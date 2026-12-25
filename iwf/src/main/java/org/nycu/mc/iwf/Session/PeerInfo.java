package org.nycu.mc.iwf.Session;


import gov.nist.javax.sip.address.SipUri;

/** 一通通話的對端（server）資訊：SIP URI、tag、RTP / RTCP 位址。 */
public class PeerInfo {
    private int peerRtpPort;
    private int peerRtcpPort;
    private String peerIp;
    private String peerUserName;
    private String peerSipDomain;
    private String peerTag;
    private SipUri peerSipUri;
    private int peerSipPort;
    private String groupuri;
    private MySdpInfo mySdpInfo;

    public PeerInfo(SipUri sipUri) {
        SipUri sipUriClone = (SipUri)sipUri.clone();
        sipUriClone.clearUriParms();
        this.peerSipUri = sipUriClone;
    }

    public int getPeerRtpPort() {
        return this.peerRtpPort;
    }

    public void setPeerRtpPort(int peerRtpPort) {
        this.peerRtpPort = peerRtpPort;
    }

    public int getPeerRtcpPort() {
        return this.peerRtcpPort;
    }

    public void setPeerRtcpPort(int peerRtcpPort) {
        this.peerRtcpPort = peerRtcpPort;
    }

    public String getPeerIp() {
        return this.peerIp;
    }

    public void setPeerIp(String peerIp) {
        this.peerIp = peerIp;
    }

    public String getPeerUserName() {
        return this.peerUserName;
    }

    public void setPeerUserName(String peerUserName) {
        this.peerUserName = peerUserName;
    }
    
    public String getPeergroupuri() {
        return this.groupuri;
    }

    public void setgroupuri(String groupuri) {
        this.groupuri = groupuri;
    }

    public String getPeerSipDomain() {
        return this.peerSipDomain;
    }

    public void setPeerSipDomain(String peerSipDomain) {
        this.peerSipDomain = peerSipDomain;
    }

    public String getPeerTag() {
        return this.peerTag;
    }

    public void setPeerTag(String peerTag) {
        this.peerTag = peerTag;
    }

    public SipUri getPeerSipUri() {
        return this.peerSipUri;
    }

    public void setPeerSipUri(SipUri peerSipUri) {
        peerSipUri.clearUriParms();
        this.peerSipUri = peerSipUri;
    }

    public int getPeerSipPort() {
        return this.peerSipPort;
    }

    public void setPeerSipPort(int peerSipPort) {
        this.peerSipPort = peerSipPort;
    }

    public void setSDPInfo(MySdpInfo sdpInfo) {
    	this.mySdpInfo = sdpInfo;
        this.peerIp = sdpInfo.getIp();
        this.peerRtpPort = sdpInfo.getPort();
        this.peerRtcpPort = sdpInfo.getRtcpPort();
        System.out.println("[peerinfo] server address"+this.peerIp+", "+this.peerRtpPort+", "+this.peerRtcpPort);
    }
    
    /** floor control（RTCP）要送到的 IP，可能與語音不同 */
    public String getPeerRtcpIp() {
        return this.mySdpInfo != null ? this.mySdpInfo.getRtcpIp() : this.peerIp;
    }

    public MySdpInfo getSDPInfo() {
    	return this.mySdpInfo;
    }
}

