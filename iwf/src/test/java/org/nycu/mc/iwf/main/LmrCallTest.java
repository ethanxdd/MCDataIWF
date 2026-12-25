package org.nycu.mc.iwf.main;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.nycu.mc.iwf.RTCP.rtcp_connect;
import org.nycu.mc.iwf.RTCP.rtcp_taken;
import org.nycu.mc.iwf.main.config.ClientConfig;
import org.nycu.mc.iwf.radio.WebSocketRouter;

/**
 * LMR 呼叫：用本機的假 Radio Server（WebSocket）、假 SIP / STUN / RTP / RTCP server 測試，不連外部。
 * 需要 127.0.0.1 的 5060、3478；被占用時略過。
 */
@Timeout(90)
class LmrCallTest {

    private static final String VOICE = Base64.getEncoder().encodeToString(new byte[320]);   // 20 ms
    private static ServerSocket sip;
    private static ServerSocket radio;
    private static DatagramSocket rtp;
    private static DatagramSocket rtcp;
    private static WebSocketRouter router;
    private static UserSession user;
    private static volatile Socket sipConnection;
    private static volatile Socket radioConnection;
    private static volatile boolean answerCall = true;
    private static final AtomicInteger radioConnections = new AtomicInteger();
    private static final AtomicInteger voicePackets = new AtomicInteger();
    private static final AtomicInteger floorReleases = new AtomicInteger();
    private static final AtomicInteger callNo = new AtomicInteger();
    private static final AtomicInteger floorRequests = new AtomicInteger();
    private static final AtomicInteger voiceWithoutFloor = new AtomicInteger();
    private static final List<byte[]> rtpIdentity = new CopyOnWriteArrayList<>();
    private static final List<byte[]> rtcpIdentity = new CopyOnWriteArrayList<>();

    private enum Floor { GRANT, DENY, SILENT }
    /** INVITE_BACK：200 不帶 SDP，再由 server 反向邀請；ANSWER：200 直接帶 SDP；REJECT：480 */
    private enum Reply { INVITE_BACK, ANSWER, REJECT }
    private static volatile Floor floor = Floor.GRANT;
    private static volatile Reply reply = Reply.INVITE_BACK;
    private static volatile long grantDelayMs;
    private static volatile boolean floorHeld;
    private static volatile boolean takenAtConnect;
    private static volatile boolean symmetric;
    private static volatile java.net.SocketAddress iwfRtcpAddress;
    private static final List<String> sipRequests = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void start() throws Throwable {
        System.setProperty("iwf.radio.pingSec", "1");
        System.setProperty("iwf.radio.readTimeoutMs", "1500");
        System.setProperty("iwf.lmr.setupWaitMs", "6000");
        System.setProperty("iwf.floor.retryMs", "300");
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        DatagramSocket stun = null;
        try {
            sip = new ServerSocket(5060, 50, lo);
            new ServerSocket(5060, 50, InetAddress.getByName("127.0.0.2")).close();
            stun = new DatagramSocket(3478, lo);
        } catch (IOException e) {
            assumeTrue(false, "port 5060 / 3478 in use");
        }
        radio = new ServerSocket(0, 50, lo);
        rtp = new DatagramSocket(0, lo);
        rtcp = new DatagramSocket(0, lo);
        final DatagramSocket stunSocket = stun;
        thread(() -> stunLoop(stunSocket));
        thread(() -> { while (true) { Socket s = sip.accept(); thread(() -> sipLoop(s)); } });
        thread(() -> { while (true) { Socket s = radio.accept(); thread(() -> radioLoop(s)); } });
        thread(() -> {
            while (true) {
                DatagramPacket p = receive(rtp);
                if (isIdentity(p)) {
                    rtpIdentity.add(java.util.Arrays.copyOf(p.getData(), p.getLength()));
                } else if (p.getLength() > 12) {
                    voicePackets.incrementAndGet();
                    if (!floorHeld) voiceWithoutFloor.incrementAndGet();
                }
            }
        });
        thread(() -> {
            while (true) {
                DatagramPacket p = receive(rtcp);
                if (isIdentity(p)) {
                    rtcpIdentity.add(java.util.Arrays.copyOf(p.getData(), p.getLength()));
                } else if (p.getLength() >= 12 && new String(p.getData(), 8, 4, StandardCharsets.US_ASCII).equals("MCPT")) {
                    onFloorMessage(p.getData()[0] & 0x1f, p.getSocketAddress());
                }
            }
        });

        GroupMappingManager groups = GroupMappingManager.getInstance();
        for (String[] m : new String[][] {{"g1", "11"}, {"g2", "26"}, {"g3", "33"}}) {
            map(groups, "groupUriToLmrId").put(m[0] + "@127.0.0.1", m[1]);
            map(groups, "lmrIdToGroupUri").put(m[1], m[0] + "@127.0.0.1");
        }
        router = new WebSocketRouter("127.0.0.1:" + radio.getLocalPort());
        user = new UserSession(new ClientConfig("tester", "x", "127.0.0.2", "127.0.0.1", "127.0.0.1", "0"), router);
        router.registerSession("0", user);
        router.connect("ws://127.0.0.1:" + radio.getLocalPort() + "/ws");
        waitFor(() -> radioConnection != null);
    }

