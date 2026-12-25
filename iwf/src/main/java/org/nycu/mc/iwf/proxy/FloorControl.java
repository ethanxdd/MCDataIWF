package org.nycu.mc.iwf.proxy;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.Random;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.nycu.mc.iwf.RTCP.rtcp_release;
import org.nycu.mc.iwf.RTCP.rtcp_request;

/**
 * 一通群組通話的發言權：送 request 之後，收到 Granted 才算可以發話。
 * request 與 release 都會重送並且有時限，任何情況都會以 granted 或 lost 結束，不會無限等待。
 */
public class FloorControl {

    public interface Listener {
        /** 沒有主動要求就收到 Granted（server 隱含授權）時，是否正要發話 */
        boolean wantsFloor();

        void granted();

        /** 要求沒有成功，或講到一半失去發言權 */
        void lost(String reason);
    }

    private enum State { IDLE, REQUESTING, QUEUED, GRANTED, RELEASING }

    /** request / release 沒有回應時的重送間隔 */
    static final long RETRY_MS = Long.getLong("iwf.floor.retryMs", 1000L);
    static final int MAX_SENDS = 3;
    /** 在 server 排隊最多等多久 */
    static final long QUEUE_WAIT_MS = Long.getLong("iwf.floor.queueWaitMs", 10000L);
    /** 剛接通時 server 可能還沒準備好：這段時間內被 Deny 可以再試 */
    static final long DENY_RETRY_WINDOW_MS = 2000L;
    static final long DENY_RETRY_DELAY_MS = 300L;

    private static final int PRIORITY = 4;
    private static final short INDICATOR = Short.MIN_VALUE;   // normal call

    private final DatagramSocket socket;
    private final InetSocketAddress server;
    private final String userUri;
    private final ScheduledExecutorService timers;
    private final Listener listener;
    private final long ssrc = new Random().nextInt() & 0xffffffffL;

    private State state = State.IDLE;
    private boolean othersTalking;
    private boolean closed;
    private long connectedAt = System.nanoTime();
    private int sends;
    private ScheduledFuture<?> timer;

    public FloorControl(DatagramSocket rtcpSocket, InetSocketAddress server, String userUri,
            ScheduledExecutorService timers, Listener listener) {
        this.socket = rtcpSocket;
        this.server = server;
        this.userUri = userUri;
        this.timers = timers;
        this.listener = listener;
    }

    /** 通話接通的時間點，用來判斷 Deny 可否重試 */
    public synchronized void connected() {
        connectedAt = System.nanoTime();
    }

    public synchronized boolean isGranted() {
        return state == State.GRANTED;
    }

    /** 要求發言權；已在要求中或已取得時不重複要求。 */
    public void request() {
        boolean already;
        synchronized (this) {
            if (closed || state == State.REQUESTING || state == State.QUEUED) {
                return;
            }
            already = state == State.GRANTED;
            if (!already) {
                state = State.REQUESTING;
                sends = 0;
                sendAndRepeat();
            }
        }
        if (already) {
            listener.granted();
        }
    }

    /** 結束發話，或取消還沒有結果的要求。 */
    public synchronized void release() {
        if (closed || state == State.IDLE || state == State.RELEASING) {
            return;
        }
        state = State.RELEASING;
        sends = 0;
        sendAndRepeat();
    }

    public synchronized void close() {
        closed = true;
        state = State.IDLE;
        cancelTimer();
    }

    // ---- 收到 server 的 floor 訊息 ----

    public void onGranted() {
        boolean wanted = listener.wantsFloor();
        synchronized (this) {
            if (closed || state == State.GRANTED) {
                return;
            }
            if (state == State.RELEASING || state == State.IDLE && !wanted) {
                send(false);   // 已經不需要了，立刻還給 server
                return;
            }
            cancelTimer();
            othersTalking = false;
            state = State.GRANTED;
        }
        listener.granted();
    }

