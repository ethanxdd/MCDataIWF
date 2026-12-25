package mcdataservice;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 共用 SDS session 的一條 MSRP TCP 連線：可同時收、送多則訊息。只處理 MSRP，不碰 SIP。
 *
 * - 所有要寫出的 frame（SEND 與 200）都進同一個佇列，由同一時間最多一個工作依序寫出，不會交錯，也不會卡住呼叫端或接收。
 * - 送出不等上一則的 200；5 秒沒有收到 200 就關閉連線，未確認的訊息交回給 Listener。
 * - 舊 server（oneWay）：只送純文字、不收訊息；server 完全不回 200 時視為已送出。
 */
final class SdsMsrpLink {

    interface Listener {
        /** 收到對方的任何一個 SEND（接收執行緒） */
        void onPeerActive();
        /** 收到一則完整的訊息，已經回過 200（接收執行緒） */
        void onMessage(String messageId, byte[] body);
        void onAcked(SdsOutgoing message, String detail);
        /** 這一則被 server 拒絕，要改走 SIP；連線繼續使用 */
        void onRejected(SdsOutgoing message, String reason);
        /** oneWay：6 秒沒有傳送且全部已確認 */
        void onIdle();
        /** 連線結束，只呼叫一次；unacked 依送出順序。主動呼叫 shutdown() 時不會呼叫。 */
        void onClosed(String reason, List<SdsOutgoing> unacked);
    }

    static final long ACK_TIMEOUT_MS = Long.getLong("iwf.sds.ackTimeoutMs", 5000L);
    static final long ONE_WAY_IDLE_MS = Long.getLong("iwf.sds.oneWayIdleMs", 6000L);
    private static final int CONNECT_TIMEOUT_MS = 5000;
    /** 對方 BYE 後，讓已在路上的 200 與訊息收完的時間 */
    private static final long BYE_GRACE_MS = 300L;
    private static final int MAX_PENDING = 2000;
    private static final int MAX_QUEUED_FRAMES = 8000;
    /** 單則訊息上限（server 的 a=max-size 是 65536，另加 mcdata-info） */
    private static final int MAX_BODY = 256 * 1024;

    private final ExecutorService pool;
    private final ScheduledExecutorService timer;
    private final Listener listener;
    private final Socket socket = new Socket();
    private final String sessionId = newId();
    private volatile String selfPath;
    private volatile SdsSdp server;

    private final ConcurrentLinkedQueue<byte[]> outgoing = new ConcurrentLinkedQueue<>();
    private final AtomicInteger queued = new AtomicInteger();
    private final AtomicBoolean writing = new AtomicBoolean();

    // 以下由 lock 保護
    private final Object lock = new Object();
    private final Map<String, SdsOutgoing> pending = new LinkedHashMap<>();   // transaction id -> 訊息，依送出順序
    private boolean closing;    // 不再接受新的訊息
    private boolean closed;
    private boolean anyAck;
    private long lastActivity;
    private ScheduledFuture<?> tick;

    // 只由接收執行緒使用
    private final ByteArrayOutputStream chunk = new ByteArrayOutputStream();
    private boolean chunkTooBig;
    private String partialId;
    private final ByteArrayOutputStream partial = new ByteArrayOutputStream();

    SdsMsrpLink(ExecutorService pool, ScheduledExecutorService timer, Listener listener) {
        this.pool = pool;
        this.timer = timer;
        this.listener = listener;
    }

    /** 先占用本地 port，SDP 的 a=path 才會是之後實際使用的位址。 */
    String reserve(String localIp) throws IOException {
        try {
            socket.bind(new InetSocketAddress(InetAddress.getByName(localIp), 0));
        } catch (IOException e) {
            socket.bind(new InetSocketAddress(0));   // localIp 是 NAT 外部位址時無法直接綁定
        }
        selfPath = "msrp://" + localIp + ":" + socket.getLocalPort() + "/" + sessionId + ";tcp";
        return selfPath;
    }

    String selfPath() {
        return selfPath;
    }

    /** 連到 server 並開始接收。IP 沿用設定檔的 server，只取 a=path 的 port。會阻塞。 */
    void connect(String serverIp, SdsSdp sdp) throws IOException {
        server = sdp;
        socket.setTcpNoDelay(true);
        socket.setKeepAlive(true);
        socket.connect(new InetSocketAddress(serverIp, sdp.port), CONNECT_TIMEOUT_MS);
        synchronized (lock) {
            if (closed) {
                throw new IOException("closed while connecting");
            }
            lastActivity = nowMs();
            tick = timer.scheduleWithFixedDelay(this::check, 250, 250, TimeUnit.MILLISECONDS);
        }
        Thread t = new Thread(this::receiveLoop, "SdsLeg-reader");
        t.setDaemon(true);
        t.start();
    }

