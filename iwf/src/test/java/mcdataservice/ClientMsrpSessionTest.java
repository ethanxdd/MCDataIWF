package mcdataservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Semaphore;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.nycu.mc.iwf.main.FdHttpTransfer;
import org.nycu.mc.iwf.main.TransferLog;

/** 用本機的假 MSRP server 測收送；不連外部 server。 */
@Timeout(30)
class ClientMsrpSessionTest {

    private static final String MESSAGE_ID = "3f0c1f4e-6b0e-4a3c-9f64-0a1b2c3d4e5f";
    private ServerSocket server;

    @BeforeAll
    static void logToTemp() throws IOException {
        System.setProperty("iwf.logDir", Files.createTempDirectory("iwf-log").toString());
    }

    @BeforeEach
    void open() throws IOException {
        server = new ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"));
    }

    @AfterEach
    void close() throws IOException {
        server.close();
    }

    private ClientMsrpSession session(boolean sending, String type) {
        Semaphore slot = new Semaphore(0);
        ClientMsrpSession s = new ClientMsrpSession(sending, type, "127.0.0.1", "me", "peer", MESSAGE_ID, "call-1", slot, null);
        s.setServerSdp("msrp://127.0.0.1:" + server.getLocalPort() + "/srv123;tcp", true);
        return s;
    }

    /** 讀一個 frame（到結尾行為止），回傳全文 */
    private static String readFrame(BufferedReader in) throws IOException {
        String first = in.readLine();
        if (first == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(first).append('\n');
        String end = "-------" + first.split(" ")[1];
        String line;
        while ((line = in.readLine()) != null) {
            sb.append(line).append('\n');
            if (line.startsWith(end)) {
                return sb.toString();
            }
        }
        return null;
    }

    private static BufferedReader reader(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    }

    /** 送一則文字，server 回指定的狀態 */
    private String sendText(String status, ClientMsrpSession s) throws Exception {
        s.setPendingText("hello");
        s.connect();
        s.sendPending();
        try (Socket c = server.accept()) {
            String frame = readFrame(reader(c));
            String tx = frame.split(" ")[1];
            c.getOutputStream().write(("MSRP " + tx + " " + status + "\r\nTo-Path: x\r\nFrom-Path: y\r\n-------" + tx + "$\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            s.awaitResult();
            return frame;
        }
    }

    @Test
    void textUsesServerPathAndSignallingMessageId() throws Exception {
        ClientMsrpSession s = session(true, TransferLog.SDS_MEDIA);
        String frame = sendText("200 OK", s);
        assertTrue(frame.contains("To-Path: msrp://127.0.0.1:" + server.getLocalPort() + "/srv123;tcp\n"), frame);
        assertTrue(frame.contains("Message-ID: " + MESSAGE_ID + "\n"), frame);
        assertTrue(s.awaitResult().ok());
    }

    @Test
    void non200IsReportedAsFailure() throws Exception {
        ClientMsrpSession s = session(true, TransferLog.SDS_MEDIA);
        sendText("481 No session", s);
        FdHttpTransfer.Result r = s.awaitResult();
        assertFalse(r.ok());
        assertEquals("msrp_481", r.error);
    }

    /** server 在同一條連線送多則 SDS：每一則都要回 200 並通知，不可只收第一則 */
    @Test
    void receivesSeveralSdsOnOneConnection() throws Exception {
        ClientMsrpSession s = session(false, TransferLog.SDS_MEDIA);
        java.util.List<String> ids = new java.util.concurrent.CopyOnWriteArrayList<>();
        s.setOnMessage(ids::add);
        s.connect();
        try (Socket c = server.accept()) {
            BufferedReader in = reader(c);
            for (int i = 1; i <= 3; i++) {
                c.getOutputStream().write(("MSRP tx" + i + " SEND\r\nTo-Path: " + s.getSelfPath()
                        + "\r\nFrom-Path: msrp://127.0.0.1:1/srv;tcp\r\nMessage-ID: m" + i
                        + "\r\nByte-Range: 1-5/5\r\nContent-Type: text/plain\r\n\r\nhello\r\n-------tx" + i + "$\r\n")
                        .getBytes(StandardCharsets.UTF_8));
                assertTrue(readFrame(in).startsWith("MSRP tx" + i + " 200"));
            }
        }
        assertEquals(java.util.Arrays.asList("m1", "m2", "m3"), ids);
    }
}
