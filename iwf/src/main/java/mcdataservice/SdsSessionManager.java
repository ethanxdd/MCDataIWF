package mcdataservice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.nycu.mc.iwf.main.TransferLog;

/**
 * 一個使用者的所有共用 SDS session：每個對話（群組或一對一）最多一條，雙向共用，各對話互不影響。
 *
 * 建立：收送頻率達門檻時由我們送 INVITE，或由 server 邀請。兩邊同時發起時，先保留 server 的邀請不接：
 * 自己的成功就回 491，自己的失敗就改接 server 的。
 * 結束：server 在閒置 6 秒後 BYE。斷線、逾時或 BYE 時還沒確認的訊息，都以同一個 messageID 改走 SIP MESSAGE。
 */
public final class SdsSessionManager {

    /** SIP 的部分，由 MCDataClient 實作 */
    public interface Signalling {
        String localIp();
        String serverIp();
        String newCallId();
        void invite(String callId, String conversation, boolean group, String target, String selfPath) throws Exception;
        /** 放棄還沒有最終回應的 INVITE */
        void cancel(String callId);
        void bye(String callId);
        /** 接受 server 的邀請 */
        void answer(Object invite, String selfPath) throws Exception;
        void reject(Object invite, int code);
        /** 從共用 session 收到一則訊息 */
        void received(String callId, String messageId, byte[] body);
    }

    private static final long ANSWER_WAIT_MS = Long.getLong("iwf.sds.msrpConnectWaitMs", 5000L);
    private static final long PAUSE_FORBIDDEN_MS = 60000L;     // 403 / 488
    private static final long PAUSE_UNAVAILABLE_MS = 30000L;   // 480、逾時與其他失敗
    private static final long PAUSE_GLARE_MS = 2000L;          // 491：server 的邀請應該馬上會到
    private static final long PAUSE_ENDED_MS = 10000L;         // 帶 Reason 的 BYE、異常斷線
    /** TCP 先關閉時，等 server 的 BYE 多久 */
    private static final long BYE_WAIT_MS = 500L;
    /** 回 200 後等 ACK 的上限 */
    private static final long ACK_WAIT_MS = 32000L;
    /** 整個 IWF 同時存在的共用 session 上限（每條一個 socket、一條接收執行緒） */
    private static final int MAX_LEGS = Integer.getInteger("iwf.sds.maxSessions", 1000);
    private static final AtomicInteger LEGS = new AtomicInteger();

