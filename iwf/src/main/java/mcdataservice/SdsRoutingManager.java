package mcdataservice;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 決定一個對話何時要從 SIP MESSAGE 切換到共用的 MSRP session：3 秒內收送合計滿 6 則。
 *
 * 每個對話（以 conversationID 區分）各自一個時間窗，互不影響；同一個 messageID 只算一次。
 * 每個登入的使用者各有一個物件。
 */
public class SdsRoutingManager {

    static final long TIME_WINDOW_MS = 3000;
    static final int FREQUENCY_THRESHOLD = 6;

    /** 對話 -> (messageID -> 收送時間)，依時間先後排列 */
    private final Map<String, LinkedHashMap<String, Long>> windows = new ConcurrentHashMap<>();
    /** 對話 -> 在這個時間之前不切換 */
    private final Map<String, Long> pausedUntil = new ConcurrentHashMap<>();
    private volatile long lastSweep = now();

    /** 記錄一則收到或送出的訊息，回傳現在是否該切換到 MSRP。 */
    public boolean record(String conversation, String messageId) {
        return record(conversation, messageId, now());
    }

    boolean record(String conversation, String messageId, long now) {
        if (now - lastSweep > TIME_WINDOW_MS * 10) {
            lastSweep = now;
            for (String key : windows.keySet()) {
                windows.computeIfPresent(key, (k, w) -> prune(w, now));   // 移除已經沒有訊息的對話
            }
            pausedUntil.values().removeIf(until -> now >= until);
        }
        int[] count = new int[1];
        windows.compute(conversation, (k, w) -> {
            LinkedHashMap<String, Long> window = w == null ? null : prune(w, now);
            if (window == null) {
                window = new LinkedHashMap<>();
            }
            window.putIfAbsent(normalizeId(messageId), now);
            count[0] = window.size();
            return window;
        });
        Long until = pausedUntil.get(conversation);
        return count[0] >= FREQUENCY_THRESHOLD && (until == null || now >= until);
    }

    /** 這段時間內不切換（已經較晚的期限不會被縮短）。 */
    public void pause(String conversation, long ms) {
        pause(conversation, ms, now());
    }

    void pause(String conversation, long ms, long now) {
        pausedUntil.merge(conversation, now + ms, Math::max);
    }

    /** MSRP session 結束後重新計算 */
    public void reset(String conversation) {
        windows.remove(conversation);
    }

    /** 登出時清除 */
    public void clear() {
        windows.clear();
        pausedUntil.clear();
    }

    int conversations() {
        return windows.size();
    }

    /** SIP 用的 messageID 有 '-'，MSRP 的 Message-ID 沒有；比對時視為相同 */
    static String normalizeId(String messageId) {
        return messageId.replace("-", "").toLowerCase(Locale.ROOT);
    }

    /** 去掉超過時間窗的紀錄；沒有剩下時回傳 null */
    private static LinkedHashMap<String, Long> prune(LinkedHashMap<String, Long> w, long now) {
        Iterator<Long> it = w.values().iterator();
        while (it.hasNext() && now - it.next() > TIME_WINDOW_MS) {
            it.remove();
        }
        return w.isEmpty() ? null : w;
    }

    /** 不受系統時間調整影響 */
    private static long now() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    }
}
