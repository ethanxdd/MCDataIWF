package org.nycu.mc.iwf.radio;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.net.URL;
import java.net.URLEncoder;
import java.security.cert.X509Certificate;
import java.text.ParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.sip.InvalidArgumentException;
import javax.sip.SipException;

import org.json.JSONObject;
import org.nycu.mc.iwf.http.getGroupList;
import org.nycu.mc.iwf.main.GroupMappingManager;
import org.nycu.mc.iwf.main.UserSession;
import org.nycu.mc.iwf.ui.GroupMapping;

import mcdataservice.FailedMessageInfo;
import mcdataservice.FailedMessageLogger;


/**
 * 解析無線電 server 的事件（SOV、語音、EOV、文字），依 deviceId 分派給 {@code UserSession}；全部使用者共用一個。
 * 在 WebSocket 收訊執行緒呼叫，不可阻塞。
 * <p>也包含送往無線電的 sendSOV / sendVOICE / sendEOV / sendMessage2，但 MC 轉無線電目前暫停，沒有呼叫端。
 * remapUserId、mapUserId2 等對照寫死在程式裡；群組對照在 GroupMappingManager。
 */
public class WebSocketRouter {
    private WebSocketHandler handler;
    /** Radio Server 沒回應時最多等多久 */
    private static final int HTTP_CONNECT_TIMEOUT_MS = Integer.getInteger("iwf.radio.connectTimeoutMs", 3000);
    private static final int HTTP_READ_TIMEOUT_MS = Integer.getInteger("iwf.radio.readTimeoutMs", 5000);

    private Map<String, UserSession> sessionMap = new ConcurrentHashMap<>();
    /** SOV / EOV 的 HTTP 在這裡送，不佔用 RTCP 收訊執行緒；每個裝置一條，保持先後順序 */
    private final Map<String, ExecutorService> pttSenders = new ConcurrentHashMap<>();
    private String Radioserverip;
//    private String currentSovFrom = null;
    /** deviceId → 目前 LMR 發話對應的群組 URI；群組沒有對應時不放 */
    private final Map<Integer, String> currentSovTo = new ConcurrentHashMap<>();
    private final Map<String, String> groupNameToUri = new HashMap<>();
    private final Map<String, String> uriToGroupName = new HashMap<>();
    private  GroupMapping groupMapping;
//    private String DeviceId = null;
//    private BlockingQueue<String> messageQueue = new LinkedBlockingQueue<>();
    
    private static final Logger logger = Logger.getLogger(WebSocketRouter.class.getName());

