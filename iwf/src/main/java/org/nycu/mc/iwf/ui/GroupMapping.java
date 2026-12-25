package org.nycu.mc.iwf.ui;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;

import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;


/** 舊的群組對照（groupconfig.json），只有沒使用的 GroupMappingEditor 會讀寫。正式的對照在 {@code GroupMappingManager}。 */
public class GroupMapping {
    private Map<String, LMRGroupInfo> mapping;

    public static class LMRGroupInfo {
        public String lmrName;
        public String lmrId;

        public LMRGroupInfo(String name, String id) {
            this.lmrName = name;
            this.lmrId = id;
        }

        public String getLmrName() {
            return lmrName;
        }

        public String getLmrId() {
            return lmrId;
        }

        public void setLmrName(String lmrName) {
            this.lmrName = lmrName;
        }

        public void setLmrId(String lmrId) {
            this.lmrId = lmrId;
        }

        @Override
        public String toString() {
            return "LMR名稱: " + lmrName + ", LMR ID: " + lmrId;
        }
    }

    public GroupMapping() {
        this.mapping = new HashMap<>();
    }

    public void put(String mcdataGroup, LMRGroupInfo info) {
        mapping.put(mcdataGroup, info);
    }

    public Map<String, LMRGroupInfo> getMapping() {
        return mapping;
    }

    public static GroupMapping loadFromFile(String path) {
        Gson gson = new Gson();
        try (FileReader reader = new FileReader(path)) {
            Type type = new TypeToken<Map<String, LMRGroupInfo>>() {}.getType();
            Map<String, LMRGroupInfo> map = gson.fromJson(reader, type);
            if (map == null) {
                map = new HashMap<>();
            }
            return new GroupMapping(map);
        } catch (IOException e) {
            e.printStackTrace();
            return new GroupMapping(new HashMap<>());
        }
    }
    
    public GroupMapping(Map<String, LMRGroupInfo> mapping) {
        this.mapping = mapping;
    }
    
    public void saveToFile(String path) {
        try (FileWriter writer = new FileWriter(path)) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(this.mapping, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public String getLmrIdByMcGroup(String groupName) {
        LMRGroupInfo info = mapping.get(groupName);
        return (info != null) ? info.getLmrId() : null;
    }

    public String getMcGroupByLmrId(String lmrId) {
        for (Map.Entry<String, LMRGroupInfo> entry : mapping.entrySet()) {
            if (entry.getValue().getLmrId().equals(lmrId)) {
                return entry.getKey(); // 回傳 group name
            }
        }
        return null; // 找不到對應的 group name
    }

}