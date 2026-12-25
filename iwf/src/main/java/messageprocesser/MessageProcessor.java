package messageprocesser;

import org.nycu.mc.iwf.sipMessageHandle.RequestObject;

import gov.nist.javax.sip.stack.SIPServerTransactionImpl;

/** 舊程式，目前沒有使用。收到的 SDS 由 {@code MCDataClient.sdsReceived} 處理。 */
public interface MessageProcessor {
    void process(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction, String xmlContent) throws Exception;

	void setdeviceid(String deviceId);
}
