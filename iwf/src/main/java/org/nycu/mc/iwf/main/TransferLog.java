package org.nycu.mc.iwf.main;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 所有收送事件共用的 log：目前實驗資料夾的 events.csv（非同步寫入）。欄位固定，detail 永遠在最後一欄。
 * 用 messageID 對應發送端與接收端；Call-ID 會被 server 換掉，只能對應同一端的紀錄。
 *
 * type：SDS_SIG / SDS_MEDIA / FD_SIG（HTTP）/ FD_MEDIA
 * event：
 *   SEND_BEGIN / SEND_END   發送開始 / 結束。SDS_SIG：收到 200 OK；FD_SIG：HTTP 上傳結束；media：全部 SEND 都收到 MSRP 200
 *                           （server 不回 200 時，detail 為 unconfirmed，elapsed 只算到最後一個 byte 寫出）
 *   NOTIFY_END              FD_SIG 的 SIP MESSAGE 通知結果
 *   RECV_BEGIN / RECV_END   接收開始（收到 INVITE 或通知）/ 結束。SDS_SIG 只有 RECV_END
 * result：ok、fail、skip（名額已滿沒送），原因在 detail
 * bytes 是實際收送的量，total 是宣告的總量，未知為 -1。
 */
public final class TransferLog {

    public static final String SDS_MEDIA = "SDS_MEDIA";
    public static final String FD_MEDIA = "FD_MEDIA";
    public static final String FD_SIG = "FD_SIG";

    public static final String SDS_SIG = "SDS_SIG";

    static final String FILE = "events.csv";
    static final String HEADER =
            "time_ms,datetime,event,type,user,peer,messageID,callId,bytes,total,elapsed_ms,result,detail\n";
    static final String TIMING_FILE = "media_timing.csv";
    static final String TIMING_HEADER = "time_ms,datetime,type,user,peer,messageID,callId,bytes,"
            + "queue_ms,sip_ms,connect_ms,transfer_ms,confirm_ms,elapsed_ms,result,detail\n";
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneId.systemDefault());

    private TransferLog() {}

    public static void write(long time, String event, String type, String user, String peer, String messageId,
                             String callId, long bytes, long total, long elapsedMs, String result, String detail) {
        AsyncLineLogger.write(ExperimentLog.path(FILE), time + "," + TIME.format(Instant.ofEpochMilli(time)) + "," + event + "," + type + "," + clean(user) + "," + clean(peer) + ","
                + clean(messageId) + "," + clean(callId) + "," + bytes + "," + total + "," + elapsedMs + ","
                + result + "," + clean(detail) + "\n");
    }

    /**
     * media plane 傳送每筆一行的各階段時間（media_timing.csv），沒有發生的階段是 -1：
     * queue 等名額；sip 送 INVITE 到收到 200 OK；connect 建立 MSRP TCP；transfer 第一個 SEND 到最後一個 byte 寫出；
     * confirm 最後一個 byte 寫出到最後一個 200；elapsed 與 events.csv 的 SEND_END 相同（從送 INVITE 起算，不含 queue）。
     */
    public static void writeTiming(long time, String type, String user, String peer, String messageId, String callId,
                                   long bytes, long queueMs, long sipMs, long connectMs, long transferMs, long confirmMs,
                                   long elapsedMs, String result, String detail) {
        AsyncLineLogger.write(ExperimentLog.path(TIMING_FILE), time + "," + TIME.format(Instant.ofEpochMilli(time)) + ","
                + type + "," + clean(user) + "," + clean(peer) + "," + clean(messageId) + "," + clean(callId) + "," + bytes
                + "," + queueMs + "," + sipMs + "," + connectMs + "," + transferMs + "," + confirmMs + "," + elapsedMs
                + "," + result + "," + clean(detail) + "\n");
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace(',', ';').replace('\r', ' ').replace('\n', ' ');
    }
}
