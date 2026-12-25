package org.nycu.mc.iwf.main;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.SocketException;
import java.text.ParseException;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
//import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

import javax.sip.InvalidArgumentException;
import javax.sip.SipException;
import javax.sip.header.CallIdHeader;

import org.nycu.mc.iwf.Session.MediaSipSession;
import org.nycu.mc.iwf.main.config.ClientConfig;
import org.nycu.mc.iwf.radio.WebSocketRouter;
import org.nycu.mc.iwf.ui.UserUI;

import gov.nist.javax.sip.message.SIPRequest;
import mcdataservice.ClientMsrpSession;
import mcdataservice.SdsConversation;
import mcdataservice.SdsOutgoing;
import mcdataservice.SdsRoutingManager;
import mcdataservice.SdsSessionManager;
import mcdataservice.mcdataSessionMode;

/**
 * 一個 IWF 使用者的中心，連接無線電事件（WebSocketRouter）、SIP（{@link MCDataClient}）與操作畫面。
 * 負責 SDS 走 SIP 或共用 MSRP session 的選擇，以及無線電發話與發言權的配合。
 * <p>無線電的 SOV、語音、EOV 在每個使用者自己的 LmrIn 執行緒依序處理；
 * 收到 Granted 之前語音只暫存，不送出。
 */
public class UserSession {
    private ClientConfig config;
    private MCDataClient client;
    private volatile UserUI ui; // 不主動建立
    private String deviceid;
    
    /** 從發出群組通話邀請起，最多等多久接通；超過就放棄這段 LMR 語音 */
    static final long LMR_SETUP_WAIT_MS = Long.getLong("iwf.lmr.setupWaitMs", 20000L);

    private final Object setupLock = new Object();
    private volatile long setupStartedAt = 0L;         // 最近一次開始建立通話的時間

    /** 無線電端這一段發話：等發言權 → 可以送 → 結束；REFUSED = 沒拿到或被收回，剩下的語音不送 */
    private enum Talk { NONE, WAITING, GRANTED, REFUSED }
    private volatile Talk talk = Talk.NONE;
    private volatile long talkStartedAt = 0L;

