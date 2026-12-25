package MCDATASipMessageHandler;

import java.text.ParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sip.header.Header;
import javax.websocket.MessageHandler;

import org.nycu.mc.iwf.sipMessageHandle.RequestObject;
import org.nycu.mc.iwf.xml_generator.try_parser;

import gov.nist.javax.sip.message.SIPRequest;

/** 舊程式，目前沒有使用。收到的 MESSAGE 由 {@code MCDataClient.replySdsDirectly} 與 {@code onMessageRequest} 處理。 */
public class MessageHandlerFactory {
	public static MessageHandler getHandler(RequestObject requestObj) throws ParseException {
	    SIPRequest sipRequest = requestObj.getSipRequest();
	    try_parser get1 = new try_parser();
	    // 提取 P-Preferred-Service 的值
	    String xmlString = requestObj.getContentString();
	    String extractedValue = extractPreferredService(sipRequest);
	    String requesttype = get1.string_try_mcdata_info_requesttype(xmlString);//one-to-one-sds fd group
	    
	    switch (extractedValue) {
	        case "group":
//	            return new SDSGroupMessageHandler();
	        case "one":
//	            return new SDSOneToOneMessageHandler();
	        default:
	            throw new IllegalArgumentException("未知的 MESSAGE 类型: " + extractedValue);
	    }
	    

	}

	private static String extractPreferredService(SIPRequest sipRequest) {
	    Header preferredServiceHeader = sipRequest.getHeader("P-Preferred-Service");
	    
	    if (preferredServiceHeader == null) {
	        return ""; // 这里可以改成 null 或者抛异常，看你的业务需求
	    }

	    String preferredServiceValue = preferredServiceHeader.toString();
	    Pattern pattern = Pattern.compile("mcdata\\.(\\S+)");
	    Matcher matcher = pattern.matcher(preferredServiceValue);

	    return matcher.find() ? matcher.group(1) : "";
	}
}
