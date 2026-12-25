package mcdataservice;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SDS 的一個對話：群組，或自己與另一個帳號。id 就是 conversationID，也是門檻計數與共用 session 的 key。 */
public final class SdsConversation {

    public final String id;
    public final boolean group;
    /** 群組是 群組@網域；一對一是對方帳號（不含網域）。收到的內容不足以判斷時為 null。 */
    public final String target;

    private SdsConversation(String id, boolean group, String target) {
        this.id = id;
        this.group = group;
        this.target = target;
    }

    /** @param defaultDomain target 是群組又沒有帶網域時使用 */
    public static SdsConversation of(boolean group, String self, String target, String defaultDomain) {
        if (group) {
            String uri = ConversationIdUtil.withoutScheme(target);
            if (uri.indexOf('@') < 0) {
                uri = uri + "@" + defaultDomain;
            }
            return new SdsConversation(ConversationIdUtil.forGroup(uri), true, uri);
        }
        String peer = ConversationIdUtil.account(target);
        return new SdsConversation(ConversationIdUtil.forOneToOne(self, peer), false, peer);
    }

    /**
     * 從收到的 SDS 本文（SIP MESSAGE、INVITE 或 MSRP SEND）判斷屬於哪個對話。
     * @param from 本文裡沒有可用的對方帳號時使用（SIP From）
     */
    public static SdsConversation ofReceived(String self, String body, String from, String defaultDomain) {
        String type = tag(body, "request-type");
        if (type != null && type.startsWith("group")) {
            int s = body.indexOf("<mcdata-request-uri");
            String uri = s < 0 ? null : tag(body.substring(s), "mcdataURI");
            if (uri != null && !uri.isEmpty()) {
                return of(true, self, uri, defaultDomain);
            }
            return new SdsConversation(String.valueOf(tag(body, "conversationID")), true, null);
        }
        String me = ConversationIdUtil.account(self);
        for (String user : new String[] {tag(body, "sendermcdatauserID"), tag(body, "mcdata-calling-user-id"), from}) {
            String account = ConversationIdUtil.account(user);
            if (!account.isEmpty() && !account.equals(me)) {
                return of(false, self, account, defaultDomain);
            }
        }
        return new SdsConversation(String.valueOf(tag(body, "conversationID")), false, null);
    }

    /** &lt;name ...&gt;文字&lt;/name&gt; 的文字；沒有或不完整時回傳 null。 */
    public static String tag(String xml, String name) {
        if (xml == null) {
            return null;
        }
        Matcher m = Pattern.compile("<" + Pattern.quote(name) + "(?:\\s[^>]*)?>([^<]*)</" + Pattern.quote(name) + ">").matcher(xml);
        return m.find() ? m.group(1).trim() : null;
    }

    /** 送達、已讀等通知，不是一則訊息 */
    public static boolean isNotification(String body) {
        return body != null && body.contains("<disposition-notification-type");
    }
}
