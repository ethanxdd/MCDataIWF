package mcdataservice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * MSRP 串流解析：邊收邊丟 body，只保留 header 與結尾行，記憶體固定（一個 buffer），與檔案大小、chunk 大小無關。
 * 非執行緒安全，一條連線一個，由該連線的接收執行緒呼叫。
 */
public final class MsrpStreamParser {

    public interface Handler {
        /**
         * 收到對方 SEND 的一個 chunk。flag：'+' 還有後續、'$' 最後一塊、'#' 對方中止。
         * rangeStart / total 未知時為 -1。headers 是整段 header 文字，用 {@link #header} 取值。
         */
        void onSend(String txId, String headers, long bodyBytes, long rangeStart, long total, char flag);

        /** 收到對方的回應（例如 200）。 */
        void onResponse(String txId, int code);

        /** 收到 REPORT。status 是 Status header 的狀態碼（例如 "000 481" 的 481），沒有或看不懂時為 -1。 */
        void onReport(String txId, int status, String headers);

        /** 收到 SEND 的部分 body（buffer 之後會被覆蓋，要保留請自行複製）。預設丟棄。 */
        default void onBody(byte[] buf, int off, int len) throws IOException { }
    }

    /** 單一 header 的上限，超過視為格式錯誤 */
    private static final int BUF_SIZE = 32 * 1024;
    private static final byte[] MSRP = ascii("MSRP ");
    private static final byte[] CRLF = ascii("\r\n");
    private static final byte[] BLANK = ascii("\r\n\r\n");

    private enum State { HEADER, BODY, END_LINE, SCAN }

    private final Handler handler;
    private final byte[] buf = new byte[BUF_SIZE];
    private int pos = 0;
    private int lim = 0;
    private State state = State.HEADER;

    // 目前這個 frame
    private String txId;
    private String method;
    private byte[] endMark;      // "-------" + txId
    private long remaining;      // BODY 還要略過的 bytes
    private long bodyBytes;
    private long total;
    private long rangeStart;
    private String headers;

    public MsrpStreamParser(Handler handler) {
        this.handler = handler;
    }

    /** 讀取用的 buffer；搭配 writePos()/writeRoom()/advance() 直接讀 socket，不另外複製。 */
    public byte[] buffer() { return buf; }
    public int writePos() { return lim; }
    public int writeRoom() { return buf.length - lim; }

    /** 剛讀入 n bytes 後呼叫。格式錯誤丟 IOException。 */
    public void advance(int n) throws IOException {
        lim += n;
        while (step()) {
            // 一直處理到資料不足
        }
        // 把未處理的部分搬到最前面，空出空間
        if (pos > 0) {
            System.arraycopy(buf, pos, buf, 0, lim - pos);
            lim -= pos;
            pos = 0;
        }
        if (lim == buf.length) {
            throw new IOException("MSRP header too long");
        }
    }

    /** 回傳 true 表示有進展，可以繼續。 */
    private boolean step() throws IOException {
        switch (state) {
            case HEADER:   return parseHeader();
            case BODY:     return skipBody();
            case END_LINE: return parseEndLine();
            default:       return scanEndLine();
        }
    }

    private boolean parseHeader() throws IOException {
        while (pos < lim && (buf[pos] == '\r' || buf[pos] == '\n')) {
            pos++;
        }
        if (lim - pos < MSRP.length) {
            return false;
        }
        if (!startsWith(MSRP, pos)) {
            int next = indexOf(MSRP, pos + 1);     // 對不齊：找下一個 frame 開頭
            pos = next >= 0 ? next : lim - (MSRP.length - 1);
            return next >= 0;
        }
        int lineEnd = indexOf(CRLF, pos);
        if (lineEnd < 0) {
            return false;
        }
        String[] parts = str(pos, lineEnd).split("\\s+");
        if (parts.length < 3) {
            throw new IOException("bad MSRP first line");
        }
        txId = parts[1];
        method = parts[2];
        endMark = ascii("-------" + txId);
        bodyBytes = 0;
        total = -1;
        rangeStart = -1;

        int blank = indexOf(BLANK, lineEnd);
        int end = indexOf(endMark, lineEnd);
        if (end >= 0 && (blank < 0 || end < blank)) {  // 沒有空行、沒有 body（200 OK、REPORT、空的 SEND）
            headers = str(lineEnd, end);
            if ("SEND".equals(method)) {
                parseByteRange(headers);
            }
            pos = end;
            state = State.END_LINE;
            return true;
        }
        if (blank < 0) {
            return false;
        }
        headers = str(lineEnd, blank + 2);
        pos = blank + BLANK.length;
        remaining = 0;
        state = State.BODY;
        if ("SEND".equals(method)) {
            remaining = parseByteRange(headers);
            if (remaining < 0) {
                state = State.SCAN;                 // 長度未知（例如 1-*/N）：找結尾行
            }
        }
        return true;
    }

