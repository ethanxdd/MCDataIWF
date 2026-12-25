package org.nycu.mc.iwf.main;


/** 舊程式，目前沒有使用。presence 續約由 {@code MCDataClient.startPresence} 排程。 */
public class SipPublishSender
extends Thread {
    private String TAG = "SipPublishSender";
    private boolean ctrl = true;
    private MCDataClient sipClient;
    private String status;
    private int expires;
    private String eTag;
    private String settingPublishETag;
    private String settingXml;

    public SipPublishSender(MCDataClient sipClient, String status, int expires) {
        this.sipClient = sipClient;
        this.status = status;
        this.expires = expires;
        this.eTag = null;
        this.settingPublishETag = null;
    }

    @Override
    public void run() {
        while (this.ctrl) {
            this.sipClient.sendPresencePublish(this.status, this.expires, this.eTag);
//            try {
//                if (this.expires >= 60) {
//                    Thread.sleep((long)(this.expires / 2) * 1000L);
//                    continue;
//                }
//                if (this.expires >= 60) continue;
//            }
//            catch (InterruptedException interruptedException) {
//                // empty catch block
//            }
            try {
                long sleepTime;
                
                // 使用 if-else 代替三元運算子
                if (this.expires > 0) {
                    sleepTime = (long)(this.expires / 2) * 1000L; // 正常狀況：過期時間的一半
                } else {
                    sleepTime = 5000L; // 安全機制：避免 expires <= 0 時發生死循環（睡 5 秒）
                }

                Thread.sleep(sleepTime);
            }
            catch (InterruptedException interruptedException) {
                // 收到中斷訊號時，重新標記中斷狀態，並準備安全退出迴圈
                Thread.currentThread().interrupt();
                break; 
            }
        }
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setETag(String eTag) {
        this.eTag = eTag;
    }

    public String getETag() {
        return this.eTag;
    }

    public void setSettingPublishETag(String settingPublishETag) {
        this.settingPublishETag = settingPublishETag;
    }

    public void setSettingXml(String settingXml) {
        this.settingXml = settingXml;
    }

    public void stopSend() {
        this.ctrl = false;
        this.expires = 0;
        if (!this.isInterrupted()) {
            this.sipClient.sendPresencePublish("closed", this.expires, this.eTag);
        }
        this.interrupt();
    }
}