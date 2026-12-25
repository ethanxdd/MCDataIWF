package org.nycu.mc.iwf.main;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 下載續傳：只連本機的假 server，依序回傳指定的回應後關閉連線。 */
@Timeout(20)
class FdHttpTransferTest {

    private static File saveDir;

    /** DL_SAVE_DIR 在類別載入時讀取，要先設定 */
    @BeforeAll
    static void saveToTemp() throws IOException {
        saveDir = Files.createTempDirectory("iwf-dl").toFile();
        saveDir.deleteOnExit();
        System.setProperty("iwf.fd.dl.saveDir", saveDir.getPath());
    }

    private ServerSocket server;
    private final List<String> ranges = Collections.synchronizedList(new ArrayList<>());
    private byte[] content;

    @BeforeEach
    void open() throws IOException {
        server = new ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"));
        content = new byte[1000];
        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) (i % 251);
        }
        for (File f : saveDir.listFiles()) {
            f.delete();
        }
    }

    @AfterEach
    void close() throws IOException {
        server.close();
    }

    private static final class Reply {
        final String head;
        final byte[] body;

        Reply(String head, byte[] body) {
            this.head = head;
            this.body = body;
        }
    }

    private Reply full(int sent) {
        return new Reply("HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n", Arrays.copyOf(content, sent));
    }

    private Reply part(int from, String contentRange) {
        return new Reply("HTTP/1.1 206 Partial Content\r\nContent-Length: " + (1000 - from) + "\r\n"
                + (contentRange == null ? "" : "Content-Range: " + contentRange + "\r\n"),
                Arrays.copyOfRange(content, from, 1000));
    }

    private FdHttpTransfer.Result download(Reply... replies) {
        Thread t = new Thread(() -> {
            for (Reply r : replies) {
                try (Socket s = server.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
                    String range = "";
                    String line;
                    while ((line = in.readLine()) != null && !line.isEmpty()) {
                        if (line.startsWith("Range:")) {
                            range = line.substring(6).trim();
                        }
                    }
                    ranges.add(range);
                    OutputStream out = s.getOutputStream();
                    out.write((r.head + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(r.body);
                    out.flush();
                } catch (IOException e) {
                    return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
        return FdHttpTransfer.download("http://127.0.0.1:" + server.getLocalPort() + "/download?file=a.bin", "a.bin");
    }

    private void assertSaved() throws IOException {
        File[] files = saveDir.listFiles();
        assertEquals(1, files.length);
        assertArrayEquals(content, Files.readAllBytes(files[0].toPath()));
    }

    @Test
    void resumesWith206() throws IOException {
        FdHttpTransfer.Result r = download(full(400), part(400, "bytes 400-999/1000"));
        assertTrue(r.ok(), r.error);
        assertEquals(1000, r.bytes);
        assertEquals(Arrays.asList("", "bytes=400-"), ranges);
        assertSaved();
    }

    @Test
    void serverIgnoringRangeRestartsFromZero() throws IOException {
        FdHttpTransfer.Result r = download(full(400), full(1000));
        assertTrue(r.ok(), r.error);
        assertEquals(1000, r.bytes);
        assertSaved();
    }

    @Test
    void wrongContentRangeIsNotAppended() throws IOException {
        FdHttpTransfer.Result r = download(full(400), part(300, "bytes 300-999/1000"), full(1000));
        assertTrue(r.ok(), r.error);
        assertEquals(1000, r.bytes);
        assertSaved();
    }

    @Test
    void changedTotalSizeRestarts() throws IOException {
        FdHttpTransfer.Result r = download(full(400), part(400, "bytes 400-999/2000"), full(1000));
        assertTrue(r.ok(), r.error);
        assertSaved();
    }

    @Test
    void unexpected2xxIsFailure() {
        FdHttpTransfer.Result r = download(new Reply("HTTP/1.1 206 Partial Content\r\nContent-Length: 10\r\n", new byte[10]));
        assertFalse(r.ok());
    }

    @Test
    void failedDownloadLeavesNoPartialFile() {
        FdHttpTransfer.Result r = download(full(400),
                new Reply("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n", new byte[0]));
        assertFalse(r.ok());
        assertEquals(404, r.code);
        assertEquals(0, saveDir.listFiles().length);
    }

    @Test
    void sameNameDoesNotOverwriteEarlierDownload() throws IOException {
        assertTrue(download(full(1000)).ok());
        byte[] first = content;
        content = new byte[1000];
        assertTrue(download(full(1000)).ok());
        assertEquals(2, saveDir.listFiles().length);
        assertArrayEquals(first, Files.readAllBytes(new File(saveDir, "a.bin").toPath()));
    }

    /** 409（同名不同內容）、413（超過大小）：視為失敗並保留狀態碼與原因，不會有下載網址可以通知對方 */
    @Test
    void refusedUploadIsReportedAsFailure() {
        for (int code : new int[] {409, 413}) {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    java.io.InputStream in = s.getInputStream();
                    StringBuilder b = new StringBuilder();
                    int c;
                    while (!b.toString().endsWith("--\r\n") && (c = in.read()) != -1) {
                        b.append((char) c);
                    }
                    String body = "{\"error\":\"refused\"}";
                    s.getOutputStream().write(("HTTP/1.1 " + code + " No\r\nConnection: close\r\nContent-Length: " + body.length()
                            + "\r\n\r\n" + body).getBytes(StandardCharsets.US_ASCII));
                } catch (IOException e) {
                    return;
                }
            });
            t.setDaemon(true);
            t.start();
            FdHttpTransfer.Result r = FdHttpTransfer.upload("http://127.0.0.1:" + server.getLocalPort() + "/upload", "127.0.0.1",
                    FdHttpTransfer.Source.synthetic(1000), "a.bin", false, "u@h", "g@h", false);
            assertFalse(r.ok());
            assertEquals(code, r.code);
            assertEquals("refused", r.error);
            assertEquals(null, r.serverUrl);
        }
    }
}
