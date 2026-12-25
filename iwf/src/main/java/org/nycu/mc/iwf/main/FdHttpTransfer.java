package org.nycu.mc.iwf.main;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * FD using HTTP 的上傳／下載（壓測用，也給一般 FD HTTP 使用）。
 *
 * 記憶體原則（client 端）：
 * 1. 上傳一律用 setFixedLengthStreamingMode，HttpURLConnection 不會把整個 body 暫存在記憶體。
 * 2. 檔案內容一律分段串流（每條執行緒一個 64 KB buffer，ThreadLocal 重複使用），不會整個讀進記憶體。
 * 3. 壓測可用「合成資料」：重複送出同一塊 64 KB 共用資料，不用每次在硬碟產生暫存檔。
 * 4. 每次傳完一定讀完／關閉 response stream；失敗時 disconnect()，避免 socket 與 native buffer 外洩。
 * 5. 下載只串流丟棄（預設）或串流寫檔（-Diwf.fd.dl.saveDir=目錄），不會整個放進記憶體；
 *    下載在有上限的執行緒池跑，不佔用 SIP 收訊執行緒，排隊上限滿了就丟棄並計數。
 *
 * 協定依「HTTP-FD上傳下載-API說明.md」：
 * - 上傳 POST http://<server>:8899/upload，multipart/form-data，回 JSON files[0].name / url / size。
 * - SIP MESSAGE 裡的 FD URL = http://<server>:8899 + url（url 已 URL encode）。
 * - 下載 GET /download?file=<name>，比對 Content-Length，不足用 Range 續傳；404 不重試。
 */
public final class FdHttpTransfer {

    private FdHttpTransfer() {}

    // ------------------------------------------------------------------ 設定
    private static final int BUF_SIZE = 64 * 1024;
    private static final int CONNECT_TIMEOUT_MS = Integer.getInteger("iwf.fd.http.connectTimeoutMs", 15000);
    /** API 說明：server 單次讀寫等待上限 60 秒，client read timeout 建議 60～120 秒（這是單次 read 的等待，不是整體傳輸時間） */
    private static final int READ_TIMEOUT_MS = Integer.getInteger("iwf.fd.http.readTimeoutMs", 120000);
    /** 下載收到的 bytes 少於 Content-Length 時，用 Range 續傳的次數 */
    private static final int DL_RESUME_TRIES = Integer.getInteger("iwf.fd.dl.resumeTries", 3);
    /** 回應 body 最多讀多少字元來解析（JSON／錯誤訊息都很小） */
    private static final int MAX_RESP_CHARS = 64 * 1024;
    private static final int DL_THREADS = Integer.getInteger("iwf.fd.dl.threads", 16);
    private static final int DL_QUEUE = Integer.getInteger("iwf.fd.dl.queue", 2000);
    private static final String DL_SAVE_DIR = System.getProperty("iwf.fd.dl.saveDir", "");
    /** console 統計間隔（秒），預設 5 秒印一行 */
    public static final int STAT_INTERVAL_SEC = Math.max(1, Integer.getInteger("iwf.fd.statIntervalSec", 5));

    private static final ThreadLocal<byte[]> BUF = ThreadLocal.withInitial(() -> new byte[BUF_SIZE]);

    /** 合成資料用的共用區塊（唯讀），所有上傳共用，不佔額外記憶體 */
    private static final byte[] SYNTH_BLOCK = new byte[BUF_SIZE];
    static {
        new Random(20261221L).nextBytes(SYNTH_BLOCK);
    }

    // ------------------------------------------------------------------ 上傳資料來源
    /** 上傳內容來源：實體檔案（串流讀取）或合成資料（不碰硬碟）。 */
    public static final class Source {
        final File file;       // null 表示合成資料
        final long length;

        private Source(File file, long length) {
            this.file = file;
            this.length = length;
        }

        public static Source ofFile(File f) {
            return new Source(f, f.length());
        }

        public static Source synthetic(long bytes) {
            return new Source(null, bytes);
        }

        public long length() {
            return length;
        }

        public boolean isSynthetic() {
            return file == null;
        }
    }

