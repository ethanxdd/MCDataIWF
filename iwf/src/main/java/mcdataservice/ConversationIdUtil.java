package mcdataservice;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

/**
 * 依對話對象產生固定的 conversationID，規則與 App 相同：UUID v5（SHA-1）、固定 namespace、UTF-8、保留大小寫。
 * 群組：群組@網域；一對一：兩個帳號（去掉 sip: 與網域）依字元碼排序後以 "_" 連接。
 * 雙方不用溝通就會算出同一個值，重開機也不變。
 */
public final class ConversationIdUtil {

    private static final UUID NAMESPACE = UUID.fromString("1b671a64-40d5-491e-99b0-da01015f0000");

    private ConversationIdUtil() {}

    /** 去掉 sip: 前綴，保留網域與大小寫。 */
    public static String withoutScheme(String id) {
        String s = id == null ? "" : id.trim();
        return s.regionMatches(true, 0, "sip:", 0, 4) ? s.substring(4) : s;
    }

    /** 去掉 sip: 前綴與網域，保留大小寫。 */
    public static String account(String id) {
        String s = withoutScheme(id);
        int at = s.indexOf('@');
        return at < 0 ? s : s.substring(0, at);
    }

    /** @param groupUri 群組@網域（可帶 sip:）；沒有網域時算出來的編號會和 App、server 不同，所以直接拒絕 */
    public static String forGroup(String groupUri) {
        String name = withoutScheme(groupUri);
        if (name.indexOf('@') <= 0) {
            throw new IllegalArgumentException("group without domain: " + groupUri);
        }
        return uuid5(name);
    }

    public static String forOneToOne(String userA, String userB) {
        String a = account(userA);
        String b = account(userB);
        return uuid5(a.compareTo(b) <= 0 ? a + "_" + b : b + "_" + a);
    }

    private static String uuid5(String name) {
        MessageDigest sha1;
        try {
            sha1 = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // Java 平台保證有 SHA-1
        }
        sha1.update(ByteBuffer.allocate(16).putLong(NAMESPACE.getMostSignificantBits())
                .putLong(NAMESPACE.getLeastSignificantBits()).array());
        ByteBuffer h = ByteBuffer.wrap(sha1.digest(name.getBytes(StandardCharsets.UTF_8)));
        long high = h.getLong() & ~0xF000L | 0x5000L;
        long low = h.getLong() & 0x3FFFFFFFFFFFFFFFL | 0x8000000000000000L;
        return new UUID(high, low).toString();
    }
}
