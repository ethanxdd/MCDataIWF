package mcdataservice;

import java.util.concurrent.*;

/**
 * 一次性 MSRP（{@link ClientMsrpSession}）的執行緒池與收送名額，全部使用者共用。
 * 共用 SDS session 不使用這裡的名額，見 {@link SdsSessionManager}。
 */
public class MsrpThreadPoolManager {

    /** 傳送執行緒會一直等到最後一個 200，所以至少要和同時傳送數一樣多，否則已接通的傳送會排隊 */
    private static final int SENDER_THREADS = Math.max(100, Integer.getInteger("iwf.msrp.maxSend", 100));

    public static final ExecutorService SENDER_POOL =
            new ThreadPoolExecutor(
                    SENDER_THREADS,
                    SENDER_THREADS,
                    60L, TimeUnit.SECONDS,
                    new LinkedBlockingQueue<>(1000),
                    new NamedThreadFactory("MSRP-SENDER")
            );

    /**
     * ClientMsrpSession 的名額，收、送分開，互不佔用。
     * 送出端在送 INVITE「之前」、接收端在建立連線之前取得，結束時歸還，所以記憶體上限 = 名額 x 每條連線的固定用量。
     */
    public static final int MAX_SEND = Integer.getInteger("iwf.msrp.maxSend", 100);
    public static final int MAX_RECV = Integer.getInteger("iwf.msrp.maxRecv", 100);
    public static final Semaphore SEND_SLOTS = new Semaphore(MAX_SEND);
    public static final Semaphore RECV_SLOTS = new Semaphore(MAX_RECV);

    /** 收到 INVITE 200 OK 後的 TCP 連線（不佔 SIP 收訊執行緒）；數量受 SEND_SLOTS 限制 */
    public static final ExecutorService SEND_CONNECT_POOL = pool("MSRP-CONN-TX", 16, MAX_SEND + 16);

    /** 收到 INVITE 後等名額、連線、回 200 OK（不佔 SIP 收訊執行緒）；排隊滿了回 503 */
    public static final ExecutorService RECV_CONNECT_POOL =
            pool("MSRP-CONN-RX", 16, Integer.getInteger("iwf.msrp.recvQueue", 1000));

    private static ExecutorService pool(String name, int threads, int queue) {
        ThreadPoolExecutor p = new ThreadPoolExecutor(threads, threads, 30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queue), r -> {
                    Thread t = new Thread(r, name);
                    t.setDaemon(true);
                    return t;
                });
        p.allowCoreThreadTimeOut(true);
        return p;
    }

    public static void shutdown() {
        SENDER_POOL.shutdown();
        SEND_CONNECT_POOL.shutdown();
        RECV_CONNECT_POOL.shutdown();
    }
}