    @BeforeEach
    void clear() throws Exception {
        user.releasesession();
        waitFor(() -> client().mediaSipSessionMap.isEmpty());
        Thread.sleep(300);
        floor = Floor.GRANT;
        reply = Reply.INVITE_BACK;
        grantDelayMs = 0;
        takenAtConnect = false;
        symmetric = false;
        rtpIdentity.clear();
        rtcpIdentity.clear();
        floorRequests.set(0);
        voiceWithoutFloor.set(0);
        answerCall = true;
        voicePackets.set(0);
        floorReleases.set(0);
        sipRequests.clear();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> map(Object o, String field) throws Exception {
        Field f = o.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return (Map<String, String>) f.get(o);
    }

    private static void talk(String lmrGroup, int packets) throws IOException {
        lmr("OPC_SOV", lmrGroup, "");
        for (int i = 0; i < packets; i++) {
            lmr("OPC_VOICE", lmrGroup, ",\"Aud\":{\"VoiceData\":\"" + VOICE + "\"}");
        }
        lmr("OPC_EOV", lmrGroup, "");
    }

    /** 一般呼叫 → server 結束通話 → 同群組再呼叫要重新建立，且舊通話的資源要釋放 */
    @Test
    void callAgainAfterServerEndsTheCall() throws Exception {
        talk("11", 10);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(10, voicePackets.get());

        talk("11", 5);   // 通話還在：不重新邀請
        waitFor(() -> floorReleases.get() == 2);
        assertEquals(15, voicePackets.get());
        assertEquals(1, count("INVITE sip:g1_pre"));

        serverBye();
        waitFor(() -> client().mediaSipSessionMap.isEmpty());
        waitFor(() -> threads("RTCPReceiver") == 0);
        talk("11", 7);
        waitFor(() -> floorReleases.get() == 3);
        assertEquals(22, voicePackets.get());
        assertEquals(2, count("INVITE sip:g1_pre"));
    }

    @Test
    void changingGroupReleasesTheOldCall() throws Exception {
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 1);
        voicePackets.set(0);
        talk("26", 8);
        waitFor(() -> floorReleases.get() == 2);
        assertEquals(8, voicePackets.get());   // 新群組的開頭語音沒有遺失
        assertEquals(1, count("BYE "));
        String bye = sipRequests.stream().filter(r -> r.startsWith("BYE ")).findFirst().get();
        assertTrue(bye.contains("Call-ID: srv") && Pattern.compile("To: .*g1@127.0.0.1.*;tag=s\\d").matcher(bye).find(), bye);
        assertEquals(1, client().mediaSipSessionMap.size());
        waitFor(() -> threads("RTCPReceiver") == 1);
    }

    @Test
    void unmappedGroupDoesNotBreakLaterCalls() throws Exception {
        talk("99", 3);
        talk("33", 4);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(4, voicePackets.get());
    }

    /** 通話一直沒接通：不可卡住收訊執行緒，逾時後放棄，之後可再呼叫 */
    @Test
    void callThatNeverConnectsIsAbandoned() throws Exception {
        answerCall = false;
        talk("26", 3);
        waitFor(() -> count("INVITE sip:g2_pre") == 1);
        long t = System.currentTimeMillis();
        router.routeMessage("{\"opcode\":\"OPC_EOV\",\"message\":" + header("26") + "}}");
        assertTrue(System.currentTimeMillis() - t < 500);
        Thread.sleep(6500);
        answerCall = true;
        talk("26", 6);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(6, voicePackets.get());
        assertEquals(2, count("INVITE sip:g2_pre"));
    }

