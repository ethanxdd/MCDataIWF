package org.nycu.mc.iwf.proxy;

import org.nycu.mc.iwf.Session.MediaSipSession;

/** 收到 server 的 RTCP Connect / Disconnect 時的通知，在 RTCP 收訊執行緒呼叫。 */
public interface OnRtcpConnectListener {
    void onConnect(MediaSipSession session);

    default void onDisconnect() {
    }
}