    /**
     * 一次上傳／下載的結果。
     * code：HTTP status；-1 連線／IO 例外；-2 上傳成功但 SIP 通知失敗；
     *       -3 回 200 但內容不對（上傳：回應沒有 name/url 或 size 不符；下載：續傳後 bytes 仍不等於 Content-Length）
     */
    public static final class Result {
        public final int code;
        public final long elapsedMs;
        public final long bytes;
        public final String error;      // 失敗原因（成功時為 null）
        /** 上傳成功時 server 回的唯一檔名（files[0].name），下載要用這個 */
        public final String serverName;
        /** 上傳成功時 server 回的相對網址（files[0].url），例如 /download?file=... */
        public final String serverUrl;

        public Result(int code, long elapsedMs, long bytes, String error) {
            this(code, elapsedMs, bytes, error, null, null);
        }

        public Result(int code, long elapsedMs, long bytes, String error, String serverName, String serverUrl) {
            this.code = code;
            this.elapsedMs = elapsedMs;
            this.bytes = bytes;
            this.error = error;
            this.serverName = serverName;
            this.serverUrl = serverUrl;
        }

        public boolean ok() {
            return code >= 200 && code < 300;
        }
    }

    // ------------------------------------------------------------------ 上傳
    /**
     * 依 FD HTTP API：POST /upload，multipart/form-data（mcdata-info 文字欄位 + 檔案 part），全程串流。
     * 成功（200）時解析回應 JSON 的 files[0].name / url / size，size 要等於送出的大小。
     *
     * @param uploadName 送給 server 的檔名（Content-Disposition filename），壓測時每次不同，
     *                   同一份來源可以重複上傳成不同檔名
     * @param keepAlive  true：不送 Connection: close，讓 HttpURLConnection 重用 TCP 連線
     *                   （避免高速率時 client 端 TIME_WAIT 耗盡 port）
     */
    public static Result upload(String urlStr, String host, Source src, String uploadName,
                                boolean isGroup, String mcdataId, String groupId, boolean keepAlive) {
        long t0 = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            String boundary = "----MCDataBoundary" + System.nanoTime();
            String mcDataInfoXml = generateMcDataInfo(isGroup, mcdataId, groupId);
            byte[] xmlBytes = ("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"mcdata-info\"\r\n"
                    + "Content-Type: application/vnd.3gpp.mcdata-info+xml; charset=UTF-8\r\n"
                    + "\r\n"
                    + mcDataInfoXml + "\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] fileHeaderBytes = ("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; filename=\"" + uploadName + "\"\r\n"
                    + "Content-Type: application/octet-stream\r\n"
                    + "\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] footerBytes = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

            long contentLength = xmlBytes.length + fileHeaderBytes.length + src.length + footerBytes.length;

            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Host", host);
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            if (!keepAlive) {
                conn.setRequestProperty("Connection", "close");
            }
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setUseCaches(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            // 關鍵：固定長度串流，body 不會在記憶體暫存
            conn.setFixedLengthStreamingMode(contentLength);

            try (OutputStream out = conn.getOutputStream()) {
                out.write(xmlBytes);
                out.write(fileHeaderBytes);
                writeBody(out, src);
                out.write(footerBytes);
                out.flush();
            }

            int code = conn.getResponseCode();
            String body = readBody(conn, code);
            long elapsed = System.currentTimeMillis() - t0;
            if (code != 200) {
                // 400/413/503/507/500：body 是 {"error":"..."}；503 另有 Retry-After
                String ra = conn.getHeaderField("Retry-After");
                return new Result(code, elapsed, 0, oneLine(jsonString(body, "error", body))
                        + (ra != null ? " Retry-After=" + ra : ""));
            }
            String name = jsonString(body, "name", null);
            String url = jsonString(body, "url", null);
            long size = jsonLong(body, "size", -1);
            if (name == null || url == null) {
                return new Result(-3, elapsed, src.length, "no name/url in response: " + oneLine(body));
            }
            if (size != src.length) {
                return new Result(-3, elapsed, src.length, "size mismatch: sent=" + src.length + " server=" + size,
                        name, url);
            }
            return new Result(code, elapsed, src.length, null, name, url);
        } catch (Exception e) {
            if (conn != null) {
                conn.disconnect();   // 失敗的連線不要放回 keep-alive cache
            }
            return new Result(-1, System.currentTimeMillis() - t0, 0,
                    e.getClass().getSimpleName() + ":" + e.getMessage());
        }
    }

    private static void writeBody(OutputStream out, Source src) throws IOException {
        if (src.isSynthetic()) {
            long remain = src.length;
            while (remain > 0) {
                int n = (int) Math.min(SYNTH_BLOCK.length, remain);
                out.write(SYNTH_BLOCK, 0, n);
                remain -= n;
            }
            return;
        }
        byte[] buf = BUF.get();
        long remain = src.length;   // 只送宣告的長度，檔案若被改大也不會超過 Content-Length
        try (InputStream in = new FileInputStream(src.file)) {
            while (remain > 0) {
                int n = in.read(buf, 0, (int) Math.min(buf.length, remain));
                if (n < 0) {
                    throw new IOException("file shrank during upload: " + src.file);
                }
                out.write(buf, 0, n);
                remain -= n;
            }
        }
    }

    /**
     * 讀完並關閉 response，回傳前 MAX_RESP_CHARS 個字元（超過的部分讀掉丟棄），讓連線可以重用或正常釋放。
     */
    private static String readBody(HttpURLConnection conn, int code) {
        InputStream in = null;
        StringBuilder sb = new StringBuilder();
        try {
            in = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (in != null) {
                byte[] buf = BUF.get();
                java.io.ByteArrayOutputStream keep = new java.io.ByteArrayOutputStream();
                int n;
                while ((n = in.read(buf)) >= 0) {
                    int room = MAX_RESP_CHARS - keep.size();
                    if (room > 0) {
                        keep.write(buf, 0, Math.min(n, room));
                    }
                }
                sb.append(new String(keep.toByteArray(), StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            conn.disconnect();
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignore) {
                }
            }
        }
        return sb.toString();
    }

    /** 取 JSON 裡第一個 "key":"字串值"（server 回應格式固定，用字串搜尋即可，不需要 JSON 套件） */
    static String jsonString(String json, String key, String def) {
        if (json == null) {
            return def;
        }
        int k = json.indexOf("\"" + key + "\"");
        if (k < 0) {
            return def;
        }
        int colon = json.indexOf(':', k + key.length() + 2);
        if (colon < 0) {
            return def;
        }
        int q = json.indexOf('"', colon + 1);
        if (q < 0) {
            return def;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = q + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char nx = json.charAt(++i);
                if (nx == 'u' && i + 4 < json.length()) {
                    sb.append((char) Integer.parseInt(json.substring(i + 1, i + 5), 16));
                    i += 4;
                } else {
                    sb.append(nx == 'n' ? '\n' : nx == 't' ? '\t' : nx);
                }
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return def;
    }

    /** 取 JSON 裡第一個 "key":數字 */
    static long jsonLong(String json, String key, long def) {
        if (json == null) {
            return def;
        }
        int k = json.indexOf("\"" + key + "\"");
        if (k < 0) {
            return def;
        }
        int i = json.indexOf(':', k + key.length() + 2);
        if (i < 0) {
            return def;
        }
        i++;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
            i++;
        }
        int st = i;
        while (i < json.length() && Character.isDigit(json.charAt(i))) {
            i++;
        }
        try {
            return Long.parseLong(json.substring(st, i));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String oneLine(String s) {
        if (s == null) {
            return "";
        }
        s = s.replace('\r', ' ').replace('\n', ' ').replace(',', ';');
        return s.length() > 200 ? s.substring(0, 200) : s;
    }

    static String generateMcDataInfo(boolean isGroup, String mcdataId, String groupId) {
        if (isGroup) {
            return "<mcdata-info>\n"
                    + "    <request-type>group-fd</request-type>\n"
                    + "    <mcdata-request-uri>" + groupId + "</mcdata-request-uri>\n"
                    + "    <mcdata-calling-user-id>" + mcdataId + "</mcdata-calling-user-id>\n"
                    + "</mcdata-info>";
        }
        return "<mcdata-info>\n"
                + "    <request-type>one-to-one-fd</request-type>\n"
                + "    <mcdata-calling-user-id>" + mcdataId + "</mcdata-calling-user-id>\n"
                + "</mcdata-info>";
    }

    // ------------------------------------------------------------------ 下載
    /**
     * 依 FD HTTP API：GET /download?file=<name>。串流讀取（丟棄或寫檔），不會整個放進記憶體。
     * 收到的 bytes 少於 Content-Length 時用 Range: bytes=已收到- 續傳（回 206），最多 DL_RESUME_TRIES 次。
     * 續傳時 server 改回 200（不支援 Range），或 206 的 Content-Range 接不上已收到的位置：從頭重新下載。
     * 404（不存在／已被完整下載過／過期）不重試。失敗時刪除未完成的存檔。
     *
     * @param urlStr 完整網址，例如 http://<server>:8899/download?file=xxx（name 已 URL encode）
     */
    public static Result download(String urlStr, String saveName) {
        File[] saved = new File[1];
        Result r = download(urlStr, saveName, saved);
        if (!r.ok() && saved[0] != null) {
            saved[0].delete();
        }
        return r;
    }

    private static Result download(String urlStr, String saveName, File[] saved) {
        long t0 = System.currentTimeMillis();
        long total = 0;
        long expected = -1;
        int lastCode = -1;
        String lastErr = null;
        for (int attempt = 0; attempt <= DL_RESUME_TRIES; attempt++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setRequestMethod("GET");
                conn.setUseCaches(false);
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                boolean resume = total > 0;
                if (resume) {
                    conn.setRequestProperty("Range", "bytes=" + total + "-");
                }
                int code = conn.getResponseCode();
                lastCode = code;
                if (code != 200 && !(resume && code == 206)) {
                    String body = readBody(conn, code);
                    // 續傳時拿到 404：完整的 GET 已經送完最後一個 byte、server 已刪檔，不能再續
                    // 其他 2xx 沒有完整內容，不能當成功
                    return new Result(code >= 200 && code < 300 ? -3 : code, System.currentTimeMillis() - t0, total,
                            "http_" + code + " " + oneLine(body));
                }
                if (code == 206 && !continuesAt(conn.getHeaderField("Content-Range"), total, expected)) {
                    lastErr = "bad Content-Range " + oneLine(conn.getHeaderField("Content-Range"))
                            + " at " + total + "/" + expected;
                    conn.disconnect();
                    total = 0;   // 接不上，下一次從頭下載
                    continue;
                }
                if (code == 200) {
                    resume = false;
                    total = 0;   // 續傳卻回 200：內容是整個檔案，前面收到的作廢
                    expected = conn.getContentLengthLong();
                    if (!DL_SAVE_DIR.isEmpty() && saved[0] == null) {
                        String orig = dispositionFileName(conn.getHeaderField("Content-Disposition"));
                        saved[0] = newFile(new File(DL_SAVE_DIR), safeName(orig != null ? orig : saveName));
                    }
                }
                byte[] buf = BUF.get();
                try (InputStream in = conn.getInputStream();
                     OutputStream out = saved[0] == null ? null : new FileOutputStream(saved[0], resume)) {
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        if (out != null) {
                            out.write(buf, 0, n);
                        }
                        total += n;
                    }
                }
                if (expected < 0 || total == expected) {
                    return new Result(200, System.currentTimeMillis() - t0, total, null);
                }
                lastErr = "size mismatch " + total + "/" + expected;
                if (total > expected) {
                    total = 0;
                }
            } catch (Exception e) {
                if (conn != null) {
                    conn.disconnect();
                }
                lastErr = e.getClass().getSimpleName() + ":" + e.getMessage();
                if (expected < 0 && total == 0 && attempt == 0) {
                    // 連線就失敗（還沒拿到 Content-Length）：不續傳，直接回報
                    return new Result(-1, System.currentTimeMillis() - t0, total, lastErr);
                }
            }
        }
        return new Result(lastCode == 200 || lastCode == 206 ? -3 : -1, System.currentTimeMillis() - t0, total, lastErr);
    }

    /** 206 的 Content-Range（bytes 起點-終點/總長）是否剛好接在已收到的 received bytes 之後，且總長沒變 */
    static boolean continuesAt(String contentRange, long received, long expected) {
        java.util.regex.Matcher m = CONTENT_RANGE.matcher(contentRange == null ? "" : contentRange.trim());
        if (!m.matches()) {
            return false;
        }
        try {
            return Long.parseLong(m.group(1)) == received
                    && ("*".equals(m.group(2)) || expected < 0 || Long.parseLong(m.group(2)) == expected);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static final java.util.regex.Pattern CONTENT_RANGE =
            java.util.regex.Pattern.compile("bytes\\s+(\\d+)-\\d+/(\\d+|\\*)", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** 建立新檔；同名檔已存在時加 _2、_3…，不覆蓋之前或同時進行中的下載 */
    private static File newFile(File dir, String name) throws IOException {
        File f = new File(dir, name);
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; !f.createNewFile(); i++) {
            f = new File(dir, base + "_" + i + ext);
        }
        return f;
    }

    /** 取 Content-Disposition 的檔名：優先 filename*=UTF-8''xxx（URL decode），其次 filename="xxx" */
    static String dispositionFileName(String cd) {
        if (cd == null) {
            return null;
        }
        try {
            int i = cd.toLowerCase().indexOf("filename*=");
            if (i >= 0) {
                String v = cd.substring(i + 10).trim();
                int semi = v.indexOf(';');
                if (semi >= 0) {
                    v = v.substring(0, semi).trim();
                }
                int q = v.indexOf("''");
                if (q >= 0) {
                    v = v.substring(q + 2);
                }
                return java.net.URLDecoder.decode(v.replace("+", "%2B"), "UTF-8");
            }
            i = cd.toLowerCase().indexOf("filename=");
            if (i >= 0) {
                String v = cd.substring(i + 9).trim();
                int semi = v.indexOf(';');
                if (semi >= 0) {
                    v = v.substring(0, semi).trim();
                }
                return v.replace("\"", "");
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    /** 從 .../download?file=xxx 取出 file 參數（URL decode） */
    public static String fileParam(String url) {
        int i = url.indexOf("file=");
        if (i < 0) {
            return "";
        }
        String v = url.substring(i + 5);
        int amp = v.indexOf('&');
        if (amp >= 0) {
            v = v.substring(0, amp);
        }
        try {
            return java.net.URLDecoder.decode(v, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return v;
        }
    }

    private static String safeName(String name) {
        if (name == null || name.isEmpty() || name.matches("[. ]+")) {
            return "fd_" + System.nanoTime() + ".dat";
        }
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    // ------------------------------------------------------------------ 接收端下載池（有上限）
    private static final AtomicInteger DL_THREAD_SEQ = new AtomicInteger();
    private static final ThreadPoolExecutor DL_POOL = new ThreadPoolExecutor(
            DL_THREADS, DL_THREADS, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(DL_QUEUE),
            r -> {
                Thread t = new Thread(r, "fd-dl-" + DL_THREAD_SEQ.incrementAndGet());
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.AbortPolicy());
    static {
        DL_POOL.allowCoreThreadTimeOut(true);
    }

    /** 接收端統計（每 5 秒印一行 [FD_DL_STAT]，只有有下載時才印） */
    public static final Stats DL_STATS = new Stats("FD_DL_STAT");
    static {
        DL_STATS.setExtra(() -> {
            int q = DL_POOL.getQueue().size();
            int a = DL_POOL.getActiveCount();
            return (q == 0 && a == 0) ? "" : " active=" + a + " queue=" + q;
        });
    }

    /**
     * 把下載丟進背景池。回傳 false 表示排隊已滿被丟棄（呼叫端記 log）。
     * 不會阻塞呼叫端（SIP 收訊執行緒）。
     */
    public static boolean submitDownload(Runnable task) {
        DL_STATS.ensureReporter();
        try {
            DL_POOL.execute(task);
            return true;
        } catch (RejectedExecutionException e) {
            DL_STATS.dropped.incrementAndGet();
            return false;
        }
    }

    public static int downloadQueueSize() {
        return DL_POOL.getQueue().size();
    }

    public static int downloadActive() {
        return DL_POOL.getActiveCount();
    }

    // ------------------------------------------------------------------ 統計
    /**
     * 定期統計（預設每 5 秒，-Diwf.fd.statIntervalSec）：ok / fail / dropped、平均與最大耗時、吞吐量、JVM heap 使用量。
     * 只有這段時間有事件時才印，閒置不洗版。
     */
    public static final class Stats {
        private final String tag;
        public final AtomicLong ok = new AtomicLong();
        public final AtomicLong fail = new AtomicLong();
        public final AtomicLong dropped = new AtomicLong();
        private final AtomicLong secOk = new AtomicLong();
        private final AtomicLong secFail = new AtomicLong();
        private final AtomicLong secBytes = new AtomicLong();
        private final AtomicLong secSumMs = new AtomicLong();
        private final AtomicLong secMaxMs = new AtomicLong();
        private final AtomicLong lastDropped = new AtomicLong();
        private volatile ScheduledExecutorService reporter;
        /** 額外顯示的欄位（例如上傳端的 inFlight） */
        private volatile java.util.function.Supplier<String> extra;

        public Stats(String tag) {
            this.tag = tag;
        }

        public void setExtra(java.util.function.Supplier<String> extra) {
            this.extra = extra;
        }

        public void record(Result r) {
            if (r.ok()) {
                ok.incrementAndGet();
                secOk.incrementAndGet();
                secBytes.addAndGet(r.bytes);
            } else {
                fail.incrementAndGet();
                secFail.incrementAndGet();
            }
            secSumMs.addAndGet(r.elapsedMs);
            long m;
            while ((m = secMaxMs.get()) < r.elapsedMs && !secMaxMs.compareAndSet(m, r.elapsedMs)) {
                // retry
            }
        }

        public synchronized void ensureReporter() {
            if (reporter != null) {
                return;
            }
            reporter = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, tag + "-reporter");
                t.setDaemon(true);
                return t;
            });
            reporter.scheduleAtFixedRate(this::report, STAT_INTERVAL_SEC, STAT_INTERVAL_SEC, TimeUnit.SECONDS);
        }

        /** 停止定期統計（壓測結束時呼叫；會先印最後一段） */
        public synchronized void shutdown() {
            if (reporter != null) {
                reporter.shutdownNow();
                reporter = null;
                report();
            }
        }

        public void reset() {
            ok.set(0);
            fail.set(0);
            dropped.set(0);
            lastDropped.set(0);
            secOk.set(0);
            secFail.set(0);
            secBytes.set(0);
            secSumMs.set(0);
            secMaxMs.set(0);
        }

        private void report() {
            long o = secOk.getAndSet(0);
            long f = secFail.getAndSet(0);
            long b = secBytes.getAndSet(0);
            long sum = secSumMs.getAndSet(0);
            long max = secMaxMs.getAndSet(0);
            long d = dropped.get();
            long dSec = d - lastDropped.getAndSet(d);
            java.util.function.Supplier<String> ex = extra;
            String extraStr = ex == null ? "" : ex.get();
            if (o == 0 && f == 0 && dSec == 0 && extraStr.isEmpty()) {
                return;
            }
            long n = o + f;
            Runtime rt = Runtime.getRuntime();
            long usedMB = (rt.totalMemory() - rt.freeMemory()) >> 20;
            long maxMB = rt.maxMemory() >> 20;
            System.out.println(String.format(
                    "[%s] %ds: ok=%d fail=%d drop=%d okPerSec=%.1f avgMs=%d maxMs=%d MBps=%.1f total(ok/fail/drop)=%d/%d/%d heap=%d/%dMB%s",
                    tag, STAT_INTERVAL_SEC, o, f, dSec, o / (double) STAT_INTERVAL_SEC, n == 0 ? 0 : sum / n, max,
                    b / 1048576.0 / STAT_INTERVAL_SEC,
                    ok.get(), fail.get(), d, usedMB, maxMB, extraStr));
        }
    }
}