    @Test
    void webSocketReconnectsAfterServerDropsOrStopsAnswering() throws Exception {
        int before = radioConnections.get();
        radioConnection.close();
        waitFor(() -> radioConnections.get() > before);
        waitFor(() -> open(radioConnection));
        Thread.sleep(3500);   // 正常回 pong 時閒置不會斷
        assertEquals(before + 1, radioConnections.get());
        Socket halfOpen = radioConnection;
        muted = halfOpen;     // 不再回 pong，也不關閉連線
        waitFor(() -> radioConnection != halfOpen);
        Thread.sleep(300);
        talk("33", 4);
        waitFor(() -> floorReleases.get() == 1);
    }

    /** Radio Server 收了連線但不回應：送 SOV / EOV 的執行緒不可被卡住 */
    @Test
    void unresponsiveRadioServerDoesNotBlockCaller() throws Throwable {
        ServerSocket silent = new ServerSocket(0);
        WebSocketRouter r = new WebSocketRouter("127.0.0.1:" + silent.getLocalPort());
        long t = System.currentTimeMillis();
        r.sendSOV("g1@127.0.0.1", "0");
        r.sendEOV("g1@127.0.0.1", "0");
        assertTrue(System.currentTimeMillis() - t < 500);
        t = System.currentTimeMillis();
        assertTrue(r.sendHttpsSOV("11", "api/radp/sendsov", "0").startsWith("Exception"));
        assertTrue(System.currentTimeMillis() - t < 4000);
        silent.close();
    }

    /** 200 OK 直接帶 SDP：回 ACK、送身分封包，拿到 Granted 才送語音；結束時送 BYE 並釋放全部資源 */
    @Test
    void outgoingCallAnsweredWithSdp() throws Exception {
        reply = Reply.ANSWER;
        symmetric = true;
        grantDelayMs = 500;
        talk("11", 6);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(6, voicePackets.get());
        assertEquals(0, voiceWithoutFloor.get());
        assertEquals(1, count("ACK "));
        waitFor(() -> rtpIdentity.size() >= 5 && rtcpIdentity.size() >= 5);
        byte[] id = rtpIdentity.get(0);
        assertEquals("sip:tester@127.0.0.1", new String(id, 14, id[13], StandardCharsets.UTF_8));
        user.releasesession();
        waitFor(() -> count("BYE ") == 1);
        String bye = sipRequests.stream().filter(r -> r.startsWith("BYE ")).findFirst().get();
        assertTrue(Pattern.compile("To: .*g1@127.0.0.1.*;tag=srv").matcher(bye).find(), bye);
        assertReleased();
    }

    @Test
    void noSymmetricAttributeMeansNoIdentityPackets() throws Exception {
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(0, rtpIdentity.size() + rtcpIdentity.size());
        assertTrue(sipRequests.stream().noneMatch(r -> r.contains("x-mcptt-symmetric")));
    }

    /** 剛接通 2 秒內被 Deny 會短暫重試；一直不給就放棄這段語音，之後可以再發話 */
    @Test
    void deniedFloorSendsNoVoice() throws Exception {
        floor = Floor.DENY;
        talk("11", 5);
        waitFor(() -> floorRequests.get() >= 3);
        Thread.sleep(2500);
        int tries = floorRequests.get();
        assertTrue(tries < 12, "tries=" + tries);
        talk("11", 5);   // 已接通超過 2 秒：不重試
        Thread.sleep(800);
        assertEquals(tries + 1, floorRequests.get());
        assertEquals(0, voicePackets.get());
        floor = Floor.GRANT;
        talk("11", 4);
        waitFor(() -> floorReleases.get() >= 1 && voicePackets.get() == 4);
    }

    @Test
    void denyIsNotRetriedWhileSomeoneIsTalking() throws Exception {
        floor = Floor.DENY;
        takenAtConnect = true;
        talk("11", 3);
        waitFor(() -> floorRequests.get() == 1);
        Thread.sleep(1000);
        assertEquals(1, floorRequests.get());
        assertEquals(0, voicePackets.get());
    }