    private long parseByteRange(String header) {
        String v = header(header, "Byte-Range");   // 1-8192/819200
        if (v == null) {
            return -1;
        }
        try {
            int slash = v.indexOf('/');
            int dash = v.indexOf('-');
            String t = v.substring(slash + 1).trim();
            total = "*".equals(t) ? -1 : Long.parseLong(t);
            rangeStart = Long.parseLong(v.substring(0, dash).trim());
            String e = v.substring(dash + 1, slash).trim();
            if ("*".equals(e)) {
                return -1;
            }
            return Math.max(0, Long.parseLong(e) - rangeStart + 1);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** 取出 header 的值（名稱不分大小寫），沒有回傳 null。headers 每行以 CRLF 開頭。 */
    public static String header(String headers, String name) {
        String key = "\r\n" + name + ":";
        for (int i = headers.indexOf("\r\n"); i >= 0; i = headers.indexOf("\r\n", i + 2)) {
            if (headers.regionMatches(true, i, key, 0, key.length())) {
                int from = i + key.length();
                int to = headers.indexOf("\r\n", from);
                return headers.substring(from, to < 0 ? headers.length() : to).trim();
            }
        }
        return null;
    }

    private boolean skipBody() throws IOException {
        int n = (int) Math.min(remaining, lim - pos);
        body(n);
        pos += n;
        remaining -= n;
        bodyBytes += n;
        if (remaining > 0) {
            return false;
        }
        state = State.END_LINE;
        return true;
    }

    /** 預期緊接著 [CRLF]-------txid{+$#}；對不上就改用掃描。 */
    private boolean parseEndLine() {
        int p = pos;
        if (p < lim && buf[p] == '\r') {
            if (p + 1 >= lim) {
                return false;
            }
            if (buf[p + 1] == '\n') {
                p += 2;
            }
        }
        if (lim - p < endMark.length + 1) {
            return false;
        }
        if (!startsWith(endMark, p) || !isFlag(buf[p + endMark.length])) {
            state = State.SCAN;
            return true;
        }
        pos = p + endMark.length + 1;
        frameDone((char) buf[pos - 1]);
        return true;
    }

    private void body(int n) throws IOException {
        if (n > 0 && "SEND".equals(method)) {
            handler.onBody(buf, pos, n);
        }
    }

    /** 長度未知時逐一找結尾行：前面要是 CRLF（或 body 是空的）、後面要是 CR，避免把 body 內容當成結尾。 */
    private boolean scanEndLine() throws IOException {
        int from = pos;
        while (true) {
            int i = indexOf(endMark, from);
            if (i < 0) {
                // 保留尾端（可能是切到一半的 CRLF + 結尾行），其餘算 body 丟掉
                int keep = Math.min(lim - pos, endMark.length + 2);
                body(lim - keep - pos);
                bodyBytes += lim - keep - pos;
                pos = lim - keep;
                return false;
            }
            int f = i + endMark.length;
            if (f >= lim) {
                int start = Math.max(pos, i - 2);
                body(start - pos);
                bodyBytes += start - pos;
                pos = start;
                return false;
            }
            boolean crlf = i - 2 >= pos && buf[i - 2] == '\r' && buf[i - 1] == '\n';
            if (isFlag(buf[f]) && (crlf || (i == pos && bodyBytes == 0)) && (f + 1 >= lim || buf[f + 1] == '\r')) {
                int bodyEnd = crlf ? i - 2 : i;
                body(bodyEnd - pos);
                bodyBytes += bodyEnd - pos;
                pos = f + 1;
                frameDone((char) buf[f]);
                return true;
            }
            from = i + 1;
        }
    }

    /** "000 481 text" 取 481 */
    private static int reportStatus(String headers) {
        String v = header(headers, "Status");
        try {
            return v == null ? -1 : Integer.parseInt(v.trim().split("\\s+")[1]);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void frameDone(char flag) {
        state = State.HEADER;
        if ("SEND".equals(method)) {
            handler.onSend(txId, headers, bodyBytes, rangeStart, total, flag);
        } else if ("REPORT".equals(method)) {
            handler.onReport(txId, reportStatus(headers), headers);
        } else if (method.length() == 3 && Character.isDigit(method.charAt(0))) {
            int code;
            try {
                code = Integer.parseInt(method);
            } catch (NumberFormatException e) {
                return;
            }
            handler.onResponse(txId, code);
        }
    }

    private static boolean isFlag(byte b) {
        return b == '+' || b == '$' || b == '#';
    }

    private boolean startsWith(byte[] p, int at) {
        if (lim - at < p.length) {
            return false;
        }
        for (int i = 0; i < p.length; i++) {
            if (buf[at + i] != p[i]) {
                return false;
            }
        }
        return true;
    }

    private int indexOf(byte[] p, int from) {
        for (int i = from; i <= lim - p.length; i++) {
            if (buf[i] == p[0] && startsWith(p, i)) {
                return i;
            }
        }
        return -1;
    }

    private String str(int from, int to) {
        return new String(buf, from, to - from, StandardCharsets.UTF_8);
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
