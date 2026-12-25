package messageprocesser;

import org.nycu.mc.iwf.sipMessageHandle.RequestObject;

import gov.nist.javax.sip.stack.SIPServerTransactionImpl;
import mcdataservice.FileDownloadService;

/** 舊程式，目前沒有使用。收到的 SDS 由 {@code MCDataClient.sdsReceived} 處理。 */
public class FdMessageProcessor implements MessageProcessor {
    private final FileDownloadService fileDownloadService;

    public FdMessageProcessor(FileDownloadService fileDownloadService) {
        this.fileDownloadService = fileDownloadService;
    }

    @Override
    public void process(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction, String xmlContent) throws Exception {
        // 解析通知類型 (00000001 / 00000010 / ...)
        // firePropertyChange
        // 呼叫 fileDownloadService 處理下載或取消
    }

	@Override
	public void setdeviceid(String deviceId) {
		// TODO Auto-generated method stub
		
	}
}