    /** server 完全不回 floor 訊息：有限次重送後放棄，EOV 不會卡住下一段 */
    @Test
    void unansweredFloorRequestGivesUp() throws Exception {
        floor = Floor.SILENT;
        talk("11", 3);
        waitFor(() -> floorRequests.get() == 3);
        Thread.sleep(600);
        assertEquals(3, floorRequests.get());
        floor = Floor.GRANT;
        floorReleases.set(0);
        talk("11", 4);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(4, voicePackets.get());
    }

    @Test
    void revokeStopsTheVoice() throws Exception {
        lmr("OPC_SOV", "11", "");
        lmr("OPC_VOICE", "11", ",\"Aud\":{\"VoiceData\":\"" + VOICE + "\"}");
        waitFor(() -> voicePackets.get() == 1);
        floorHeld = false;
        floorSend(new org.nycu.mc.iwf.RTCP.rtcp_revoke(1L, (short) 4, Short.MIN_VALUE).message, iwfRtcpAddress);
        waitFor(() -> floorReleases.get() == 1);
        for (int i = 0; i < 5; i++) lmr("OPC_VOICE", "11", ",\"Aud\":{\"VoiceData\":\"" + VOICE + "\"}");
        lmr("OPC_EOV", "11", "");
        Thread.sleep(400);
        assertEquals(1, voicePackets.get());
        talk("11", 3);
        waitFor(() -> voicePackets.get() == 4);
    }

