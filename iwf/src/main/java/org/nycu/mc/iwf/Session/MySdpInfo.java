package org.nycu.mc.iwf.Session;


/** 從 server SDP 取出的媒體位址、port，以及是否支援身分封包（a=x-mcptt-symmetric:1）。 */
public class MySdpInfo {
    private String ip;
    private int port;
    private int rtcpPort;
    private String rtcpIp;
    private String mediaType;
    private boolean symmetric;

    /** session level 有 a=x-mcptt-symmetric:1：server 依封包的來源位址回送 */
    public boolean isSymmetric() {
        return this.symmetric;
    }

    public void setSymmetric(boolean symmetric) {
        this.symmetric = symmetric;
    }

    public String getIp() {
        return this.ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public int getPort() {
        return this.port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public int getRtcpPort() {
        return this.rtcpPort;
    }

    public void setRtcpPort(int rtcpPort) {
        this.rtcpPort = rtcpPort;
    }

    /** a=rtcp 指定的 IP；沒有指定時與 RTP 相同 */
    public String getRtcpIp() {
        return this.rtcpIp != null ? this.rtcpIp : this.ip;
    }

    public void setRtcpIp(String rtcpIp) {
        this.rtcpIp = rtcpIp;
    }

    public String getMediaType() {
        return this.mediaType;
    }

    public void setMediaType(String mediaType) {
        this.mediaType = mediaType;
    }
}

