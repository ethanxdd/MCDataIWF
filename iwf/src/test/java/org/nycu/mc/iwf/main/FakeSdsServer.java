package org.nycu.mc.iwf.main;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 測試用的 SIP（127.0.0.1:5060）與 MSRP server，不連外部。依「對象」設定收到 INVITE 時的行為。 */
final class FakeSdsServer {

    static final int SHARED = 200;
    static final int OLD = 1;       // 只回 recvonly、沒有共用標記
    static final int HOLD = 0;      // 先不回應，由測試呼叫 answer()

    final List<String> sip = new CopyOnWriteArrayList<>();
    final List<Leg> legs = new CopyOnWriteArrayList<>();
    final Map<String, Integer> behaviour = new ConcurrentHashMap<>();
    private final ServerSocket sipServer;
    volatile Socket sipConnection;
    private final AtomicInteger branch = new AtomicInteger();

    FakeSdsServer() throws IOException {
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        sipServer = new ServerSocket(5060, 50, lo);
        thread(() -> {
            while (true) {
                Socket s = sipServer.accept();
                thread(() -> sipLoop(s));
            }
        });
    }

    void close() throws IOException {
        sipServer.close();
    }

    /** 一條 session：SIP 對話與它的 MSRP port */
    final class Leg {
        final String callId;
        final String target;
        String invite;               // client 送來的 INVITE；server 發起時為 null
        final ServerSocket port;
        final List<String> frames = new CopyOnWriteArrayList<>();      // 收到的 SEND
        final List<String> responses = new CopyOnWriteArrayList<>();   // 收到對我們 SEND 的回應
        volatile Socket socket;
        volatile boolean acked;
        volatile boolean silent;     // 收到 SEND 不回應
        volatile int status = 200;
        volatile int early;          // ACK 之前就收到的 SEND 數
        volatile boolean closed;

        Leg(String callId, String target) throws IOException {
            this.callId = callId;
            this.target = target;
            port = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
            legs.add(this);
            thread(() -> {
                socket = port.accept();
                port.close();        // 每個 port 只接受一條連線
                msrpLoop(this);
            });
        }

        String sdp(boolean shared) {
            return "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nc=IN IP4 127.0.0.1\r\nt=0 0\r\na=path:msrp://127.0.0.1:"
                    + port.getLocalPort() + "/srv" + port.getLocalPort() + ";tcp\r\n"
                    + (shared ? "a=sendrecv\r\na=accept-types:multipart/mixed application/vnd.3gpp.mcdata-signalling "
                    + "application/vnd.3gpp.mcdata-payload\r\na=setup:passive\r\na=x-mcdata-shared:1\r\na=max-size:65536\r\n"
                    : "a=recvonly\r\na=setup:passive\r\n");
        }

