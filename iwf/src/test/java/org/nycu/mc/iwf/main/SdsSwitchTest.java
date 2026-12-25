package org.nycu.mc.iwf.main;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.nycu.mc.iwf.main.FakeSdsServer.Leg;
import org.nycu.mc.iwf.main.config.ClientConfig;

import mcdataservice.ConversationIdUtil;

/**
 * SDS 在 SIP MESSAGE 與共用 MSRP session 之間切換。對手是本機的假 server（client 用 127.0.0.2），不連外部。
 * 每個測試用不同的對象，互不影響。5060 被占用時略過。
 */
@Timeout(60)
class SdsSwitchTest {

    private static FakeSdsServer server;
    private static UserSession user;

    @BeforeAll
    static void start() throws Throwable {
        System.setProperty("iwf.logDir", Files.createTempDirectory("iwf-log").toString());
        System.setProperty("iwf.sds.ackTimeoutMs", "1500");
        System.setProperty("iwf.sds.oneWayIdleMs", "1500");
        System.setProperty("iwf.sds.msrpConnectWaitMs", "3000");
        try {
            server = new FakeSdsServer();
        } catch (IOException e) {
            assumeTrue(false, "port 5060 in use");
        }
        user = new UserSession(new ClientConfig("tester", "x", "127.0.0.2", "127.0.0.1", "127.0.0.1", "d"), null);
        user.sendMessageFromUI("nobody", "open connection");
        server.waitFor("SIP connection", () -> server.count("MESSAGE sip:nobody") == 1);
    }

    @AfterAll
    static void stop() throws IOException {
        if (server != null) server.close();
    }

    private static void send(String peer, int from, int to) throws Throwable {
        for (int i = from; i < to; i++) {
            user.sendMessageFromUI(peer, peer + "-" + i);
        }
    }

    private static long messages(String peer) {
        return server.count("MESSAGE sip:" + peer + "@");
    }

    private static long invites(String peer) {
        return server.count("INVITE sip:" + peer + "@");
    }

    private static Leg leg(String peer) {
        return server.legs.stream().filter(l -> l.target.equals(peer)).findFirst().orElse(null);
    }

    /** 送 6 則並等共用 session 可用 */
    private static Leg open(String peer) throws Throwable {
        send(peer, 0, 6);
        server.waitFor("open " + peer, () -> user.usesSharedSds(false, peer));
        return leg(peer);
    }

    /** 每則訊息到 server 幾次（SIP 與 MSRP 合計） */
    private static Map<String, Integer> arrivals(String peer) {
        Map<String, Integer> n = new HashMap<>();
        for (String r : server.sip) {
            if (r.startsWith("MESSAGE sip:" + peer + "@")) n.merge(FakeSdsServer.messageId(r), 1, Integer::sum);
        }
        for (Leg l : server.legs) {
            if (l.target.equals(peer)) for (String f : l.frames) n.merge(FakeSdsServer.messageId(f), 1, Integer::sum);
        }
        return n;
    }

