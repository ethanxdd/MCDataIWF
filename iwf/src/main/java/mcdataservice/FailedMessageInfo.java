package mcdataservice;

import java.time.LocalDateTime;

/** 一筆傳送失敗的訊息，由 {@link FailedMessageLogger} 保存。 */
public class FailedMessageInfo {
    private String sender;
    private String receiver;
    private final String direction;
    private String protocol;       // 例如 "HTTP", "SIP"
    private String messageContent;
    private int statusCode;
    private String errorMessage;
    private LocalDateTime timestamp;
    private final String userId; 

    public FailedMessageInfo(String userId, String sender, String receiver, String direction,
            String messageContent, int statusCode, String errorMessage) {
		this.userId = userId;
		this.sender = sender;
		this.receiver = receiver;
		this.direction = direction;
		this.messageContent = messageContent;
		this.statusCode = statusCode;
		this.errorMessage = errorMessage;
		this.timestamp = LocalDateTime.now();
	}

    // Getter methods
    public String getSender() { return sender; }
    public String getReceiver() { return receiver; }
    public String getProtocol() { return protocol; }
    public String getMessageContent() { return messageContent; }
    public int getStatusCode() { return statusCode; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getDirection() {
        return direction;
    }
    public String getUserId() {
        return userId;
    }
}