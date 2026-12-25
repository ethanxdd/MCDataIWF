package org.nycu.mc.iwf.Session;

import java.net.DatagramSocket;
import java.net.SocketException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;

import javax.sip.Dialog;
import javax.sip.Transaction;

import org.nycu.mc.iwf.main.MCDataClient;
import org.nycu.mc.iwf.proxy.FloorControl;
import org.nycu.mc.iwf.proxy.Proxy;
import org.nycu.mc.iwf.proxy.SymmetricIdentity;

import gov.nist.javax.sip.address.SipUri;
import gov.nist.javax.sip.stack.SIPClientTransactionImpl;
import org.nycu.mc.iwf.redirect.handler;

/**
 * 一通群組通話的全部狀態：Call-ID、SDP、RTP / RTCP socket、發言權與計時器。
 * 由 {@code MCDataClient} 建立與釋放；建立資源與釋放以本物件為鎖，結束後不可再使用。
 */
public class MediaSipSession {
    private static String TAG = "MediaSipSession";
    private static String sipTarget;
    private String callId;
    private String myTag;
    private String callIdIp;
    private boolean isActive;
    private boolean isfirstTalk;
    private static PermissionState permissionState;
    private Dialog dialog;
    private MediaSessionState mediaSessionState;
    private Transaction inviteTransacation;
    private boolean isEmergency;
    private Map<String, String> userActiveMap;
    private PeerInfo peerInfo;
    private MeaninglessSender rtcpMeaninglesSender;
    private boolean isConnect = false;
    private boolean isGroup;
	private Proxy proxy;
	private int rtpport;
	private int rtcpport;
	private int rtpPport;
	private int rtcpPport;
	private handler handler;
	/** 所有通話共用的計時：發言權重送、身分封包、接通逾時 */
	public static final ScheduledThreadPoolExecutor TIMERS = new ScheduledThreadPoolExecutor(2, r -> {
		Thread t = new Thread(r, "mcptt-timer");
		t.setDaemon(true);
		return t;
	});
	static {
		TIMERS.setRemoveOnCancelPolicy(true);
	}
	private volatile boolean ended;
	private boolean connectNotified;
	private String answerSdp;
	private volatile FloorControl floor;
	private SymmetricIdentity identity;
	private ScheduledFuture<?> setupTimer;

    public MediaSipSession(String callId, String tag, Dialog dialog, String sipTarget, SipUri peerSipUri, boolean isGroup) throws SocketException {
        this.callId = callId;
        this.myTag = tag;
        this.dialog = dialog;
        MediaSipSession.sipTarget = sipTarget;
        this.isGroup = isGroup;
        this.createSipSession(peerSipUri);
    }

    private void createSipSession(SipUri peerSipUri) {
        this.isfirstTalk = true;
        this.isActive = false;
        permissionState = new PermissionState(this);
        this.userActiveMap = new HashMap<String, String>();
        this.mediaSessionState = new MediaSessionState(this);
        this.peerInfo = new PeerInfo(peerSipUri);
    }

    /** 我們回給 server 的 SDP，re-INVITE 時原樣再回一次 */
    public String getAnswerSdp() {
        return this.answerSdp;
    }

    public void setAnswerSdp(String answerSdp) {
        this.answerSdp = answerSdp;
    }

    /** 通話已結束，不可再建立媒體資源 */
    public boolean isEnded() {
        return this.ended;
    }

    public synchronized void setSetupTimer(ScheduledFuture<?> timer) {
        this.setupTimer = timer;
        if (this.ended) {
            timer.cancel(false);
        }
    }

    public FloorControl getFloor() {
        return this.floor;
    }

    public void setFloor(FloorControl floor) {
        this.floor = floor;
    }

    public void setIdentity(SymmetricIdentity identity) {
        this.identity = identity;
    }

    /** @return true = 這次是接通的第一次通知；server 重送的 Connect 不再處理 */
    public synchronized boolean markConnected() {
        if (this.ended || this.connectNotified) {
            return false;
        }
        this.connectNotified = true;
        return true;
    }

    public synchronized void clearConnected() {
        this.connectNotified = false;
    }

    public synchronized boolean isConnectNotified() {
        return this.connectNotified;
    }