    @Test
    void sixthMessageStillUsesSipThenEverythingSharesOneSession() throws Throwable {
        send("alice", 0, 5);
        server.waitFor("5 messages", () -> messages("alice") == 5);
        Thread.sleep(200);
        assertEquals(0, invites("alice"));

        send("alice", 5, 6);
        server.waitFor("open", () -> user.usesSharedSds(false, "alice"));
        assertEquals(6, messages("alice"));
        send("alice", 6, 10);
        user.sendMessageFromUI("alice", "\u4e2d\u6587\u8a0a\u606f");
        Leg leg = leg("alice");
        server.waitFor("frames", () -> leg.frames.size() == 5);
        assertEquals(1, invites("alice"));
        assertEquals(6, messages("alice"));
        assertEquals(0, leg.early);

        String invite = leg.invite;
        String conversation = ConversationIdUtil.forOneToOne("tester", "alice");
        int resource = invite.indexOf("resource-lists+xml"), info = invite.indexOf("mcdata-info+xml");
        int signalling = invite.indexOf("application/vnd.3gpp.mcdata-signalling"), sdp = invite.indexOf("application/sdp\r\n\r\nv=0");
        assertTrue(resource > 0 && resource < info && info < signalling && signalling < sdp, invite);
        assertTrue(invite.contains("<conversationID>" + conversation + "</conversationID>"), invite);
        assertTrue(invite.contains("<sendermcdatauserID>tester@127.0.0.1</sendermcdatauserID>"), invite);
        String offer = invite.substring(sdp);
        assertTrue(offer.contains("a=sendrecv\r\n") && offer.contains("a=setup:active\r\n")
                && offer.contains("a=x-mcdata-shared:1\r\n") && !offer.contains("m="), offer);
        String selfPath = FakeSdsServer.header(offer.replace("a=path:", "a=path: "), "a=path");
        assertTrue(selfPath.matches("msrp://127\\.0\\.0\\.2:" + leg.socket.getPort() + "/\\w+;tcp"), selfPath);

        String f = leg.frames.get(4);
        String body = f.substring(f.indexOf("\r\n\r\n") + 4, f.lastIndexOf("\r\n-------"));
        int n = body.getBytes(StandardCharsets.UTF_8).length;
        assertEquals("1-" + n + "/" + n, FakeSdsServer.header(f, "Byte-Range"));
        assertEquals("multipart/mixed;boundary=boundary1", FakeSdsServer.header(f, "Content-Type"));
        assertEquals(selfPath, FakeSdsServer.header(f, "From-Path"));
        assertTrue(FakeSdsServer.header(f, "To-Path").endsWith("/srv" + leg.socket.getLocalPort() + ";tcp"), f);
        assertEquals(FakeSdsServer.messageId(f).replace("-", ""), FakeSdsServer.header(f, "Message-ID"));
        assertTrue(body.contains("\u4e2d\u6587\u8a0a\u606f") && body.contains(conversation), body);
        assertTrue(body.indexOf("mcdata-signalling") < body.indexOf("mcdata-payload") && !body.contains("mcdata-info"), body);
        // 與 SIP MESSAGE 的 signalling / payload 是相同的產生方式
        String sip = server.sip.stream().filter(r -> r.startsWith("MESSAGE sip:alice@")).findFirst().get();
        assertEquals(skeleton(sip.substring(sip.indexOf("--boundary1\r\nContent-Type: application/vnd.3gpp.mcdata-signalling"))), skeleton(body));
    }

    private static String skeleton(String xml) {
        return xml.replaceAll(">[^<]+<", "><").trim();
    }

    @Test
    void receivingCountsAndDuplicatesAreIgnoredAcrossSipAndMsrp() throws Throwable {
        int before = received();
        for (int i = 0; i < 3; i++) server.message(UUID.randomUUID().toString(), "dave", false, "dave", "in" + i);
        server.waitFor("received", () -> received() == before + 3);
        send("dave", 0, 3);
        server.waitFor("open", () -> user.usesSharedSds(false, "dave"));
        Leg leg = leg("dave");

        String id = UUID.randomUUID().toString();
        for (int i = 0; i < 2; i++) leg.send(id, "dave", false, "dave", "\u4f60\u597d");
        server.message(id, "dave", false, "dave", "\u4f60\u597d");
        String other = UUID.randomUUID().toString();
        server.message(other, "dave", false, "dave", "sip while msrp is open");
        leg.send(other, "dave", false, "dave", "sip while msrp is open");
        server.waitFor("responses", () -> leg.responses.size() == 3);
        for (String r : leg.responses) {
            assertTrue(r.contains(" 200 OK"), r);
            assertEquals("msrp://server/y;tcp", FakeSdsServer.header(r, "To-Path"));
            assertEquals("msrp://client/x;tcp", FakeSdsServer.header(r, "From-Path"));
        }
        server.waitFor("two new messages", () -> received() == before + 5);
        Thread.sleep(200);
        assertEquals(before + 5, received());
    }

