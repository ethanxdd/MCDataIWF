package mcdataservice;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SDS media plane 的 SDP：只取需要的屬性，並產生自己的 offer / answer。 */
public final class SdsSdp {

    private static final Pattern PATH =
            Pattern.compile("(?m)^a=path:(msrps?://[^:/;\\s]+:(\\d+)(?:/([^;\\s]*))?(?:;\\S*)?)");
    private static final Pattern MAX_SIZE = Pattern.compile("(?m)^a=max-size:(\\d+)");
    private static final Pattern SHARED = Pattern.compile("(?m)^a=x-mcdata-shared:1\\s*$");

    final String path;
    final int port;
    /** 雙向共用 session；false = 舊 server，只能由我們單向傳送 */
    final boolean shared;
    /** 看起來會回 MSRP 200 的 server（有 session-id 且 setup:passive） */
    final boolean answersSend;
    final long maxSize;

    private SdsSdp(String body) {
        Matcher m = PATH.matcher(body);
        if (!m.find()) {
            throw new IllegalArgumentException("SDP without a=path");
        }
        path = m.group(1);
        port = Integer.parseInt(m.group(2));
        shared = isShared(body);
        answersSend = m.group(3) != null && !m.group(3).isEmpty() && body.contains("a=setup:passive");
        Matcher size = MAX_SIZE.matcher(body);
        maxSize = size.find() ? Long.parseLong(size.group(1)) : Long.MAX_VALUE;
    }

    /** @param body SIP 本文（單獨的 SDP，或含有 SDP 的 multipart） */
    static SdsSdp parse(String body) {
        return new SdsSdp(body);
    }

    public static boolean isShared(String body) {
        return body != null && SHARED.matcher(body).find();
    }

    /** 自己的 SDP；INVITE 與 200 OK 相同。TCP 一律由我們連到 server，所以是 setup:active。 */
    public static String local(String ip, String selfPath) {
        return "v=0\r\n"
                + "o=- " + System.currentTimeMillis() + " 1 IN IP4 " + ip + "\r\n"
                + "s=-\r\n"
                + "c=IN IP4 " + ip + "\r\n"
                + "t=0 0\r\n"
                + "a=path:" + selfPath + "\r\n"
                + "a=sendrecv\r\n"
                + "a=accept-types:multipart/mixed application/vnd.3gpp.mcdata-signalling application/vnd.3gpp.mcdata-payload\r\n"
                + "a=setup:active\r\n"
                + "a=x-mcdata-shared:1\r\n";
    }
}
