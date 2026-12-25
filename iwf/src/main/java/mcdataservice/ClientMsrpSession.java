package mcdataservice;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.nycu.mc.iwf.main.FdHttpTransfer;
import org.nycu.mc.iwf.main.TransferLog;

/**
 * 一次 SDS / FD using media plane 的傳送或接收（一個 INVITE、一條 MSRP TCP 連線、一則訊息或一個檔案）。
 * 例外：接收 SDS 時，對方可以在同一條連線陸續送多則訊息，直到 BYE、關閉連線或閒置逾時。
 *
 * 記憶體原則：
 * 1. 建立前必須先取得名額（MsrpThreadPoolManager.SEND_SLOTS / RECV_SLOTS），由本物件負責歸還，只歸還一次。
 * 2. 接收只用一條執行緒邊讀邊解析，沒有佇列；處理不及時 TCP 會自動讓對方變慢。
 * 3. 不論成功、失敗、逾時、INVITE 沒回應，最後都走 shutdown()：關 socket、歸還名額、從 map 移除（並由 MCDataClient 送 BYE）。
 *
 * 傳送確認：
 * - 每個 SEND 用新的 transaction id，同一則訊息／檔案共用一個 Message-ID；To-Path 是 server SDP 的 a=path。
 * - 未收到 200 的資料量不超過 WINDOW_BYTES；全部 SEND 都收到 200 才算成功。非 200 或 REPORT 失敗立即結束。
 * - 舊 server 不回 200：開始傳送後 ACK_PROBE_MS 內一個 200 都沒有，就不等確認繼續送，寫完後等 server 的 BYE／關閉連線。
 *   之後只要收到任何 200，就恢復成等確認的方式。
 */
public class ClientMsrpSession {

    /** 傳輸中無任何活動即判定卡死 */
    private static final long IDLE_TIMEOUT_MS = Long.getLong("iwf.msrp.idleTimeoutMs", 120000L);
    /** INVITE 送出後等不到連線的上限（SIP transaction 逾時是 32 秒，這是最後防線） */
    private static final long CONNECT_WAIT_MS = 40000L;
    /** 等 200 的上限：這段時間內沒有任何新的 200 就判定失敗（server 硬碟卡住時會比較慢，所以給得長） */
    private static final long ACK_TIMEOUT_MS = Long.getLong("iwf.msrp.ackTimeoutMs", 120000L);
    /** 已送出但未確認的上限 */
    private static final long WINDOW_BYTES = Long.getLong("iwf.msrp.windowBytes", 1024L * 1024);
    private static final int CHUNK_BYTES = Integer.getInteger("iwf.msrp.chunkBytes", 8 * 1024);
    /** 開始傳送後這麼久完全沒有 200，就當作對方不回 200（舊 server） */
    private static final long ACK_PROBE_MS = Long.getLong("iwf.msrp.ackProbeMs", 5000L);
    /** 不回 200 的情況下，寫完後等 server BYE／關閉連線的上限 */
    private static final long NO_ACK_LINGER_MS = Long.getLong("iwf.msrp.noAckLingerMs", 15000L);
    private static final long NO_ACK_LINGER_SDS_MS = 5000L;
    /** 連線先關閉、一個 200 都沒有時，再等 server BYE 的上限 */
    private static final long CLOSE_BYE_WAIT_MS = 6000L;
    /** 對方已 BYE 時，還在路上的 200 / REPORT 最多再等多久 */
    private static final long BYE_GRACE_MS = 500L;
    /** 接收端收完、回 200 後，等 server 關閉連線或 BYE 的上限 */
    private static final long RECV_LINGER_MS = Long.getLong("iwf.msrp.recvLingerMs", 5000L);
    /** 接收端待送的回應上限：對方完全不讀時（舊 server）不再累積 */
    private static final int MAX_PENDING_RESPONSES = 4096;
    private static final int TCP_CONNECT_TIMEOUT_MS = 10000;