    private static int received() {
        return user.receivedSdsCount();
    }

    @Test
    void serverInviteIsAcceptedAndUsedInBothDirections() throws Throwable {
        Leg leg = server.invite("erin", false);
        server.waitFor("200", () -> server.replied(leg.callId, "INVITE", 200));
        String ok = server.sip.stream().filter(r -> r.startsWith("SIP/2.0 200") && r.contains(leg.callId)).findFirst().get();
        assertTrue(ok.contains("a=sendrecv") && ok.contains("a=x-mcdata-shared:1") && ok.contains("a=path:msrp://127.0.0.2:"), ok);
        assertFalse(user.usesSharedSds(false, "erin"));      // ACK 之前不可送
        user.sendMessageFromUI("erin", "before ack");
        server.waitFor("sip", () -> messages("erin") == 1);
        server.ackInvite(leg);
        server.waitFor("open", () -> user.usesSharedSds(false, "erin"));
        send("erin", 0, 8);
        server.waitFor("frames", () -> leg.frames.size() == 8);
        assertEquals(0, invites("erin"));

        Leg second = server.invite("erin", false);           // 已有連線
        server.waitFor("491", () -> server.replied(second.callId, "INVITE", 491));
    }

    /** 根節點兩種拼字（既有格式 mcdatasognalling、IWF 送出的 mcdatasignalling）由 SIP MESSAGE、INVITE、MSRP 收到都能用 */
    @Test
    void bothSignallingRootSpellingsAreAccepted() throws Throwable {
        try {
            for (String root : new String[] {"mcdatasognalling", "mcdatasignalling"}) {
                FakeSdsServer.signallingRoot = root;
                String peer = "root" + root.charAt(7);
                int before = received();
                server.message(UUID.randomUUID().toString(), peer, false, peer, "by sip");
                server.waitFor("SIP MESSAGE " + root, () -> received() == before + 1);
                Leg leg = server.invite(peer, false);
                server.waitFor("INVITE " + root, () -> server.replied(leg.callId, "INVITE", 200));
                server.ackInvite(leg);
                server.waitFor("open " + root, () -> user.usesSharedSds(false, peer));
                String id = UUID.randomUUID().toString();
                leg.send(id, peer, false, peer, "by msrp");
                leg.send(id, peer, false, peer, "by msrp");      // 重複：messageID 有解析到才濾得掉
                server.waitFor("MSRP " + root, () -> leg.responses.size() == 2 && received() == before + 2);

                String body = FakeSdsServer.part("application/vnd.3gpp.mcdata-signalling", FakeSdsServer.signalling(id, peer)) + "--boundary1--";
                assertTrue(body.contains("<" + root + ">"), body);
                assertEquals("c", new mcdataservice.McdataMultipartParser(body).getConversationId());
                assertEquals(peer + "@127.0.0.1", new mcdataservice.McdataMultipartParser(body).getSenderid());
                assertEquals("c", new org.nycu.mc.iwf.xml_generator.try_parser().string_try_mcdata_signalling_conversationid(body));
            }
        } finally {
            FakeSdsServer.signallingRoot = "mcdatasignalling";
        }
        String sent = new org.nycu.mc.iwf.xml_generator.try_mcdatasignalling_factory()
                .string_try_mcdatasignalling_factory("Normal", "tester@127.0.0.1", "c", "m");
        assertTrue(sent.contains("<mcdatasignalling ") && sent.endsWith("</mcdatasignalling>"), sent);
    }

