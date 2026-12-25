package org.nycu.mc.iwf.main;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.HashMap;
import java.util.Map;

/** MC 群組與無線電群組編號的對照表，來源是執行目錄的 groupmap.txt。全部使用者共用，可由多個執行緒呼叫。 */
public class GroupMappingManager {
	private static GroupMappingManager instance;

    // 正向：groupUri → lmrId
    private Map<String, String> groupUriToLmrId = new HashMap<>();

    // 反向：lmrId → groupUri
    private Map<String, String> lmrIdToGroupUri = new HashMap<>();

    private static final String GROUP_MAP_FILE = "groupmap.txt";

    private GroupMappingManager() {
        reload();
    }

    public static synchronized GroupMappingManager getInstance() {
        if (instance == null) {
            instance = new GroupMappingManager();
        }
        return instance;
    }

    /* ========================
       對外查詢 API
       ======================== */

    public synchronized String getLmrIdByGroupUri(String groupUri) {
        return groupUriToLmrId.get(groupUri);
    }

    public synchronized String getGroupUriByLmrId(String lmrId) {
        return lmrIdToGroupUri.get(lmrId);
    }

    public synchronized boolean hasGroupUri(String groupUri) {
        return groupUriToLmrId.containsKey(groupUri);
    }

    /* ========================
       Reload & internal
       ======================== */

    public synchronized void reload() {
        Map<String, String> raw = readMappingTxt();

        groupUriToLmrId.clear();
        lmrIdToGroupUri.clear();

        for (Map.Entry<String, String> e : raw.entrySet()) {
            String groupUri = e.getKey();
            String lmrId = e.getValue();
//            System.out.println("[111]"+groupUri+", "+lmrId);
            groupUriToLmrId.put(groupUri, lmrId);

            // 若一個 lmrId 對多 group，可在這裡處理
            lmrIdToGroupUri.put(lmrId, groupUri);
        }

        System.out.println("[GroupMappingManager] mapping loaded: "
                + groupUriToLmrId.size());
    }

    /* ========================
       TXT 讀取（只在這裡）
       ======================== */

    private Map<String, String> readMappingTxt() {
        Map<String, String> map = new HashMap<>();
        File file = new File(GROUP_MAP_FILE);
        System.out.println(file.exists() + ", " + file.getAbsolutePath());

        if (!file.exists()) return map;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim(); // 去掉首尾空格
                if (line.isEmpty()) continue;

                // 移除可能多餘的尾逗號
                if (line.endsWith(",")) line = line.substring(0, line.length() - 1);

                // 只拆第一個逗號
                String[] parts = line.split(",", 2);
                if (parts.length != 2) {
                    System.out.println("[WARN] Invalid line, skip: " + line);
                    continue;
                }

                String groupUri = parts[0].trim();
                String lmrId = parts[1].trim();

                if (!groupUri.isEmpty() && !lmrId.isEmpty()) {
                    map.put(groupUri, lmrId);
                    System.out.println("[LOAD] " + groupUri + "," + lmrId);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return map;
    }
}