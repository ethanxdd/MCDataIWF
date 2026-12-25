package mcdataservice;

/** 一筆 SIP transaction 的紀錄欄位。只剩 {@code MCDataClient} 的宣告，沒有實際建立。 */
public class SipTransactionss {
    String callId;
    long cseq;
    long sendTimestamp;
    boolean responded;
    int responseCode;
    String sessionType;
    
	public void setCallId(String callId2) {
		// TODO Auto-generated method stub
		callId = callId2;
	}

	public void setCseq(long cseq2) {
		// TODO Auto-generated method stub
		cseq = cseq2;
	}

	public void setSendTimestamp(long currentTimeMillis) {
		// TODO Auto-generated method stub
		sendTimestamp = currentTimeMillis;
	}

	public void setResponded(boolean b) {
		// TODO Auto-generated method stub
		responded = b;
	}

	public void setResponseCode(int i) {
		// TODO Auto-generated method stub
		responseCode = i;
	}

	public void setsessiontype(String siptargetname) {
		// TODO Auto-generated method stub
		sessionType = siptargetname;
	}

	public long getSendTimestamp() {
		// TODO Auto-generated method stub
		return sendTimestamp;
	}

	public boolean isResponded() {
		// TODO Auto-generated method stub
		return responded;
	}

	public int getResponseCode() {
		// TODO Auto-generated method stub
		return responseCode;
	} 
}