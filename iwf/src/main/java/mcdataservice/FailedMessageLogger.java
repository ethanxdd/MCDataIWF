package mcdataservice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** 在記憶體保存最近的失敗訊息（全部使用者共用，數量有上限），由 {@code MCDataClient} 寫入。可由多個執行緒呼叫。 */
public class FailedMessageLogger {

    private static final FailedMessageLogger instance = new FailedMessageLogger();

    // 使用 synchronizedList 確保執行緒安全（比手動 synchronized 管理更清晰）
    private static final int MAX_MESSAGES = 10000;
    private final List<FailedMessageInfo> failedMessages = Collections.synchronizedList(new ArrayList<>());

    private FailedMessageLogger() {
        // 私有建構子，防止外部建立實例
    }

    public static FailedMessageLogger getInstance() {
        return instance;
    }

    public void addFailedMessage(FailedMessageInfo info) {
    	System.out.println("new fail message"+info.getUserId());
        synchronized (failedMessages) {
            if (failedMessages.size() >= MAX_MESSAGES) {
                failedMessages.remove(0);   // 只保留最近的，長時間壓測不會一直佔記憶體
            }
            failedMessages.add(info);
        }
        // 將來你可以在這裡通知 UI 觀察者來更新畫面，例如：
        // notifyListeners(info);
        
    }

    public List<FailedMessageInfo> getAllMessages() {
        // 回傳複製後的列表以避免外部修改原始資料
        synchronized (failedMessages) {
            return new ArrayList<>(failedMessages);
        }
    }

    public List<FailedMessageInfo> getMessagesByDirection(String direction) {
        synchronized (failedMessages) {
            return failedMessages.stream()
                .filter(msg -> direction.equals(msg.getDirection()))
                .collect(Collectors.toList());
        }
    }
    
    public List<FailedMessageInfo> getMessagesByUser(String userId) {
    	System.out.println("getMessagesByUser"+ userId);
        return getAllMessages().stream()
                .filter(msg -> userId.equals(msg.getUserId()))
                .collect(Collectors.toList());
    }


    public void clear() {
        failedMessages.clear();
    }
}