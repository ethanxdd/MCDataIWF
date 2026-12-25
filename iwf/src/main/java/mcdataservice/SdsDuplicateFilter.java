package mcdataservice;

import java.util.LinkedHashMap;
import java.util.Map;

/** 記住最近處理過的 messageID（不分 SIP / MSRP），用來略過重複的訊息。數量有上限，超過時丟掉最舊的。 */
public final class SdsDuplicateFilter {

    private final Map<String, Boolean> seen;

    public SdsDuplicateFilter(int capacity) {
        seen = new LinkedHashMap<String, Boolean>() {
            private static final long serialVersionUID = 1L;
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                return size() > capacity;
            }
        };
    }

    /** 第一次看到這個 messageID 回傳 true，並記住它。 */
    public synchronized boolean add(String messageId) {
        return seen.put(SdsRoutingManager.normalizeId(messageId), Boolean.TRUE) == null;
    }

    public synchronized boolean contains(String messageId) {
        return seen.containsKey(SdsRoutingManager.normalizeId(messageId));
    }
}