    private static final ScheduledThreadPoolExecutor WATCHDOG = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "MsrpWatchdog-Worker");
        t.setDaemon(true);
        return t;
    });
    static {
        WATCHDOG.setRemoveOnCancelPolicy(true);   // 取消後立刻移除，不讓已結束的連線被排程器抓住
    }

    /** 曾經整筆都沒回 200、由 server BYE 結束的 server；下一筆直接不等確認，收到 200 就移除 */
    private static final Set<String> NO_ACK_SERVERS = ConcurrentHashMap.newKeySet();
    /** 寫 200 給 server 用，與讀取分開：就算對方不讀，也不會卡住接收。每個 session 同時最多一個工作 */
    private static final ExecutorService RESPONSE_POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "MsrpResponse");
        t.setDaemon(true);
        return t;
    });
    /** 已收完、名額已歸還、只在等 server 關閉的接收連線數 */
    private static final AtomicInteger RECV_LINGERING = new AtomicInteger();
    private static final Pattern MSRP_URI = Pattern.compile("msrps?://[^:/;\\s]+:(\\d+)(?:/([^;\\s]*))?(?:;\\S*)?");

    /** 接收端統計，每 5 秒印一行（含 heap 使用量），沒有接收時不印 */
    private static final FdHttpTransfer.Stats RX_STATS = new FdHttpTransfer.Stats("MSRP_RX_STAT");
    static {
        RX_STATS.setExtra(() -> {
            int used = MsrpThreadPoolManager.MAX_RECV - MsrpThreadPoolManager.RECV_SLOTS.availablePermits();
            return used == 0 ? "" : " active=" + used;
        });
    }

    private final boolean sending;
    private final String type;          // TransferLog.SDS_MEDIA / FD_MEDIA
    private final String serverIp;
    private final String user;
    private final String peer;
    private final String messageId;     // mcdata-signalling 的 messageID，收送兩端用它對應
    private final String callId;
    private final Semaphore slot;
    private final Consumer<ClientMsrpSession> onClosed;
    private final long beginTime = System.currentTimeMillis();

    private final String sessionId = newId().substring(0, 12);

    private volatile int serverPort;
    private volatile String serverPath;              // server SDP 的 a=path，SEND 的 To-Path
    private volatile String selfPath;                // 自己的 path；連線後才知道 port
    /** server SDP 有 a=setup:passive 與 session-id：很可能是會回 200 的新 server */
    private volatile boolean ackExpected;
    private volatile Socket socket;
    private volatile long lastActivity = beginTime;
    private volatile long idleLimit = CONNECT_WAIT_MS;
    private volatile long bytes = 0;
    private volatile long total = -1;
    private ScheduledFuture<?> watchdog;

    private String pendingText;
    private long pendingFileSize = -1;

    private final AtomicBoolean answered = new AtomicBoolean(false);
    private final AtomicBoolean finished = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final CountDownLatch done = new CountDownLatch(1);
    private volatile FdHttpTransfer.Result result;

    // 傳送端的確認狀態，以下都由 ackLock 保護
    private final Object ackLock = new Object();
    private final Set<String> unacked = new HashSet<>();
    private boolean noAckMode;
    private boolean anyAck;
    private boolean allWritten;
    private boolean remoteClosed;
    private boolean remoteBye;
    private long firstSendAt;
    private long lastWriteAt;
    private long lastAckAt;

    // 接收端狀態，只由接收執行緒使用
    private String recvMessageId;
    private boolean rangeError;
    private final ConcurrentLinkedQueue<byte[]> responses = new ConcurrentLinkedQueue<>();
    private final AtomicInteger responseCount = new AtomicInteger();
    private final AtomicBoolean responding = new AtomicBoolean();
    private final AtomicBoolean slotReleased = new AtomicBoolean();
    private volatile Consumer<String> onMessage;
    private volatile Consumer<FdHttpTransfer.Result> onResult;

    // 各階段時間（media_timing.csv）
    private volatile long queueMs;
    private volatile long answeredAt;
    private volatile long connectedAt;

    /**
     * @param slot     已經取得的名額；從這裡開始由本物件負責歸還
     * @param onClosed 結束時呼叫一次（用來從 map 移除），可為 null
     */
    public ClientMsrpSession(boolean sending, String type, String serverIp, String user, String peer,
                             String messageId, String callId, Semaphore slot, Consumer<ClientMsrpSession> onClosed) {
        this.sending = sending;
        this.type = type;
        this.serverIp = serverIp;
        this.user = user;
        this.peer = peer;
        this.messageId = messageId;
        this.callId = callId;
        this.slot = slot;
        this.onClosed = onClosed;
        if (!sending) {
            RX_STATS.ensureReporter();
        }
    }

    /** 接收端：每完整收到一則訊息呼叫一次，參數是 MSRP Message-ID（沒有就用 signalling 的 messageID）。連線前設定。 */
    public void setOnMessage(Consumer<String> listener) {
        this.onMessage = listener;
    }

    /** 結果確定時呼叫一次；可能在 SIP 收訊執行緒上，不可阻塞。送 INVITE 前設定。 */
    public void setOnResult(Consumer<FdHttpTransfer.Result> listener) {
        this.onResult = listener;
    }

    /** 寫 BEGIN log 並開始計時。送出端在送 INVITE 前呼叫，接收端在連線前呼叫。 */
    public void begin() {
        TransferLog.write(beginTime, sending ? "SEND_BEGIN" : "RECV_BEGIN", type, user, peer, messageId, callId,
                0, total, 0, "ok", "");
        synchronized (this) {
            if (!closed.get()) {
                watchdog = WATCHDOG.scheduleWithFixedDelay(this::checkIdle, 1, 1, TimeUnit.SECONDS);
            }
        }
    }

    private void checkIdle() {
        long idle = System.currentTimeMillis() - lastActivity;
        if (idle > idleLimit) {
            if (!sending && receivedAll()) {
                finish(true, "no_last_flag");
            }
            fail(socket == null ? "no_connection_after_invite" : "idle_timeout_" + idle + "ms");
        }
    }

    public void setPendingText(String text) {
        this.pendingText = text;
        this.total = text.getBytes(StandardCharsets.UTF_8).length;
    }

    public void setPendingFileSize(long size) {
        this.pendingFileSize = size;
        this.total = size;
    }

    /** 等送出名額花的時間，只用於記錄 */
    public void setQueueMs(long ms) {
        this.queueMs = ms;
    }

    /**
     * 設定 server SDP 的內容。path 是 a=path 的值，例如 msrp://1.2.3.4:5000/abc;tcp。
     * 連線的 IP 沿用設定檔的 server IP，只取 path 的 port。
     */
    public void setServerSdp(String path, boolean passive) {
        Matcher m = path == null ? null : MSRP_URI.matcher(path.trim());
        if (m == null || !m.lookingAt()) {
            throw new IllegalArgumentException("bad a=path: " + path);
        }
        serverPort = Integer.parseInt(m.group(1));
        boolean hasSession = m.group(2) != null && !m.group(2).isEmpty();
        serverPath = hasSession ? path.trim() : "msrp://" + serverIp + ":" + serverPort + "/" + sessionId + ";tcp";
        ackExpected = passive && hasSession;
    }

    /** 自己的 a=path，連線成功後才有值 */
    public String getSelfPath() {
        return selfPath;
    }

    /** 整個傳送都沒收到過 200（舊 server）：BYE 要晚一點送，讓 server 把資料轉完 */
    public boolean endedWithoutAck() {
        synchronized (ackLock) {
            return sending && allWritten && !anyAck;
        }
    }

    /** MSRP 的 TCP 是否已接通過 */
    public boolean isConnected() {
        return connectedAt > 0;
    }

    /** 第一次收到 INVITE 200 OK 回傳 true；重送的 200 OK 回傳 false。 */
    public boolean markAnswered() {
        boolean first = answered.compareAndSet(false, true);
        if (first) {
            answeredAt = System.currentTimeMillis();
        }
        return first;
    }

    /** 建立 TCP 連線並開始接收。失敗會寫 log、釋放資源並丟例外。會阻塞，不可在 SIP 收訊執行緒呼叫。 */
    public void connect() throws IOException {
        Socket s = new Socket();
        try {
            s.setKeepAlive(true);
            s.connect(new InetSocketAddress(serverIp, serverPort), TCP_CONNECT_TIMEOUT_MS);
            selfPath = "msrp://" + s.getLocalAddress().getHostAddress() + ":" + s.getLocalPort() + "/" + sessionId + ";tcp";
            connectedAt = System.currentTimeMillis();
            socket = s;
            touch();
            // 傳送端等 200 有自己的逾時，watchdog 要比它晚
            idleLimit = sending ? Math.max(IDLE_TIMEOUT_MS, ACK_TIMEOUT_MS + 10000L) : IDLE_TIMEOUT_MS;
            if (closed.get()) {
                throw new IOException("session already closed");
            }
            Thread t = new Thread(this::receiveLoop, sending ? "MsrpTx-reader" : "MsrpReceiver");
            t.setDaemon(true);
            t.start();
        } catch (IOException | RuntimeException | Error e) {
            closeQuietly(s);
            fail("connect_error:" + e.getMessage());
            throw e;
        }
    }

    // ------------------------------------------------------------------ 接收

    private void receiveLoop() {
        MsrpStreamParser parser = new MsrpStreamParser(new MsrpStreamParser.Handler() {
            @Override
            public void onSend(String txId, String headers, long bodyBytes, long rangeStart, long totalBytes, char flag) {
                if (!sending) {
                    onChunk(txId, headers, bodyBytes, rangeStart, totalBytes, flag);
                }
            }

            @Override
            public void onResponse(String txId, int code) {
                if (sending) {
                    onAck(txId, code);
                }
            }

            @Override
            public void onReport(String txId, int status, String headers) {
                if (sending && status != 200) {
                    fail("msrp_report_" + status);
                }
            }
        });
        String reason = "closed_before_end";
        boolean lingering = false;
        try {
            Socket s = socket;
            InputStream in = s.getInputStream();
            int n;
            while ((n = in.read(parser.buffer(), parser.writePos(), parser.writeRoom())) != -1) {
                touch();
                parser.advance(n);
                if (!sending && finished.get() && !lingering) {
                    // 已收完：先歸還名額，再等 server 讀到 200 後 BYE／關閉。等待中的連線太多時只等 100 ms
                    lingering = true;
                    releaseSlot();
                    // SDS 可能還有下一則，等到 BYE 或閒置逾時才關閉
                    long linger = isSds() ? IDLE_TIMEOUT_MS : RECV_LINGER_MS;
                    boolean room = RECV_LINGERING.incrementAndGet() <= MsrpThreadPoolManager.MAX_RECV;
                    idleLimit = linger + 1000L;
                    s.setSoTimeout(room ? (int) linger : 100);
                }
            }
        } catch (IOException e) {
            reason = "read_error:" + e.getMessage();
        } catch (Throwable t) {
            reason = "error:" + t;
            t.printStackTrace();
        }
        if (lingering) {
            RECV_LINGERING.decrementAndGet();
        }
        if (sending) {
            synchronized (ackLock) {
                if (allWritten) {
                    // 已全部寫出：成功或失敗由傳送執行緒依確認狀態決定
                    remoteClosed = true;
                    ackLock.notifyAll();
                    return;
                }
            }
        } else if (receivedAll()) {
            finish(true, "no_last_flag");
        }
        fail(reason);   // 已經 finish 過就只會關閉連線，不會重複寫 log
    }

    /** 大小已收齊（對方沒有送 '$' 就關閉時使用） */
    private boolean receivedAll() {
        return total > 0 && bytes == total && !rangeError;
    }

    /** 接收端：處理一個 SEND 並回應。 */
    private void onChunk(String txId, String headers, long bodyBytes, long rangeStart, long totalBytes, char flag) {
        String report = MsrpStreamParser.header(headers, "Failure-Report");
        boolean reply = report == null || "yes".equalsIgnoreCase(report);
        if (finished.get() && !isSds()) {
            if (reply) {
                respond(txId, headers, "200 OK");
            }
            return;
        }
        String id = MsrpStreamParser.header(headers, "Message-ID");
        if (bodyBytes > 0 && id != null && !id.equals(recvMessageId)) {
            recvMessageId = id;
            bytes = 0;
            rangeError = false;
        }
        if (bodyBytes > 0 && rangeStart > 0 && rangeStart != bytes + 1) {
            rangeError = true;
        }
        bytes += bodyBytes;
        if (totalBytes >= 0) {
            total = totalBytes;
        }
        // 還沒有任何內容就收到沒有 Byte-Range 的空 SEND：只是用來綁定連線，不是檔案結尾
        boolean last = flag == '$' && (bytes > 0 || totalBytes >= 0);
        boolean bad = last && (rangeError || (total >= 0 && bytes != total));
        if (reply) {
            respond(txId, headers, bad ? "413 Incomplete" : "200 OK");
        }
        if (flag == '#') {
            received(false, "aborted_by_sender");
        } else if (bad) {
            received(false, rangeError ? "byte_range_gap" : "size_mismatch");
        } else if (last) {
            received(true, "");
        }
    }

    private boolean isSds() {
        return TransferLog.SDS_MEDIA.equals(type);
    }

    /** 收完一則。第一則決定這條連線的結果；SDS 後續每一則另外記一行 RECV_END。 */
    private void received(boolean ok, String detail) {
        String id = recvMessageId != null ? recvMessageId : messageId;
        if (!finished.get()) {
            finish(ok, detail);
        } else {
            TransferLog.write(System.currentTimeMillis(), "RECV_END", type, user, peer, id, callId,
                    bytes, total, 0, ok ? "ok" : "fail", detail);
            RX_STATS.record(new FdHttpTransfer.Result(ok ? 200 : -1, 0, bytes, ok ? null : detail));
        }
        Consumer<String> listener = onMessage;
        if (ok && listener != null) {
            listener.accept(id);
        }
        if (isSds()) {
            recvMessageId = null;
            bytes = 0;
            total = -1;
            rangeError = false;
        }
    }

    private void respond(String txId, String sendHeaders, String status) {
        String from = MsrpStreamParser.header(sendHeaders, "From-Path");
        if (from == null || responseCount.get() >= MAX_PENDING_RESPONSES) {
            return;
        }
        responseCount.incrementAndGet();
        responses.add(("MSRP " + txId + " " + status + "\r\n"
                + "To-Path: " + from.split("\\s+")[0] + "\r\n"
                + "From-Path: " + selfPath + "\r\n"
                + "-------" + txId + "$\r\n").getBytes(StandardCharsets.UTF_8));
        if (responding.compareAndSet(false, true)) {
            RESPONSE_POOL.execute(this::writeResponses);
        }
    }

    private void writeResponses() {
        try {
            OutputStream out = socket.getOutputStream();
            do {
                byte[] b;
                while ((b = responses.poll()) != null) {
                    responseCount.decrementAndGet();
                    out.write(b);
                }
                responding.set(false);
            } while (!responses.isEmpty() && responding.compareAndSet(false, true));
        } catch (IOException e) {
            // 連線已斷，由接收執行緒處理；responding 維持 true，不再嘗試寫
        }
    }

    // ------------------------------------------------------------------ 傳送

    /** 連線成功後在背景送出 pending 的訊息或檔案。 */
    public void sendPending() {
        try {
            MsrpThreadPoolManager.SENDER_POOL.execute(() -> {
                try {
                    if (pendingText != null) {
                        sendText(pendingText);
                    } else {
                        sendVirtualFile(pendingFileSize);
                    }
                    touch();
                    finish(true, awaitConfirm());
                    shutdown();
                } catch (Throwable e) {
                    fail(e instanceof SendFailed ? e.getMessage() : "write_error:" + e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            fail("sender_pool_full");
        }
    }

    private void sendText(String message) throws IOException {
        byte[] body = message.getBytes(StandardCharsets.UTF_8);
        String tx = newId();
        beforeWrite(tx);
        byte[] head = (headerPrefix(tx, messageId)   // server 以 Message-ID 當訊息編號，要和 signalling 的 messageID 相同
                + "Byte-Range: 1-" + body.length + "/" + body.length + "\r\n"
                + "Content-Type: text/plain\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n-------" + tx + "$\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] packet = new byte[head.length + body.length + tail.length];
        System.arraycopy(head, 0, packet, 0, head.length);
        System.arraycopy(body, 0, packet, head.length, body.length);
        System.arraycopy(tail, 0, packet, head.length + body.length, tail.length);
        OutputStream out = socket.getOutputStream();
        out.write(packet);
        out.flush();
        bytes = body.length;
        afterLastWrite();
    }

    /** 傳送失敗，訊息就是寫進 log 的原因 */
    private static final class SendFailed extends IOException {
        private static final long serialVersionUID = 1L;
        SendFailed(String reason) { super(reason); }
    }

    /** 送一個 SEND 之前：未確認的量已達上限就等 200；登記這個 transaction。 */
    private void beforeWrite(String tx) throws IOException {
        synchronized (ackLock) {
            if (firstSendAt == 0) {
                firstSendAt = System.currentTimeMillis();
                noAckMode = NO_ACK_SERVERS.contains(serverIp);
            }
            long waitFrom = System.currentTimeMillis();
            int limit = (int) Math.max(1, WINDOW_BYTES / CHUNK_BYTES);
            while (true) {
                checkOpen();
                long now = System.currentTimeMillis();
                if (remoteBye) {
                    pause(BYE_GRACE_MS);          // 讓同時到達的 REPORT / 錯誤回應先被處理，留下真正原因
                    checkOpen();
                    throw new SendFailed("remote_bye_before_end");
                }
                if (noAckMode || unacked.size() < limit) {
                    break;
                }
                if (!anyAck) {
                    long left = firstSendAt + ACK_PROBE_MS - now;
                    if (left <= 0) {
                        noAckMode = true;
                        break;
                    }
                    ackWait(left);
                } else {
                    long left = Math.max(waitFrom, lastAckAt) + ACK_TIMEOUT_MS - now;
                    if (left <= 0) {
                        throw new SendFailed("ack_timeout");
                    }
                    ackWait(left);
                }
            }
            unacked.add(tx);
        }
    }

    private void afterLastWrite() {
        synchronized (ackLock) {
            allWritten = true;
            lastWriteAt = System.currentTimeMillis();
        }
    }

    /** 收到對 SEND 的回應。 */
    private void onAck(String txId, int code) {
        synchronized (ackLock) {
            if (!unacked.contains(txId)) {
                return;
            }
            if (code == 200) {
                unacked.remove(txId);
                if (!anyAck) {
                    anyAck = true;
                    NO_ACK_SERVERS.remove(serverIp);
                }
                noAckMode = false;
                lastAckAt = System.currentTimeMillis();
                ackLock.notifyAll();
                return;
            }
        }
        fail("msrp_" + code);
    }

    /**
     * 全部寫出後等確認。回傳寫進 log 的備註（一般是空字串），失敗丟 SendFailed。
     * 一個 200 都沒收到時視為舊 server：server BYE 或關閉連線就算送完；都沒有則等到上限。
     */
    private String awaitConfirm() throws IOException {
        synchronized (ackLock) {
            while (true) {
                checkOpen();
                if (unacked.isEmpty()) {
                    return "";
                }
                // 看起來是新 server 的檔案傳送：可能只是硬碟慢，等滿 ACK_TIMEOUT_MS
                boolean strict = ackExpected && pendingText == null;
                long now = System.currentTimeMillis();
                if (remoteBye || remoteClosed) {
                    long before = unacked.size();
                    if (!remoteClosed) {
                        pause(BYE_GRACE_MS);
                    } else if (strict && !anyAck && !remoteBye) {
                        // 連線斷了又沒有任何 200：舊 server 幾秒內會送 BYE，沒有 BYE 就是真的斷線
                        for (long end = now + CLOSE_BYE_WAIT_MS; !remoteBye && !closed.get() && now < end; now = System.currentTimeMillis()) {
                            ackWait(end - now);
                        }
                        if (!remoteBye) {
                            throw new SendFailed("closed_without_ack");
                        }
                    }
                    checkOpen();
                    if (unacked.isEmpty()) {
                        return "";
                    }
                    if (anyAck) {
                        throw new SendFailed("closed_before_ack_" + unacked.size() + "_of_" + before);
                    }
                    if (remoteBye) {
                        NO_ACK_SERVERS.add(serverIp);
                    }
                    return "unconfirmed";
                }
                long left;
                if (anyAck) {
                    left = Math.max(lastWriteAt, lastAckAt) + ACK_TIMEOUT_MS - now;
                } else {
                    long limit = strict ? ACK_TIMEOUT_MS
                            : pendingText != null && !ackExpected ? NO_ACK_LINGER_SDS_MS : NO_ACK_LINGER_MS;
                    left = lastWriteAt + limit - now;
                    if (left <= 0 && !strict) {
                        return "unconfirmed";
                    }
                }
                if (left <= 0) {
                    throw new SendFailed("ack_timeout");
                }
                ackWait(left);
            }
        }
    }

    private void checkOpen() throws IOException {
        if (closed.get() || finished.get()) {
            throw new SendFailed("session_closed");
        }
    }

    /** 需持有 ackLock。等到有變化或時間到。 */
    private void ackWait(long ms) throws IOException {
        try {
            ackLock.wait(Math.max(1, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SendFailed("interrupted");
        }
    }

    /** 需持有 ackLock。等滿 ms，或已關閉、已全部確認。 */
    private void pause(long ms) throws IOException {
        long end = System.currentTimeMillis() + ms;
        long left;
        while ((left = end - System.currentTimeMillis()) > 0 && !closed.get() && !unacked.isEmpty()) {
            ackWait(left);
        }
    }

    /** 送出指定大小的測試內容（全部是 'A'），不讀檔、不佔用與檔案大小相關的記憶體。 */
    private void sendVirtualFile(long size) throws IOException {
        if (size <= 0) {
            throw new IOException("file size is " + size);
        }
        String msrpMessageId = newId();
        byte[] payload = new byte[CHUNK_BYTES];
        Arrays.fill(payload, (byte) 'A');
        byte[] packet = new byte[payload.length + 1024];
        OutputStream out = socket.getOutputStream();
        long offset = 1;
        while (offset <= size) {
            int n = (int) Math.min(payload.length, size - offset + 1);
            long end = offset + n - 1;
            String tx = newId();
            beforeWrite(tx);
            byte[] head = (headerPrefix(tx, msrpMessageId) + "Byte-Range: " + offset + "-" + end + "/" + size + "\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] tail = ("\r\n-------" + tx + (end == size ? "$" : "+") + "\r\n").getBytes(StandardCharsets.UTF_8);
            int len = head.length + n + tail.length;
            if (packet.length < len) {
                packet = new byte[len];
            }
            System.arraycopy(head, 0, packet, 0, head.length);
            System.arraycopy(payload, 0, packet, head.length, n);
            System.arraycopy(tail, 0, packet, head.length + n, tail.length);
            touch();
            out.write(packet, 0, len);
            touch();
            bytes += n;
            offset = end + 1;
        }
        out.flush();
        afterLastWrite();
    }

    private String headerPrefix(String tx, String msrpMessageId) {
        return "MSRP " + tx + " SEND\r\n"
                + "To-Path: " + serverPath + "\r\n"
                + "From-Path: " + selfPath + "\r\n"
                + "Message-ID: " + msrpMessageId + "\r\n";
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    // ------------------------------------------------------------------ 結束

    /** 收到對方的 SIP BYE。傳送端：喚醒等待確認的執行緒；接收端：讓已在路上的資料收完，5 秒沒有動靜就關閉。 */
    public void onRemoteBye() {
        if (sending) {
            synchronized (ackLock) {
                remoteBye = true;
                ackLock.notifyAll();
            }
            return;
        }
        idleLimit = Math.min(idleLimit, 5000L);
        if (finished.get()) {
            shutdown();   // 已收完，server 也已確認
        }
    }

    /** 失敗結束：寫 END log（若尚未寫過）並釋放資源。可重複呼叫。 */
    public void fail(String reason) {
        finish(false, reason);
        shutdown();
    }

    private void finish(boolean ok, String detail) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        long now = System.currentTimeMillis();
        long written;
        long acked;
        long first;
        synchronized (ackLock) {
            first = firstSendAt;
            written = lastWriteAt;
            acked = lastAckAt;
        }
        // 沒有 200 可等時，傳送時間算到最後一個 byte 寫出（不含等 server BYE 的時間）
        long elapsed = (ok && sending && acked == 0 && written > 0 ? written : now) - beginTime;
        TransferLog.write(now, sending ? "SEND_END" : "RECV_END", type, user, peer, messageId, callId,
                bytes, total, elapsed, ok ? "ok" : "fail", detail);
        if (sending) {
            TransferLog.writeTiming(now, type, user, peer, messageId, callId, bytes, queueMs,
                    span(beginTime, answeredAt), span(answeredAt, connectedAt), span(first, written),
                    ok && acked > 0 ? Math.max(0, acked - written) : -1, elapsed, ok ? "ok" : "fail", detail);
        }
        FdHttpTransfer.Result r = new FdHttpTransfer.Result(ok ? 200 : -1, elapsed, bytes, ok ? null : detail);
        if (!sending) {
            RX_STATS.record(r);
        }
        result = r;
        done.countDown();
        Consumer<FdHttpTransfer.Result> listener = onResult;
        if (listener != null) {
            listener.accept(r);
        }
    }

    /** 兩個時間點的間隔；還沒發生的階段回傳 -1 */
    private static long span(long from, long to) {
        return from > 0 && to > 0 ? to - from : -1;
    }

    private void releaseSlot() {
        if (slotReleased.compareAndSet(false, true)) {
            slot.release();
        }
    }

    private void shutdown() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        synchronized (this) {
            if (watchdog != null) {
                watchdog.cancel(false);
            }
        }
        Socket s = socket;
        if (s != null) {
            closeQuietly(s);
        }
        synchronized (ackLock) {
            ackLock.notifyAll();
        }
        releaseSlot();
        if (onClosed != null) {
            onClosed.accept(this);
        }
    }

    /** 等到送完或失敗（逾時由 watchdog 保證會結束）。 */
    public FdHttpTransfer.Result awaitResult() throws InterruptedException {
        done.await();
        return result;
    }

    public String getCallId() {
        return callId;
    }

    private void touch() {
        lastActivity = System.currentTimeMillis();
    }

    private static void closeQuietly(Socket s) {
        try {
            s.close();
        } catch (IOException ignored) {
        }
    }
}