        void send(String messageId, String sender, boolean group, String peerOrGroup, String text) throws IOException {
            String body = part("application/vnd.3gpp.mcdata-info+xml", info(group, peerOrGroup, sender))
                    + part("application/vnd.3gpp.mcdata-signalling", signalling(messageId, sender))
                    + part("application/vnd.3gpp.mcdata-payload", "<?xml version=\"1.0\"?><mcdatapayload><data>" + text + "</data></mcdatapayload>")
                    + "--boundary1--";
            String tid = UUID.randomUUID().toString().substring(0, 8);
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            o.write(("MSRP " + tid + " SEND\r\nTo-Path: msrp://client/x;tcp\r\nFrom-Path: msrp://server/y;tcp\r\nMessage-ID: "
                    + messageId.replace("-", "") + "\r\nByte-Range: 1-" + b.length + "/" + b.length
                    + "\r\nContent-Type: multipart/mixed;boundary=boundary1\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            o.write(b);
            o.write(("\r\n-------" + tid + "$\r\n").getBytes(StandardCharsets.UTF_8));
            synchronized (this) {
                socket.getOutputStream().write(o.toByteArray());
            }
        }
    }

    static String part(String type, String xml) {
        return "--boundary1\r\nContent-Type: " + type + "\r\n\r\n" + xml + "\r\n";
    }

    static String info(boolean group, String peerOrGroup, String sender) {
        return "<?xml version=\"1.0\"?><mcdatainfo><mcdata-Params><request-type>" + (group ? "group-sds" : "one-to-one-sds") + "</request-type>"
                + (group ? "<mcdata-request-uri type=\"Normal\"><mcdataURI>" + peerOrGroup + "</mcdataURI></mcdata-request-uri>" : "")
                + "<mcdata-calling-user-id>" + sender + "@127.0.0.1</mcdata-calling-user-id></mcdata-Params></mcdatainfo>";
    }

    /** server 送出的 signalling 根節點拼字 */
    static volatile String signallingRoot = "mcdatasignalling";

    static String signalling(String messageId, String sender) {
        return "<?xml version=\"1.0\"?><" + signallingRoot + "><mcdata-Params><message-type>00000001</message-type><mcdata-request-id><messageID>"
                + messageId + "</messageID><conversationID>c</conversationID><sendermcdatauserID>" + sender
                + "@127.0.0.1</sendermcdatauserID></mcdata-request-id></mcdata-Params></" + signallingRoot + ">";
    }

    // ------------------------------------------------------------------ server 發起

    /** 送一則 SIP MESSAGE 給 client */
    void message(String messageId, String sender, boolean group, String peerOrGroup, String text) throws IOException {
        String body = part("application/vnd.3gpp.mcdata-info+xml", info(group, peerOrGroup, sender))
                + part("application/vnd.3gpp.mcdata-signalling", signalling(messageId, sender))
                + part("application/vnd.3gpp.mcdata-payload", "<?xml version=\"1.0\"?><mcdatapayload><data>" + text + "</data></mcdatapayload>")
                + "--boundary1--";
        request("MESSAGE", "msg-" + UUID.randomUUID(), sender, "", 1, body, "multipart/mixed;boundary=boundary1");
    }

    /** server 邀請 client 加入共用 session */
    Leg invite(String peer, boolean group) throws IOException {
        Leg leg = new Leg("srv-" + UUID.randomUUID(), peer);
        String body = part("application/vnd.3gpp.mcdata-info+xml", info(group, peer + "@127.0.0.1", group ? "other" : peer))
                + part("application/vnd.3gpp.mcdata-signalling", signalling(UUID.randomUUID().toString(), group ? "other" : peer))
                + part("application/sdp", leg.sdp(true)) + "--boundary1--";
        request("INVITE", leg.callId, peer, "", 1, body, "multipart/mixed;boundary=boundary1");
        return leg;
    }

    void ackInvite(Leg leg) throws IOException {
        leg.acked = true;
        request("ACK", leg.callId, leg.target, "", 1, "", null);
    }

    void cancel(Leg leg) throws IOException {
        request("CANCEL", leg.callId, leg.target, "", 1, "", null);
    }

    void bye(Leg leg, String reason) throws IOException {
        request("BYE", leg.callId, leg.target, reason == null ? "" : "Reason: " + reason + "\r\n", 2, "", null);
    }

    private void request(String method, String callId, String from, String extra, int cseq, String body, String type) throws IOException {
        // CANCEL 必須與它要取消的 INVITE 使用相同的 branch
        String b = method.equals("INVITE") || method.equals("CANCEL") ? "z9hG4bKinv" + callId : "z9hG4bKs" + branch.incrementAndGet();
        byte[] content = body.getBytes(StandardCharsets.UTF_8);
        String head = method + " sip:tester@127.0.0.2:5060;transport=tcp SIP/2.0\r\nVia: SIP/2.0/TCP 127.0.0.1:5060;branch=" + b
                + "\r\nFrom: <sip:" + from + "@127.0.0.1>;tag=s1\r\nTo: <sip:tester@127.0.0.1>\r\nCall-ID: " + callId
                + "\r\nCSeq: " + cseq + " " + method + "\r\nMax-Forwards: 70\r\n"
                + "Contact: <sip:srv@127.0.0.1:5060;transport=tcp>;g.3gpp.mcdata.sds\r\n"
                + "P-Preferred-Service: urn:urn-7:3gpp-service.ims.icsi.mcdata.sds\r\n" + extra
                + (type == null ? "" : "Content-Type: " + type + "\r\n") + "Content-Length: " + content.length + "\r\n\r\n";
        write(head, content);
    }

    private void write(String head, byte[] body) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(head.getBytes(StandardCharsets.UTF_8));
        o.write(body);
        synchronized (this) {
            sipConnection.getOutputStream().write(o.toByteArray());
        }
    }

    // ------------------------------------------------------------------ 收 SIP

    private void sipLoop(Socket s) throws IOException {
        sipConnection = s;
        InputStream in = s.getInputStream();
        while (true) {
            String head = readUntil(in, "\r\n\r\n");
            if (head == null) return;
            head = head.replaceFirst("^(\r\n)+", "");
            if (head.trim().isEmpty()) continue;
            Matcher m = Pattern.compile("(?i)\r\nContent-Length: *(\\d+)").matcher(head);
            byte[] body = new byte[m.find() ? Integer.parseInt(m.group(1)) : 0];
            for (int n = 0; n < body.length; ) n += in.read(body, n, body.length - n);
            String text = head + new String(body, StandardCharsets.UTF_8);
            if (text.startsWith("ACK")) {
                leg(header(text, "Call-ID")).ifPresent(l -> l.acked = true);
            }
            sip.add(text);
            if (text.startsWith("SIP/2.0") || text.startsWith("ACK")) continue;
            if (!text.startsWith("INVITE")) {
                reply(text, "200 OK", "");
                continue;
            }
            String target = text.substring("INVITE sip:".length(), text.indexOf('@'));
            Leg leg = new Leg(header(text, "Call-ID"), target);
            leg.invite = text;
            int b = behaviour.getOrDefault(target, SHARED);
            if (b != HOLD) {
                answer(leg, b);
            } else {
                reply(text, "100 Trying", "");
            }
        }
    }

