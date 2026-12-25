package org.nycu.mc.iwf.main;

/** 舊程式，目前沒有使用。REGISTER 續約由 {@code MCDataClient.login} 排程。 */
public class SipRegisterSender
extends Thread {
    private static final String TAG = "SipRegisterSender";
    private boolean registerCtrl = true;
    private MCDataClient sipClient;
    private static int expires;

    public SipRegisterSender(MCDataClient sipClient, int expires) {
        this.sipClient = sipClient;
        SipRegisterSender.expires = expires;
    }

    @Override
    public void run() {
        while (this.registerCtrl) {
            this.sipClient.sendRegister(expires);
//            try {
//                if (expires >= 60) {
//                    Thread.sleep((long)(expires / 2) * 1000L);
//                    continue;
//                }
//                if (expires >= 60) continue;
//            }
//            catch (InterruptedException interruptedException) {
//                // empty catch block
//            }
            try {
                long sleepTime;
                
                // 使用 if-else 代替三元運算子
                if (expires > 0) {
                    sleepTime = (long)(expires / 2) * 1000L; // 正常狀況：過期時間的一半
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

    public void stopSend() {
        this.registerCtrl = false;
        expires = 0;
        if (!this.isInterrupted()) {
            this.interrupt();
        }
    }

    public static int getExpires() {
        return expires;
    }
}

