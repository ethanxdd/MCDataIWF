package org.nycu.mc.iwf.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class StunRequestInfoTest {

    /** STUN 回應沒有位址時：回報失敗，不留下執行緒，socket 的逾時要還原 */
    @Test
    void failedRequestsLeaveNothingBehind() throws Exception {
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket server = new DatagramSocket(0, lo); DatagramSocket socket = new DatagramSocket(0, lo)) {
            Thread t = new Thread(() -> {
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(new byte[500], 500);
                        server.receive(p);
                        byte[] r = new byte[20];   // Binding Success，沒有任何屬性
                        System.arraycopy(p.getData(), 0, r, 0, 20);
                        r[0] = 1; r[1] = 1; r[2] = 0; r[3] = 0;
                        server.send(new DatagramPacket(r, r.length, p.getSocketAddress()));
                    }
                } catch (IOException e) {
                    // 測試結束
                }
            });
            t.setDaemon(true);
            t.start();
            int baseline = 0;
            for (int i = 0; i < 4; i++) {
                StunRequestInfo stun = new StunRequestInfo(socket, "127.0.0.1:" + server.getLocalPort());
                stun.establish();
                assertFalse(stun.isEstablishmentSuccess());
                assertEquals(0, socket.getSoTimeout());
                Thread.sleep(300);
                int live = Thread.getAllStackTraces().size();
                if (i == 0) {
                    baseline = live;
                }
                assertTrue(live <= baseline, "threads " + baseline + " -> " + live + " " + Thread.getAllStackTraces().keySet());
            }
        }
    }
}