    private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "SdsLeg");
        t.setDaemon(true);
        return t;
    });
    private static final ScheduledThreadPoolExecutor TIMER = new ScheduledThreadPoolExecutor(2, r -> {
        Thread t = new Thread(r, "SdsLeg-timer");
        t.setDaemon(true);
        return t;
    });
    static {
        TIMER.setRemoveOnCancelPolicy(true);
    }

    /**
     * INVITING：自己的 INVITE 等回應；ACCEPTING：正在接 server 的邀請；
     * OPENING：已回應，等 TCP 接通或等 ACK；OPEN：可以傳送；CLOSED：已斷線，等 BYE。
     */
    private enum State { INVITING, ACCEPTING, OPENING, OPEN, CLOSED }

    private static final class Invite {
        final Object handle;
        final String callId;
        final String sdp;

        Invite(Object handle, String callId, String sdp) {
            this.handle = handle;
            this.callId = callId;
            this.sdp = sdp;
        }
    }

    private final SdsRoutingManager routing;
    private final Signalling signalling;
    private final String user;

    // 以下與 Leg 的狀態都由 lock 保護；持有 lock 時不做網路動作
    private final Object lock = new Object();
    private final Map<String, Leg> legs = new HashMap<>();        // conversationID -> leg
    private final Map<String, Leg> byCallId = new HashMap<>();
    private boolean stopped;

    public SdsSessionManager(SdsRoutingManager routing, Signalling signalling, String user) {
        this.routing = routing;
        this.signalling = signalling;
        this.user = user;
    }

    private final class Leg implements SdsMsrpLink.Listener {
        final String conversation;
        final boolean group;
        final String target;
        final SdsMsrpLink link = new SdsMsrpLink(POOL, TIMER, this);
        State state;
        String callId;
        Invite incoming;     // ACCEPTING：正在接的邀請
        Invite held;         // INVITING：先保留不接的 server 邀請
        boolean peerActive;

        Leg(String conversation, boolean group, String target, State state) {
            this.conversation = conversation;
            this.group = group;
            this.target = target;
            this.state = state;
        }

        @Override
        public void onPeerActive() {
            synchronized (lock) {
                peerActive = true;
                if (state == State.OPENING) {
                    state = State.OPEN;
                }
            }
        }

        @Override
        public void onMessage(String messageId, byte[] body) {
            try {
                signalling.received(callId, messageId, body);
            } catch (RuntimeException e) {
                e.printStackTrace();   // 一則處理失敗不影響後面的訊息
            }
        }

        @Override
        public void onAcked(SdsOutgoing m, String detail) {
            logEnd(this, m, "ok", detail);
        }

        @Override
        public void onRejected(SdsOutgoing m, String reason) {
            POOL.execute(() -> bySip(this, m, reason));
        }

        @Override
        public void onIdle() {
            end(this, 0, true, "idle");
        }

        @Override
        public void onClosed(String reason, List<SdsOutgoing> unacked) {
            boolean unanswered;
            synchronized (lock) {
                unanswered = state == State.ACCEPTING;
                state = State.CLOSED;
                if (unanswered && !remove(this)) {
                    return;   // 已被 CANCEL 或登出，最終回應已經送過
                }
            }
            if (unanswered) {
                // 還沒回 200 連線就斷了：INVITE 仍要有最終回應
                routing.pause(conversation, PAUSE_UNAVAILABLE_MS);
                signalling.reject(incoming.handle, 500);
                return;
            }
            for (SdsOutgoing m : unacked) {
                bySip(this, m, reason);
            }
            // server 正常結束時 TCP 與 BYE 會一起到；真的只有斷線才由我們 BYE
            TIMER.schedule(() -> end(this, PAUSE_ENDED_MS, true, reason), BYE_WAIT_MS, TimeUnit.MILLISECONDS);
        }
    }

    // ------------------------------------------------------------------ 傳送

    /** 這個對話有可用的 session 就送出並回傳 true；否則回傳 false，由呼叫端走 SIP。不會阻塞。 */
    public boolean send(String conversation, SdsOutgoing m) {
        Leg leg;
        synchronized (lock) {
            leg = legs.get(conversation);
            if (leg == null || leg.state != State.OPEN) {
                return false;
            }
        }
        if (!leg.link.send(m)) {
            return false;
        }
        byte[] text = m.text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        TransferLog.write(System.currentTimeMillis(), "SEND_BEGIN", TransferLog.SDS_MEDIA, user, leg.target, m.messageId,
                leg.callId, 0, text.length, 0, "ok", "");
        return true;
    }

    public boolean isOpen(String conversation) {
        synchronized (lock) {
            Leg leg = legs.get(conversation);
            return leg != null && leg.state == State.OPEN;
        }
    }

    public int size() {
        synchronized (lock) {
            return legs.size();
        }
    }

    private void bySip(Leg leg, SdsOutgoing m, String reason) {
        logEnd(leg, m, "fail", "to_sip:" + reason);
        try {
            m.sendBySip.accept(reason);
        } catch (RuntimeException e) {
            System.err.println("[SDS] 改走 SIP 失敗 messageID=" + m.messageId + ": " + e);
        }
    }

    private void logEnd(Leg leg, SdsOutgoing m, String result, String detail) {
        int n = m.text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        TransferLog.write(System.currentTimeMillis(), "SEND_END", TransferLog.SDS_MEDIA, user, leg.target, m.messageId,
                leg.callId, "ok".equals(result) ? n : 0, n, SdsMsrpLink.nowMs() - m.startedAt, result, detail);
    }

    // ------------------------------------------------------------------ 自己發起

    /** 達到門檻：這個對話還沒有 session 就在背景建立。target 群組是 id@host，一對一是帳號。 */
    public void open(String conversation, boolean group, String target) {
        Leg leg = new Leg(conversation, group, target, State.INVITING);
        synchronized (lock) {
            if (stopped || legs.containsKey(conversation) || !add(leg)) {
                return;
            }
        }
        POOL.execute(() -> invite(leg));
    }

    private void invite(Leg leg) {
        try {
            String selfPath = leg.link.reserve(signalling.localIp());
            String callId = signalling.newCallId();
            synchronized (lock) {
                if (legs.get(leg.conversation) != leg) {
                    return;   // 已登出
                }
                leg.callId = callId;
                byCallId.put(callId, leg);
            }
            TIMER.schedule(() -> {
                if (inviteFailed(leg, PAUSE_UNAVAILABLE_MS, "invite_timeout")) {
                    signalling.cancel(callId);
                }
            }, ANSWER_WAIT_MS, TimeUnit.MILLISECONDS);
            signalling.invite(callId, leg.conversation, leg.group, leg.target, selfPath);
        } catch (Exception e) {
            inviteFailed(leg, PAUSE_UNAVAILABLE_MS, "invite_error:" + e.getMessage());
        }
    }

    /** INVITE 收到 200，而且 ACK 已經送出。回傳 false = 不是這裡的（或已放棄的）INVITE。 */
    public boolean onAnswer(String callId, String body) {
        Leg leg;
        Invite held;
        synchronized (lock) {
            leg = byCallId.get(callId);
            if (leg == null) {
                return false;
            }
            if (leg.state != State.INVITING) {
                return true;   // 重送的 200
            }
            leg.state = State.OPENING;
            held = leg.held;
            leg.held = null;
        }
        if (held != null) {
            signalling.reject(held.handle, 491);
        }
        POOL.execute(() -> {
            try {
                leg.link.connect(signalling.serverIp(), SdsSdp.parse(body));
                synchronized (lock) {
                    if (leg.state == State.OPENING) {
                        leg.state = State.OPEN;
                    }
                }
            } catch (Exception e) {
                leg.link.shutdown();
                end(leg, PAUSE_UNAVAILABLE_MS, true, "connect_error:" + e.getMessage());
            }
        });
        return true;
    }

    /** INVITE 被拒絕（code >= 300）或逾時（code = 408）。 */
    public boolean onInviteFailed(String callId, int code) {
        Leg leg;
        synchronized (lock) {
            leg = byCallId.get(callId);
        }
        if (leg == null) {
            return false;
        }
        long pause = code == 403 || code == 488 ? PAUSE_FORBIDDEN_MS : code == 491 ? PAUSE_GLARE_MS : PAUSE_UNAVAILABLE_MS;
        inviteFailed(leg, pause, "invite_rejected_" + code);
        return true;
    }

    private boolean inviteFailed(Leg leg, long pauseMs, String reason) {
        Invite held;
        Leg accepted = null;
        boolean full = false;
        synchronized (lock) {
            if (leg.state != State.INVITING || !remove(leg)) {
                return false;
            }
            held = leg.held;
            if (held != null) {
                accepted = newIncoming(leg.conversation, leg.group, leg.target, held);
                full = !add(accepted);
            }
        }
        System.err.println("[SDS] MSRP 沒有建立，使用 SIP MESSAGE：" + leg.target + " " + reason);
        leg.link.shutdown();
        routing.pause(leg.conversation, pauseMs);
        if (full) {
            signalling.reject(held.handle, 486);
        } else if (accepted != null) {
            Leg a = accepted;
            POOL.execute(() -> accept(a));
        }
        return true;
    }

    // ------------------------------------------------------------------ server 發起

    /** 收到帶有共用標記的 INVITE。 */
    public void onInvite(Object handle, String callId, String conversation, boolean group, String target, String sdp) {
        Invite invite = new Invite(handle, callId, sdp);
        Leg leg = null;
        int reject = 0;
        synchronized (lock) {
            Leg current = legs.get(conversation);
            if (byCallId.containsKey(callId)) {
                return;   // 重送
            }
            if (stopped) {
                reject = 480;
            } else if (current == null) {
                leg = newIncoming(conversation, group, target, invite);
                if (!add(leg)) {
                    reject = 486;
                }
            } else if (current.state == State.INVITING && current.held == null) {
                current.held = invite;
                return;
            } else {
                reject = 491;
            }
        }
        if (reject != 0) {
            signalling.reject(handle, reject);
            return;
        }
        Leg accepted = leg;
        POOL.execute(() -> accept(accepted));
    }

    private Leg newIncoming(String conversation, boolean group, String target, Invite invite) {
        Leg leg = new Leg(conversation, group, target, State.ACCEPTING);
        leg.incoming = invite;
        leg.callId = invite.callId;
        return leg;
    }

    private void accept(Leg leg) {
        String error = null;
        try {
            SdsSdp sdp = SdsSdp.parse(leg.incoming.sdp);
            leg.link.reserve(signalling.localIp());
            leg.link.connect(signalling.serverIp(), sdp);
        } catch (Exception e) {
            error = "accept_error:" + e.getMessage();
        }
        synchronized (lock) {
            if (leg.state != State.ACCEPTING || legs.get(leg.conversation) != leg) {
                leg.link.shutdown();
                return;   // 已被 CANCEL 或登出，最終回應已經送過
            }
            leg.state = leg.peerActive ? State.OPEN : State.OPENING;   // 從這裡開始由我們負責最終回應
        }
        if (error != null) {
            leg.link.shutdown();
            signalling.reject(leg.incoming.handle, 500);
            end(leg, PAUSE_UNAVAILABLE_MS, false, error);
            return;
        }
        try {
            signalling.answer(leg.incoming.handle, leg.link.selfPath());
        } catch (Exception e) {
            leg.link.shutdown();
            end(leg, PAUSE_UNAVAILABLE_MS, false, "answer_error:" + e.getMessage());
            return;
        }
        TIMER.schedule(() -> {
            boolean noAck;
            synchronized (lock) {
                noAck = leg.state == State.OPENING;
            }
            if (noAck) {
                end(leg, PAUSE_UNAVAILABLE_MS, true, "no_ack");
            }
        }, ACK_WAIT_MS, TimeUnit.MILLISECONDS);
    }

    /** 收到對我們 200 的 ACK：可以開始傳送 */
    public boolean onAck(String callId) {
        synchronized (lock) {
            Leg leg = byCallId.get(callId);
            if (leg == null) {
                return false;
            }
            if (leg.state == State.OPENING) {
                leg.state = State.OPEN;
            }
            return true;
        }
    }

    /** 收到 CANCEL（呼叫端已回 200）。還沒回應的邀請回 487。 */
    public boolean onCancel(String callId) {
        Object handle = null;
        Leg cancelled = null;
        synchronized (lock) {
            Leg leg = byCallId.get(callId);
            if (leg != null) {
                if (leg.state != State.ACCEPTING) {
                    return true;   // 已經回過最終回應，CANCEL 沒有作用
                }
                remove(leg);
                cancelled = leg;
                handle = leg.incoming.handle;
            } else {
                for (Leg l : legs.values()) {
                    if (l.held != null && l.held.callId.equals(callId)) {
                        handle = l.held.handle;
                        l.held = null;
                        break;
                    }
                }
            }
        }
        if (cancelled != null) {
            cancelled.link.shutdown();
        }
        if (handle == null) {
            return false;
        }
        signalling.reject(handle, 487);
        return true;
    }

    // ------------------------------------------------------------------ 結束

    /** 收到 BYE（由呼叫端回 200）。withReason：server 不希望馬上再建立。 */
    public boolean onBye(String callId, boolean withReason) {
        Leg leg;
        synchronized (lock) {
            leg = byCallId.get(callId);
            if (leg == null) {
                return false;
            }
            remove(leg);
        }
        routing.reset(leg.conversation);
        if (withReason) {
            routing.pause(leg.conversation, PAUSE_ENDED_MS);
        }
        leg.link.closeSoon("remote_bye");
        return true;
    }

    private void end(Leg leg, long pauseMs, boolean bye, String reason) {
        synchronized (lock) {
            if (!remove(leg)) {
                return;   // 已經由 BYE 或登出結束
            }
        }
        if (pauseMs > 0) {
            System.err.println("[SDS] MSRP session 結束：" + leg.target + " " + reason);
            routing.pause(leg.conversation, pauseMs);
        }
        routing.reset(leg.conversation);
        if (bye) {
            signalling.bye(leg.callId);
        }
        leg.link.close(reason);
    }

    /** 登出：結束所有 session，未確認的訊息先改走 SIP 送出。返回後才能送 REGISTER expires=0。 */
    public void stop() {
        List<Leg> all;
        synchronized (lock) {
            stopped = true;
            all = new ArrayList<>(legs.values());
            for (Leg leg : all) {
                remove(leg);
            }
        }
        for (Leg leg : all) {
            List<SdsOutgoing> unacked = leg.link.shutdown();
            if (leg.held != null) {
                signalling.reject(leg.held.handle, 480);
            }
            if (leg.state == State.ACCEPTING) {
                signalling.reject(leg.incoming.handle, 480);
            } else if (leg.state == State.INVITING) {
                if (leg.callId != null) {
                    signalling.cancel(leg.callId);
                }
            } else {
                signalling.bye(leg.callId);
            }
            if (unacked != null) {
                for (SdsOutgoing m : unacked) {
                    bySip(leg, m, "logout");
                }
            }
        }
    }

    /** 重新登入後允許再次建立 */
    public void start() {
        synchronized (lock) {
            stopped = false;
        }
    }

    // 需持有 lock
    private boolean add(Leg leg) {
        if (LEGS.incrementAndGet() > MAX_LEGS) {
            LEGS.decrementAndGet();
            return false;
        }
        legs.put(leg.conversation, leg);
        if (leg.callId != null) {
            byCallId.put(leg.callId, leg);
        }
        return true;
    }

    // 需持有 lock
    private boolean remove(Leg leg) {
        if (!legs.remove(leg.conversation, leg)) {
            return false;
        }
        LEGS.decrementAndGet();
        if (leg.callId != null) {
            byCallId.remove(leg.callId);
        }
        return true;
    }
}
