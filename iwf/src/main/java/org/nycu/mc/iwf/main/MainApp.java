package org.nycu.mc.iwf.main;

import javax.swing.SwingUtilities;

import org.nycu.mc.iwf.radio.WebSocketRouter;

/** 程式進入點：讀取設定、連到無線電 server、開啟使用者選擇視窗。 */
public class MainApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ConfigLoader loader = new ConfigLoader("config.txt");
            WebSocketRouter router;
			try {
				router = new WebSocketRouter(loader.getRadioServerIp());
				// [暫停 LMR 連線；恢復時拿掉註解] router.connect("wss://"+loader.getRadioServerIp()+"/ws");
	            new MainUI(loader.getUsers(), router);  // 顯示主介面
			} catch (Throwable e) {
				
				e.printStackTrace();
			}
//            router.connect("wss://192.168.0.36:9091/ws");
            
        });
    }
}
