package MCDATASipMessageHandler;

import org.nycu.mc.iwf.sipMessageHandle.RequestObject;

/** 舊程式，目前沒有使用。收到的 MESSAGE 由 {@code MCDataClient.replySdsDirectly} 與 {@code onMessageRequest} 處理。 */
public class FDNotificationMessageHandler implements MessageHandler {
	@Override
    public void handle(RequestObject requestObj) {
        
        System.out.println("生成的 SIP 请求:\n" );
    }

}
