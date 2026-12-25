package MCDATASipMessageHandler;

import org.nycu.mc.iwf.sipMessageHandle.RequestObject;

/** 舊程式，目前沒有使用。收到的 MESSAGE 由 {@code MCDataClient.replySdsDirectly} 與 {@code onMessageRequest} 處理。 */
public interface MessageHandler {
    void handle(RequestObject requestObj);
}