    void answer(Leg leg, int behaviour) throws IOException {
        if (behaviour == SHARED || behaviour == OLD) {
            reply(leg.invite, "200 OK", leg.sdp(behaviour == SHARED));
        } else {
            reply(leg.invite, behaviour + " No", "");
        }
    }

    private java.util.Optional<Leg> leg(String callId) {
        return legs.stream().filter(l -> l.callId.equals(callId)).findFirst();
    }

    private void reply(String request, String status, String sdp) throws IOException {
        StringBuilder r = new StringBuilder("SIP/2.0 " + status + "\r\n");
        for (String line : request.substring(0, request.indexOf("\r\n\r\n")).split("\r\n")) {
            if (line.startsWith("Via:") || line.startsWith("From:") || line.startsWith("Call-ID:") || line.startsWith("CSeq:")) {
                r.append(line).append("\r\n");
            } else if (line.startsWith("To:")) {
                r.append(line).append(line.contains("tag=") ? "" : ";tag=srv").append("\r\n");
            }
        }
        if (!sdp.isEmpty()) {
            r.append("Contact: <sip:srv@127.0.0.1:5060;transport=tcp>\r\nContent-Type: application/sdp\r\n");
        }
        write(r.append("Content-Length: ").append(sdp.length()).append("\r\n\r\n").toString(), sdp.getBytes(StandardCharsets.UTF_8));
    }

    static String header(String text, String name) {
        Matcher m = Pattern.compile("(?m)^" + name + ": *(.*?)\\s*$").matcher(text);
        return m.find() ? m.group(1) : null;
    }

    // ------------------------------------------------------------------ 收 MSRP

    private void msrpLoop(Leg leg) throws IOException {
        InputStream in = leg.socket.getInputStream();
        while (true) {
            String first = readUntil(in, "\r\n");
            if (first == null) break;
            String tid = first.split(" ")[1];
            String rest = readUntil(in, "-------" + tid + "$\r\n");
            if (rest == null) break;
            if (!first.contains(" SEND")) {
                leg.responses.add(first + rest);
                continue;
            }
            boolean early = !leg.acked;
            if (early) leg.early++;      // 403：不算收下
            else leg.frames.add(first + rest);
            if (leg.silent) continue;
            synchronized (leg) {
                leg.socket.getOutputStream().write(("MSRP " + tid + " " + (early ? 403 : leg.status) + " X\r\nTo-Path: x\r\nFrom-Path: y\r\n-------"
                        + tid + "$\r\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        leg.closed = true;
    }

    private static String readUntil(InputStream in, String end) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            b.write(c);
            if (c == end.charAt(end.length() - 1)) {
                String s = b.toString("UTF-8");
                if (s.endsWith(end)) return s;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ 查詢

    long count(String prefix) {
        return sip.stream().filter(r -> r.startsWith(prefix)).count();
    }

    /** 對這個 Call-ID 的某個 method，client 回的狀態碼 */
    boolean replied(String callId, String method, int code) {
        return sip.stream().anyMatch(r -> r.startsWith("SIP/2.0 " + code) && callId.equals(header(r, "Call-ID"))
                && header(r, "CSeq").endsWith(method));
    }

    static String messageId(String text) {
        Matcher m = Pattern.compile("<messageID>([^<]+)<").matcher(text);
        if (!m.find()) throw new AssertionError("no messageID: " + text);
        return m.group(1);
    }

    void waitFor(String what, BooleanSupplier ok) throws InterruptedException {
        long end = System.currentTimeMillis() + 10000;
        while (!ok.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                StringBuilder sb = new StringBuilder("timeout: " + what);
                for (Leg l : legs) sb.append("\nleg ").append(l.target).append(" frames=").append(l.frames.size()).append(" acked=").append(l.acked);
                for (String r : sip) sb.append("\n").append(r.split("\r\n")[0]).append(" | ").append(header(r, "CSeq")).append(" | ").append(header(r, "Call-ID"));
                throw new AssertionError(sb.toString());
            }
            Thread.sleep(10);
        }
    }

    private interface Io { void run() throws IOException; }

    private static void thread(Io io) {
        Thread t = new Thread(() -> {
            try {
                io.run();
            } catch (IOException e) {
                // 測試結束時關閉 socket
            }
        });
        t.setDaemon(true);
        t.start();
    }
}