    @Test
    void groupConversationUsesGroupIdWithDomain() throws Throwable {
        for (int i = 0; i < 6; i++) user.receiveMessage("g" + i, true, "group1@127.0.0.1", "radio");
        server.waitFor("open", () -> user.usesSharedSds(true, "group1"));
        user.receiveMessage("over msrp", true, "group1@127.0.0.1", "radio");
        Leg leg = leg("group1");
        server.waitFor("frame", () -> leg.frames.size() == 1);
        String id = ConversationIdUtil.forGroup("group1@127.0.0.1");
        assertTrue(leg.invite.contains(id) && leg.invite.contains("group-sds") && !leg.invite.contains("resource-lists"), leg.invite);
        assertTrue(leg.frames.get(0).contains(id), leg.frames.get(0));
        assertTrue(server.sip.stream().filter(r -> r.startsWith("MESSAGE sip:group1@")).allMatch(r -> r.contains(id)));
    }

    /** 壓測畫面的兩個按鈕（UI Message、Invite MSRP）選群組時都要送成群組 */
    @Test
    void groupChosenInTheUiIsSentAsGroup() throws Throwable {
        String id = ConversationIdUtil.forGroup("group2@127.0.0.1");
        user.sendMessage("group2", "to group", true);
        user.sendInviteMSRP("group2", 70, "to group", "group", "group2");
        server.waitFor("both", () -> messages("group2") == 1 && invites("group2") == 1);
        for (String method : new String[] {"MESSAGE", "INVITE"}) {
            String r = server.sip.stream().filter(x -> x.startsWith(method + " sip:group2@")).findFirst().get();
            assertTrue(r.contains("<request-type>group-sds</request-type>"), r);
            assertTrue(r.contains("<mcdataURI>group2@127.0.0.1</mcdataURI>") && r.contains(id), r);
            assertFalse(r.contains("one-to-one") || r.contains("resource-lists"), r);
        }

        user.sendMessage("wendy", "to one", false);
        server.waitFor("one", () -> messages("wendy") == 1);
        String one = server.sip.stream().filter(x -> x.startsWith("MESSAGE sip:wendy@")).findFirst().get();
        assertTrue(one.contains("one-to-one-sds") && one.contains("resource-lists"), one);
    }

    @Test
    void glareOwnInviteWins() throws Throwable {
        server.behaviour.put("gina", FakeSdsServer.HOLD);
        send("gina", 0, 6);
        server.waitFor("invite", () -> invites("gina") == 1);
        Leg own = leg("gina");
        Leg theirs = server.invite("gina", false);
        Thread.sleep(300);
        assertFalse(server.replied(theirs.callId, "INVITE", 200) || server.replied(theirs.callId, "INVITE", 491));
        server.answer(own, FakeSdsServer.SHARED);
        server.waitFor("491", () -> server.replied(theirs.callId, "INVITE", 491));
        server.waitFor("open", () -> user.usesSharedSds(false, "gina"));
        send("gina", 6, 8);
        server.waitFor("frames", () -> own.frames.size() == 2);
    }

    @Test
    void glareOwnInviteFailsSoTheServerInviteIsUsed() throws Throwable {
        server.behaviour.put("hank", FakeSdsServer.HOLD);
        send("hank", 0, 6);
        server.waitFor("invite", () -> invites("hank") == 1);
        Leg own = leg("hank");
        Leg theirs = server.invite("hank", false);
        Thread.sleep(200);
        server.answer(own, 491);
        server.waitFor("accepted", () -> server.replied(theirs.callId, "INVITE", 200));
        server.ackInvite(theirs);
        server.waitFor("open", () -> user.usesSharedSds(false, "hank"));
        send("hank", 6, 8);
        server.waitFor("frames", () -> theirs.frames.size() == 2);
    }

    @Test
    void cancelledInviteGets487() throws Throwable {
        server.behaviour.put("ivan", FakeSdsServer.HOLD);
        send("ivan", 0, 6);
        server.waitFor("invite", () -> invites("ivan") == 1);
        Leg theirs = server.invite("ivan", false);
        Thread.sleep(200);
        server.cancel(theirs);
        server.waitFor("200 to CANCEL and 487", () -> server.replied(theirs.callId, "CANCEL", 200)
                && server.replied(theirs.callId, "INVITE", 487));
        server.answer(leg("ivan"), FakeSdsServer.SHARED);     // 自己的邀請不受影響
        server.waitFor("open", () -> user.usesSharedSds(false, "ivan"));
    }

