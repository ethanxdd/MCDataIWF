package messageprocesser;

import java.beans.PropertyChangeSupport;
import java.text.ParseException;
import java.util.HashMap;
import java.util.Map;

import javax.sip.SipException;
import javax.sip.header.CallIdHeader;
import javax.sip.message.MessageFactory;
import javax.sip.message.Request;
import javax.sip.message.Response;

import org.nycu.mc.iwf.radio.WebSocketRouter;
import org.nycu.mc.iwf.sipMessageHandle.RequestObject;

import gov.nist.javax.sip.stack.SIPServerTransactionImpl;
import mcdataservice.ConversationService;
import mcdataservice.McdataMultipartParser;

/** 舊程式，目前沒有使用。收到的 SDS 由 {@code MCDataClient.sdsReceived} 處理。 */
public class SdsMessageProcessor implements MessageProcessor {
	    private final ConversationService conversationService;
//	    private final PropertyChangeSupport support;
	    private final MessageFactory messageFactory;
	    private static final Map<String, String> CONTENT_TYPE_MAP;
	    private final WebSocketRouter router;
	    private String sipUserName;
	    private String deviceid;
	    static {
	        CONTENT_TYPE_MAP = new HashMap<>();
	        CONTENT_TYPE_MAP.put("00000001", "TEXT");
	        CONTENT_TYPE_MAP.put("00000010", "BINARY");
	        CONTENT_TYPE_MAP.put("00000011", "HYPERLINKS");
	        CONTENT_TYPE_MAP.put("00000100", "FILEURL");
	    }

	    public SdsMessageProcessor(ConversationService conversationService, MessageFactory messageFactory, WebSocketRouter router, String sipUserName) {
	        this.conversationService = conversationService;
//	        this.support = support;
	        this.messageFactory = messageFactory;
	        this.router = router;
	        this.sipUserName = sipUserName;
	    }

	    @Override
	    public void process(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction, String xmlContent) throws Exception {
	        // 1. 解析 conversationId、requestType
	        // 2. 更新 conversation
	        // 3. firePropertyChange
	        // 4. send SIP 200 OK response
//	    	System.out.println("[sdsmessageprocess]");
	    	Request request = requestObj.getSipRequest();
	    	CallIdHeader callIdHeader = (CallIdHeader) request.getHeader(CallIdHeader.NAME);
	    	String callId = callIdHeader.getCallId();
//	    	router.sendMessage2("1","sds", "1", false, sipUserName, "", callId);
//	    	McdataMultipartParser parser = new McdataMultipartParser(xmlContent);
//	    	String payload = parser.getPayloadData();
////	    	String conversationId = parser.getConversationId();
//	    	String groupUri = "";
////	    	String contenttype = parser.getContenttype();
//	    	String senderid = parser.getSenderid();
//	    	String request_type = parser.getReuest_type();
//	    	String receiver = parser.getreceiver();
////	    	System.out.println("[receiver]"+receiver);
//	    	
//	    	String[] parts = payload.split(",");
//	    	if(!request_type.equals("one-to-one-sds")) {
//	    		groupUri = parser.getGroupUri();
////	    		System.out.println("[group]"+groupUri);
////	    		router.sendMessage2(groupUri,"sds", parts[1], true, sipUserName, senderid, callId);
//	    		router.sendMessage2(groupUri,"sds", parts[1], true, sipUserName, deviceid, callId);
//	    	}else {
////	    		router.sendMessage2(receiver,"sds", parts[1], false, sipUserName, senderid, callId);
//	    		router.sendMessage2(receiver,"sds", parts[1], false, sipUserName, deviceid, callId);
//	    	}
//
//	    	
//	    	contenttype = CONTENT_TYPE_MAP.getOrDefault(contenttype, contenttype);

//    		String[] answer = {parts[0], parts[1], contenttype, senderid, conversationId, request_type, groupUri};
//    		support.firePropertyChange("MCDatasipMessage", null, answer);
    		
	        Response response = null;
	        try {
	        	response = messageFactory.createResponse(200, (Request)requestObj.getSipRequest());
	        	sipServerTransaction.sendResponse(response);
	        } catch (ParseException e) {
	        	e.printStackTrace();
	        } catch (SipException e) {
	        	e.printStackTrace();
	        } 
//	        sendHttpsPostRequest(parts[1]);//radioserver
	    }
	    
	    public void setdeviceid(String deviceId) {
	    	this.deviceid = deviceId;
	    	System.out.println("deviceid?: " + deviceid);
	    }
	}
