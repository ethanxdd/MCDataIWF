package org.nycu.mc.iwf.main;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.nycu.mc.iwf.main.config.ClientConfig;

/**
 * 讀取 config.txt，每行一個使用者，共 6 欄（見 docs/程式導覽.md 第 8 節）。
 * 欄位不足的行會略過。錯誤訊息只印行號，不印內容，因為檔案含有密碼。
 */
public class ConfigLoader {
    private List<ClientConfig> users = new ArrayList<>();
    private String Radioserverip = "";

    public ConfigLoader(String filePath) {
        loadConfig(filePath);
    }

    private void loadConfig(String filePath) {
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue; // 跳過空行和註解
                String[] parts = line.split(",");
                if (parts.length < 6) {
                    System.err.println(filePath + " 第 " + lineNo + " 行欄位不足（需要 6 欄），略過");   // 不印內容，裡面有密碼
                } else {
                    String displayName = parts[0].trim();
                    String password = parts[1].trim();
//                    String displayName = parts[2].trim();
                    String localip = parts[2].trim();
                    String serverip = parts[3].trim();
                    String radioserverip = parts[4].trim();
                    String deviceid = parts[5].trim();
                    Radioserverip = radioserverip;
                    users.add(new ClientConfig(displayName, password, localip, serverip, radioserverip, deviceid));
                }
            }
        } catch (IOException e) {
            System.err.println("讀取 config 檔案失敗：" + e.getMessage());
        }
    }

    public List<ClientConfig> getUsers() {
        return users;
    }
    
    public String getRadioServerIp() {
        return Radioserverip;
    }
}