    /** LMR 的 SOV → 語音 → EOV 依序在這裡處理，不佔用所有裝置共用的 WebSocket 收訊執行緒 */
    private final ExecutorService lmrExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "LmrIn");
        t.setDaemon(true);
        return t;
    });

    private volatile String Groupcallnowname = "";
    private ConcurrentLinkedQueue<String> voiceBuffer = new ConcurrentLinkedQueue<>();
    
    private static final Object LOG_LOCK = new Object();
    private static final String FD_LOG_PATH = "fd_http_log.txt";
    private static final String FD_LOG2_PATH = "fd_httpend_log.txt";
    
    /** 依每個對話各自的收送則數，決定何時從 SIP 切換到 MSRP */
    private final SdsRoutingManager routingManager = new SdsRoutingManager();
    /** 每個對話一條雙向共用的 MSRP session */
    private final SdsSessionManager sdsSessions;

    public UserSession(ClientConfig config, WebSocketRouter router) throws SocketException {
        this.config = config;
        this.client = new MCDataClient(config, router, this);
        this.sdsSessions = client.createSdsSessions(routingManager);
        this.deviceid = config.getDeviceId();
        // 建構子不再啟動任何 thread；由 UserSessionManager 建立後呼叫 login()
    }

    // ================= Login / Logout =================

    /** 登入（送 REGISTER，成功後自動開始 presence）。可在登出後再次呼叫。 */
    public void login() {
        client.login(120);
    }

    /**
     * 登出：先向 server 查詢目前已 aff 的群組並逐一 de-aff，
     * 再停止續約、presence closed、REGISTER expires=0。會阻塞，請在背景執行緒呼叫。
     */
    public void logout() {
        List<String> groups = java.util.Collections.emptyList();
        if (client.isRegistered()) {
            try {
                List<String> g = client.getAffiliatedGroup(getDisplayName(), getServerIp());
                if (g != null) {
                    groups = g;
                }
            } catch (Throwable t) {
                System.out.println("[logout] cannot get affiliated groups, skip de-aff: " + t);
            }
        }
        client.logout(groups);
    }

    public MCDataClient.RegState getRegState() {
        return client.getRegState();
    }

    public boolean isRegistered() {
        return client.isRegistered();
    }

    /**
     * 【回呼】登入狀態改變（SIP / 排程執行緒呼叫）。
     * 回到 IDLE（登出完成）時清除 SDS 的流量統計。
     */
    public void onRegStateChanged(MCDataClient.RegState state, String reason) {
        System.out.println("[" + config.getDisplayName() + "] RegState -> " + state + (reason != null ? " (" + reason + ")" : ""));
        if (state == MCDataClient.RegState.IDLE) {
            routingManager.clear();
        }
        UserUI u = this.ui;
        if (u != null) {
            u.onRegStateChanged(state, reason);
        }
    }

    // UIManager 呼叫後設定 UI
    public void setUI(UserUI ui) {
        this.ui = ui;
    }

    public void sendText(String text) {
//        client.sendText(text);
    }
    
    public void onVoiceIncoming(String groupname, String voiceData) {
        lmrExecutor.execute(() -> {
            if (Groupcallnowname.isEmpty() || (talk != Talk.WAITING && talk != Talk.GRANTED)) {
                return;   // 通話已結束或沒有發言權，等下一次 SOV
            }
            // 語音先塞進 buffer（每個 user session 各自一份）
            voiceBuffer.add(voiceData);

            // 若已取得發言權 → 可以立即 flush
            if (talk == Talk.GRANTED) {
                flushBufferedVoice();
            }
        });
    }

    /** 只在 LmrIn 執行緒呼叫；送到一半失去發言權就停止。 */
    private void flushBufferedVoice() {
        String data;
        while (talk == Talk.GRANTED && (data = voiceBuffer.poll()) != null) {
            try {
                client.groupcallvoice(Groupcallnowname, data);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // ================= 群組通話的結果（由 MCDataClient 呼叫） =================

    private boolean isCurrent(String groupname) {
        return groupname.equalsIgnoreCase(Groupcallnowname);
    }

    /** @return true = 無線電端正在等這個群組的發言權 */
    boolean wantsFloor(String groupname) {
        return isCurrent(groupname) && talk == Talk.WAITING;
    }

    /** 通話接通。無線電端正在發話才要求發言權；只是接聽時不佔用。 */
    void onCallConnected(String groupname) {
        synchronized (setupLock) {
            if (!isCurrent(groupname) || (talk != Talk.WAITING && talk != Talk.GRANTED)) {
                return;
            }
            talk = Talk.WAITING;
        }
        client.groupcallsov(groupname);
    }

    void onFloorGranted(String groupname) {
        synchronized (setupLock) {
            if (!wantsFloor(groupname)) {
                return;
            }
            talk = Talk.GRANTED;
            setupLock.notifyAll();
        }
        lmrExecutor.execute(this::flushBufferedVoice);
    }

    void onFloorLost(String groupname, String reason) {
        synchronized (setupLock) {
            if (!isCurrent(groupname) || (talk != Talk.WAITING && talk != Talk.GRANTED)) {
                return;
            }
            talk = Talk.REFUSED;
            setupLock.notifyAll();
        }
        System.err.println("[LMR] 沒有發言權（" + reason + "），這段語音不再送出：" + groupname);
    }

    /** 群組通話建立失敗、逾時或被拒絕；資源已釋放，下一次 SOV 會重新建立。 */
    void onCallFailed(String groupname, String reason) {
        System.err.println("[LMR] 群組通話沒有接通（" + reason + "）：" + groupname);
        onMediaSessionEnded(groupname);
    }

    /** server 的邀請在接通前被取消；若同時有我們自己發起的通話，不影響它。 */
    void onIncomingCallCancelled(String groupname) {
        if (!client.hasCall(groupname)) {
            onMediaSessionEnded(groupname);
        }
    }

    public void receiveMessage(String text, Boolean sendToGroup, String targetname, String LMRMCid) throws ParseException, InvalidArgumentException, SipException {//解析無線電端來的值 在選擇要值轄下一ˋㄨ
//        if (ui != null) {
//            ui.appendMessage(text);
//        }
        if (client.isLoggedOut()) {
            System.err.println("[SDS] " + getDisplayName() + " 已登出，無線電端的訊息未送出");
            return;
        }
        if (targetname == null) {
            System.err.println("[SDS] 無線電端的對象沒有對應的 MC ID（groupmap.txt），訊息未送出");
            return;
        }
        sendSds(targetname, text, sendToGroup, LMRMCid);
    }
    

    
//    public void requestfloor() throws Exception {//解析無線電端來的值 在選擇要值轄下一ˋㄨ
//
//    	client.FloorRequest();
//    }
    
    public void sendInvite(String groupName, String sipServer, int expires) throws Throwable {//解析無線電端來的值 在選擇要值轄下一ˋㄨ
    	beginSetup(groupName + "@" + sipServer);
    	replaceMediaSessions();
    	client.sendInvite2(groupName, sipServer, expires);
    }
    
    public void sendInviteMSRP(String groupName, int expires, String message, String type, String receiver)  throws Throwable {//解析無線電端來的值 在選擇要值轄下一ˋㄨ
    	client.sendInviteMSRP(groupName,  expires, message, type, receiver, mcdataSessionMode.MESSAGE);
    }
    
    public void printsessioncount() {
    	client.printsessioncount();
	}
    
    public void printsessioncountsignalling() {
    	client.printsessioncountsignalling();
	}

    public String getDisplayName() {
        return config.getDisplayName();
    }

//    public String getUserId() {
//        return config.getUserId();
//    }
    
    public String getServerIp() {
        return config.getServerIp();
    }

    public void close() {
        if (ui != null) ui.dispose();
    }

	public void groupcalleov(String groupname, String groupuri) throws Exception {
		System.out.println("[eov]"+groupname);
		if (groupname == null) {
			return;   // LMR 群組沒有對應，SOV 時已略過
		}
		lmrExecutor.execute(() -> {
			try {
				doGroupcalleov(groupname, groupuri);
			} catch (Exception e) {
				e.printStackTrace();
			}
		});
	}

	private void doGroupcalleov(String groupname, String groupuri) throws Exception {
		if (!groupname.equals(Groupcallnowname)) {
			return;   // 這個群組的通話已結束或已換到別的群組
		}
		Talk result;
		synchronized (setupLock) {
			// 正常情況由 Granted / Deny / 逾時通知叫醒；這裡的時限是最後保險
			long remain;
			while (talk == Talk.WAITING && (remain = talkStartedAt + LMR_SETUP_WAIT_MS - System.currentTimeMillis()) > 0) {
				setupLock.wait(remain);
			}
			result = talk;
			if (result != Talk.GRANTED) {
				talk = Talk.NONE;
			}
		}
		if (result == Talk.GRANTED) {
			flushBufferedVoice();
			talk = Talk.NONE;
			client.groupcalleov(groupname, groupuri);
		} else if (result == Talk.WAITING) {
			System.err.println("[LMR] 等不到發言權，放棄這段語音：" + groupname);
			if (client.hasActiveMediaSession(groupname)) {
				client.groupcalleov(groupname, groupuri);
			} else {
				client.abandonCall(groupname);
				onMediaSessionEnded(groupname);
			}
		}
		voiceBuffer.clear();
	}

	public void groupcallsov(String groupname) throws Exception {
		System.out.println("[sov]"+groupname);
		if (groupname == null || groupname.isEmpty()) {
			return;
		}
		lmrExecutor.execute(() -> {
			try {
				doGroupcallsov(groupname);
			} catch (Exception e) {
				e.printStackTrace();
			}
		});
	}

	private void doGroupcallsov(String groupname) throws Exception {
		if (client.isLoggedOut()) {
			System.err.println("[LMR] " + getDisplayName() + " 已登出，略過無線電端的呼叫：" + groupname);
			return;
		}
		voiceBuffer.clear();
		synchronized (setupLock) {
			talkStartedAt = System.currentTimeMillis();
			talk = Talk.WAITING;
		}
		if (groupname.equals(Groupcallnowname)) {
			if (client.hasActiveMediaSession(groupname)) {
				client.groupcallsov(groupname);   // 還沒接通完成時不會送，接通後由 onCallConnected 要求
				return;
			}
			if (System.currentTimeMillis() - setupStartedAt < LMR_SETUP_WAIT_MS) {
				return;   // 上一次的邀請還在建立中
			}
			// 沒有可用的通話（沒接通過）：往下重新建立
		}
		beginSetup(groupname);
		replaceMediaSessions();
		client.groupcallsovnobutton(groupname.split("@")[0]);
	}

	private void beginSetup(String groupname) {
		synchronized (setupLock) {
			Groupcallnowname = groupname;
			setupStartedAt = System.currentTimeMillis();
		}
	}

	/** 【回呼】這個群組的通話已結束；下一次 SOV 會重新建立。 */
	public void onMediaSessionEnded(String groupname) {
		synchronized (setupLock) {
			if (isCurrent(groupname)) {
				endTalk();
			}
		}
	}

	/** 呼叫時持有 setupLock */
	private void endTalk() {
		Groupcallnowname = "";
		talk = Talk.NONE;
		setupLock.notifyAll();
	}

	public List<String> getAllGroupDisplayName(String string) throws Throwable {
		return client.getAllGroupDisplayName(string);
		
	}

	/** server 目前認定已 affiliation 的群組 ID；查詢失敗會丟例外。 */
	public List<String> getAffiliatedGroup(String string, String string2) throws Throwable {
		return client.getAffiliatedGroup(string, string2);
	}

	/** 名下有群組文件的群組 ID（XCAP directory.xml），不是 affiliation 狀態。 */
	public List<String> getDirectoryGroupIds(String username, String serverIp) throws Throwable {
		return client.getDirectoryGroupIds(username, serverIp);
	}
	
	 public HashMap<String, String> getGroupdictionary() {
	        return client.getGroupdictionary();
	    }

	public void releasesession() {
		synchronized (setupLock) {
			endTalk();
		}
		closeAllMediaSessions();
	}

	private boolean closeAllMediaSessions() {
		boolean any = false;
		for (MediaSipSession sessionsip : client.mediaSipSessionMap.values()) {
			client.closeSession(sessionsip);
			any = true;
		}
		return any;
	}

	/** 建立下一通之前結束原本的通話；有結束的話稍等，讓 server 先處理完 BYE。 */
	private void replaceMediaSessions() {
		if (closeAllMediaSessions()) {
			try {
				Thread.sleep(800);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}
	
	public void onIncomingSipRequest(
			SIPRequest request,
	        Consumer<IncomingRequestDecision> callback) {

	    if (ui != null) {
	        ui.showIncomingRequestDialog(request, callback);
	    } else {
	        // 沒 UI，預設拒絕或自動處理
	        callback.accept(IncomingRequestDecision.REJECT);
	    }
	}


	/** 即將接聽 server 對這個群組的邀請：同群組直接接手，不同群組先結束原本的通話。 */
	public void changenowgroupname(String groupName) {
		if (isCurrent(groupName)) {
			return;
		}
		synchronized (setupLock) {
			talk = Talk.NONE;   // 無線電端原本在別的群組發話：已換群組
			setupLock.notifyAll();
		}
		beginSetup(groupName);
		replaceMediaSessions();
	}
	
	/** 一律走 SIP MESSAGE。isGroup 為 true 時 targetId 是群組 ID，送出 group-sds；否則是對方帳號，送出 one-to-one-sds。 */
	public void sendMessage(String targetId, String messageContent, boolean isGroup) throws Throwable {
		long pressTime = System.currentTimeMillis(); // UI 按下送出的時間
		String messageId = UUID.randomUUID().toString();
		routingManager.record(client.conversation(isGroup, targetId).id, messageId);
		String[] ids = client.sendMESSAGEWithIds(targetId, messageContent, isGroup, "", messageContent, messageId);
		logSdsSend(pressTime, ids[0], ids[1]);
	}
	
	/** true = sendMessageFromUI 一律走 SIP MESSAGE，不自動升級為 MSRP（壓測 SIP 用）。 */
	private volatile boolean forceSignalling = false;
	
	public void setForceSignalling(boolean force) {
		this.forceSignalling = force;
	}
	
	public boolean isForceSignalling() {
		return forceSignalling;
	}
	
	public void sendMessageFromUI(String targetId, String messageContent) throws Throwable {
		if (forceSignalling) {
			sendMessage(targetId, messageContent, false);
			return;
		}
		logFDBegin("");
		sendSds(targetId, messageContent, false, messageContent);
    }

    /**
     * 送一則 SDS：這個對話有共用的 MSRP session 就用它，否則走 SIP MESSAGE。
     * 3 秒內收送合計滿 6 則時在背景建立 session，達到門檻的這一則仍走 SIP。
     * MSRP 沒有送成功時，用同一個 messageID 改走 SIP。不會阻塞等待 MSRP。
     */
    public void sendSds(String target, String text, boolean isGroup, String lmrMcid)
            throws ParseException, InvalidArgumentException, SipException {
        String messageId = UUID.randomUUID().toString();
        SdsConversation conversation = client.conversation(isGroup, target);
        boolean switchNow = routingManager.record(conversation.id, messageId);
        if (!forceSignalling && sdsSessions.send(conversation.id, new SdsOutgoing(messageId, text,
                () -> client.sdsMsrpBody(conversation, text, messageId), reason -> {
                    try {
                        client.sendMESSAGEWithIds(target, text, isGroup, conversation.id, lmrMcid, messageId);
                    } catch (Exception e) {
                        System.err.println("[SDS] MSRP 失敗（" + reason + "），改走 SIP 也失敗: " + e);
                    }
                }))) {
            return;
        }
        client.sendMESSAGEWithIds(target, text, isGroup, conversation.id, lmrMcid, messageId);
        if (switchNow && !forceSignalling) {
            sdsSessions.open(conversation.id, isGroup, conversation.target);
        }
    }

    /**
     * 【回呼】收到一則 SDS（SIP 或 MSRP），重複的 messageID 已經濾掉。
     * 目前沒有把 MC 端文字轉到無線電的功能；之後要接上時，sentByIwf 為 true 的是我們自己從無線電轉進來的，不可再轉回去。
     */
    void onSdsReceived(SdsConversation conversation, String messageId, boolean sentByIwf) {
        boolean switchNow = routingManager.record(conversation.id, messageId);
        if (switchNow && !forceSignalling && conversation.target != null) {
            sdsSessions.open(conversation.id, conversation.group, conversation.target);
        }
    }

    /** 收到的 SDS 則數，重複的不計 */
    int receivedSdsCount() {
        return client.receivedSdsCount();
    }

    /** 這個對話目前是否使用共用的 MSRP session */
    boolean usesSharedSds(boolean isGroup, String target) {
        return sdsSessions.isOpen(client.conversation(isGroup, target).id);
    }

    /** 送出 affiliation PUBLISH。groupId 不含 "@server"（PIDF 內會自動補上）。 */
    public void aff(String groupId) throws ParseException, InvalidArgumentException, SipException, IOException {
    	requireRegistered();
    	client.sendPUBLISH(groupId, true);
	}

    /**
     * 送出 de-affiliation PUBLISH。
     * 原本呼叫 client.publishsenderclose()，那會停掉 presence 並把 isRegister 設成 false，
     * 之後的 PUBLISH 200 OK 會觸發 sendRegister(0)，等於把使用者登出，所以改回真正的 de-aff。
     */
    public void deaff(String groupId) throws ParseException, InvalidArgumentException, SipException, IOException {
    	requireRegistered();
    	client.sendPUBLISH(groupId, false);
	}

    private void requireRegistered() {
        if (!client.isRegistered()) {
            throw new IllegalStateException("Not logged in (" + client.getRegState() + ")");
        }
    }

    /**
     * 【回呼】收到 affiliation / de-affiliation 結果（NOTIFY）時由 MCDataClient 呼叫。
     * 在 SIP 執行緒上執行，不可做阻塞操作；UI 端會自行切回 EDT。
     */
    public void onAffResult(boolean isAffiliation, String groupName, String status, String text, boolean isWarning) {
        UserUI u = this.ui;
        if (u != null) {
            u.onAffResult(isAffiliation, groupName, status, text, isWarning);
        } else {
            System.out.println("[AffResult] " + text);
        }
    }
    
    
	public void sendFDHTTP(File targetFile, String serverfileurl, String receiver, String groupname, String type) throws ParseException, InvalidArgumentException, SipException, IOException {
		logFDBegin(targetFile);
		client.sendFDHTTP(targetFile, serverfileurl, receiver, groupname, type);
	}

	
	/**
	 * FD HTTP 壓測：上傳一次（串流），成功後依 notify 決定是否送 SIP MESSAGE。
	 * log（fd_http_log）：
	 *   BEGIN,開始時間,檔名                     （格式同 sendFDHTTP）
	 *   UPEND,結果,結束時間,檔名,耗時ms,bytes,server檔名
	 *     結果 = HTTP status；-1 連線/IO 例外；-2 上傳成功但 SIP 通知失敗；-3 回 200 但沒有 name/url 或 size 不符
	 *     server檔名 = 回應的 files[0].name，和接收端 END 行的檔名相同，用來對應
	 */
	public FdHttpTransfer.Result sendFDHTTPStress(FdHttpTransfer.Source src, String uploadName, String serverfileurl,
			String receiver, String groupname, String type, boolean notify, boolean keepAlive) {
		long begin = System.currentTimeMillis();
		AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), "BEGIN," + begin + "," + uploadName + "\n");
		FdHttpTransfer.Result r = client.sendFDHTTPStress(src, uploadName, serverfileurl, receiver, groupname, type, notify, keepAlive);
		AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), "UPEND," + r.code + "," + (begin + r.elapsedMs) + "," + uploadName
				+ "," + r.elapsedMs + "," + r.bytes + "," + (r.serverName == null ? "" : r.serverName) + "\n");
		return r;
	}

	public void sendFDmediaplane(File targetFile, String serverfileurl, String receiver, String groupname, String type) {
		client.sendFDmediaplane(targetFile, serverfileurl, receiver, groupname, type);
	}

	/** FD media plane 壓測：送一筆並等結果。log 在 events.csv。 */
	public FdHttpTransfer.Result sendFDmediaStress(String fileName, long size, String receiver, String groupname, String type) {
		return client.sendFDmediaStress(fileName, size, receiver, groupname, type);
	}
	
	private void logFDBegin(File file) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "BEGIN," + nowNano +","+file.getName()+ "\n";
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDBegin2(String messageid) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "BEGIN2," + messageid +"," + nowNano +"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	/** SDS 送出：200okBEGIN,時間,Call-ID */
	public void logSdsSend(long time, String callId) {
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), "200okBEGIN," + time + "," + callId + "\n");
	}
	
	/** SDS 送出：200okBEGIN,時間,Call-ID,messageID（messageID 用來對應接收端） */
	public void logSdsSend(long time, String callId, String messageId) {
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), "200okBEGIN," + time + "," + callId + "," + messageId + "\n");
	}
	
	/** SDS 收到 200/202 或收到 MESSAGE：END,標記,時間,Call-ID */
	public void logFDEnd2(String messageid, String callId) {
	    long nowNano = System.currentTimeMillis();
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG2_PATH), "END," + messageid + "," + nowNano + "," + callId + "\n");
	}
	
	/** SDS 收到 MESSAGE：END,標記,時間,Call-ID,messageID（Call-ID 被 server 換過，用 messageID 對應送出端） */
	public void logFDEnd2(String messageid, String callId, String sdsMessageId) {
	    long nowNano = System.currentTimeMillis();
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG2_PATH), "END," + messageid + "," + nowNano + "," + callId + "," + sdsMessageId + "\n");
	}
	
	/** 同上，但時間由呼叫端傳入（在背景執行緒寫 log 時，時間仍是收到訊息的當下） */
	public void logFDEnd2At(String messageid, long time, String callId, String sdsMessageId) {
	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG2_PATH), "END," + messageid + "," + time + "," + callId + "," + sdsMessageId + "\n");
	}
	
	public void logFDEnd2(String messageid) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END,"+messageid+","+nowNano+"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG2_PATH), line);
	}
	
	public void logFDBegin(String sessionid) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "BEGIN3," + sessionid +"," + nowNano +"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDBegin() {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "200okBEGIN," + nowNano +"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDend() {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "200okend," + nowNano +"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDEnd(String message) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END,"+message+","+nowNano+"\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDEnd(String clientname, long fileSize) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END,"+clientname+"," + nowNano + ","+fileSize+ "\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDEnd(String clientname, long fileSize, String sessionid) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END,"+clientname+"," + nowNano + ","+fileSize+","+sessionid+ "\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDEnd(String clientname, String filename) {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END,"+clientname+"," + nowNano + ","+filename+ "\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
	
	public void logFDEnd() {
//	    long nowNano = System.nanoTime();
	    long nowNano = System.currentTimeMillis();
	    String line = "END," + nowNano + "\n";

	    AsyncLineLogger.write(ExperimentLog.path(FD_LOG_PATH), line);
	}
}
