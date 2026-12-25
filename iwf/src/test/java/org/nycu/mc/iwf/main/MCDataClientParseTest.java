package org.nycu.mc.iwf.main;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.nycu.mc.iwf.Session.MySdpInfo;

class MCDataClientParseTest {

    private static final String SDP = "v=0\r\no=- 1 1 IN IP4 10.0.0.1\r\ns=-\r\nc=IN IP4 10.0.0.1\r\nt=0 0\r\n"
            + "m=audio 4000 RTP/AVP 0\r\na=rtpmap:0 PCMU/8000\r\n";

    @Test
    void rtcpAddressMayDifferFromRtp() throws Exception {
        MySdpInfo i = MCDataClient.getSDPInfo(SDP + "a=rtcp:4001 IN IP4 10.0.0.2\r\n");
        assertEquals("10.0.0.1", i.getIp());
        assertEquals("10.0.0.2", i.getRtcpIp());
        assertEquals(4001, i.getRtcpPort());
        assertEquals("10.0.0.1", MCDataClient.getSDPInfo(SDP + "a=rtcp:4001\r\n").getRtcpIp());
    }
}
