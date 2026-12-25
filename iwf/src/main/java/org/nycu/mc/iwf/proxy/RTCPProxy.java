package org.nycu.mc.iwf.proxy;

import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;

import org.nycu.mc.iwf.RTCP.RTCPSender;
import org.nycu.mc.iwf.Session.MediaSipSession;
import org.nycu.mc.iwf.Session.PermissionState;
import org.nycu.mc.iwf.network.StunRequestInfo;


/**
 * 一通通話的 RTCP socket 與收訊執行緒，建立時以 STUN 取得對外位址。
 * sendRequest / sendRelease 是舊的發言權傳送方式，現在使用 {@link FloorControl}。
 */
public class RTCPProxy {
    private int port;
    private String pIp;
    private int pPort;
    private RTCPThread rtcpThread;
    private DatagramSocket rtcpSocket;

    RTCPProxy(String localIp, int Port2, String stunServer) throws SocketException {
        this.initialize(localIp, Port2, stunServer);
    }

    public void initialize(String localIp, int Port2, String stunServer) throws SocketException {
        this.port = Port2 + 1;
        this.pIp = null;
        this.pPort = 0;
        System.out.println("[socket]"+localIp+", "+this.port);
        InetSocketAddress address = new InetSocketAddress(localIp, this.port);
        this.rtcpSocket = new DatagramSocket(null);
        try {
            this.rtcpSocket.bind(address);
        } catch (SocketException e) {
            this.rtcpSocket.close();
            throw e;
        }
        StunRequestInfo stunRequestInfo = new StunRequestInfo(this.rtcpSocket, stunServer);
        stunRequestInfo.establish();
        if (stunRequestInfo.isEstablishmentSuccess()) {
            this.pIp = stunRequestInfo.getResponseHost();
            this.pPort = stunRequestInfo.getResponsePort();
        }
        this.rtcpThread = new RTCPThread(this.rtcpSocket);

//        System.out.println("[initialize]thread"+ this.rtcpThread );
        this.rtcpThread.setName("RTCPThread");
        this.rtcpThread.start();
    }

    public void start() {
    	
        this.rtcpThread.start();
        // run() 是接收迴圈，要在自己的執行緒跑；原本直接呼叫會一直佔住 SIP 收訊執行緒
        Thread t = new Thread(this.rtcpThread::run, "RTCPReceiver");
        t.setDaemon(true);
        t.start();
        System.out.println("[]rtcpproxy]"+pPort);
    }

    public DatagramSocket getRTCPSocket() {
        return this.rtcpSocket;
    }

    public String getRTCPProxyIp() {
        return this.rtcpSocket.getLocalAddress().getHostAddress();
    }

    public int getRTCPProxyPort() {
        return this.rtcpSocket.getLocalPort();
    }

    public String getPublicAddr() {
        if (this.pIp != null) {
            return this.pIp;
        }
        return this.rtcpSocket.getLocalAddress().getHostAddress();
    }

    public int getPublicPort() {
        if (this.pPort != 0) {
            return this.pPort;
        }
        return this.rtcpSocket.getLocalPort();
    }

    public RTCPThread getRTCPThread() {
//    	System.out.println("[getRTCPThread]");
        return this.rtcpThread;
    }

    public void closeProxy() {
        if (this.rtcpThread != null) {
            this.rtcpThread.stopThread();
            this.rtcpThread.clearsocket();
        }
        this.rtcpSocket = null;
        this.rtcpThread = null;
    }

    public void sendRequest(MediaSipSession mediaSipSession, int priority) {
        String peerIp = mediaSipSession.getPeerInfo().getPeerRtcpIp();
        int peerPort = mediaSipSession.getPeerInfo().getPeerRtcpPort();
        PermissionState permissionState = MediaSipSession.getPermissionState();
        RTCPSender sender = new RTCPSender(peerIp, peerPort, this.rtcpSocket, 0, permissionState);
        sender.setName("RTCP Sender send Request");
        sender.setTBPriority(priority);
        sender.start();
    }

    public void sendRelease(MediaSipSession mediaSipSession, int lastSeq) {
        String peerIP = mediaSipSession.getPeerInfo().getPeerRtcpIp();
        int peerPort = mediaSipSession.getPeerInfo().getPeerRtcpPort();
        PermissionState permissionState = MediaSipSession.getPermissionState();
        RTCPSender sender = new RTCPSender(peerIP, peerPort, this.rtcpSocket, 4, permissionState);
        sender.setLastSeq(lastSeq);
        sender.setName("RTCP Sender send Release");
        sender.start();
    }

    public void sendRtcpQueueRequest(MediaSipSession mediaSipSession) {
        String peerIP = mediaSipSession.getPeerInfo().getPeerRtcpIp();
        int peerPort = mediaSipSession.getPeerInfo().getPeerRtcpPort();
        PermissionState permissionState = MediaSipSession.getPermissionState();
        RTCPSender sender = new RTCPSender(peerIP, peerPort, this.rtcpSocket, 8, permissionState);
        sender.setName("RTCP Sender send Queue Request");
        sender.start();
    }
}

