package org.nycu.mc.iwf.Session;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class MeaninglessSenderTest {

    /** 網路暫時不通時不可停掉：server 超過 90 秒沒收到封包會把我們移出通話 */
    @Test
    void keepsSendingAfterATemporaryFailure() throws Exception {
        AtomicInteger tries = new AtomicInteger();
        CountDownLatch sent = new CountDownLatch(2);
        try (DatagramSocket socket = new DatagramSocket() {
            @Override
            public void send(DatagramPacket p) throws IOException {
                if (tries.incrementAndGet() <= 2) {
                    throw new IOException("Network is unreachable");
                }
                sent.countDown();
            }
        }) {
            MeaninglessSender sender = new MeaninglessSender(socket, "127.0.0.1", 9);
            sender.setTimePeriod(20);
            sender.start();
            assertTrue(sent.await(5, TimeUnit.SECONDS));
            sender.stop();
        }
    }
}
