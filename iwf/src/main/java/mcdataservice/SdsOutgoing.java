package mcdataservice;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** 一則要送出的 SDS。走 MSRP 沒有成功時，以同一個 messageID 改走 SIP MESSAGE。 */
public final class SdsOutgoing {

    public final String messageId;
    final String text;
    final Supplier<byte[]> multipart;
    final Consumer<String> sendBySip;
    long startedAt;

    /**
     * @param multipart 共用 session 的 SEND 本文（signalling + payload），真的走 MSRP 時才會產生
     * @param sendBySip 改走 SIP，參數是原因；在背景執行緒呼叫
     */
    public SdsOutgoing(String messageId, String text, Supplier<byte[]> multipart, Consumer<String> sendBySip) {
        this.messageId = messageId;
        this.text = text;
        this.multipart = multipart;
        this.sendBySip = sendBySip;
    }
}
