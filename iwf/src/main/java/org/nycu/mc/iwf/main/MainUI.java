package org.nycu.mc.iwf.main;

import java.awt.GridLayout;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFrame;

import org.nycu.mc.iwf.main.config.ClientConfig;
import org.nycu.mc.iwf.radio.WebSocketRouter;
import org.nycu.mc.iwf.ui.GroupMappingEditor;
import org.nycu.mc.iwf.ui.UIManager;

/** 使用者選擇視窗：每個設定的使用者一個按鈕，按下後建立 {@link UserSession}、登入並開啟操作畫面。 */
public class MainUI extends JFrame {
    private UserSessionManager sessionManager;
    private UIManager uiManager;

    public MainUI(List<ClientConfig> userConfigs, WebSocketRouter router) {
        this.sessionManager = new UserSessionManager(router);
        this.uiManager = new UIManager();

        setTitle("MCData IWF");
        setLayout(new GridLayout(userConfigs.size(), 1));
        setSize(300, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        for (ClientConfig config : userConfigs) {
            JButton userButton = new JButton("啟動使用者：" + config.getDisplayName());
            add(userButton);

            userButton.addActionListener(e -> {
                UserSession session = sessionManager.getOrCreateSession(config);
                uiManager.showUI(config.getDisplayName(), session); // 僅這裡建立與顯示 UI
            });
        }
        
//        JButton mappingButton = new JButton("編輯 Group 對應設定");
//        add(mappingButton);
//        
//        mappingButton.addActionListener(e -> {
//            GroupMappingEditor.showEditor("groupconfig.json");  // 假設你的 editor 有靜態方法可呼叫
//        });

        setVisible(true);
    }
}