    /** 排入一則訊息並立刻返回。回傳 false = 這條連線不能送這一則，請改走 SIP。 */
    boolean send(SdsOutgoing m) {
        SdsSdp s = server;
        if (s == null) {
            return false;
        }
        byte[] body = s.shared ? m.multipart.get() : m.text.getBytes(StandardCharsets.UTF_8);
        if (body.length == 0 || body.length > s.maxSize) {
            return false;
        }
        String tid = newId().substring(0, 16);
        byte[] frame = frame(tid, m.messageId, body,
                s.shared ? "multipart/mixed;boundary=boundary1" : "text/plain");
        synchronized (lock) {
            if (closing || closed || pending.size() >= MAX_PENDING) {
                return false;
            }
            m.startedAt = nowMs();
            lastActivity = m.startedAt;
            pending.put(tid, m);
            outgoing.add(frame);        // 與 pending 同一個順序
            queued.incrementAndGet();
        }
        drainLater();
        return true;
    }

    private byte[] frame(String tid, String messageId, byte[] body, String contentType) {
        byte[] head = ("MSRP " + tid + " SEND\r\n"
                + "To-Path: " + server.path + "\r\n"
                + "From-Path: " + selfPath + "\r\n"
                + "Message-ID: " + messageId.replace("-", "") + "\r\n"
                + "Byte-Range: 1-" + body.length + "/" + body.length + "\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n-------" + tid + "$\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] f = new byte[head.length + body.length + tail.length];
        System.arraycopy(head, 0, f, 0, head.length);
        System.arraycopy(body, 0, f, head.length, body.length);
        System.arraycopy(tail, 0, f, head.length + body.length, tail.length);
        return f;
    }

    // ------------------------------------------------------------------ 寫出

    private void drainLater() {
        if (writing.compareAndSet(false, true)) {
            pool.execute(this::drain);
        }
    }

    private void drain() {
        try {
            OutputStream out = socket.getOutputStream();
            do {
                byte[] f;
                while ((f = outgoing.poll()) != null) {
                    queued.decrementAndGet();
                    out.write(f);
                }
                writing.set(false);
            } while (!outgoing.isEmpty() && writing.compareAndSet(false, true));
        } catch (IOException e) {
            close("write_error:" + e.getMessage());   // writing 維持 true，不再嘗試寫
        }
    }

    // ------------------------------------------------------------------ 接收

    private void receiveLoop() {
        MsrpStreamParser parser = new MsrpStreamParser(new MsrpStreamParser.Handler() {
            @Override
            public void onBody(byte[] buf, int off, int len) {
                if (chunk.size() + len > MAX_BODY) {
                    chunkTooBig = true;
                } else if (!chunkTooBig) {
                    chunk.write(buf, off, len);
                }
            }

            @Override
            public void onSend(String txId, String headers, long bodyBytes, long rangeStart, long total, char flag) {
                received(txId, headers, rangeStart, total, flag);
            }

            @Override
            public void onResponse(String txId, int code) {
                answered(txId, code);
            }

            @Override
            public void onReport(String txId, int status, String headers) {
                if (status != 200) {
                    reported(MsrpStreamParser.header(headers, "Message-ID"), status);
                }
            }
        });
        String reason = "closed_by_server";
        try {
            InputStream in = socket.getInputStream();
            int n;
            while ((n = in.read(parser.buffer(), parser.writePos(), parser.writeRoom())) != -1) {
                parser.advance(n);
            }
        } catch (IOException e) {
            reason = "read_error:" + e.getMessage();
        } catch (RuntimeException e) {
            reason = "error:" + e;
            e.printStackTrace();
        }
        close(reason);
    }

    private void received(String txId, String headers, long rangeStart, long total, char flag) {
        byte[] data = chunk.toByteArray();
        boolean tooBig = chunkTooBig;
        chunk.reset();
        chunkTooBig = false;
        String id = MsrpStreamParser.header(headers, "Message-ID");
        // 一般一則一個 SEND；分成多個 chunk 時依 Message-ID 接起來
        if (rangeStart > 1 && id != null && id.equals(partialId)) {
            tooBig |= partial.size() + data.length > MAX_BODY || rangeStart != partial.size() + 1;
        } else {
            tooBig |= rangeStart > 1;
            partial.reset();
            partialId = id;
        }
        if (!tooBig) {
            partial.write(data, 0, data.length);
        }
        boolean complete = flag == '$' && !tooBig && partial.size() > 0 && (total < 0 || partial.size() == total);
        boolean empty = flag == '$' && !tooBig && partial.size() == 0 && total <= 0;   // 只用來綁定連線的空 SEND
        respond(txId, headers, complete || empty || (flag == '+' && !tooBig) ? "200 OK" : "413 Incomplete");
        byte[] body = complete ? partial.toByteArray() : null;
        if (flag != '+' || tooBig) {
            partial.reset();
            partialId = null;
        }
        listener.onPeerActive();
        if (body != null) {
            listener.onMessage(id == null ? "" : id, body);
        }
    }

    private void respond(String txId, String headers, String status) {
        String from = MsrpStreamParser.header(headers, "From-Path");
        String to = MsrpStreamParser.header(headers, "To-Path");
        if (from == null) {
            return;
        }
        if (queued.incrementAndGet() > MAX_QUEUED_FRAMES) {
            close("server_not_reading");
            return;
        }
        outgoing.add(("MSRP " + txId + " " + status + "\r\n"
                + "To-Path: " + from + "\r\n"
                + "From-Path: " + (to == null ? selfPath : to) + "\r\n"
                + "-------" + txId + "$\r\n").getBytes(StandardCharsets.UTF_8));
        drainLater();
    }

    private void answered(String txId, int code) {
        SdsOutgoing m;
        synchronized (lock) {
            m = pending.get(txId);
            if (m == null || (code != 200 && closed)) {
                return;   // 已經逾時改走 SIP
            }
            if (code != 481) {
                pending.remove(txId);
            }
            anyAck |= code == 200;
        }
        if (code == 200) {
            listener.onAcked(m, "");
        } else if (code == 481) {
            close("msrp_481");       // server 沒有這條 session：這一則連同其他未確認的一起改走 SIP
        } else {
            listener.onRejected(m, "msrp_" + code);
        }
    }

    private void reported(String messageId, int status) {
        SdsOutgoing found = null;
        synchronized (lock) {
            for (Iterator<SdsOutgoing> it = pending.values().iterator(); messageId != null && it.hasNext(); ) {
                SdsOutgoing m = it.next();
                if (SdsRoutingManager.normalizeId(m.messageId).equals(SdsRoutingManager.normalizeId(messageId))) {
                    it.remove();
                    found = m;
                    break;
                }
            }
        }
        if (found != null) {
            listener.onRejected(found, "msrp_report_" + status);
        }
    }

    // ------------------------------------------------------------------ 逾時與結束

    private void check() {
        List<SdsOutgoing> unconfirmed = new ArrayList<>();
        boolean timeout = false;
        boolean idle;
        synchronized (lock) {
            if (closed) {
                return;
            }
            long now = nowMs();
            boolean silentServer = !server.shared && !server.answersSend && !anyAck;
            Iterator<SdsOutgoing> it = pending.values().iterator();
            while (it.hasNext()) {
                SdsOutgoing m = it.next();
                if (now - m.startedAt < ACK_TIMEOUT_MS) {
                    break;
                }
                if (!silentServer) {
                    timeout = true;
                    break;
                }
                it.remove();
                unconfirmed.add(m);
            }
            idle = !server.shared && !closing && pending.isEmpty() && now - lastActivity >= ONE_WAY_IDLE_MS;
        }
        for (SdsOutgoing m : unconfirmed) {
            listener.onAcked(m, "unconfirmed");
        }
        if (timeout) {
            close("ack_timeout");
        } else if (idle) {
            listener.onIdle();
        }
    }

    /** 對方已 BYE：不再送新的訊息，稍等在路上的 200 與訊息後關閉。 */
    void closeSoon(String reason) {
        synchronized (lock) {
            closing = true;
        }
        timer.schedule(() -> close(reason), BYE_GRACE_MS, TimeUnit.MILLISECONDS);
    }

    void close(String reason) {
        List<SdsOutgoing> unacked = shutdown();
        if (unacked != null) {
            pool.execute(() -> listener.onClosed(reason, unacked));
        }
    }

    /** 立刻關閉並回傳還沒確認的訊息；已經關閉過回傳 null。 */
    List<SdsOutgoing> shutdown() {
        List<SdsOutgoing> unacked;
        synchronized (lock) {
            if (closed) {
                return null;
            }
            closed = true;
            unacked = new ArrayList<>(pending.values());
            pending.clear();
            if (tick != null) {
                tick.cancel(false);
            }
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // 已經斷線
        }
        outgoing.clear();
        return unacked;
    }

    static long nowMs() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