    /** 停掉這通話的計時工作與發言權 */
    public synchronized void end() {
        this.ended = true;
        if (this.setupTimer != null) {
            this.setupTimer.cancel(false);
        }
        if (this.floor != null) {
            this.floor.close();
        }
        if (this.identity != null) {
            this.identity.stop();
        }
    }

    public Dialog getDialog() {
        return this.dialog;
    }

    public void setDialog(Dialog dialog) {
        this.dialog = dialog;
    }

    public String getCallId() {
        return callId;
    }

    public String getMyTag() {
        return this.myTag;
    }

    public String getCallIdIp() {
        return this.callIdIp;
    }

    public boolean isfirstTalk() {
        return this.isfirstTalk;
    }

    public void setIsfirstTalk(boolean isfirstTalk) {
        this.isfirstTalk = isfirstTalk;
    }

    public boolean isActive() {
        return this.isActive;
    }

    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
        if (isActive) {
//            SipClient sipClient = SipClient.getInstance();
//            if (sipClient != null) {
//                this.subscribeGroup(sipClient);
//            }
            if (this.rtcpMeaninglesSender == null) {
            	System.out.println("[setIsActive]-rtcp");
                DatagramSocket socket = proxy.getRTCPSocket();
                this.rtcpMeaninglesSender = new MeaninglessSender(socket, this.peerInfo.getPeerRtcpIp(), this.peerInfo.getPeerRtcpPort());
                this.rtcpMeaninglesSender.setTag("setIsActive: true  Meaningless send");
                this.rtcpMeaninglesSender.printInfo();
            }
            this.rtcpMeaninglesSender.start();
        } else if (this.rtcpMeaninglesSender != null) {
            this.rtcpMeaninglesSender.stop();
        }
        if (!this.isGroup) {
            this.isConnect = isActive;
        }
    }

    private void subscribeGroup(final MCDataClient sipClient) {
        Runnable runnable = new Runnable(){

            @Override
            public void run() {
//                sipClient.sendConferenceSubscribe(sipTarget);
                Thread.currentThread().interrupt();
            }
        };
        Thread thread = new Thread(runnable);
        thread.setName("subscribeGroup");
        thread.start();
    }

    public MeaninglessSender getMeaningSender() {
        return this.rtcpMeaninglesSender;
    }

    public static PermissionState getPermissionState() {
        return permissionState;
    }

    public static String getSipTarget() {
        return sipTarget;
    }

    public MediaSessionState getMediaSessionState() {
        return this.mediaSessionState;
    }

    public Transaction getInviteTransacation() {
        return this.inviteTransacation;
    }

    public void setInviteTransacation(Transaction inviteTransacation) {
        this.inviteTransacation = inviteTransacation;
    }

    public boolean isUAC() {
        return this.inviteTransacation instanceof SIPClientTransactionImpl;
    }

    public boolean isEmergency() {
        return this.isEmergency;
    }

    public void setIsEmergency(boolean isEmergency) {
        this.isEmergency = isEmergency;
    }

    public Map<String, String> getUserActiveMap() {
        return this.userActiveMap;
    }

    public void setUserActiveMap(Map<String, String> userActiveMap) {
        this.userActiveMap = userActiveMap;
    }

    public PeerInfo getPeerInfo() {
        return this.peerInfo;
    }

    public boolean isConnect() {
        return this.isConnect;
    }

    public void setIsConnect(boolean isConnect) {
        this.isConnect = isConnect;
    }

    public boolean isGroup() {
        return this.isGroup;
    }

    public void setIsGroup(boolean isGroup) {
        this.isGroup = isGroup;
    }

	public Proxy getproxy() {
		return proxy;
	}

	public void setproxy(Proxy proxy) {
		this.proxy = proxy;
		
	}

	public void setrtpport(int rtpport) {
		this.rtpport = rtpport;
	}

	public void setrtcpport(int rtcpport) { 
		this.rtcpport = rtcpport;
	}

	public void setrtpPport(int rtpPport) {
		this.rtpPport = rtpPport;
	}

	public void setrtcpPport(int rtcpPport) {
		this.rtcpPport = rtcpPport;
	}

	public int getRtpPort() {
		return rtpport;
	}

	public int getprtpPport() {
		return rtpPport;
	}

	public int getprtcpPport() {
		return rtcpPport;
	}
}

