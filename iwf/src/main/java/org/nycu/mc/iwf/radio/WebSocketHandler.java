package org.nycu.mc.iwf.radio;

import okhttp3.*;
import com.google.gson.Gson;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import okhttp3.*;
import okhttp3.*;
import javax.net.ssl.*;
import java.security.cert.CertificateException;


/**
 * 與無線電 server 的一條 WebSocket：連線、ping、斷線後以 1、2、4… 秒重連。
 * 收到的內容交給 {@link WebSocketRouter}；斷線會通知它結束進行中的發話。
 * <p>注意：不驗證 TLS 憑證。
 */
public class WebSocketHandler extends WebSocketListener {
    /** 每隔幾秒 ping 一次，用來發現沒有正常關閉的斷線；0 = 不 ping */
    private static final long PING_SEC = Long.getLong("iwf.radio.pingSec", 20L);
    /** 重連等待時間：1、2、4… 秒，最長到這個值 */
    private static final long RECONNECT_MAX_MS = Long.getLong("iwf.radio.reconnectMaxMs", 30000L);

    private volatile WebSocket webSocket;   // 已連線才有值
    private WebSocket current;              // 目前這次連線（含連線中）；舊連線的事件一律忽略
    private String wsUrl;
    private int failCount;
    private boolean stopped;                // 所有使用者都已登出：不連線也不重連
    private ScheduledFuture<?> reconnect;   // 已排定、還沒執行的重連
    private WebSocketRouter router;
    private OkHttpClient client;
    private Gson gson = new Gson();
    private final ScheduledExecutorService reconnector = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "RadioReconnect");
        t.setDaemon(true);
        return t;
    });

    public WebSocketHandler(WebSocketRouter router) {
        this.router = router;
    }

    /** 已連線或連線中時不會再建立第二條。 */
    public synchronized void connect(String wsUrl) {
        this.wsUrl = wsUrl;
        stopped = false;
        open();
    }

    /** 停止連線與重連，直到 resume() 或 connect()。 */
    public synchronized void stop() {
        stopped = true;
        failCount = 0;
        cancelReconnect();
        WebSocket ws = current;
        boolean opened = webSocket != null;
        current = null;
        webSocket = null;
        if (ws != null) {
            if (opened) {
                ws.close(1000, null);
            } else {
                ws.cancel();
            }
        }
    }

    /** stop() 之後重新連線；沒有停止過時不做事。 */
    public synchronized void resume() {
        if (stopped && wsUrl != null) {
            stopped = false;
            open();
        }
    }

    private void cancelReconnect() {
        if (reconnect != null) {
            reconnect.cancel(false);
            reconnect = null;
        }
    }

    private synchronized void open() {
        cancelReconnect();
        if (stopped || current != null) {
            return;
        }
        if (client == null) {
            client = getUnsafeOkHttpClient(); // 使用信任所有憑證的 Client
        }
//        System.out.println("[wsUrl]"+wsUrl);
        Request request = new Request.Builder()
                .url(wsUrl)
                .build();

        current = client.newWebSocket(request, this);
    }

    /** 連線中斷：清掉目前連線並排程重連。同一條連線只會處理一次。 */
    private void onDisconnected(WebSocket ws, String reason) {
        if (!scheduleReconnect(ws, reason)) {
            return;
        }
        router.onRadioDisconnected();
    }

    private synchronized boolean scheduleReconnect(WebSocket ws, String reason) {
        if (ws != current) {
            return false;
        }
        current = null;
        webSocket = null;
        long delay = Math.min(RECONNECT_MAX_MS, 1000L << Math.min(failCount, 10));
        failCount++;
        System.err.println("[LMR] WebSocket 中斷：" + reason + "，" + delay + " ms 後重連");
        cancelReconnect();
        reconnect = reconnector.schedule(this::open, delay, TimeUnit.MILLISECONDS);
        return true;
    }

    /** @return false 代表目前沒有連線，訊息沒有送出 */
    public boolean send(String message) {
        WebSocket ws = webSocket;
        return ws != null && ws.send(message);
    }

    @Override
    public synchronized void onOpen(WebSocket ws, Response response) {
        if (ws != current) {
            return;
        }
        this.webSocket = ws;
        failCount = 0;
        System.out.println("WebSocket 已連線");
    }

    @Override
    public void onMessage(WebSocket ws, String text) {
        synchronized (this) {
            if (ws != current) {
                return;   // 已停止或已換新連線
            }
        }
//    	System.out.println("[onmessage]");
        router.routeMessage(text);
    }

    @Override
    public void onFailure(WebSocket ws, Throwable t, Response response) {
        onDisconnected(ws, String.valueOf(t));
    }

    @Override
    public void onClosing(WebSocket ws, int code, String reason) {
        ws.close(1000, null);   // 回應對方的關閉，之後才會收到 onClosed
        onDisconnected(ws, "server closing " + code + " " + reason);
    }

    @Override
    public void onClosed(WebSocket ws, int code, String reason) {
        onDisconnected(ws, "closed " + code + " " + reason);
    }
    
//    public void sendVoiceMessage(String to, String base64data) {
//        // 建立 Header
//        Map<String, Object> header = new HashMap<>();
//        header.put("From", "");
//        header.put("To", to);
//        header.put("DeviceId", 0);
//        header.put("DevType", 0);
//        header.put("DialType", 0);
//        header.put("ConReqId", 0);
//
//        // 建立 Aud
//        Map<String, Object> aud = new HashMap<>();
//        aud.put("VoiceData", base64data);
//
//        // 建立 message
//        Map<String, Object> message = new HashMap<>();
//        message.put("ConName", "");
//        message.put("Header", header);
//        message.put("Aud", aud);
//
//        // 建立最外層資料
//        Map<String, Object> data = new HashMap<>();
//        data.put("opcode", "OPC_VOICE");
//        data.put("message", message);
//
//        // 轉換成 JSON 字串
//        String json = gson.toJson(data);
//
//        // 傳送
//        send(json);
//    }
    
    public void sendSimpleVoiceMessage(String base64data, String DeviceId) {
        // 建立 message
        Map<String, Object> message = new HashMap<>();
        message.put("DeviceId", Integer.parseInt(DeviceId));
        message.put("Data", base64data);
        System.out.println("deviceid"+DeviceId);
        // 建立最外層資料
        Map<String, Object> data = new HashMap<>();
        data.put("opcode", "OP_VOICE");
        data.put("message", message);

        // 轉換成 JSON 字串
        String json = gson.toJson(data);

        // 傳送
        send(json);
    }

    // ==== 允許自簽名憑證的 Client ====
    private OkHttpClient getUnsafeOkHttpClient() {
        try {
            final TrustManager[] trustAllCerts = new TrustManager[] {
                new X509TrustManager() {
                    @Override public void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) throws CertificateException {}
                    @Override public void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) throws CertificateException {}
                    @Override public java.security.cert.X509Certificate[] getAcceptedIssuers() { return new java.security.cert.X509Certificate[]{}; }
                }
            };

            final SSLContext sslContext = SSLContext.getInstance("SSL");
            sslContext.init(null, trustAllCerts, new java.security.SecureRandom());
            final SSLSocketFactory sslSocketFactory = sslContext.getSocketFactory();

            return new OkHttpClient.Builder()
                    .sslSocketFactory(sslSocketFactory, (X509TrustManager) trustAllCerts[0])
                    .hostnameVerifier((hostname, session) -> true)
                    .readTimeout(10, TimeUnit.SECONDS)   // 只限制連線交握；連上之後閒置不會逾時
                    .pingInterval(PING_SEC, TimeUnit.SECONDS)
                    .build();

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