    static {
        try {
            FileHandler fh = new FileHandler("IWFtoLMR.log", true);
            fh.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    return String.format(
                        "%1$tF %1$tT,%2$s%n",  // yyyy-MM-dd HH:mm:ss,callid
                        new java.util.Date(record.getMillis()),
                        record.getMessage()
                    );
                }
            });
            logger.addHandler(fh);
            logger.setUseParentHandlers(false); // 不要印到 console
        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    public WebSocketRouter(String radioserverip) throws Throwable {
        handler = new WebSocketHandler(this);
        Radioserverip = radioserverip;
//        startSenderThread(); // 啟動發送執行緒
//        groupMapping = GroupMapping.loadFromFile("groupconfig.json");
//        getGroupList grouplist = new getGroupList();
//        grouplist.getGroupList("140.113.110.221");
//        updateGroupUriMappingFromServer(grouplist);
//        System.out.println("[test]"+getLmrIdFromUri("2024_10_3_898260@140.113.110.221"));
//
//        System.out.println("[test]"+getLmrIdFromUri("2024_10_3_989299@140.113.110.221"));
//        System.out.println("[test]"+getLmrIdFromUri("2024_3_21_435882@140.113.110.221"));
//        System.out.println("[test]"+getUriFromLmrId("11"));
//
//        System.out.println("[test]"+getUriFromLmrId("22"));
//        System.out.println("[test]"+getUriFromLmrId("33"));
//        printGroupUriMappings();
    }

    public void connect(String url) {
        handler.connect(url);
    }

    /** 使用中（登入後、登出前）的裝置；全部登出時停止無線電連線與重連 */
    private final java.util.Set<String> activeDevices = new java.util.HashSet<>();

    public void userLoggedIn(String deviceId) {
        synchronized (activeDevices) {
            activeDevices.add(deviceId);
            handler.resume();
        }
    }

    public void userLoggedOut(String deviceId) {
        synchronized (activeDevices) {
            if (activeDevices.remove(deviceId) && activeDevices.isEmpty()) {
                System.out.println("[LMR] 所有使用者都已登出，停止無線電連線");
                handler.stop();
                onRadioDisconnected();
            }
        }
    }

    /**
     * 無線電連線中斷：這時收不到 EOV，正在發話的要替它結束，否則發言權會一直被佔住。
     * 這個協定沒有登入或訂閱訊息，重連後 server 直接開始送事件；裝置對應（sessionMap）保留不動。
     */
    void onRadioDisconnected() {
        for (Integer deviceId : currentSovTo.keySet()) {
            String groupUri = currentSovTo.remove(deviceId);
            UserSession session = sessionMap.get(Integer.toString(deviceId));
            if (groupUri != null && session != null) {
                try {
                    session.groupcalleov(groupUri, "");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    public void registerSession(String deviceId, UserSession session) {
    	System.out.println("[websocketrouter]register "+ deviceId);
        if (session != null) {
            sessionMap.put(deviceId, session);
        }
    }

    private void sendPtt(String deviceid, String name, java.util.function.Supplier<String> request) {
        pttSenders.computeIfAbsent(deviceid, id -> Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "RadioPtt-" + id);
            t.setDaemon(true);
            return t;
        })).execute(() -> {
            String result = request.get();
            if (result.startsWith("Request failed") || result.startsWith("Exception occurred")) {
                System.err.println("[LMR] " + name + " 失敗，deviceId=" + deviceid + "：" + result);
            }
        });
    }

    public void unregisterSession(String deviceId) {
        sessionMap.remove(deviceId);
    }
    

    public void sendMessage2(String userId, String type, String message, boolean test, String senderid, String deviceid, String callId) {
        // 你可以選擇在 message 中封裝 userId，例如 JSON 格式
//    	logToFile(callId);
    	System.out.println("[routersendMESSAGE]");
    	 System.out.println("userId: " + userId);
    	 System.out.println("type: " + type);
    	 System.out.println("message: " + message);
    	 System.out.println("group?: " + test);
    	 System.out.println("deviceid?: " + deviceid);
    	 System.out.println("senderid?: " + senderid);
    	 switch (type) {
	         case "sds":
////	        	 sendHttpsPostRequest(mapUserId2(userId, test), "api/radp/sendtext", message, test, sipUserName);
//	        	 sendHttpsPostRequest(userId, "api/radp/sendtext", message, test, sipUserName, senderid);
	        	 sendHttpsPostRequest(userId, "api/radp/sendtext", callId, test, deviceid, senderid);
	             break;
	             
	         default:
	             System.err.println("未知的 opcode: " );
	             break;
    	 }
    }
    
    public void sendSOV(String groupname, String deviceid) {
        // 你可以選擇在 message 中封裝 userId，例如 JSON 格式
    	if (groupname.startsWith("sip:")) {
    		groupname = groupname.substring(4);
    	}
    	 System.out.println("[sov]groupname: " + groupname);
//    	 GroupMappingManager.getInstance().getLmrIdByGroupUri(userId);
    	 String lmrId = GroupMappingManager.getInstance().getLmrIdByGroupUri(groupname);
    	 sendPtt(deviceid, "SOV", () -> sendHttpsSOV(lmrId, "api/radp/sendsov", deviceid));
//    	 sendHttpsSOV(mapUserId(userId, true), "api/radp/sendsov", deviceid);
    }
    
    public void sendVOICE(String userId, String base64data, String deviceid) {
        // 你可以選擇在 message 中封裝 userId，例如 JSON 格式
//    	handler.sendVoiceMessage(mapUserId(userId, true), base64data);
//    	System.out.println("[sipUserName]: " + sipUserName);
    	System.out.println("[voice]deviceid: " + deviceid);
//    	System.out.println("[voice]mapdeviceId(sipUserName): " + mapdeviceId(sipUserName));
    	handler.sendSimpleVoiceMessage( base64data, deviceid);
    	 
    	
    }
    
//    public void sendVOICE(String userId, String base64data, String sipUserName) {
//        System.out.println("[sipUserName]: " + sipUserName);
//
//        // 組裝 JSON
//        Map<String, Object> message = new HashMap<>();
//        message.put("DeviceId", mapdeviceId(sipUserName));
//        message.put("Data", base64data);
//
//        Map<String, Object> data = new HashMap<>();
//        data.put("opcode", "OP_VOICE");
//        data.put("message", message);
//
//        String json = new com.google.gson.Gson().toJson(data);
//
//        enqueueMessage(json);
//        System.out.println("[voice]userId: " + userId);
//    }
//    
//    private void enqueueMessage(String json) {
//        try {
//            messageQueue.put(json); // thread-safe，阻塞式加入佇列
//        } catch (InterruptedException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void startSenderThread() {
//        Thread sender = new Thread(() -> {
//            while (true) {
//                try {
//                    String json = messageQueue.take(); // thread-safe，阻塞式取得訊息
//                    handler.send(json); // 真正發送
//                } catch (Exception e) {
//                    System.err.println("[WebSocketRouter] 發送失敗：" + e.getMessage());
//                    e.printStackTrace();
//                }
//            }
//        });
//        sender.setName("WebSocketSenderThread");
//        sender.setDaemon(true);
//        sender.start();
//    }

    
    public void sendEOV(String groupname, String deviceid) {
        // 你可以選擇在 message 中封裝 userId，例如 JSON 格式
    	if (groupname.startsWith("sip:")) {
    		groupname = groupname.substring(4);
    	}
    	 System.out.println("[eov]groupnme: " + groupname);
    	 String lmrId = GroupMappingManager.getInstance().getLmrIdByGroupUri(groupname);
    	 sendPtt(deviceid, "EOV", () -> sendHttpsEOV(lmrId, "api/radp/sendeov", deviceid));
//    	 sendHttpsEOV(mapUserId(userId, true), "api/radp/sendeov", deviceid);
    }

    
    public void routeMessage(String rawMessage) {
//        System.out.println("rawMessage: " + rawMessage);

        try {
            JSONObject json = new JSONObject(rawMessage);
            String opcode = json.getString("opcode");

            switch (opcode) {
                case "OPC_DevStatus":
                    handleDevStatus(json.getJSONObject("message"));
                    break;

                case "OPC_RequestResp":
                    handleRequestResp(json.getJSONObject("message"));
                    break;

                case "OPC_SOV":
                    handleSOV(json.getJSONObject("message"));
                    break;

                case "OPC_Text":
                    handleText(json.getJSONObject("message"));
                    break;

                case "OPC_VOICE":
                    handleVOICE(json.getJSONObject("message"));
                    break;

                case "OPC_EOV":
                    handleEOV(json.getJSONObject("message"));
                    break;
                    
                default:
                    System.err.println("未知的 opcode: " + opcode);
                    break;
            }

        } catch (Exception e) {
            System.err.println("無法解析訊息: ");
            e.printStackTrace();
        }
    }

	private void handleEOV(JSONObject jsonObject) throws Exception {
		JSONObject header = jsonObject.getJSONObject("Header");
	    String from = header.getString("From");
	    String to = header.getString("To");
	    int Deviceid = header.getInt("DeviceId");
	    currentSovTo.remove(Deviceid);

//	    UserSession session = sessionMap.get(remapUserId(Integer.toString(Deviceid)));
	    UserSession session = sessionMap.get(Integer.toString(Deviceid));
	    if (session != null) {
//	    	session.groupcalleov(remapUserId(to), to); // DailTYPE 好像無用
	    	session.groupcalleov(GroupMappingManager.getInstance().getGroupUriByLmrId(to), to);
	    } else {
	    	System.out.println("找不到對應的 UserSession: " + from);
	    }
	}

//	private void handleVOICE(JSONObject jsonObject) throws Exception {
//		JSONObject header = jsonObject.getJSONObject("Header");
//	    String from = header.getString("From");
//	    String to = header.getString("To");
//
//	    JSONObject aud = jsonObject.getJSONObject("Aud");
//	    String voiceData = aud.getString("VoiceData");
//
//	    UserSession session = sessionMap.get(remapUserId(from));
//	    if (session != null) {
//	    	System.out.println("[router]"+to+",  "+remapUserId(to));
//	    	session.groupcallvoice(remapUserId(to),voiceData); // DailTYPE 好像無用
//	    } else {
//	    	System.out.println("找不到對應的 UserSession: " + from);
//	    }		
//	}
	
	private void handleVOICE(JSONObject jsonObject) throws Exception {
	    JSONObject aud = jsonObject.getJSONObject("Aud");
	    String voiceData = aud.getString("VoiceData");
	    JSONObject header = jsonObject.getJSONObject("Header");
	    int Deviceid = header.getInt("DeviceId");
	    String groupUri = currentSovTo.get(Deviceid);
	    if (groupUri == null) {
	        System.out.println("SOV 尚未處理，無法識別通話對象");
	        return;
	    }

//		System.out.println("[DeviceId]"+Deviceid);
	    UserSession session = sessionMap.get(Integer.toString(Deviceid));
//	    UserSession session = sessionMap.get(currentSovFrom);
	    if (session != null) {
//	        session.groupcallvoice(currentSovTo, voiceData);
	        session.onVoiceIncoming(groupUri, voiceData);
	    } else {
	        System.out.println("找不到對應的 UserSession: " + Deviceid);
	    }
	}


	private void handleText(JSONObject jsonObject) throws ParseException, InvalidArgumentException, SipException {
		JSONObject header = jsonObject.getJSONObject("Header");
	    String from = header.getString("From");
	    String to = header.getString("To");
//	    String ConName = jsonObject.getString("ConName");
	    int DeviceId = header.getInt("DeviceId");
//	    int DialType = header.getInt("DialType");
//	    int ConReqId = header.getInt("ConReqId");
	    JSONObject msgObject = jsonObject.getJSONObject("Msg");
	    String msgContent = msgObject.getString("Contect");
	
	    Boolean sendToGroup = to.length() == 2;
	    if (!sendToGroup) {
	        // 無線電帳號要對應到哪個 MC 使用者還沒有規則，不猜測、不送出
	        System.err.println("[LMR] 一對一文字未送出：沒有無線電帳號對 MC 使用者的對應規則（From=" + from
	                + "，To=" + to + "，DeviceId=" + DeviceId + "，" + msgContent.length() + " 字）");
	        return;
	    }
//
//      // 可根據 From 當作 userId
//      UserSession session = sessionMap.get(remapUserId(from));
	    UserSession session = sessionMap.get(Integer.toString(DeviceId));
      if (session != null) {
//          session.receiveMessage(msgContent, sendToGroup, remapUserId(to), LMRodtoMcid(from)); // DailTYPE 好像無用

//      		System.out.println("[receiveMessage]");
//    	  session.receiveMessage(msgContent, sendToGroup, remapUserId(to), remapUserId(Integer.toString(DeviceId)));
    	  session.receiveMessage(msgContent, sendToGroup, GroupMappingManager.getInstance().getGroupUriByLmrId(to), remapUserId(Integer.toString(DeviceId)));
      } else {
          System.out.println("找不到對應的 UserSession: " + DeviceId);
      }
		
	}

	private void handleSOV(JSONObject jsonObject)  {
		JSONObject header = jsonObject.getJSONObject("Header");
	    String from = header.getString("From");
	    String to = header.getString("To");
	    int Deviceid = header.getInt("DeviceId");
	    System.out.println("[Deviceid]"+Deviceid);
//	    currentSovFrom = remapUserId(from);
//	    currentSovTo = remapUserId(to);
	    System.out.println("[from]"+from);
	    System.out.println("[to]"+to);
//	    currentSovFrom = GroupMappingManager.getInstance().getGroupUriByLmrId(from);
	    String groupUri = GroupMappingManager.getInstance().getGroupUriByLmrId(to);
	    if (groupUri == null) {
	        currentSovTo.remove(Deviceid);
	        System.err.println("[LMR] 群組 " + to + " 沒有對應的 MCPTT 群組（groupmap.txt），略過這次呼叫");
	        return;
	    }
	    currentSovTo.put(Deviceid, groupUri);
	    
//	    System.out.println("[currentSovFrom]"+currentSovFrom);
	    System.out.println("[currentSovTo]"+groupUri);
//	    UserSession session = sessionMap.get(remapUserId(from));
//	    System.out.println("[Deviceid]"+remapUserId(Integer.toString(Deviceid)));
	    UserSession session = sessionMap.get(Integer.toString(Deviceid));
	    if (session != null) {
	    	try {
				session.groupcallsov(groupUri);
			} catch (Exception e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} // DailTYPE 好像無用
//	    	session.sendInvite(currentSovTo, "140.113.110.221", 70);
	    } else {
	    	System.out.println("找不到對應的 UserSession: " + Deviceid);
	    }
		
	}

	private void handleRequestResp(JSONObject jsonObject) {
//		JSONObject header = jsonObject.getJSONObject("Header");
//	    String from = header.getString("From");
//	    String to = header.getString("To");
//	    String ConName = jsonObject.getString("ConName");
//	    int DeviceId = header.getInt("DeviceId");
//	    int DialType = header.getInt("DialType");
//	    int ConReqId = header.getInt("ConReqId");
//	    int RequestID = jsonObject.getInt("RequestID");
//	    int ErrorCode = jsonObject.getInt("ErrorCode");
	
	}

	private void handleDevStatus(JSONObject jsonObject) {
//		JSONObject header = jsonObject.getJSONObject("Header");
//	    String from = header.getString("From");
//	    String to = header.getString("To");
//	    String ConName = jsonObject.getString("ConName");
//	    int DeviceId = header.getInt("DeviceId");
//	    int DialType = header.getInt("DialType");
//	    int ConReqId = header.getInt("ConReqId");
//	    int status = jsonObject.getInt("Status");

		
	}
	
	public String sendHttpsPostRequest(String uid, String courl, String message, boolean grouporone, String deviceid, String senderid) {
		String uid2=uid;
		try {
	    	uid = mapUserId2(uid, grouporone);
	        // 👉 關閉 SSL 驗證（只用於測試環境！）
	        TrustManager[] trustAllCerts = new TrustManager[]{
	            new X509TrustManager() {
	                public java.security.cert.X509Certificate[] getAcceptedIssuers() { return null; }
	                public void checkClientTrusted(X509Certificate[] certs, String authType) { }
	                public void checkServerTrusted(X509Certificate[] certs, String authType) { }
	            }
	        };
	        SSLContext sc = SSLContext.getInstance("TLS");
	        sc.init(null, trustAllCerts, new java.security.SecureRandom());
	        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
	        HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

	        Map<String, String> paramsWithMsg = new HashMap<>();
	        paramsWithMsg.put("ConName", "");
	        paramsWithMsg.put("From", "0");
	        paramsWithMsg.put("To", uid);
	        paramsWithMsg.put("DeviceId", deviceid);
	        if(grouporone) {
	        	paramsWithMsg.put("DialType", "2");
	        }else {
	        	paramsWithMsg.put("DialType", "2");
	        }
	        paramsWithMsg.put("ConReqId", "1");
	        if(courl.equals("api/radp/sendtext")) {
	        	paramsWithMsg.put("Msg", message);
	        }
	        String queryParams = buildQueryParams(paramsWithMsg);
//	        int atIndex = senderid.indexOf("@");
//	        if (atIndex != -1) {
//	            senderid = senderid.substring(0, atIndex);  // 保留 @ 前的部分
//	            System.out.println("[senderid] " + senderid);
//	        }
	        String postUrl = "https://"+Radioserverip+"/" + courl + "?" + queryParams;
	        System.out.println("[post]"+postUrl);
	        URL url = new URL(postUrl);
	        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
	        connection.setRequestMethod("POST");
	        connection.setConnectTimeout(HTTP_CONNECT_TIMEOUT_MS);
	        connection.setReadTimeout(HTTP_READ_TIMEOUT_MS);
	        connection.setDoOutput(true);
	        connection.setDoInput(true);
	        connection.setRequestProperty("Accept", "application/json");
	        int responseCode = connection.getResponseCode();
	        if (responseCode == HttpsURLConnection.HTTP_OK) {
	            try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"))) {
	                StringBuilder response = new StringBuilder();
	                String inputLine;
	                while ((inputLine = in.readLine()) != null) {
	                    response.append(inputLine);
	                }
//	                System.out.println("[response] " + response.toString());
	                return response.toString();
	            }
	        } else {
//	        	FailedMessageInfo failInfo = new FailedMessageInfo(
//	        			sipUserName,  // ←這裡是新加的
//	        			senderid,
//	        		    uid2,
//	        		    "ToLMR",
//	        		    message,
//	        		    responseCode,
//	        		    connection.getResponseMessage()
//	        		);
//	        		FailedMessageLogger.getInstance().addFailedMessage(failInfo);

	            return "Request failed with code: " + responseCode;
	        }

	    } catch (Exception e) {
//	    	FailedMessageInfo failInfo = new FailedMessageInfo(
//	    			sipUserName,             // 你可以用 uid 當 userId
//	    			senderid,
//	    	        uid2,
//	    	        "ToLMR",
//	    	        message,
//	    	        -1,              // 你可以用 -1 或其他特殊碼表示連線錯誤
//	    	        e.getMessage()   // Exception 訊息
//	    	    );
//	    	    FailedMessageLogger.getInstance().addFailedMessage(failInfo);
	        return "Exception occurred: " + e.getMessage();
	    }
	}
	
	public String sendHttpsEOV(String uid, String type, String deviceid) {
	    try {
	        // 👉 關閉 SSL 驗證（只用於測試環境！）
	        TrustManager[] trustAllCerts = new TrustManager[]{
	            new X509TrustManager() {
	                public java.security.cert.X509Certificate[] getAcceptedIssuers() { return null; }
	                public void checkClientTrusted(X509Certificate[] certs, String authType) { }
	                public void checkServerTrusted(X509Certificate[] certs, String authType) { }
	            }
	        };
	        SSLContext sc = SSLContext.getInstance("TLS");
	        sc.init(null, trustAllCerts, new java.security.SecureRandom());
	        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
	        HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

	        Map<String, String> paramsWithMsg = new HashMap<>();
	        paramsWithMsg.put("ConName", "");
	        paramsWithMsg.put("From", "0");
	        paramsWithMsg.put("To", uid);
	        paramsWithMsg.put("DeviceId", deviceid);
        	paramsWithMsg.put("DialType", "2");
	        paramsWithMsg.put("ConReqId", "0");
	        String queryParams = buildQueryParams(paramsWithMsg);
	        
	        String postUrl = "https://"+Radioserverip+"/" + type + "?" + queryParams;
	        System.out.println("[post]"+postUrl);
	        URL url = new URL(postUrl);
	        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
	        connection.setRequestMethod("POST");
	        connection.setConnectTimeout(HTTP_CONNECT_TIMEOUT_MS);
	        connection.setReadTimeout(HTTP_READ_TIMEOUT_MS);
	        connection.setDoOutput(true);
	        connection.setDoInput(true);
	        connection.setRequestProperty("Accept", "application/json");

	        int responseCode = connection.getResponseCode();

	        if (responseCode == HttpsURLConnection.HTTP_OK) {
	            try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"))) {
	                StringBuilder response = new StringBuilder();
	                String inputLine;
	                while ((inputLine = in.readLine()) != null) {
	                    response.append(inputLine);
	                }
	                System.out.println("[response] " + response.toString());
	                return response.toString();
	            }
	        } else {
	            return "Request failed with code: " + responseCode;
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	        return "Exception occurred: " + e.getMessage();
	    }
	}
	
	public String sendHttpsSOV(String uid, String type, String deviceid) {
	    try {
//	    	System.out.println("uid"+uid);
	        // 👉 關閉 SSL 驗證（只用於測試環境！）
	        TrustManager[] trustAllCerts = new TrustManager[]{
	            new X509TrustManager() {
	                public java.security.cert.X509Certificate[] getAcceptedIssuers() { return null; }
	                public void checkClientTrusted(X509Certificate[] certs, String authType) { }
	                public void checkServerTrusted(X509Certificate[] certs, String authType) { }
	            }
	        };
	        SSLContext sc = SSLContext.getInstance("TLS");
	        sc.init(null, trustAllCerts, new java.security.SecureRandom());
	        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
	        HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

	        Map<String, String> paramsWithMsg = new HashMap<>();
	        paramsWithMsg.put("ConName", "");
	        paramsWithMsg.put("From", "0");//也許需要改
	        paramsWithMsg.put("To", uid);//改
	        paramsWithMsg.put("DeviceId", deviceid);//改
        	paramsWithMsg.put("DialType", "2");
	        paramsWithMsg.put("ConReqId", "0");
	        String queryParams = buildQueryParams(paramsWithMsg);
	        
	        String postUrl = "https://"+Radioserverip+"/" + type + "?" + queryParams;
	        System.out.println("[post]"+postUrl);
	        URL url = new URL(postUrl);
	        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
	        connection.setRequestMethod("POST");
	        connection.setConnectTimeout(HTTP_CONNECT_TIMEOUT_MS);
	        connection.setReadTimeout(HTTP_READ_TIMEOUT_MS);
	        connection.setDoOutput(true);
	        connection.setDoInput(true);
	        connection.setRequestProperty("Accept", "application/json");

	        int responseCode = connection.getResponseCode();

	        if (responseCode == HttpsURLConnection.HTTP_OK) {
	            try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"))) {
	                StringBuilder response = new StringBuilder();
	                String inputLine;
	                while ((inputLine = in.readLine()) != null) {
	                    response.append(inputLine);
	                }
	                System.out.println("[response] " + response.toString());
	                return response.toString();
	            }
	        } else {
	            return "Request failed with code: " + responseCode;
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	        return "Exception occurred: " + e.getMessage();
	    }
	}


	
	public static String buildQueryParams(Map<String, String> params) throws UnsupportedEncodingException {
	    StringBuilder query = new StringBuilder();

	    for (Map.Entry<String, String> entry : params.entrySet()) {
	        if (entry.getValue() != null && !entry.getValue().isEmpty()) {
	            if (query.length() > 0) {
	                query.append("&");
	            }
	            query.append(URLEncoder.encode(entry.getKey(), "UTF-8"))
	                 .append("=")
	                 .append(URLEncoder.encode(entry.getValue(), "UTF-8"));
	        }
	    }

	    return query.toString();
	}

	private String mapUserId(String userId, boolean grouporone) {
	    Map<String, String> userIdMap = new HashMap<>();
	    if(grouporone) {
		    userIdMap.put("2024_10_3_898260@140.113.110.221", "11");
		    userIdMap.put("2024_10_3_989299@140.113.110.221", "16");
		    userIdMap.put("2024_3_21_435882@140.113.110.221", "33"); // ➕ 你可以擴充更多對應
	    }else {
	    	userIdMap.put("test1", "2");
		    userIdMap.put("test2", "3");
		    userIdMap.put("test3", "33")
		    ; 
//		    userIdMap.put("test2", "33"); 
//		    userIdMap.put("test3", "33"); 
		    userIdMap.put("LMRRO1", "0"); 
		    userIdMap.put("LMRRO2", "1"); 
	    }
	    return userIdMap.getOrDefault(userId, userId); // 如果沒對應就回傳原本 userId
	}
	
	private String remapUserId(String userId) {
	    Map<String, String> userIdMap = new HashMap<>();
	    
		    userIdMap.put("11", "2024_10_3_898260@140.113.110.221");
//		    userIdMap.put("16", "2024_10_3_989299@140.113.110.221");
		    userIdMap.put("33", "2024_3_21_435882@140.113.110.221");
//		    userIdMap.put("16", "2024_10_3_898260@140.113.110.221");
		    userIdMap.put("26", "2024_10_3_989299@140.113.110.221");

		    
//		    userIdMap.put("0", "test2");
//		    userIdMap.put("1", "test3");
		    userIdMap.put("0", "LMRRO1");
		    userIdMap.put("1", "LMRRO2");// ➕ 你可以擴充更多對應
	    
	    return userIdMap.getOrDefault(userId, userId); // 如果沒對應就回傳原本 userId
	}
	
	private String mapUserId2(String userId, boolean grouporone) {
		Map<String, String> userIdMap = new HashMap<>();
	    if(grouporone) {
		    userIdMap.put("2024_10_3_898260@140.113.110.221", "11");
//		    userIdMap.put("2024_10_3_989299@140.113.110.221", "22");
		    userIdMap.put("2024_3_21_435882@140.113.110.221", "33"); 
//		    userIdMap.put("2024_10_3_898260@140.113.110.221", "16");
		    userIdMap.put("2024_10_3_989299@140.113.110.221", "26");// ➕ 你可以擴充更多對應
	    }else {
	    	userIdMap.put("test1", "2");
		    userIdMap.put("test2", "3");
		    userIdMap.put("test3", "33")
		    ; 
//		    userIdMap.put("test2", "33"); 
//		    userIdMap.put("test3", "33"); 
		    userIdMap.put("LMRRO1", "33"); 
		    userIdMap.put("LMRRO2", "33"); 
	    }
	    return userIdMap.getOrDefault(userId, userId); // 如果沒對應就回傳原本 userId
	}
	
	private String mapdeviceId(String userId) {
		Map<String, String> deviceIdMap = new HashMap<>();

	    	deviceIdMap.put("LMRRO1", "0"); 
	    	deviceIdMap.put("LMRRO2", "1"); 
	
	    return deviceIdMap.getOrDefault(userId, userId); // 如果沒對應就回傳原本 userId
	}

	public void logToFile(String message) {
	    logger.info(message);
	}
}