    @Test
    void rejectedOrUnansweredInviteStaysOnSipWithoutRetrying() throws Throwable {
        server.behaviour.put("jack", 403);
        server.behaviour.put("kate", FakeSdsServer.HOLD);
        send("jack", 0, 12);
        send("kate", 0, 12);
        server.waitFor("all by SIP", () -> messages("jack") == 12 && messages("kate") == 12);
        String kate = leg("kate").callId;
        server.waitFor("CANCEL after no answer", () -> server.sip.stream()
                .anyMatch(r -> r.startsWith("CANCEL ") && r.contains(kate)));
        send("jack", 12, 20);
        send("kate", 12, 20);
        server.waitFor("still by SIP", () -> messages("jack") == 20 && messages("kate") == 20);
        assertEquals(1, invites("jack"));
        assertEquals(1, invites("kate"));
        // 太晚才來的 200：回 ACK 後 BYE，不留下 session
        server.answer(leg("kate"), FakeSdsServer.SHARED);
        server.waitFor("BYE", () -> server.sip.stream().anyMatch(r -> r.startsWith("BYE ") && r.contains(kate)));
        assertFalse(user.usesSharedSds(false, "kate"));
    }

    @Test
    void oldServerUsesOneWaySessionAndWeSendBye() throws Throwable {
        server.behaviour.put("liam", FakeSdsServer.OLD);
        Leg leg = open("liam");
        send("liam", 6, 9);
        server.waitFor("frames", () -> leg.frames.size() == 3);
        assertTrue(leg.frames.get(0).contains("Content-Type: text/plain\r\n\r\nliam-6\r\n"), leg.frames.get(0));
        server.waitFor("BYE from us", () -> server.sip.stream().anyMatch(r -> r.startsWith("BYE ") && r.contains(leg.callId)));
        assertFalse(user.usesSharedSds(false, "liam"));
        server.waitFor("socket closed", () -> leg.closed);
    }

    @Test
    void byeReturnsToSipAndCountsAgain() throws Throwable {
        Leg leg = open("mona");
        server.bye(leg, null);
        server.waitFor("200 to BYE", () -> server.replied(leg.callId, "BYE", 200));
        server.waitFor("closed", () -> leg.closed);
        send("mona", 6, 11);
        server.waitFor("5 by SIP", () -> messages("mona") == 11);
        Thread.sleep(200);
        assertEquals(1, invites("mona"));
        send("mona", 11, 12);
        server.waitFor("second session", () -> invites("mona") == 2 && user.usesSharedSds(false, "mona"));

        Leg again = server.legs.stream().filter(l -> l.target.equals("mona") && l != leg).findFirst().get();
        server.bye(again, "SIP;cause=503;text=\"overload\"");
        server.waitFor("closed", () -> again.closed);
        send("mona", 12, 22);
        server.waitFor("by SIP", () -> messages("mona") == 22);
        Thread.sleep(200);
        assertEquals(2, invites("mona"));                    // 帶 Reason：10 秒內不再切換
    }

    @Test
    void unconfirmedMessagesAreResentBySipWithTheSameId() throws Throwable {
        for (String how : new String[] {"nora", "oscar", "paul"}) {
            Leg leg = open(how);
            leg.silent = true;
            send(how, 6, 9);
            server.waitFor("frames", () -> leg.frames.size() == 3);
            if (how.equals("nora")) {
                server.bye(leg, null);                       // BYE 與傳送同時
            } else if (how.equals("oscar")) {
                leg.socket.close();                          // 斷線
            }                                                // paul：一直沒有 200
            server.waitFor(how + " resent", () -> messages(how) == 9);
            Set<String> bySip = new HashSet<>();
            server.sip.stream().filter(r -> r.startsWith("MESSAGE sip:" + how + "@")).forEach(r -> bySip.add(FakeSdsServer.messageId(r)));
            for (String f : leg.frames) assertTrue(bySip.contains(FakeSdsServer.messageId(f)), f);
            assertFalse(user.usesSharedSds(false, how));
            assertEquals(9, arrivals(how).size());
        }
    }

