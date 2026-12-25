package mcdataservice;

/** 舊程式，只有沒使用的 messageprocesser 引用。對話編號請用 {@link ConversationIdUtil}。 */
public class ConversationService {
    public void handleConversation(String conversationId, String requestType, String xmlContent) {
        // 查詢是否存在，若不存在新增，否則更新時間
    }
}
