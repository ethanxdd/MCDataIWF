package mcdataservice;

/** 舊程式，只有沒使用的 messageprocesser 引用。下載由 {@code FdHttpTransfer} 處理。 */
public class FileDownloadService {
    public void startDownload(String path, String fileName, String groupUri, String conversationId, String callingUser) {
        // 實作下載邏輯
    }
    public void cancelDownload(String groupUri, String conversationId, String callingUser) {
        // 實作取消下載
    }
}