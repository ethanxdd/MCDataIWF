package org.nycu.mc.iwf.main;

import java.net.SocketException;
import java.util.HashMap;
import java.util.Map;

import org.nycu.mc.iwf.main.config.ClientConfig;
import org.nycu.mc.iwf.radio.WebSocketRouter;

/** 保存已啟動的 {@link UserSession}，以 deviceId 為 key；第一次取得時會建立並登入。由 MainUI 呼叫。 */
public class UserSessionManager {
    private Map<String, UserSession> sessionMap = new HashMap<>();
    private WebSocketRouter router;

    public UserSessionManager(WebSocketRouter router) {
        this.router = router;
    }

    public UserSession getOrCreateSession(ClientConfig config) {
//        return sessionMap.computeIfAbsent(config.getDisplayName(), id -> {
    	return sessionMap.computeIfAbsent(config.getDeviceId(), id -> {
            UserSession session = null;
			try {
				session = new UserSession(config, router);
			} catch (SocketException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
            router.registerSession(id, session); // 建立 WebSocket
            if (session != null) {
                session.login();   // 原本在 UserSession 建構子內自動 REGISTER，改到這裡明確呼叫
            }
            return session;
        });
    }

//    public void closeSession(String userId) {
//        UserSession session = sessionMap.remove(userId);
//        if (session != null) {
//            session.close();
//        }
//    }
//
//    public void closeAllSessions() {
//        for (UserSession session : sessionMap.values()) {
//            session.close();
//        }
//        sessionMap.clear();
//    }
}
