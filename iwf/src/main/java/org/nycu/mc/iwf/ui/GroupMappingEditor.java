package org.nycu.mc.iwf.ui;

import java.awt.BorderLayout;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** 舊的群組對照編輯視窗，入口已移除。目前請直接編輯 groupmap.txt。 */
public class GroupMappingEditor extends JFrame {
    private GroupMapping groupMapping;
    private JTable table;
    private DefaultTableModel tableModel;
    private String filePath;

    public GroupMappingEditor(String filePath) {
        this.filePath = filePath;
        this.groupMapping = GroupMapping.loadFromFile(filePath);

        setTitle("群組對應編輯器");
        setSize(600, 400);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        String[] columnNames = {"MCData Group", "LMR Name", "LMR ID"};
        tableModel = new DefaultTableModel(columnNames, 0);
        table = new JTable(tableModel);

        // 載入資料
        for (Map.Entry<String, GroupMapping.LMRGroupInfo> entry : groupMapping.getMapping().entrySet()) {
            GroupMapping.LMRGroupInfo info = entry.getValue();
            tableModel.addRow(new Object[]{entry.getKey(), info.getLmrName(), info.getLmrId()});
        }


        // 儲存按鈕
        JButton saveButton = new JButton("儲存修改");
        saveButton.addActionListener(e -> saveToFile());

        add(new JScrollPane(table), BorderLayout.CENTER);
        add(saveButton, BorderLayout.SOUTH);
    }

    private void saveToFile() {
        Map<String, GroupMapping.LMRGroupInfo> newMap = new HashMap<>();

        for (int i = 0; i < tableModel.getRowCount(); i++) {
            String mcdata = (String) tableModel.getValueAt(i, 0);
            String lmrName = (String) tableModel.getValueAt(i, 1);
            String lmrId = (String) tableModel.getValueAt(i, 2);

            GroupMapping.LMRGroupInfo info = new GroupMapping.LMRGroupInfo(lmrName, lmrId);
            newMap.put(mcdata, info);
        }

        try (Writer writer = new FileWriter(filePath)) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(newMap, writer);
            JOptionPane.showMessageDialog(this, "儲存成功！");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "儲存失敗：" + e.getMessage());
        }
    }

    public static void showEditor(String filePath) {
        SwingUtilities.invokeLater(() -> {
            GroupMappingEditor editor = new GroupMappingEditor(filePath);
            editor.setVisible(true);
        });
    }
}