    @Test
    void rejectedCallIsReleasedAndCanBeRetriedAtOnce() throws Exception {
        reply = Reply.REJECT;
        talk("11", 3);
        waitFor(() -> count("INVITE sip:g1_pre") == 1);
        assertReleased();
        reply = Reply.INVITE_BACK;
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 1);
        assertEquals(3, voicePackets.get());
    }

    /** server 的邀請在我們回 200 之前取消：CANCEL 回 200、INVITE 回 487，不留資源；只接聽時不要求發言權 */
    @Test
    void serverCancelsItsInvite() throws Exception {
        serverInvite("g3");
        waitFor(() -> count("SIP/2.0 100") == 1);
        int n = callNo.get();
        sipSend("CANCEL sip:tester@127.0.0.2:5060;transport=tcp SIP/2.0\r\nVia: SIP/2.0/TCP 127.0.0.1:5060;branch=z9hG4bKs" + n
                + "\r\nMax-Forwards: 70\r\nFrom: <sip:g3@127.0.0.1>;tag=s" + n + "\r\nTo: <sip:tester@127.0.0.1>\r\nCall-ID: srv"
                + n + "@127.0.0.1\r\nCSeq: 1 CANCEL\r\nContent-Length: 0\r\n\r\n");
        waitFor(() -> count("SIP/2.0 487") == 1);
        assertReleased();
        assertEquals(0, sipRequests.stream().filter(r -> r.startsWith("SIP/2.0 200") && r.contains("INVITE")).count());

        serverInvite("g3");
        waitFor(() -> client().hasActiveMediaSession("g3@127.0.0.1"));
        Thread.sleep(800);
        assertEquals(0, floorRequests.get());
        serverBye();
        assertReleased();
    }

    /** 發話中無線電斷線收不到 EOV：要把發言權還回去 */
    @Test
    void losingTheRadioWhileTalkingReleasesTheFloor() throws Exception {
        lmr("OPC_SOV", "11", "");
        waitFor(() -> floorHeld);
        int before = radioConnections.get();
        radioConnection.close();
        waitFor(() -> floorReleases.get() == 1);
        waitFor(() -> radioConnections.get() == before + 1 && open(radioConnection));
        Thread.sleep(300);
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 2);
        assertEquals(3, voicePackets.get());
    }

    /** 登出：結束通話、停止無線電連線與重連；再登入只建立一條連線 */
    @Test
    void logoutEndsCallsAndStopsReconnecting() throws Exception {
        user.login();
        waitFor(() -> user.isRegistered());
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 1);
        int before = radioConnections.get();
        user.logout();
        waitFor(() -> count("BYE ") == 1);
        assertReleased();
        Thread.sleep(2500);
        assertEquals(before, radioConnections.get());
        serverInvite("g3");
        waitFor(() -> count("SIP/2.0 480") == 1);
        waitFor(() -> user.getRegState() == MCDataClient.RegState.IDLE);
        user.login();
        waitFor(() -> radioConnections.get() == before + 1);
        Thread.sleep(1500);
        assertEquals(before + 1, radioConnections.get());
        talk("11", 3);
        waitFor(() -> floorReleases.get() == 2);
    }

    @Test
    void repeatedCallsLeakNoThreads() throws Exception {
        reply = Reply.ANSWER;
        long baseline = 0;
        for (int i = 1; i <= 5; i++) {
            int n = i;
            talk("11", 1);
            waitFor(() -> floorReleases.get() == n);
            user.releasesession();
            assertReleased();
            Thread.sleep(300);
            long live = Thread.getAllStackTraces().size();
            if (i == 2) baseline = live;
            assertTrue(i < 3 || live <= baseline + 1, "threads " + baseline + " -> " + live + " "
                    + Thread.getAllStackTraces().keySet());
        }
    }

    /** 帳號對應規則未定：一對一文字不可送出；群組文字照常 */
    @Test
    void oneToOneRadioTextIsNotSent() throws Exception {
        lmr("OPC_Text", "123", ",\"Msg\":{\"Contect\":\"private\"}");
        lmr("OPC_Text", "11", ",\"Msg\":{\"Contect\":\"group\"}");
        waitFor(() -> count("MESSAGE ") == 1);
        Thread.sleep(300);
        assertEquals(1, count("MESSAGE "));
        assertTrue(sipRequests.stream().noneMatch(r -> r.contains("private")));
    }

    // ------------------------------------------------------------------ 假 server

    private static boolean isIdentity(DatagramPacket p) {
        return p.getLength() > 12 && (p.getData()[0] & 0xff) == 0x88 && (p.getData()[1] & 0xff) == 0xcc;
    }

    private static void assertReleased() throws InterruptedException {
        waitFor(() -> client().mediaSipSessionMap.isEmpty());
        waitFor(() -> threads("RTCPReceiver") + threads("RTPReceiver") + threads("McpttKeepAlive") == 0);
    }

    private static void floorSend(byte[] message, java.net.SocketAddress to) throws IOException {
        rtcp.send(new DatagramPacket(message, message.length, to));
    }

    private static void onFloorMessage(int type, java.net.SocketAddress from) throws IOException {
        if (type == 0) {
            floorRequests.incrementAndGet();
            iwfRtcpAddress = from;
            if (floor == Floor.DENY) {
                floorSend(new org.nycu.mc.iwf.RTCP.rtcp_deny(1L, 1, "sip:tester@127.0.0.1", Short.MIN_VALUE).message, from);
            } else if (floor == Floor.GRANT) {
                long delay = grantDelayMs;
                thread(() -> {
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException e) {
                        return;
                    }
                    floorHeld = true;
                    floorSend(new org.nycu.mc.iwf.RTCP.rtcp_granted(1L, 2L, (short) 60, 4, Short.MIN_VALUE).message, from);
                });
            }
        } else if (type == 4) {
            floorReleases.incrementAndGet();
            floorHeld = false;
            floorSend(new org.nycu.mc.iwf.RTCP.rtcp_idle(1L, (short) 1, Short.MIN_VALUE).message, from);
        }
    }

    private static String serverSdp() {
        return "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nc=IN IP4 127.0.0.1\r\nt=0 0\r\n" + (symmetric ? "a=x-mcptt-symmetric:1\r\n" : "")
                + "m=audio " + rtp.getLocalPort() + " RTP/AVP 0\r\na=rtcp:" + rtcp.getLocalPort() + "\r\n";
    }

    private static volatile Socket muted;

    private static MCDataClient client() {
        try {
            Field f = UserSession.class.getDeclaredField("client");
            f.setAccessible(true);
            return (MCDataClient) f.get(user);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static long threads(String name) {
        return Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().equals(name)).count();
    }

    private static boolean open(Socket s) {
        return s != null && !s.isClosed();
    }

    private static String header(String to) {
        return "{\"Header\":{\"From\":\"5\",\"To\":\"" + to + "\",\"DeviceId\":0}";
    }

    private static void lmr(String opcode, String to, String extra) throws IOException {
        byte[] b = ("{\"opcode\":\"" + opcode + "\",\"message\":" + header(to) + extra + "}}").getBytes(StandardCharsets.UTF_8);
        frame(radioConnection, 1, b);
    }

    private static void frame(Socket s, int opcode, byte[] b) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(0x80 | opcode);
        if (b.length < 126) {
            o.write(b.length);
        } else {
            o.write(126);
            o.write(b.length >> 8);
            o.write(b.length);
        }
        o.write(b);
        synchronized (s) {
            s.getOutputStream().write(o.toByteArray());
        }
    }

    private static void radioLoop(Socket s) throws IOException {
        InputStream in = s.getInputStream();
        String head = readHead(in);
        Matcher m = Pattern.compile("(?i)Sec-WebSocket-Key: *(\\S+)").matcher(head == null ? "" : head);
        if (!m.find()) return;
        String accept;
        try {
            accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1")
                    .digest((m.group(1) + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IOException(e);
        }
        s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        radioConnection = s;
        radioConnections.incrementAndGet();
        int op;
        while ((op = in.read()) != -1) {
            int len = in.read() & 0x7f;
            if (len == 126) len = in.read() << 8 | in.read();
            byte[] b = new byte[len + 4];
            for (int n = 0; n < b.length; ) n += in.read(b, n, b.length - n);
            byte[] data = new byte[len];
            for (int i = 0; i < len; i++) data[i] = (byte) (b[i + 4] ^ b[i % 4]);
            if ((op & 0xf) == 9 && s != muted) frame(s, 10, data);
        }
    }

    private static void stunLoop(DatagramSocket s) throws IOException {
        while (true) {
            DatagramPacket p = receive(s);
            byte[] r = new byte[32];
            System.arraycopy(p.getData(), 0, r, 0, 20);
            r[0] = 1; r[1] = 1; r[2] = 0; r[3] = 12;
            r[21] = 0x20; r[23] = 8; r[25] = 1;
            int port = p.getPort() ^ (((r[4] & 0xff) << 8) | (r[5] & 0xff));
            r[26] = (byte) (port >> 8);
            r[27] = (byte) port;
            for (int i = 0; i < 4; i++) r[28 + i] = (byte) (p.getAddress().getAddress()[i] ^ r[4 + i]);
            s.send(new DatagramPacket(r, r.length, p.getAddress(), p.getPort()));
        }
    }

    private static DatagramPacket receive(DatagramSocket s) throws IOException {
        DatagramPacket p = new DatagramPacket(new byte[2048], 2048);
        s.receive(p);
        return p;
    }

    private static volatile String dialogHeaders;   // server 發起的通話：From / To / Call-ID

    private static void serverInvite(String group) throws IOException {
        int n = callNo.incrementAndGet();
        String sdp = serverSdp();
        sipSend("INVITE sip:tester@127.0.0.2:5060;transport=tcp SIP/2.0\r\nVia: SIP/2.0/TCP 127.0.0.1:5060;branch=z9hG4bKs" + n
                + "\r\nMax-Forwards: 70\r\nFrom: <sip:" + group + "@127.0.0.1>;tag=s" + n + "\r\nTo: <sip:tester@127.0.0.1>\r\nCall-ID: srv"
                + n + "@127.0.0.1\r\nCSeq: 1 INVITE\r\nContact: <sip:" + group + "@127.0.0.1:5060;transport=tcp>;+g.3gpp.mcptt\r\n"
                + "Content-Type: application/sdp\r\nContent-Length: " + sdp.length() + "\r\n\r\n" + sdp);
    }

    private static void serverBye() throws IOException {
        sipSend("BYE sip:tester@127.0.0.2:5060;transport=tcp SIP/2.0\r\nVia: SIP/2.0/TCP 127.0.0.1:5060;branch=z9hG4bKb"
                + callNo.get() + "\r\nMax-Forwards: 70\r\n" + dialogHeaders + "CSeq: 2 BYE\r\nContent-Length: 0\r\n\r\n");
    }

    private static void sipSend(String s) throws IOException {
        synchronized (sipConnection) {
            sipConnection.getOutputStream().write(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void sipLoop(Socket s) throws IOException {
        sipConnection = s;
        InputStream in = s.getInputStream();
        while (true) {
            String head = readHead(in);
            if (head == null) return;
            head = head.replaceFirst("^(\r\n)+", "");
            if (head.trim().isEmpty()) continue;
            Matcher m = Pattern.compile("(?i)\r\nContent-Length: *(\\d+)").matcher(head);
            byte[] body = new byte[m.find() ? Integer.parseInt(m.group(1)) : 0];
            for (int n = 0; n < body.length; ) n += in.read(body, n, body.length - n);
            String text = head + new String(body, StandardCharsets.UTF_8);
            sipRequests.add(text);
            StringBuilder same = new StringBuilder();
            StringBuilder dialog = new StringBuilder();
            for (String line : head.split("\r\n")) {
                if (line.startsWith("Via:") || line.startsWith("CSeq:")) same.append(line).append("\r\n");
                if (line.startsWith("From:") || line.startsWith("Call-ID:")) dialog.append(line).append("\r\n");
                if (line.startsWith("To:")) dialog.append(line).append(line.contains("tag=") ? "" : ";tag=srv").append("\r\n");
            }
            if (text.startsWith("SIP/2.0 200") && same.indexOf("INVITE") > 0) {
                dialogHeaders = dialog.toString();
                sipSend("ACK sip:tester@127.0.0.2:5060;transport=tcp SIP/2.0\r\nVia: SIP/2.0/TCP 127.0.0.1:5060;branch=z9hG4bKa"
                        + callNo.get() + "\r\nMax-Forwards: 70\r\n" + dialog + "CSeq: 1 ACK\r\nContent-Length: 0\r\n\r\n");
                Matcher port = Pattern.compile("a=rtcp:(\\d+)").matcher(text);
                assertTrue(port.find(), text);
                int iwfRtcp = Integer.parseInt(port.group(1));
                thread(() -> {
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        return;
                    }
                    new rtcp_connect(1L, "x", "g", 1, 2, 0);
                    rtcp.send(new DatagramPacket(rtcp_connect.message, rtcp_connect.message.length,
                            InetAddress.getByName("127.0.0.2"), iwfRtcp));
                    if (takenAtConnect) {
                        byte[] taken = new rtcp_taken(1L, 2L, "sip:other@127.0.0.1", 1, (short) 1, Short.MIN_VALUE).message;
                        rtcp.send(new DatagramPacket(taken, taken.length, InetAddress.getByName("127.0.0.2"), iwfRtcp));
                    }
                });
            }
            if (text.startsWith("SIP/2.0") || text.startsWith("ACK")) continue;
            Matcher inv = Pattern.compile("^INVITE sip:(\\w+)_preestablished").matcher(text);
            boolean call = inv.find();
            if (call && reply == Reply.REJECT) {
                sipSend("SIP/2.0 480 Temporarily Unavailable\r\n" + same + dialog + "Content-Length: 0\r\n\r\n");
                continue;
            }
            if (call && reply == Reply.ANSWER) {
                String sdp = serverSdp();
                sipSend("SIP/2.0 200 OK\r\n" + same + dialog + "Contact: <sip:" + inv.group(1) + "@127.0.0.1:5060;transport=tcp>\r\n"
                        + "Content-Type: application/sdp\r\nContent-Length: " + sdp.length() + "\r\n\r\n" + sdp);
                continue;
            }
            sipSend("SIP/2.0 200 OK\r\n" + same + dialog
                    + (call ? "Contact: <sip:" + inv.group(1) + "@127.0.0.1:5060;transport=tcp>\r\n" : "") + "Content-Length: 0\r\n\r\n");
            if (call && answerCall) serverInvite(inv.group(1));
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            b.write(c);
            if (c == '\n' && b.toString("UTF-8").endsWith("\r\n\r\n")) return b.toString("UTF-8");
        }
        return null;
    }

    private interface Io { void run() throws IOException; }

    private static void thread(Io io) {
        Thread t = new Thread(() -> {
            try {
                io.run();
            } catch (IOException e) {
                // 測試中會主動關閉 socket
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static int count(String prefix) {
        return (int) sipRequests.stream().filter(r -> r.startsWith(prefix)).count();
    }

    private static void waitFor(BooleanSupplier ok) throws InterruptedException {
        long end = System.currentTimeMillis() + 20000;
        while (!ok.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                StringBuilder sb = new StringBuilder("timeout; voice=" + voicePackets + " release=" + floorReleases);
                for (String r : sipRequests) sb.append("\n").append(r.split("\r\n")[0]);
                throw new AssertionError(sb.toString());
            }
            Thread.sleep(20);
        }
    }
}
