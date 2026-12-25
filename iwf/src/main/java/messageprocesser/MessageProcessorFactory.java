package messageprocesser;

import java.beans.PropertyChangeSupport;

import javax.sip.message.MessageFactory;

import org.nycu.mc.iwf.radio.WebSocketRouter;

import mcdataservice.ConversationService;
import mcdataservice.FileDownloadService;

/** 舊程式，目前沒有使用。收到的 SDS 由 {@code MCDataClient.sdsReceived} 處理。 */
public class MessageProcessorFactory {
    public static MessageProcessor getProcessor(String type, MessageFactory messageFactory, WebSocketRouter router, String sipUserName) {
        switch (type.toUpperCase()) {
            case "SDS":
                return new SdsMessageProcessor(new ConversationService(), messageFactory, router, sipUserName);
            case "FD":
                return new FdMessageProcessor(new FileDownloadService());
            default:
                throw new IllegalArgumentException("Unknown message type: " + type);
        }
    }
}
