package org.nycu.mc.iwf.proxy;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * server SDP 有 a=x-mcptt-symmetric:1 時，從 RTP 與 RTCP socket 送出的身分封包：
 * server 由封包的來源位址得知我們實際的 IP 與 port。
 */
public final class SymmetricIdentity {

    private static final long[] START_MS = {0, 200, 400, 600, 800, 2000, 4000, 8000};
    private static final long PERIOD_MS = 20000;

    private final List<ScheduledFuture<?>> tasks = new ArrayList<>();

    /** 88 CC、總長度（byte 數）、SSRC、"MCPT"、06、User ID 長度、User ID，補 0 到 4 的倍數 */
    public static byte[] packet(int ssrc, String userUri) {
        byte[] id = userUri.getBytes(StandardCharsets.UTF_8);
        if (id.length > 255) {
            throw new IllegalArgumentException("User ID too long");
        }
        int length = (14 + id.length + 3) / 4 * 4;
        ByteBuffer b = ByteBuffer.allocate(length);
        b.put((byte) 0x88).put((byte) 0xCC).putShort((short) length).putInt(ssrc);
        b.put("MCPT".getBytes(StandardCharsets.US_ASCII)).put((byte) 6).put((byte) id.length).put(id);
        return b.array();
    }

    public SymmetricIdentity(ScheduledExecutorService timers, byte[] packet, DatagramSocket rtp, InetSocketAddress rtpServer,
            DatagramSocket rtcp, InetSocketAddress rtcpServer) {
        Runnable send = () -> {
            send(rtp, packet, rtpServer);
            send(rtcp, packet, rtcpServer);
        };
        for (long ms : START_MS) {
            tasks.add(timers.schedule(send, ms, TimeUnit.MILLISECONDS));
        }
        tasks.add(timers.scheduleAtFixedRate(send, START_MS[START_MS.length - 1] + PERIOD_MS, PERIOD_MS, TimeUnit.MILLISECONDS));
    }

    public void stop() {
        for (ScheduledFuture<?> t : tasks) {
            t.cancel(false);
        }
    }

    private static void send(DatagramSocket socket, byte[] packet, InetSocketAddress server) {
        try {
            socket.send(new DatagramPacket(packet, packet.length, server));
        } catch (IOException e) {
            if (!socket.isClosed()) {
                System.err.println("[MCPTT] send identity failed: " + e);
            }
        }
    }
}