    @Test
    void refusedMessageGoesBySipAndUnknownSessionIsClosed() throws Throwable {
        Leg leg = open("quinn");
        leg.status = 413;
        send("quinn", 6, 7);
        server.waitFor("resent", () -> messages("quinn") == 7);
        assertTrue(user.usesSharedSds(false, "quinn"));
        leg.status = 200;
        send("quinn", 7, 8);
        server.waitFor("frames", () -> leg.frames.size() == 2);
        user.sendMessageFromUI("quinn", new String(new char[70000]).replace('\0', 'x'));   // 超過 server 的 max-size
        server.waitFor("large by SIP", () -> messages("quinn") == 8);
        leg.status = 481;
        send("quinn", 8, 9);
        server.waitFor("resent", () -> messages("quinn") == 9);
        server.waitFor("closed", () -> leg.closed && !user.usesSharedSds(false, "quinn"));
    }

    @Test
    void threeConversationsAreIndependent() throws Throwable {
        List<Leg> legs = new ArrayList<>();
        for (String p : new String[] {"rita", "sam", "tina"}) legs.add(open(p));
        server.bye(legs.get(0), null);
        server.waitFor("first closed", () -> legs.get(0).closed);
        send("rita", 6, 8);
        send("sam", 6, 8);
        send("tina", 6, 8);
        server.waitFor("each by its own way", () -> messages("rita") == 8 && legs.get(1).frames.size() == 2
                && legs.get(2).frames.size() == 2);
        assertTrue(legs.get(1).frames.stream().allMatch(f -> f.contains("sam-")));
        assertTrue(legs.get(2).frames.stream().allMatch(f -> f.contains("tina-")));
    }

    @Test
    void twoHundredMessagesArriveExactlyOnce() throws Throwable {
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            int from = t * 50;
            Thread th = new Thread(() -> {
                try {
                    send("uma", from, from + 50);
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            });
            threads.add(th);
            th.start();
        }
        int before = received();
        server.waitFor("open", () -> user.usesSharedSds(false, "uma"));
        Leg leg = leg("uma");
        for (int i = 0; i < 100; i++) leg.send(UUID.randomUUID().toString(), "uma", false, "uma", "in" + i);   // 同時反向傳送
        for (Thread th : threads) th.join();
        server.waitFor("200 messages", () -> arrivals("uma").size() == 200);
        Thread.sleep(300);
        assertTrue(arrivals("uma").values().stream().allMatch(n -> n == 1), () -> "early=" + leg.early + " sip=" + messages("uma") + " msrp=" + leg.frames.size() + " " + arrivals("uma").values());
        assertEquals(1, invites("uma"));
        // ACK 可能比另一條 TCP 上的 SEND 晚被 server 處理，那幾則會收到 403 後改走 SIP，仍然不漏不重
        server.waitFor("100 received", () -> received() == before + 100 && leg.responses.size() == 100);
    }

    /** 同一個本機 IP 的第二個使用者拿不到 5060：登入要明確失敗，且不影響第一個使用者 */
    @Test
    void secondUserOnTheSameAddressFailsToLogIn() throws Throwable {
        UserSession second = new UserSession(new ClientConfig("second", "x", "127.0.0.2", "127.0.0.1", "127.0.0.1", "e"), null);
        second.login();
        assertEquals(MCDataClient.RegState.FAILED, second.getRegState());
        send("vera", 0, 1);
        server.waitFor("first user still works", () -> messages("vera") == 1);
    }
}