    public void onDeny() {
        synchronized (this) {
            if (closed || state == State.IDLE || state == State.RELEASING) {
                return;
            }
            cancelTimer();
            boolean justConnected = System.nanoTime() - connectedAt < TimeUnit.MILLISECONDS.toNanos(DENY_RETRY_WINDOW_MS);
            if (state != State.GRANTED && justConnected && !othersTalking) {
                state = State.REQUESTING;
                sends = 0;
                timer = timers.schedule(this::repeat, DENY_RETRY_DELAY_MS, TimeUnit.MILLISECONDS);
                return;
            }
            state = State.IDLE;
        }
        listener.lost("deny");
    }

    /** server 收回發言權；依規範回 Release。 */
    public void onRevoke() {
        synchronized (this) {
            if (closed) {
                return;
            }
            boolean had = state != State.IDLE && state != State.RELEASING;
            send(false);
            cancelTimer();
            state = State.IDLE;
            if (!had) {
                return;
            }
        }
        listener.lost("revoke");
    }

    /** 有人取得發言權；party 為 null 代表不知道是誰。 */
    public void onTaken(String party) {
        synchronized (this) {
            if (closed || userUri.equalsIgnoreCase(party)) {
                return;
            }
            othersTalking = true;
            if (state == State.RELEASING) {
                cancelTimer();
                state = State.IDLE;
            }
            if (state != State.GRANTED) {
                return;   // 要求還沒有結果：等 server 的 Deny / Queue / Granted，逾時會自己結束
            }
            state = State.IDLE;
        }
        listener.lost("taken");
    }

    /** 沒有人發話（Idle），或 server 送來 Release。 */
    public void onIdle() {
        synchronized (this) {
            if (closed) {
                return;
            }
            othersTalking = false;
            if (state == State.RELEASING) {
                cancelTimer();
                state = State.IDLE;
            }
            if (state != State.GRANTED) {
                return;   // 接通時 server 會先送一次 Idle，不影響正在進行的要求
            }
            state = State.IDLE;
        }
        listener.lost("idle");
    }

    public synchronized void onQueued() {
        if (closed || state != State.REQUESTING) {
            return;
        }
        cancelTimer();
        state = State.QUEUED;
        timer = timers.schedule(this::giveUp, QUEUE_WAIT_MS, TimeUnit.MILLISECONDS);
    }

    /** server 送 Disconnect：通話已不可用 */
    public void onDisconnect() {
        synchronized (this) {
            if (closed || state == State.IDLE) {
                return;
            }
            boolean had = state != State.RELEASING;
            cancelTimer();
            state = State.IDLE;
            if (!had) {
                return;
            }
        }
        listener.lost("disconnect");
    }

    // ---- 內部（呼叫時持有 lock） ----

    private void sendAndRepeat() {
        cancelTimer();
        sends++;
        send(state == State.REQUESTING);
        timer = timers.schedule(this::repeat, RETRY_MS, TimeUnit.MILLISECONDS);
    }

    private void repeat() {
        synchronized (this) {
            if (closed || state != State.REQUESTING && state != State.RELEASING) {
                return;
            }
            if (sends < MAX_SENDS) {
                sendAndRepeat();
                return;
            }
            if (state == State.RELEASING) {
                state = State.IDLE;
                return;
            }
        }
        giveUp();
    }

    private void giveUp() {
        synchronized (this) {
            if (closed || state != State.REQUESTING && state != State.QUEUED) {
                return;
            }
            send(false);   // server 之後才處理到要求時，不要讓發言權被佔住
            cancelTimer();
            state = State.IDLE;
        }
        listener.lost("no answer");
    }

    private void cancelTimer() {
        if (timer != null) {
            timer.cancel(false);
            timer = null;
        }
    }

    private void send(boolean request) {
        byte[] data = request ? new rtcp_request(ssrc, PRIORITY, userUri, INDICATOR).message
                : new rtcp_release(ssrc, userUri, INDICATOR).message;
        try {
            socket.send(new DatagramPacket(data, data.length, server));
        } catch (IOException e) {
            System.err.println("[Floor] send " + (request ? "request" : "release") + " failed: " + e);
        }
    }
}
