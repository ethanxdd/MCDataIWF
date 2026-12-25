package org.nycu.mc.iwf.ui;

import org.nycu.mc.iwf.main.ExperimentLog;
import org.nycu.mc.iwf.main.FdHttpTransfer;
import org.nycu.mc.iwf.main.GroupMappingManager;
import org.nycu.mc.iwf.main.IncomingRequestDecision;
import org.nycu.mc.iwf.main.MCDataClient;
import org.nycu.mc.iwf.main.UserSession;

import gov.nist.javax.sip.message.SIPRequest;
import mcdataservice.FailedMessageInfo;
import mcdataservice.FailedMessageLogger;
//import ui.clientUI;
//import ui.clientUI;

import javax.sip.InvalidArgumentException;
import javax.sip.SipException;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;

import java.awt.*;
import java.awt.event.*;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import javax.swing.*;
import java.awt.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 一個使用者的操作畫面：登入、affiliation、SDS 與 FD 壓力測試。
 * <p>關閉視窗會停止壓測但不登出，之後可能再開啟，所以不可在關閉時停掉 affExecutor。
 * 網路動作在背景執行緒執行，元件只在 EDT 更新。
 * <p>createGroupcallPanel、creategroupmapPanel、createsdsmsrp、createSendFDPanel 目前沒有放進畫面。
 */
public class UserUI extends JFrame {
    private JPanel rightPanel;
    private CardLayout cardLayout;
    private Map<String, JPanel> functionPanels = new HashMap<>();
    private UserSession session;
    private static final String GROUP_MAP_FILE = "groupmap.txt";
//    private List<GroupInfo> groupInfoList = new ArrayList<>();
    private DefaultTableModel groupTableModel;
    private JTable groupTable;
    
    private File file1;
    private File file2;
    private File file3;

    public UserUI(UserSession session) {
        this.session = session;
        setTitle(session.getDisplayName()+" 操作介面");
        setSize(800, 500);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        // 關閉視窗時停止 SDS 排程，避免背景繼續傳送
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stopSDSScheduler();
                stopFDHttpStress();
                // affExecutor 不可關：UIManager 會重複使用這個視窗，再打開後還要能登入、登出、aff
            }
        });

        // 左邊：功能選單（用 JList 或按鈕面板）
//        String[] functions = {"login/out","groupmapping", "aff/deaff", "groupcall","sdsmsrp", "FD"};
        String[] functions = {"login/out", "aff/deaff", "SDS", "FD"};
        JList<String> functionList = new JList<>(functions);
        functionList.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        functionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JScrollPane leftScroll = new JScrollPane(functionList);
        leftScroll.setPreferredSize(new Dimension(150, 0));

        // 右邊：操作畫面面板（CardLayout）
        cardLayout = new CardLayout();
        rightPanel = new JPanel(cardLayout);

        // 加入各功能對應的畫面（Panel 可自訂）
        functionPanels.put("login/out", createSendMessagePanel());
//        functionPanels.put("groupmapping", creategroupmapPanel());
        functionPanels.put("aff/deaff", createAffDeaffPanel());
//        functionPanels.put("groupcall", createGroupcallPanel());
        functionPanels.put("SDS", createSendSDSPanel());
        functionPanels.put("FD", createFDHttpStressPanel());
        // HTTP（signalling）與 Media plane 共用同一個畫面
//        functionPanels.put("FD", createSendFDPanel());

        for (Map.Entry<String, JPanel> entry : functionPanels.entrySet()) {
            rightPanel.add(entry.getValue(), entry.getKey());
        }

        // 分割面板
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftScroll, rightPanel);
        splitPane.setDividerLocation(150);
        splitPane.setDividerSize(4);

        add(splitPane);

        // 點選切換功能畫面
        functionList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = functionList.getSelectedValue();
                cardLayout.show(rightPanel, selected);
            }
        });

        functionList.setSelectedIndex(0); // 預設選第一個
    }

    // ==== 各功能區塊 Panel 建立方法 ====

//    private JPanel createLoginPanel() {
//        JPanel panel = new JPanel();
//        panel.setLayout(new FlowLayout());
//
//        JButton loginBtn = new JButton("Log In");
//        loginBtn.addActionListener(e -> {
//            System.out.println("登入邏輯處理...");
//        });
//
//        JButton logoutBtn = new JButton("Log Out");
//        logoutBtn.addActionListener(e -> {
//            System.out.println("登出邏輯處理...");
//        });
//
//        panel.add(loginBtn);
//        panel.add(logoutBtn);
//        return panel;
//    }
    
//    private JPanel createaffdeaffPanel() {
//        JPanel panel = new JPanel();
//        panel.setLayout(new FlowLayout());
//
//        JButton loginBtn = new JButton("Log In");
//        loginBtn.addActionListener(e -> {
//        	try {
//				session.aff("2024_10_3_898260");
//			} catch (ParseException | InvalidArgumentException | SipException | IOException e1) {
//				// TODO Auto-generated catch block
//				e1.printStackTrace();
//			}
//        });
//
//        JButton logoutBtn = new JButton("Log Out");
//        logoutBtn.addActionListener(e -> {
//        	try {
//				session.deaff("2024_10_3_898260");
//			} catch (ParseException | InvalidArgumentException | SipException | IOException e1) {
//				// TODO Auto-generated catch block
//				e1.printStackTrace();
//			}
//        });
//
//        panel.add(loginBtn);
//        panel.add(logoutBtn);
//        return panel;
//    }
    
//    private JPanel createsdsmsrp() {
//        JPanel panel = new JPanel(new BorderLayout());
//
//        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
//
//        JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
//        JLabel receiverLabel = new JLabel("Receiver:");
//        JTextField receiverField = new JTextField(15); // 使用者輸入收件者
//        inputPanel.add(receiverLabel);
//        inputPanel.add(receiverField);
//        
//        JButton printsessioncount = new JButton("printsessioncount");
//        printsessioncount.addActionListener(e -> {
//            try {
//            	session.printsessioncount();
////            	session.printsessioncountsignalling();
//            } catch (Exception ex) {
//                ex.printStackTrace();
//            } catch (Throwable e1) {
//				// TODO Auto-generated catch block
//				e1.printStackTrace();
//			}
//        });
//        
//        JButton sendBtn = new JButton("SDS MSRP (持續傳送)");
//        sendBtn.addActionListener(e -> {
//            try {
////                String SDSmessage = "123";
//            	
//                String receiver = receiverField.getText().trim();
//                char[] chars = new char[1000];
//          	  	Arrays.fill(chars, 'A');
//          	  	String SDSmessage = new String(chars);
////                session.sendInviteMSRP("111", 70, SDSmessage, "one", "test2");
////                Thread.sleep(8000);
////                session.sendInviteMSRP("111", 70, SDSmessage, "one", "LMRRO1");
////                Thread.sleep(8000);
//                session.sendInviteMSRP("111", 70, SDSmessage, "one", "test1");
//                Thread.sleep(8000);
//
//                // 等待 MSRP TCP session 建立
////                Thread.sleep(5000); // 等待 8 秒，可依實際狀況調整
////                System.out.println("[sleep]");
//                // 排程：定期發送多筆 INVITE
//                final Instant startTime = Instant.now();
//                final long totalDurationSeconds = 10 * 3; // 3 分鐘
//                final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(200);
//                String username = session.getDisplayName();
//                String[] receivers = {"test1"};
////                String[] receivers = {"LMRRO1", "test2", "test1"};
//                ConcurrentHashMap<String, AtomicLong> receiverCountMap = new ConcurrentHashMap<>();
//
//                for (String rcv : receivers) {
//                    receiverCountMap.put(rcv, new AtomicLong(1));
//                }
//
//                final AtomicLong totalSendCount = new AtomicLong(0);
//                int pipelineCount = 1;
//
//                // 用來確保只印一次
//                AtomicBoolean printed = new AtomicBoolean(false);
//
//                for (int i = 0; i < pipelineCount; i++) {
//
//                    String myReceiver = receivers[i % receivers.length];
//
//                    Runnable sendTask = new Runnable() {
//                        @Override
//                        public void run() {
//                            try {
//                                Instant now = Instant.now();
//                                long elapsedSeconds = Duration.between(startTime, now).getSeconds();
//
//                                if (elapsedSeconds >= totalDurationSeconds) {
//
//                                    // 保證只有一條 pipeline 負責印出
//                                    if (printed.compareAndSet(false, true)) {
//
//                                        scheduler.shutdown();
//
//                                        System.out.println("======== 測試結束 ========");
//                                        System.out.println("每個 receiver 的發送次數：");
//                                        receiverCountMap.forEach((rcv, count) -> {
//                                            System.out.println("Receiver " + rcv + ": " + count.get());
//                                        });
//                                        System.out.println("總共發送次數：" + totalSendCount.get());
//                                    }
//                                    return; // 其他 pipeline exit
//                                }
////                                session.receiveMessage(SDSmessage, false, myReceiver, "IWF");
//                                session.sendInviteMSRP("111", 70, SDSmessage, "one", myReceiver);
//
//                                receiverCountMap.get(myReceiver).incrementAndGet();
//                                totalSendCount.incrementAndGet();
//
//                            } catch (Exception ex) {
//                                ex.printStackTrace();
//                            } catch (Throwable e) {
//								// TODO Auto-generated catch block
//								e.printStackTrace();
//							}
//                        }
//                    };
//
//                    scheduler.scheduleAtFixedRate(sendTask, 0, 10, TimeUnit.MILLISECONDS);
//                }
//
//            } catch (Exception ex) {
//                ex.printStackTrace();
//            } catch (Throwable e1) {
//				// TODO Auto-generated catch block
//				e1.printStackTrace();
//			}
//        });
//        
//        
//
//        // 加入到 panel
//        buttonPanel.add(sendBtn);
//        buttonPanel.add(printsessioncount);
//
//        // 組裝畫面
//        panel.add(inputPanel, BorderLayout.NORTH);
//        panel.add(buttonPanel, BorderLayout.SOUTH);
//
//        return panel;
//    	}

    private JPanel createsdsmsrp() {
        JPanel panel = new JPanel(new BorderLayout());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel receiverLabel = new JLabel("Receiver:");
        JTextField receiverField = new JTextField(15); // 使用者輸入收件者
        inputPanel.add(receiverLabel);
        inputPanel.add(receiverField);
        
        JButton printsessioncount = new JButton("printsessioncount");
        printsessioncount.addActionListener(e -> {
            try {
            	session.printsessioncount();
            	session.printsessioncountsignalling();
            } catch (Exception ex) {
                ex.printStackTrace();
            } catch (Throwable e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			}
        });
        
        JButton sendBtn = new JButton("SDS MSRP (持續傳送)");
        sendBtn.addActionListener(e -> {
            try {
//                String SDSmessage = "123";
            	
                String receiver = receiverField.getText().trim();
                char[] chars = new char[10];
          	  	Arrays.fill(chars, 'A');
          	  	String SDSmessage = new String(chars);
          	  	
                final Instant startTime = Instant.now();
                final long totalDurationSeconds = 60 * 60 * 4; 
                final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(200);
//                String[] receivers = {"LMRRO1", "test2", "test1"};
//                String[] receivers = {"2024_10_3_898260"};
                String[] receivers = {"test1"};
                


//                if (receiver.isEmpty()) {
//                    JOptionPane.showMessageDialog(panel, "請輸入 Receiver");
//                    return;
//                }
//
//                String[] receivers = {receiver};
                
                ConcurrentHashMap<String, AtomicLong> receiverCountMap = new ConcurrentHashMap<>();

                for (String rcv : receivers) {
                    receiverCountMap.put(rcv, new AtomicLong(0));
                }

                final AtomicLong totalSendCount = new AtomicLong(0);
                int pipelineCount = 1;

                // 用來確保只印一次
                AtomicBoolean printed = new AtomicBoolean(false);

                for (int i = 0; i < pipelineCount; i++) {

                    String myReceiver = receivers[i % receivers.length];

                    Runnable sendTask = new Runnable() {
                        @Override
                        public void run() {
                            try {
                                Instant now = Instant.now();
                                long elapsedSeconds = Duration.between(startTime, now).getSeconds();

                                // 檢查測試是否結束
                                if (elapsedSeconds >= totalDurationSeconds) {
                                    if (printed.compareAndSet(false, true)) {
                                        scheduler.shutdown();
                                        System.out.println("======== 測試結束 ========");
                                        System.out.println("每個 receiver 的發送次數：");
                                        receiverCountMap.forEach((rcv, count) -> {
                                            System.out.println("Receiver " + rcv + ": " + count.get());
                                        });
                                        System.out.println("總共發送次數：" + totalSendCount.get());
                                    }
                                    return;
                                }
                                session.sendMessageFromUI(myReceiver, SDSmessage);
                                totalSendCount.incrementAndGet();

                            } catch (Exception ex) {
                                ex.printStackTrace();
                            } catch (Throwable e) {
								// TODO Auto-generated catch block
//                            	System.out.println("[error]"+myReceiver);
								e.printStackTrace();
							}
                        }
                    };

                    scheduler.scheduleAtFixedRate(sendTask, 0, 50000, TimeUnit.MILLISECONDS);
                }

            } catch (Exception ex) {
                ex.printStackTrace();
            } catch (Throwable e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			}
        });
        
        

        // 加入到 panel
        buttonPanel.add(sendBtn);
        buttonPanel.add(printsessioncount);

        // 組裝畫面
        panel.add(inputPanel, BorderLayout.NORTH);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
	}




    
//    private JPanel createSendFDPanel() {
//        JPanel panel = new JPanel(new BorderLayout());
//        // 使用 GridBagLayout 可以讓排版更精準，這裡先用簡單的 GridLayout 演示
//        JPanel configPanel = new JPanel(new GridLayout(0, 3, 5, 5)); 
//
//        // --- 1. 目標設定 (Individual / Group) ---
//        JRadioButton oneToOneBtn = new JRadioButton("One-to-One", true);
//        JRadioButton groupBtn = new JRadioButton("Group", false);
//        ButtonGroup modeGroup = new ButtonGroup();
//        modeGroup.add(oneToOneBtn);
//        modeGroup.add(groupBtn);
//
//        JTextField receiverField = new JTextField("LMRRO1", 10);
//        JComboBox<String> groupComboBox = new JComboBox<>();
//        JButton refreshBtn = new JButton("Refresh Groups");
//
//        // 初始狀態
//        groupComboBox.setEnabled(false);
//        refreshBtn.setEnabled(false);
//
//        // 切換邏輯：選 One-to-One 鎖住 Group，反之亦然
//        oneToOneBtn.addActionListener(e -> {
//            receiverField.setEnabled(true);
//            groupComboBox.setEnabled(false);
//            refreshBtn.setEnabled(false);
//        });
//        groupBtn.addActionListener(e -> {
//            receiverField.setEnabled(false);
//            groupComboBox.setEnabled(true);
//            refreshBtn.setEnabled(true);
//        });
//
//        // --- 2. 檔案選擇 ---
//        JTextField filePathField = new JTextField(20);
//        JButton selectFileBtn = new JButton("Select File");
//        // 假設 chooseFile(JTextField field, int index) 是你現有的方法
//        selectFileBtn.addActionListener(e -> chooseFile(filePathField, 1));
//
//        // --- 3. 傳送參數 (間隔、持續時間、併發) ---
//        JTextField intervalField = new JTextField("20000", 5); // 間隔 ms
//        JTextField durationField = new JTextField("3600", 6);  // 持續秒數
//        JTextField concurrencyField = new JTextField("1", 5); // 同時發送數
//
//        // --- 4. 刷新群組清單邏輯 ---
//        refreshBtn.addActionListener(e -> {
//            try {
//                groupComboBox.removeAllItems();
//                session.getAllGroupDisplayName(session.getServerIp());
//                List<String> affiliatedGroups = session.getAffiliatedGroup(session.getDisplayName(), session.getServerIp());
//                HashMap<String, String> groupDict = session.getGroupdictionary();
//                for (String group : affiliatedGroups) {
//                    String fullURI = group + "@" + session.getServerIp();
//                    List<String> displayNames = getKeyList(groupDict, fullURI); // 你現有的反查方法
//                    groupComboBox.addItem(!displayNames.isEmpty() ? displayNames.get(0) : group);
//                }
//            } catch (Throwable ex) { ex.printStackTrace(); }
//        });
//
//        // --- 5. 放入面板 ---
//        configPanel.add(new JLabel("Mode:"));
//        JPanel radioWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
//        radioWrap.add(oneToOneBtn);
//        radioWrap.add(groupBtn);
//        configPanel.add(radioWrap);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Individual Receiver:"));
//        configPanel.add(receiverField);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Group List:"));
//        configPanel.add(groupComboBox);
//        configPanel.add(refreshBtn);
//
//        configPanel.add(new JLabel("Select File:"));
//        configPanel.add(filePathField);
//        configPanel.add(selectFileBtn);
//
//        configPanel.add(new JLabel("Interval (ms):"));
//        configPanel.add(intervalField);
//        configPanel.add(new JLabel("每隔多久傳一次"));
//
//        configPanel.add(new JLabel("Duration (sec):"));
//        configPanel.add(durationField);
//        configPanel.add(new JLabel("總測試時長"));
//
//        configPanel.add(new JLabel("Concurrency:"));
//        configPanel.add(concurrencyField);
//        configPanel.add(new JLabel("同時傳送任務數"));
//
//        // --- 6. 發送按鈕邏輯 ---
//        ActionListener startAction = e -> {
//            try {
//                String finalTarget;
//                String modeType;
//                String groupNameParam = "";
//
//                if (oneToOneBtn.isSelected()) {
//                    finalTarget = receiverField.getText().trim();
//                    modeType = "one";
//                } else {
//                    String selectedDisplayName = (String) groupComboBox.getSelectedItem();
//                    HashMap<String, String> groupDict = session.getGroupdictionary();
//                    String groupURI = groupDict.get(selectedDisplayName);
//                    if (groupURI == null) return;
//                    
//                    finalTarget = groupURI.split("@")[0]; 
//                    groupNameParam = finalTarget;
//                    modeType = "group";
//                }
//
//                String protocol = e.getActionCommand().contains("HTTP") ? "HTTP" : "MEDIA";
//
//                // 調用排程器
//                startFDScheduler(
//                    finalTarget,
//                    Long.parseLong(intervalField.getText().trim()),
//                    Long.parseLong(durationField.getText().trim()),
//                    Integer.parseInt(concurrencyField.getText().trim()),
//                    protocol,
//                    groupNameParam,
//                    modeType
//                );
//                
//                JOptionPane.showMessageDialog(panel, "Started " + protocol + " FD Scheduler to " + finalTarget);
//
//            } catch (Exception ex) {
//                JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
//                ex.printStackTrace();
//            }
//        };
//
//        JButton sendBtnHTTP = new JButton("Start FD HTTP");
//        JButton sendBtnMedia = new JButton("Start FD Media Plane");
//        sendBtnHTTP.addActionListener(startAction);
//        sendBtnMedia.addActionListener(startAction);
//
//        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
//        actionPanel.add(sendBtnHTTP);
//        actionPanel.add(sendBtnMedia);
//
//        panel.add(configPanel, BorderLayout.CENTER);
//        panel.add(actionPanel, BorderLayout.SOUTH);
//
//        return panel;
//    }
 
//    private JPanel createSendFDPanel() {
//        JPanel panel = new JPanel(new BorderLayout());
//        // 使用 GridBagLayout 可以讓排版更精準，這裡先用簡單的 GridLayout 演示
//        JPanel configPanel = new JPanel(new GridLayout(0, 3, 5, 5)); 
//
//        // --- 1. 目標設定 (Individual / Group) ---
//        JRadioButton oneToOneBtn = new JRadioButton("One-to-One", true);
//        JRadioButton groupBtn = new JRadioButton("Group", false);
//        ButtonGroup modeGroup = new ButtonGroup();
//        modeGroup.add(oneToOneBtn);
//        modeGroup.add(groupBtn);
//
//        JTextField receiverField = new JTextField("LMRRO1", 10);
//        JComboBox<String> groupComboBox = new JComboBox<>();
//        JButton refreshBtn = new JButton("Refresh Groups");
//
//        // 初始狀態
//        groupComboBox.setEnabled(false);
//        refreshBtn.setEnabled(false);
//
//        // 切換邏輯：選 One-to-One 鎖住 Group，反之亦然
//        oneToOneBtn.addActionListener(e -> {
//            receiverField.setEnabled(true);
//            groupComboBox.setEnabled(false);
//            refreshBtn.setEnabled(false);
//        });
//        groupBtn.addActionListener(e -> {
//            receiverField.setEnabled(false);
//            groupComboBox.setEnabled(true);
//            refreshBtn.setEnabled(true);
//        });
//
//        // --- 2. 檔案選擇 ---
//        JTextField filePathField = new JTextField(20);
//        JButton selectFileBtn = new JButton("Select File");
//        // 假設 chooseFile(JTextField field, int index) 是你現有的方法
//        selectFileBtn.addActionListener(e -> chooseFile(filePathField, 1));
//
//        // --- 3. 傳送參數 (間隔、持續時間、併發) ---
//        JTextField intervalField = new JTextField("20000", 5); // 間隔 ms
//        JTextField durationField = new JTextField("3600", 6);  // 持續秒數
//        JTextField concurrencyField = new JTextField("1", 5); // 同時發送數
//
//        // --- 4. 刷新群組清單邏輯 ---
//        refreshBtn.addActionListener(e -> {
//            try {
//                groupComboBox.removeAllItems();
//                session.getAllGroupDisplayName(session.getServerIp());
//                List<String> affiliatedGroups = session.getAffiliatedGroup(session.getDisplayName(), session.getServerIp());
//                HashMap<String, String> groupDict = session.getGroupdictionary();
//                for (String group : affiliatedGroups) {
//                    String fullURI = group + "@" + session.getServerIp();
//                    List<String> displayNames = getKeyList(groupDict, fullURI); // 你現有的反查方法
//                    groupComboBox.addItem(!displayNames.isEmpty() ? displayNames.get(0) : group);
//                }
//            } catch (Throwable ex) { ex.printStackTrace(); }
//        });
//
//        // --- 5. 放入面板 ---
//        configPanel.add(new JLabel("Mode:"));
//        JPanel radioWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
//        radioWrap.add(oneToOneBtn);
//        radioWrap.add(groupBtn);
//        configPanel.add(radioWrap);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Individual Receiver:"));
//        configPanel.add(receiverField);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Group List:"));
//        configPanel.add(groupComboBox);
//        configPanel.add(refreshBtn);
//
//        configPanel.add(new JLabel("Select File:"));
//        configPanel.add(filePathField);
//        configPanel.add(selectFileBtn);
//
//        configPanel.add(new JLabel("Interval (ms):"));
//        configPanel.add(intervalField);
//        configPanel.add(new JLabel("每隔多久傳一次"));
//
//        configPanel.add(new JLabel("Duration (sec):"));
//        configPanel.add(durationField);
//        configPanel.add(new JLabel("總測試時長"));
//
//        configPanel.add(new JLabel("Concurrency:"));
//        configPanel.add(concurrencyField);
//        configPanel.add(new JLabel("同時傳送任務數"));
//
//     // --- 6. 發送按鈕邏輯 ---
//        ActionListener startAction = e -> {
//            try {
//                // 檢查檔案是否已選擇
//                String filePath = filePathField.getText().trim();
//
//
//                String finalTarget;
//                String modeType;
//                String groupNameParam = "";
//
//                if (oneToOneBtn.isSelected()) {
//                    finalTarget = receiverField.getText().trim();
//                    modeType = "one";
//                } else {
//                    String selectedDisplayName = (String) groupComboBox.getSelectedItem();
//                    HashMap<String, String> groupDict = session.getGroupdictionary();
//                    String groupURI = groupDict.get(selectedDisplayName);
//                    if (groupURI == null) return;
//                    
//                    finalTarget = groupURI.split("@")[0]; 
//                    groupNameParam = finalTarget;
//                    modeType = "group";
//                }
//
//                // 判斷傳送協議
//                String command = e.getActionCommand();
//                String protocol;
//                protocol = command;
//                long interval = Long.parseLong(intervalField.getText().trim());
//                long totalGroups = Long.parseLong(durationField.getText().trim()); // 或是你的總並發/群組數變數
//                long totalInviteTimeMs = totalGroups * interval;
//                // 調用排程器
//                startFDScheduler(
//                    finalTarget,
//                    Long.parseLong(intervalField.getText().trim()),
//                    Long.parseLong(durationField.getText().trim()),
//                    Integer.parseInt(concurrencyField.getText().trim()),
//                    protocol,
//                    groupNameParam,
//                    modeType
//                );
//
//                JOptionPane.showMessageDialog(panel, "Started [" + protocol + "] FD Scheduler (Mode: " + command + ") to " + finalTarget);
//
//            } catch (Exception ex) {
//                JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
//                ex.printStackTrace();
//            }
//        };
//
//        // 建立三個功能按鈕
//        JButton sendBtnHTTP = new JButton("Start FD HTTP");
//        JButton sendBtnMedia = new JButton("Start FD Media Plane");
//        JButton sendBtnAuto = new JButton("Start Auto (Size-based)");
//
//        // 設定 ActionCommand 用於邏輯判斷
//        sendBtnHTTP.setActionCommand("HTTP");
//        sendBtnMedia.setActionCommand("MEDIA");
//        sendBtnAuto.setActionCommand("AUTO");
//
//        // 綁定同一個監聽器
//        sendBtnHTTP.addActionListener(startAction);
//        sendBtnMedia.addActionListener(startAction);
//        sendBtnAuto.addActionListener(startAction);
//
//        // 將按鈕加入下方控制面板
//        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
//        actionPanel.add(sendBtnHTTP);
//        actionPanel.add(sendBtnMedia);
//        actionPanel.add(sendBtnAuto); // 新增自動按鈕
//
//        panel.add(configPanel, BorderLayout.CENTER);
//        panel.add(actionPanel, BorderLayout.SOUTH);
//
//        return panel;
//    }
//    
    private JPanel createSendFDPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        // 使用 GridBagLayout 可以讓排版更精準，這裡先用簡單的 GridLayout 演示
        JPanel configPanel = new JPanel(new GridLayout(0, 3, 5, 5)); 

        // --- 1. 目標設定 (Individual / Group) ---
        JRadioButton oneToOneBtn = new JRadioButton("One-to-One", true);
        JRadioButton groupBtn = new JRadioButton("Group", false);
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(oneToOneBtn);
        modeGroup.add(groupBtn);

        JTextField receiverField = new JTextField("LMRRO1", 10);
        JComboBox<String> groupComboBox = new JComboBox<>();
        JButton refreshBtn = new JButton("Refresh Groups");

        // 初始狀態
        groupComboBox.setEnabled(false);
        refreshBtn.setEnabled(false);

        // 切換邏輯：選 One-to-One 鎖住 Group，反之亦然
        oneToOneBtn.addActionListener(e -> {
            receiverField.setEnabled(true);
            groupComboBox.setEnabled(false);
            refreshBtn.setEnabled(false);
        });
        groupBtn.addActionListener(e -> {
            receiverField.setEnabled(false);
            groupComboBox.setEnabled(true);
            refreshBtn.setEnabled(true);
        });

        // --- 2. 檔案選擇 ---
        JTextField filePathField = new JTextField(20);
        JButton selectFileBtn = new JButton("Select File");
        selectFileBtn.addActionListener(e -> chooseFile(filePathField, 1));

        // --- 3. 傳送參數 (間隔、持續時間、併發) ---
        JTextField intervalField = new JTextField("20000", 5); // 間隔 ms
        JTextField durationField = new JTextField("3600", 6);  // 持續秒數
        JTextField concurrencyField = new JTextField("1", 5); // 同時發送數

        // --- 4. 刷新群組清單邏輯 ---
        mcdataGroupCombos.add(groupComboBox);
        refreshBtn.addActionListener(e -> refreshMcdataGroups(groupComboBox, refreshBtn));

        // --- 5. 放入面板 ---
        configPanel.add(new JLabel("Mode:"));
        JPanel radioWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        radioWrap.add(oneToOneBtn);
        radioWrap.add(groupBtn);
        configPanel.add(radioWrap);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Individual Receiver:"));
        configPanel.add(receiverField);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Group List:"));
        configPanel.add(groupComboBox);
        configPanel.add(refreshBtn);

        configPanel.add(new JLabel("Select File:"));
        configPanel.add(filePathField);
        configPanel.add(selectFileBtn);

        configPanel.add(new JLabel("Interval (ms):"));
        configPanel.add(intervalField);
        configPanel.add(new JLabel("每隔多久傳一次"));

        configPanel.add(new JLabel("Duration (sec):"));
        configPanel.add(durationField);
        configPanel.add(new JLabel("總測試時長"));

        configPanel.add(new JLabel("Concurrency:"));
        configPanel.add(concurrencyField);
        configPanel.add(new JLabel("同時傳送任務數"));

        // --- 6. 核心任務邏輯 (抽出來做為單次執行) ---
        Runnable executeTask = () -> {
            try {
                String filePath = filePathField.getText().trim();
                String finalTarget;
                String modeType;
                String groupNameParam = "";

                if (oneToOneBtn.isSelected()) {
                    finalTarget = receiverField.getText().trim();
                    modeType = "one";
                } else {
                    String selectedDisplayName = (String) groupComboBox.getSelectedItem();
                    HashMap<String, String> groupDict = session.getGroupdictionary();
                    String groupURI = groupDict.get(selectedDisplayName);
                    if (groupURI == null) return;
                    
                    finalTarget = groupURI.split("@")[0]; 
                    groupNameParam = finalTarget;
                    modeType = "group";
                }

                // 這邊以 actionCommand 紀錄目前的 protocol，也可改由外部傳入
                String protocol = "HTTP"; // 預設值，後面會依據按鈕觸發情境代入

                // 呼叫排程器
                startFDScheduler(
                    finalTarget,
                    Long.parseLong(intervalField.getText().trim()),
                    Long.parseLong(durationField.getText().trim()),
                    Integer.parseInt(concurrencyField.getText().trim()),
                    protocol,
                    groupNameParam,
                    modeType
                );

            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
                ex.printStackTrace();
            }
        };

        // --- 7. 發送按鈕觸發邏輯 ---
        ActionListener startAction = e -> {
            String command = e.getActionCommand(); // HTTP, MEDIA, 或 AUTO

            if ("HTTP".equals(command) || "MEDIA".equals(command)) {
                // 設定重複次數與計數器
                final int maxRuns = 100;
                final int intervalMs = 10;

                javax.swing.Timer timer = new javax.swing.Timer(intervalMs, null);
                final int[] runCount = {0};

                timer.addActionListener(evt -> {
                    runCount[0]++;
                    
                    // 執行傳送邏輯
                    try {
                        String filePath = filePathField.getText().trim();
                        String finalTarget;
                        String modeType;
                        String groupNameParam = "";

                        if (oneToOneBtn.isSelected()) {
                            finalTarget = receiverField.getText().trim();
                            modeType = "one";
                        } else {
                            String selectedDisplayName = (String) groupComboBox.getSelectedItem();
                            HashMap<String, String> groupDict = session.getGroupdictionary();
                            String groupURI = groupDict.get(selectedDisplayName);
                            if (groupURI != null) {
                                finalTarget = groupURI.split("@")[0]; 
                                groupNameParam = finalTarget;
                                modeType = "group";
                            } else {
                                timer.stop();
                                return;
                            }
                        }

                        startFDScheduler(
                            finalTarget,
                            Long.parseLong(intervalField.getText().trim()),
                            Long.parseLong(durationField.getText().trim()),
                            Integer.parseInt(concurrencyField.getText().trim()),
                            command, // 使用 "HTTP" 或 "MEDIA"
                            groupNameParam,
                            modeType
                        );
                        
                    } catch (Exception ex) {
                        timer.stop();
                        JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
                        ex.printStackTrace();
                    }

                    // 當達到 3 次時停止 Timer
                    if (runCount[0] >= maxRuns) {
                        timer.stop();
                        JOptionPane.showMessageDialog(panel, "Started [" + command + "] FD Scheduler 3 times (Interval: 50ms)");
                    }
                });

                // 啟動定時器
                timer.start();

            } else {
                // 單次執行的情況 (例如 AUTO)
                try {
                    String finalTarget;
                    String modeType;
                    String groupNameParam = "";

                    if (oneToOneBtn.isSelected()) {
                        finalTarget = receiverField.getText().trim();
                        modeType = "one";
                    } else {
                        String selectedDisplayName = (String) groupComboBox.getSelectedItem();
                        HashMap<String, String> groupDict = session.getGroupdictionary();
                        String groupURI = groupDict.get(selectedDisplayName);
                        if (groupURI == null) return;
                        
                        finalTarget = groupURI.split("@")[0]; 
                        groupNameParam = finalTarget;
                        modeType = "group";
                    }

                    startFDScheduler(
                        finalTarget,
                        Long.parseLong(intervalField.getText().trim()),
                        Long.parseLong(durationField.getText().trim()),
                        Integer.parseInt(concurrencyField.getText().trim()),
                        command,
                        groupNameParam,
                        modeType
                    );

                    JOptionPane.showMessageDialog(panel, "Started [" + command + "] FD Scheduler to " + finalTarget);

                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
                    ex.printStackTrace();
                }
            }
        };

        // 建立三個功能按鈕
        JButton sendBtnHTTP = new JButton("Start FD HTTP");
        JButton sendBtnMedia = new JButton("Start FD Media Plane");
        JButton sendBtnAuto = new JButton("Start Auto (Size-based)");

        // 設定 ActionCommand 用於邏輯判斷
        sendBtnHTTP.setActionCommand("HTTP");
        sendBtnMedia.setActionCommand("MEDIA");
        sendBtnAuto.setActionCommand("AUTO");

        // 綁定監聽器
        sendBtnHTTP.addActionListener(startAction);
        sendBtnMedia.addActionListener(startAction);
        sendBtnAuto.addActionListener(startAction);

        // 將按鈕加入下方控制面板
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actionPanel.add(sendBtnHTTP);
        actionPanel.add(sendBtnMedia);
        actionPanel.add(sendBtnAuto);

        panel.add(configPanel, BorderLayout.CENTER);
        panel.add(actionPanel, BorderLayout.SOUTH);

        return panel;
    }
    
    private JPanel createSendSDSPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel configPanel = new JPanel(new GridLayout(0, 3, 5, 5)); 

        // --- 1. 目標設定 (Individual / Group) ---
        JRadioButton oneToOneBtn = new JRadioButton("One-to-One", true);
        JRadioButton groupBtn = new JRadioButton("Group", false);
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(oneToOneBtn);
        modeGroup.add(groupBtn);

        JTextField receiverField = new JTextField("LMRRO1", 10);
        JTextField receiverField2 = new JTextField("", 10);   // 第二個目標，可留空
        receiverField2.setToolTipText("可留空；填了就兩個目標各自用相同 Rate 傳送");
        JComboBox<String> groupComboBox = new JComboBox<>();
        JButton refreshBtn = new JButton("Refresh Groups");

        // 初始狀態
        groupComboBox.setEnabled(false);
        refreshBtn.setEnabled(false);

        // 切換邏輯：選 One-to-One 鎖住 Group，反之亦然
        oneToOneBtn.addActionListener(e -> {
            receiverField.setEnabled(true);
            receiverField2.setEnabled(true);
            groupComboBox.setEnabled(false);
            refreshBtn.setEnabled(false);
        });
        groupBtn.addActionListener(e -> {
            receiverField.setEnabled(false);
            receiverField2.setEnabled(false);
            groupComboBox.setEnabled(true);
            refreshBtn.setEnabled(true);
        });

        // --- 2. 訊息內容輸入 ---
        JTextField messageField = new JTextField("", 20);
        messageField.setToolTipText("若留空，預設傳送 1000 個 A 的字串");

        // --- 3. 傳送參數 (間隔、持續時間、併發) ---
        JTextField rateField = new JTextField("500", 5);        // 目標速率 (msg/s)
        JTextField durationField = new JTextField("14400", 6);  // 持續秒數 (預設 4 小時)
        JLabel sdsStatusLabel = new JLabel("已送出: 0    目前速率: 0 msg/s");

        // --- 4. 刷新群組清單邏輯 ---
        mcdataGroupCombos.add(groupComboBox);
        refreshBtn.addActionListener(e -> refreshMcdataGroups(groupComboBox, refreshBtn));

        // --- 5. 放入面板配置 ---
        configPanel.add(new JLabel("Mode:"));
        JPanel radioWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        radioWrap.add(oneToOneBtn);
        radioWrap.add(groupBtn);
        configPanel.add(radioWrap);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Individual Receiver:"));
        configPanel.add(receiverField);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Individual Receiver 2:"));
        configPanel.add(receiverField2);
        configPanel.add(new JLabel("可留空；填了總速率 = Rate x 2"));

        configPanel.add(new JLabel("Group List:"));
        configPanel.add(groupComboBox);
        configPanel.add(refreshBtn);

        configPanel.add(new JLabel("SDS Message:"));
        configPanel.add(messageField);
        configPanel.add(new JLabel("預設為 1000 個 'A'"));

        configPanel.add(new JLabel("Rate (msg/s):"));
        configPanel.add(rateField);
        configPanel.add(new JLabel("每秒傳送則數"));

        configPanel.add(new JLabel("Duration (sec):"));
        configPanel.add(durationField);
        configPanel.add(new JLabel("總測試時長(秒)"));


        // --- 6. 發送按鈕邏輯 ---
        ActionListener startAction = e -> {
            try {
                String finalTarget;
                String modeType;
                List<String> targets = new ArrayList<>();

                if (oneToOneBtn.isSelected()) {
                    finalTarget = receiverField.getText().trim();
                    modeType = "one";
                    String second = receiverField2.getText().trim();
                    if (!finalTarget.isEmpty()) targets.add(finalTarget);
                    if (!second.isEmpty() && !second.equals(finalTarget)) targets.add(second);
                    if (finalTarget.isEmpty() && !second.isEmpty()) finalTarget = second;
                } else {
                    String selectedDisplayName = (String) groupComboBox.getSelectedItem();
                    HashMap<String, String> groupDict = session.getGroupdictionary();
                    String groupURI = groupDict.get(selectedDisplayName);
                    if (groupURI == null) {
                        JOptionPane.showMessageDialog(panel, "請選擇有效的群組！");
                        return;
                    }
                    finalTarget = groupURI.split("@")[0];
                    modeType = "group";
                    targets.add(finalTarget);
                }

                if (finalTarget.isEmpty()) {
                    JOptionPane.showMessageDialog(panel, "Receiver/Group 不能為空！");
                    return;
                }

                // 準備訊息內容，若空白則生成 10 個 'A'
                String sdsMessage = messageField.getText().trim();
                if (sdsMessage.isEmpty()) {
                    char[] chars = new char[1000];
                    Arrays.fill(chars, 'A');
                    sdsMessage = new String(chars);
                }

                String actionType = e.getActionCommand(); // "INVITE_MSRP" 或 "UI_MESSAGE"
                int rate = Integer.parseInt(rateField.getText().trim());
                long duration = Long.parseLong(durationField.getText().trim());
                if (rate <= 0 || duration <= 0) {
                    JOptionPane.showMessageDialog(panel, "Rate 與 Duration 必須大於 0！");
                    return;
                }

                // 啟動 SDS 定時任務
                startSDSScheduler(targets, sdsMessage, rate, duration, actionType, modeType, sdsStatusLabel);

                JOptionPane.showMessageDialog(panel, "Started SDS [" + actionType + "] Scheduler to " + targets
                        + "（總速率 " + (rate * targets.size()) + " msg/s）");

            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
                ex.printStackTrace();
            }
        };

        // 建立兩種傳送方式的按鈕
        JButton sendBtnInviteMSRP = new JButton("Start SDS (Invite MSRP)");
        JButton sendBtnUIMessage = new JButton("Start SDS (UI Message)");

        // 設定 ActionCommand 用於判斷呼叫哪個 API
        sendBtnInviteMSRP.setActionCommand("INVITE_MSRP");
        sendBtnUIMessage.setActionCommand("UI_MESSAGE");

        // 綁定監聽器
        sendBtnInviteMSRP.addActionListener(startAction);
        sendBtnUIMessage.addActionListener(startAction);

        // 按鈕控制面板
        JButton stopBtn = new JButton("Stop");
        stopBtn.addActionListener(ev -> stopSDSScheduler());

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actionPanel.add(sendBtnInviteMSRP);
        actionPanel.add(sendBtnUIMessage);
        actionPanel.add(stopBtn);
        actionPanel.add(createNewLogFolderButton(panel));
        actionPanel.add(createLogLocationButton(panel));

        JPanel southPanel = new JPanel(new BorderLayout());
        sdsStatusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        southPanel.add(sdsStatusLabel, BorderLayout.NORTH);
        southPanel.add(actionPanel, BorderLayout.SOUTH);

        panel.add(configPanel, BorderLayout.CENTER);
        panel.add(southPanel, BorderLayout.SOUTH);

        return panel;
    }

    // =====================================================================
    // FD using HTTP 壓測（做法同 SDS：固定速率排程 + 每 5 秒統計 + Stop）
    // =====================================================================
    private JPanel createFDHttpStressPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel configPanel = new JPanel(new GridLayout(0, 3, 5, 5));

        JRadioButton oneToOneBtn = new JRadioButton("One-to-One", true);
        JRadioButton groupBtn = new JRadioButton("Group", false);
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(oneToOneBtn);
        modeGroup.add(groupBtn);

        JTextField receiverField = new JTextField("LMRRO1", 10);
        JTextField receiverField2 = new JTextField("", 10);   // 第二個目標，可留空（同 SDS）
        receiverField2.setToolTipText("可留空；填了就兩個目標各自用相同 Rate 傳送");
        JComboBox<String> groupComboBox = new JComboBox<>();
        JButton refreshBtn = new JButton("Refresh Groups");
        groupComboBox.setEnabled(false);
        refreshBtn.setEnabled(false);
        oneToOneBtn.addActionListener(e -> {
            receiverField.setEnabled(true);
            receiverField2.setEnabled(true);
            groupComboBox.setEnabled(false);
            refreshBtn.setEnabled(false);
        });
        groupBtn.addActionListener(e -> {
            receiverField.setEnabled(false);
            receiverField2.setEnabled(false);
            groupComboBox.setEnabled(true);
            refreshBtn.setEnabled(true);
        });
        mcdataGroupCombos.add(groupComboBox);
        refreshBtn.addActionListener(e -> refreshMcdataGroups(groupComboBox, refreshBtn));

        JTextField filePathField = new JTextField("", 20);
        filePathField.setToolTipText("留空：不產生檔案，直接送合成資料（大小用 File Size）");
        JButton selectFileBtn = new JButton("Select File");
        selectFileBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
                filePathField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        JTextField sizeField = new JTextField("600", 6);         // KB，預設 600 KB
        JTextField rateField = new JTextField("10", 5);          // files/s，可有小數
        JTextField maxInFlightField = new JTextField("50", 5);   // 同時上傳上限
        JTextField durationField = new JTextField("600", 6);     // 秒
        JCheckBox notifyBox = new JCheckBox("HTTP：上傳後送 SIP 通知", true);
        JCheckBox keepAliveBox = new JCheckBox("HTTP：Keep-Alive", true);
        JLabel statusLabel = new JLabel("成功: 0  失敗: 0  目前速率: 0 files/s  進行中: 0  略過: 0");

        configPanel.add(new JLabel("Mode:"));
        JPanel radioWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        radioWrap.add(oneToOneBtn);
        radioWrap.add(groupBtn);
        configPanel.add(radioWrap);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Individual Receiver:"));
        configPanel.add(receiverField);
        configPanel.add(new JLabel(""));

        configPanel.add(new JLabel("Individual Receiver 2:"));
        configPanel.add(receiverField2);
        configPanel.add(new JLabel("可留空；填了總速率 = Rate x 2"));

        configPanel.add(new JLabel("Group List:"));
        configPanel.add(groupComboBox);
        configPanel.add(refreshBtn);

        configPanel.add(new JLabel("File (可留空):"));
        configPanel.add(filePathField);
        configPanel.add(selectFileBtn);

        configPanel.add(new JLabel("File Size (KB):"));
        configPanel.add(sizeField);
        configPanel.add(new JLabel("留空 File 時使用，不寫硬碟"));

        configPanel.add(new JLabel("Rate (files/s):"));
        configPanel.add(rateField);
        configPanel.add(new JLabel("每個目標每秒傳幾個，可填 0.5"));

        configPanel.add(new JLabel("Max In-Flight:"));
        configPanel.add(maxInFlightField);
        configPanel.add(new JLabel("同時傳送上限（所有目標合計）"));

        configPanel.add(new JLabel("Duration (sec):"));
        configPanel.add(durationField);
        configPanel.add(new JLabel("總測試時長(秒)"));

        configPanel.add(notifyBox);
        configPanel.add(keepAliveBox);
        configPanel.add(new JLabel("這兩項只對 HTTP 有效"));

        // 同 SDS：每種傳送方式一個 Start 按鈕
        JButton startMediaBtn = new JButton("Start FD (Media Plane)");
        JButton startHttpBtn = new JButton("Start FD (HTTP)");
        JButton stopBtn = new JButton("Stop");
        ActionListener startAction = e -> {
            boolean mediaPlane = e.getSource() == startMediaBtn;
            try {
                List<String> targets = new ArrayList<>();
                String modeType;
                String groupName = "";
                if (oneToOneBtn.isSelected()) {
                    String first = receiverField.getText().trim();
                    String second = receiverField2.getText().trim();
                    if (!first.isEmpty()) targets.add(first);
                    if (!second.isEmpty() && !second.equals(first)) targets.add(second);
                    modeType = "one";
                } else {
                    String selectedDisplayName = (String) groupComboBox.getSelectedItem();
                    String groupURI = session.getGroupdictionary().get(selectedDisplayName);
                    if (groupURI == null) {
                        JOptionPane.showMessageDialog(panel, "請選擇有效的群組！");
                        return;
                    }
                    groupName = groupURI.split("@")[0];
                    targets.add(groupName);
                    modeType = "group";
                }
                if (targets.isEmpty()) {
                    JOptionPane.showMessageDialog(panel, "Receiver/Group 不能為空！");
                    return;
                }

                FdHttpTransfer.Source src;
                String sizeTag;
                String path = filePathField.getText().trim();
                if (!path.isEmpty()) {
                    File f = new File(path);
                    if (!f.isFile()) {
                        JOptionPane.showMessageDialog(panel, "檔案不存在：" + path);
                        return;
                    }
                    src = FdHttpTransfer.Source.ofFile(f);   // 只讀不刪，每次串流讀
                    sizeTag = (f.length() / 1024) + "KB";
                } else {
                    long kb = Long.parseLong(sizeField.getText().trim());
                    if (kb <= 0) {
                        JOptionPane.showMessageDialog(panel, "File Size 必須大於 0！");
                        return;
                    }
                    src = FdHttpTransfer.Source.synthetic(kb * 1024L);
                    sizeTag = kb + "KB";
                }
                double rate = Double.parseDouble(rateField.getText().trim());
                int maxInFlight = Integer.parseInt(maxInFlightField.getText().trim());
                long duration = Long.parseLong(durationField.getText().trim());
                if (rate <= 0 || maxInFlight <= 0 || duration <= 0) {
                    JOptionPane.showMessageDialog(panel, "Rate、Max In-Flight、Duration 必須大於 0！");
                    return;
                }
                startFDHttpStress(targets, groupName, modeType, src, sizeTag, rate, maxInFlight, duration,
                        notifyBox.isSelected(), keepAliveBox.isSelected(), mediaPlane, statusLabel);
                JOptionPane.showMessageDialog(panel, "Started FD [" + (mediaPlane ? "Media Plane" : "HTTP") + "] to " + targets
                        + "（總速率 " + (rate * targets.size()) + " files/s）");
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(panel, "數字格式錯誤：" + ex.getMessage());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, "Error: " + ex.getMessage());
                ex.printStackTrace();
            }
        };
        startMediaBtn.addActionListener(startAction);
        startHttpBtn.addActionListener(startAction);
        stopBtn.addActionListener(ev -> stopFDHttpStress());

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actionPanel.add(startMediaBtn);
        actionPanel.add(startHttpBtn);
        actionPanel.add(stopBtn);
        actionPanel.add(createNewLogFolderButton(panel));
        actionPanel.add(createLogLocationButton(panel));
        JPanel southPanel = new JPanel(new BorderLayout());
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        southPanel.add(statusLabel, BorderLayout.NORTH);
        southPanel.add(actionPanel, BorderLayout.SOUTH);

        panel.add(configPanel, BorderLayout.CENTER);
        panel.add(southPanel, BorderLayout.SOUTH);
        return panel;
    }

    /** 選 log 要存在哪裡（例如 VM 的共用資料夾），會記住 */
    private JButton createLogLocationButton(JPanel panel) {
        JButton btn = new JButton("log 位置");
        btn.setToolTipText("選擇實驗資料夾要建立在哪裡，這台電腦會記住");
        btn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(ExperimentLog.root());
            chooser.setDialogTitle("目前: " + ExperimentLog.root());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showDialog(panel, "使用這個資料夾") != JFileChooser.APPROVE_OPTION) {
                return;
            }
            JOptionPane.showMessageDialog(panel, ExperimentLog.setRoot(chooser.getSelectedFile())
                    ? "下一次實驗開始寫到：\n" + ExperimentLog.root()
                    : "這個資料夾不能寫入，設定沒有改變：\n" + chooser.getSelectedFile());
        });
        return btn;
    }

    /** 接收端換新的 log 資料夾用（發送端按 Start 會自動換） */
    private JButton createNewLogFolderButton(JPanel panel) {
        JButton btn = new JButton("新實驗資料夾");
        btn.setToolTipText("接收端在每次實驗前按一次；發送端按 Start 會自動建立");
        btn.addActionListener(e -> {
            String label = JOptionPane.showInputDialog(panel, "實驗名稱（可留空）：", "receive");
            if (label == null) {
                return;
            }
            String dir = ExperimentLog.newFolder(label);
            JOptionPane.showMessageDialog(panel, dir == null ? "壓測進行中，請先按 Stop" : "log 會寫到：\n" + dir);
        });
        return btn;
    }

    private static final int FD_TICK_MS = 10;
    /** 停止時等進行中的上傳完成的最長時間（大檔需要較久） */
    private static final long FD_STOP_WAIT_MS = Long.getLong("iwf.fd.stopWaitMs", 30000L);
    private ScheduledExecutorService fdTicker;
    private ExecutorService fdSendPool;
    private javax.swing.Timer fdStatsTimer;
    private FdHttpTransfer.Stats fdStats;
    private AtomicLong fdSkipCount = new AtomicLong();
    private AtomicLong fdNotifyFail = new AtomicLong();
    private AtomicInteger fdInFlight = new AtomicInteger();

    /**
     * 固定速率上傳。記憶體控管：
     * - 同時上傳數不超過 maxInFlight；送不完的量直接記「略過」，不排隊（佇列不會無限長）。
     * - 執行緒池大小 = maxInFlight，每條執行緒一個 64 KB buffer → client 額外記憶體約 maxInFlight x 64 KB。
     * - 不產生暫存檔、不刪檔：合成資料或同一個選定檔案重複串流上傳。
     */
    private synchronized void startFDHttpStress(List<String> targets, String groupName, String modeType,
                                                FdHttpTransfer.Source src, String sizeTag, double ratePerTarget,
                                                int maxInFlight, long durationSec, boolean notify, boolean keepAlive,
                                                boolean mediaPlane, JLabel statusLabel) {
        stopFDHttpStress();
        final int nTargets = targets.size();
        final double ratePerSec = ratePerTarget * nTargets;   // 總速率，輪流送給每個目標
        ExperimentLog.begin((mediaPlane ? "FD_MEDIA_" : "FD_SIG_") + sizeTag + "_" + ratePerSec + "fps",
                "user=" + session.getDisplayName() + " targets=" + targets + " mode=" + modeType + " size=" + sizeTag
                + " rate=" + ratePerTarget + "/s/target maxInFlight=" + maxInFlight + " duration=" + durationSec + "s"
                + (mediaPlane ? "" : " notify=" + notify + " keepAlive=" + keepAlive));
        final String serverDir = "";   // FD URL 改用 server 回應的 url，這個參數已不使用
        final String runId = Long.toString(System.currentTimeMillis() % 1000000L, 36);
        final AtomicLong seq = new AtomicLong();
        final AtomicLong skipped = new AtomicLong();
        final AtomicLong notifyFail = new AtomicLong();
        final AtomicInteger inFlight = new AtomicInteger();
        final AtomicLong dispatched = new AtomicLong();
        final FdHttpTransfer.Stats stats = new FdHttpTransfer.Stats(mediaPlane ? "FD_MEDIA_STAT" : "FD_HTTP_STAT");
        final long[] lastSkip = {0};
        stats.setExtra(() -> {
            long sk = skipped.get();
            long skSec = sk - lastSkip[0];
            lastSkip[0] = sk;
            return " inFlight=" + inFlight.get() + " skip=" + skSec + " notifyFail=" + notifyFail.get();
        });
        fdStats = stats;
        fdSkipCount = skipped;
        fdNotifyFail = notifyFail;
        fdInFlight = inFlight;

        final AtomicInteger threadSeq = new AtomicInteger();
        final ExecutorService pool = Executors.newFixedThreadPool(maxInFlight, r -> {
            Thread t = new Thread(r, "fd-up-" + threadSeq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
        final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();
        fdSendPool = pool;
        fdTicker = ticker;

        final Runnable sendOne = () -> {
            try {
                long n = seq.incrementAndGet();
                String target = targets.get((int) ((n - 1) % nTargets));
                // 原始檔名（server 會另外產生唯一 name，log 的 UPEND 會記下對應）
                String name = "fdst_" + sizeTag + "_" + runId + "_" + n + ".dat";
                FdHttpTransfer.Result r = mediaPlane
                        ? session.sendFDmediaStress(name, src.length(), target, groupName, modeType)
                        : session.sendFDHTTPStress(src, name, serverDir, target, groupName, modeType, notify, keepAlive);
                if (r.code == -2) {
                    notifyFail.incrementAndGet();
                }
                stats.record(r);
                if (!r.ok() && stats.fail.get() == 1) {
                    System.err.println("[FD] 第一筆失敗: code=" + r.code + " " + r.error);
                }
            } catch (Throwable e) {
                stats.record(new FdHttpTransfer.Result(-1, 0, 0, e.toString()));
            } finally {
                inFlight.decrementAndGet();
            }
        };

        final long startNano = System.nanoTime();
        final long durationNano = durationSec * 1_000_000_000L;
        ticker.scheduleAtFixedRate(() -> {
            long elapsed = System.nanoTime() - startNano;
            if (elapsed >= durationNano) {
                SwingUtilities.invokeLater(this::stopFDHttpStress);
                return;
            }
            long due = (long) (ratePerSec * elapsed / 1_000_000_000.0);
            long toSend = due - dispatched.get();
            if (toSend <= 0) {
                return;
            }
            // 進行中已達上限：這一批不送，記為略過（代表 server 或網路跟不上這個速率）
            int room = maxInFlight - inFlight.get();
            long send = Math.min(toSend, Math.max(room, 0));
            if (send < toSend) {
                skipped.addAndGet(toSend - send);
            }
            dispatched.set(due);
            for (long i = 0; i < send; i++) {
                inFlight.incrementAndGet();
                pool.execute(sendOne);
            }
        }, 0, FD_TICK_MS, TimeUnit.MILLISECONDS);

        stats.ensureReporter();
        final long[] lastOk = {0};
        final int statSec = FdHttpTransfer.STAT_INTERVAL_SEC;
        fdStatsTimer = new javax.swing.Timer(statSec * 1000, ev -> {
            long ok = stats.ok.get();
            double rate = (ok - lastOk[0]) / (double) statSec;
            lastOk[0] = ok;
            statusLabel.setText("成功: " + ok + "  失敗: " + stats.fail.get() + "  近 " + statSec + " 秒平均: "
                    + String.format("%.1f", rate)
                    + " files/s  進行中: " + inFlight.get() + "  略過: " + skipped.get());
        });
        fdStatsTimer.start();

        System.out.println((mediaPlane ? "[FD_MEDIA]" : "[FD_HTTP]") + " 開始壓測 -> " + targets + " (" + modeType + "), 大小 " + sizeTag
                + (src.isSynthetic() ? "（合成資料）" : "（檔案）") + ", 速率 " + ratePerSec + " files/s, maxInFlight "
                + maxInFlight + ", 時長 " + durationSec + " 秒"
                + (mediaPlane ? "" : ", notify=" + notify + ", keepAlive=" + keepAlive
                + ", server=" + System.getProperty("iwf.fd.http.base", "http://<server>:8899")));
    }

    private synchronized void stopFDHttpStress() {
        boolean wasRunning = fdTicker != null;
        if (fdTicker != null) {
            fdTicker.shutdownNow();
            fdTicker = null;
        }
        if (fdStatsTimer != null) {
            fdStatsTimer.stop();
            fdStatsTimer = null;
        }
        final ExecutorService pool = fdSendPool;
        fdSendPool = null;
        if (pool == null) {
            return;
        }
        pool.shutdown();
        final FdHttpTransfer.Stats stats = fdStats;
        final AtomicLong skipped = fdSkipCount;
        final AtomicLong notifyFail = fdNotifyFail;
        final AtomicInteger inFlight = fdInFlight;
        Thread waiter = new Thread(() -> {
            try {
                if (!pool.awaitTermination(FD_STOP_WAIT_MS, TimeUnit.MILLISECONDS)) {
                    pool.shutdownNow();
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }
            if (stats != null) {
                stats.shutdown();
            }
            if (wasRunning && stats != null) {
                System.out.println("======== FD 壓測結束 ========");
                ExperimentLog.end("user=" + session.getDisplayName() + " ok=" + stats.ok.get() + " fail=" + stats.fail.get()
                        + " notifyFail=" + notifyFail.get() + " skip=" + skipped.get());
                System.out.println("成功: " + stats.ok.get() + ", 失敗: " + stats.fail.get()
                        + "（其中 SIP 通知失敗 " + notifyFail.get() + "）, 積壓略過: " + skipped.get()
                        + ", 停止時仍在上傳: " + inFlight.get());
            }
        }, "fd-stop-waiter");
        waiter.setDaemon(true);
        waiter.start();
    }

    /**
     * SDS 排程傳送處理邏輯
     */
    // ===== SDS 速率排程（每 10ms 觸發一次，依目標速率分批送出）=====
    private static final int SDS_TICK_MS = 10;
    private static final int SDS_SEND_THREADS = 16;
    private ScheduledExecutorService sdsTicker;
    private ExecutorService sdsSendPool;
    private javax.swing.Timer sdsStatsTimer;
    private final AtomicLong sdsSentCount = new AtomicLong(0);
    private final AtomicLong sdsFailCount = new AtomicLong(0);

    /**
     * @param targets    目標清單（one-to-one 可 1 或 2 個；group 為 1 個）
     * @param ratePerSec 每個目標的速率，總速率 = ratePerSec x targets.size()
     */
    private synchronized void startSDSScheduler(List<String> targets, String message, int ratePerSec, long durationSec,
                                                String actionType, String modeType, JLabel statusLabel) {
        stopSDSScheduler();
        final List<String> targetList = new ArrayList<>(targets);
        final int nTargets = targetList.size();
        final long totalRate = (long) ratePerSec * nTargets;
        ExperimentLog.begin(("INVITE_MSRP".equals(actionType) ? "SDS_MEDIA_" : "SDS_SIG_") + totalRate + "tps",
                "user=" + session.getDisplayName() + " targets=" + targetList + " mode=" + modeType
                + " bytes=" + message.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                + " rate=" + ratePerSec + "/s/target duration=" + durationSec + "s");

        sdsSentCount.set(0);
        sdsFailCount.set(0);
        final long startNano = System.nanoTime();
        final long durationNano = durationSec * 1_000_000_000L;
        final AtomicLong dispatched = new AtomicLong(0);   // 已排入的則數
        final AtomicInteger inFlight = new AtomicInteger(0); // 尚未送完的則數

        final ExecutorService pool = Executors.newFixedThreadPool(SDS_SEND_THREADS * nTargets);
        final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();
        sdsSendPool = pool;
        sdsTicker = ticker;

        // 每個目標各一個送出工作，同一個 tick 內每個目標都送相同則數
        final List<Runnable> sendOnes = new ArrayList<>();
        for (String target : targetList) {
            sendOnes.add(() -> {
                try {
                    if ("INVITE_MSRP".equals(actionType)) {
                        session.sendInviteMSRP(target, 70, message, modeType, target);
                    } else {
                        session.sendMessage(target, message, "group".equals(modeType));
                    }
                    sdsSentCount.incrementAndGet();
                } catch (Throwable e) {
                    // 只印第一筆錯誤，避免高速率時洗版
                    if (sdsFailCount.incrementAndGet() == 1) {
                        System.err.println("[SDS Error] Action: " + actionType + ", Target: " + target);
                        e.printStackTrace();
                    }
                } finally {
                    inFlight.decrementAndGet();
                }
            });
        }

        ticker.scheduleAtFixedRate(() -> {
            long elapsed = System.nanoTime() - startNano;
            if (elapsed >= durationNano) {
                SwingUtilities.invokeLater(this::stopSDSScheduler);
                return;
            }
            // 依經過時間計算「到現在應該送出」的則數，補足差額
            long due = (long) ratePerSec * elapsed / 1_000_000_000L;
            long toSend = due - dispatched.get();
            if (toSend <= 0) {
                return;
            }
            // 積壓超過 1 秒的量時不再補送，避免送不完的訊息無限堆積
            if (inFlight.get() > totalRate) {
                dispatched.set(due);
                return;
            }
            dispatched.addAndGet(toSend);
            for (long i = 0; i < toSend; i++) {
                for (Runnable sendOne : sendOnes) {
                    inFlight.incrementAndGet();
                    pool.execute(sendOne);
                }
            }
        }, 0, SDS_TICK_MS, TimeUnit.MILLISECONDS);

        // 每秒更新畫面：已送出數、目前速率
        final long[] lastCount = {0};
        sdsStatsTimer = new javax.swing.Timer(1000, ev -> {
            long cur = sdsSentCount.get();
            long rate = cur - lastCount[0];
            lastCount[0] = cur;
            statusLabel.setText("已送出: " + cur + "    目前速率: " + rate + " msg/s");
        });
        sdsStatsTimer.start();

        System.out.println("[SDS] 開始傳送 " + actionType + " -> " + targetList + ", 每個目標 " + ratePerSec
                + " msg/s, 總速率 " + totalRate + " msg/s, 時長 " + durationSec + " 秒");
    }

    private synchronized void stopSDSScheduler() {
        boolean wasRunning = sdsTicker != null;
        if (sdsTicker != null) {
            sdsTicker.shutdownNow();
            sdsTicker = null;
        }
        if (sdsSendPool != null) {
            sdsSendPool.shutdownNow();
            sdsSendPool = null;
        }
        if (sdsStatsTimer != null) {
            sdsStatsTimer.stop();
            sdsStatsTimer = null;
        }
        if (wasRunning) {
            System.out.println("======== SDS 測試結束 ========");
            ExperimentLog.end("user=" + session.getDisplayName() + " sent=" + sdsSentCount.get() + " fail=" + sdsFailCount.get());
            System.out.println("總發送次數: " + sdsSentCount.get() + ", 失敗: " + sdsFailCount.get());
        }
    }

//    private void startFDScheduler(
//    	    String receiver,
//    	    long intervalMs,
//    	    long totalDurationSec,
//    	    int concurrency,
//    	    String mode,
//    	    String groupname,
//    	    String type
//    	) {
//    		System.out.print(groupname);
//    	    final long startNano = System.nanoTime();
//
//    	    ScheduledExecutorService scheduler =
//    	        Executors.newSingleThreadScheduledExecutor();
//
//    	    ExecutorService sendPool =
//    	        Executors.newFixedThreadPool(concurrency);
//
//    	    class DynamicTask implements Runnable {
//
//    	        @Override
//    	        public void run() {
//
//    	            try {
//
//    	                long elapsedSec =
//    	                    (System.nanoTime() - startNano) / 1_000_000_000L;
//
//    	                if (elapsedSec >= totalDurationSec) {
//    	                    scheduler.shutdown();
//    	                    sendPool.shutdown();
//    	                    System.out.println("FD " + mode + " finished.");
//    	                    return;
//    	                }
//
//    	                File targetFile =
//    	                    selectFileByTime(elapsedSec, totalDurationSec);
//
//    	                for (int i = 0; i < concurrency; i++) {
//
//    	                    sendPool.submit(() -> {
//
//    	                        try {
//
//    	                            if ("HTTP".equals(mode)) {
//    	                                session.sendFDHTTP(
//    	                                		targetFile,
//    	                                    "/home/mcpttserver/Desktop/FDfile/",
//    	                                    receiver,
//    	                                    groupname,
//    	                                    type
//    	                                );
//    	                            } else {
//    	                                session.sendFDmediaplane(
//    	                                		targetFile,
//    	                                    "/home/mcpttserver/Desktop/FDfile/",
//    	                                    receiver,
//    	                                    groupname,
//    	                                    type
//    	                                );
//    	                            }
//
//    	                        } catch (Exception ex) {
//    	                            ex.printStackTrace();
//    	                        }
//
//    	                    });
//    	                }
//
//    	                // ===== 動態計算下一次 interval =====
//
//    	                long elapsedMinutes = elapsedSec / 60;
//
//    	                long reductionCount = elapsedMinutes / 30;
//
//    	                long nextInterval =
//    	                    intervalMs - reductionCount * 5000;
//
//    	                // 避免變成負數
//    	                nextInterval = Math.max(nextInterval, 5000);
//
//    	                System.out.println(
//    	                    "Elapsed="
//    	                    + elapsedMinutes
//    	                    + " min, next interval="
//    	                    + nextInterval
//    	                    + " ms"
//    	                );
//
//    	                scheduler.schedule(
//    	                    this,
//    	                    nextInterval,
//    	                    TimeUnit.MILLISECONDS
//    	                );
//
//    	            } catch (Exception ex) {
//    	                ex.printStackTrace();
//    	            }
//    	        }
//    	    }
//
//    	    scheduler.schedule(
//    	        new DynamicTask(),
//    	        0,
//    	        TimeUnit.MILLISECONDS
//    	    );
//    	}
//    
    //now
    private void startFDScheduler(
            String receiver,
            long intervalMs,
            long totalDurationSec,
            int concurrency,
            String originalMode, // 介面傳進來的初始 mode (如果是手動點擊 HTTP/MEDIA 可當作參考，若是 AUTO 則由本方法完全主導)
            String groupname,
            String type
        ) {

            final long startNano = System.nanoTime();

            ScheduledExecutorService scheduler =
                Executors.newSingleThreadScheduledExecutor();

            ExecutorService sendPool =
                Executors.newFixedThreadPool(concurrency);

            class DynamicTask implements Runnable {

                @Override
                public void run() {

                    try {
                        long elapsedSec =
                            (System.nanoTime() - startNano) / 1_000_000_000L;

                        // 檢查總測試時間是否到了
                        if (elapsedSec >= totalDurationSec) {
                            scheduler.shutdown();
                            sendPool.shutdown();
//                            System.out.println("FD Test Finished. All thread pools closed.");
                            Thread.sleep(1000);
//                            session.logFDBegin2("all");
//                            session.sendmapfile();
                            return;
                        }

                        // 1. 依據目前時間取得對應的檔案 (你的 selectFileByTime 內部應該有每30分鐘回傳更大檔案的邏輯)
                        File targetFile = selectFileByTime(elapsedSec, totalDurationSec);
                        
                        // 2. 動態判定此時該用什麼協定傳送
                        String activeMode = originalMode; 
                        
                        if (activeMode.equals("AUTO")) {
                            if (targetFile != null && targetFile.exists()) {
                                long fileSizeInBytes = targetFile.length();
                                long limit500KB = 800 * 1024;
//                                System.out.println("[Auto Mode] File size < 500KB (" + fileSizeInBytes + " bytes). Selected: HTTP");
                                if (fileSizeInBytes < limit500KB) {
                                    activeMode = "HTTP";
                                } else {
                                    activeMode = "MEDIA";
                                }
                            } else {
                                // 預防檔案不存在，給個默認值
                                activeMode = "HTTP"; 
                            }
                        }

                        long elapsedMinutes = elapsedSec / 60;


                        // 3. 根據併發數 (Concurrency) 丟入線程池執行
                        final String finalActiveMode = activeMode;
                        final File finalTargetFile = targetFile;

                        for (int i = 0; i < concurrency; i++) {
                            sendPool.submit(() -> {
                                try {
                                    if ("HTTP".equals(finalActiveMode)) {
                                        session.sendFDHTTP(
                                            finalTargetFile,
                                            "/home/mcpttserver/Desktop/FDfile/",
                                            receiver,
                                            groupname,
                                            type
                                        );
                                    } else {
                                        // Media Plane 傳送 (若你的方法第一個參數原本是 File，請把 null 改成 finalTargetFile)
                                        session.sendFDmediaplane(
                                            finalTargetFile, 
                                            "/home/mcpttserver/Desktop/FDfile/",
                                            receiver,
                                            groupname,
                                            type
                                        );
                                    }
                                } catch (Exception ex) {
                                    System.err.println("Error sending file in thread pool: " + ex.getMessage());
                                    ex.printStackTrace();
                                }
                            });
                        }

                        // 4. 固定頻率：下一次任務依然使用使用者設定的固定 intervalMs
                        scheduler.schedule(
                            this,
                            intervalMs,
                            TimeUnit.MILLISECONDS
                        );

                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            }

            // 立即啟動第一次任務
            scheduler.schedule(
                new DynamicTask(),
                0,
                TimeUnit.MILLISECONDS
            );
        }
    
//    private void startFDScheduler(
//            String receiver,
//            long intervalMs,
//            long totalDurationSec,
//            int concurrency, // 這個參數在 AUTO 壓測下可以當作參考，或者改用我們寫死的 BURST_COUNT
//            String originalMode, 
//            String groupname,
//            String type
//        ) {
//
//            final long startNano = System.nanoTime();
//            
//            // ==========================================
//            // 【修改 1】寫死你想要同時呼叫、瞬間衝擊的筆數
//            // ==========================================
//            final int BURST_COUNT = 50; // 比如說你想測試同時 50 筆衝擊
//
//            ScheduledExecutorService scheduler =
//                Executors.newSingleThreadScheduledExecutor();
//
//            // ==========================================
//            // 【修改 2】線程池大小必須大於或等於你的瞬間衝擊筆數
//            // 否則多出來的筆數一樣會在佇列裡面排隊，無法做到同時發送
//            // ==========================================
////            ExecutorService sendPool =
////                Executors.newFixedThreadPool(BURST_COUNT);
//            ExecutorService sendPool =
//                    Executors.newFixedThreadPool(concurrency);
//            class DynamicTask implements Runnable {
//
//                @Override
//                public void run() {
//
//                    try {
//                        long elapsedSec =
//                            (System.nanoTime() - startNano) / 1_000_000_000L;
//
//                        if (elapsedSec >= totalDurationSec) {
//                            scheduler.shutdown();
//                            sendPool.shutdown();
//                            System.out.println("FD Test Finished. All thread pools closed.");
//                            return;
//                        }
//
//                        File targetFile = selectFileByTime(elapsedSec, totalDurationSec);
//                        String activeMode = originalMode; 
//                        
//                        if (activeMode.equals("AUTO")) {
//                            if (targetFile != null && targetFile.exists()) {
//                                long fileSizeInBytes = targetFile.length();
//                                long limit500KB = 800 * 1024;
//                                if (fileSizeInBytes < limit500KB) {
//                                    activeMode = "HTTP";
//                                } else {
//                                    activeMode = "MEDIA";
//                                }
//                            } else {
//                                activeMode = "HTTP"; 
//                            }
//                        }
//
//                        long elapsedMinutes = elapsedSec / 60;
//                        System.out.println(String.format(
//                            "[Scheduler] Time: %d min | File: %s (%s) | Protocol: %s | Dynamic Burst: %d", 
//                            elapsedMinutes, 
//                            (targetFile != null ? targetFile.getName() : "None"),
//                            (targetFile != null ? (targetFile.length() / 1024) + "KB" : "0KB"),
//                            activeMode,
//                            BURST_COUNT
//                        ));
//
//                        final String finalActiveMode = activeMode;
//                        final File finalTargetFile = targetFile;
//
//                        // ==========================================
//                        // 【修改 3】引入倒數計時鎖，發揮「發令槍」的作用
//                        // ==========================================
////                        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(BURST_COUNT);
//                        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(concurrency);
//                        for (int i = 0; i < concurrency; i++) {
//                            sendPool.submit(() -> {
//                                try {
//                                    // 1. 所有線程起跑前先扣除計數
//                                    latch.countDown();
//                                    // 2. 在這裡死等，直到計數歸零（也就是 BURST_COUNT 個線程都準備好了）
//                                    latch.await(); 
//
//                                    // 3. 所有人同時開跑發送！
//                                    if ("HTTP".equals(finalActiveMode)) {
//                                        session.sendFDHTTP(
//                                            finalTargetFile,
//                                            "/home/mcpttserver/Desktop/FDfile/",
//                                            receiver,
//                                            groupname,
//                                            type
//                                        );
//                                    } else {
//                                        session.sendFDmediaplane(
//                                            finalTargetFile, 
//                                            "/home/mcpttserver/Desktop/FDfile/",
//                                            receiver,
//                                            groupname,
//                                            type
//                                        );
//                                    }
//                                } catch (Exception ex) {
//                                    System.err.println("Error sending file in thread pool: " + ex.getMessage());
//                                    ex.printStackTrace();
//                                }
//                            });
//                        }
//
//                        scheduler.schedule(
//                            this,
//                            intervalMs,
//                            TimeUnit.MILLISECONDS
//                        );
//
//                    } catch (Exception ex) {
//                        ex.printStackTrace();
//                    }
//                }
//            }
//
//            scheduler.schedule(
//                new DynamicTask(),
//                0,
//                TimeUnit.MILLISECONDS
//            );
//        }
//    
    
//    private File selectFileByTime(long elapsedSec, long totalDurationSec) throws IOException {
//
//        long startSizeMB =5*1024;
//        long stepSizeMB = 0;
//        long maxSizeMB = 50000;
//
//        long intervalSec = 120; // 你的 interval = 20000ms
//
//        long stepIndex = elapsedSec / intervalSec;
//
//        long sizeMB = startSizeMB + stepIndex * stepSizeMB;
//
//        if (sizeMB > maxSizeMB) {
//            sizeMB = maxSizeMB;
//        }
////        System.out.println("[size]"+sizeMB);
//        return generateFileInKB(sizeMB);
//    }
    
    private File selectFileByTime(long elapsedSec, long totalDurationSec) throws IOException {
        long elapsedMinutes = elapsedSec / 30;
        long stage = elapsedMinutes / 2000; // 每 30 分鐘一階，stage 會是 0, 1, 2, 3, 4, 5, 6, 7...

        long sizeKB;

        // 依據 30 分鐘的階梯 (stage) 來決定 KB 大小
        if (stage == 0) {
            sizeKB = 800;  // 0~30分
        } else if (stage == 1) {
            sizeKB = 2000;  // 30~60分
        } else if (stage == 2) {
            sizeKB = 4000;  // 60~90分
        } else if (stage == 3) {
            sizeKB = 6000;  // 90~120分
        } else if (stage == 4) {
            sizeKB = 8000;  // 120~150分 (⭐ 切換點)
        } else if (stage == 5) {
            sizeKB = 10000;  // 150~180分
        } else if (stage == 6) {
            sizeKB = 500; // 180~210分 (2MB)
        } else if (stage == 7) {
            sizeKB = 500;  // 150~180分
        } else if (stage == 8) {
            sizeKB = 500; // 180~210分 (2MB)
        } else {
            sizeKB = 500;// 210~240分 (10MB)
        }

        return generateFileInKB(sizeKB);
    }
    
//    private File selectFileByTime(long elapsedSec, long totalDurationSec) throws IOException {
//        long elapsedMinutes = elapsedSec / 60;
//        long stage = elapsedMinutes / 20; // 每 30 分鐘一階，stage 會是 0, 1, 2, 3, 4, 5, 6, 7...
//
//        long sizeKB;
//
//        // 依據 30 分鐘的階梯 (stage) 來決定 KB 大小
//        if (stage == 0) {
//            sizeKB = 5000;  // 0~30分
//        } else if (stage == 1) {
//            sizeKB = 5000;  // 30~60分
//        } else if (stage == 2) {
//            sizeKB = 5000;  // 60~90分
//        } else if (stage == 3) {
//            sizeKB = 5000;  // 90~120分
//        } else if (stage == 4) {
//            sizeKB = 5000;  // 120~150分 (⭐ 切換點)
//        } else if (stage == 5) {
//            sizeKB = 5000;  // 150~180分
//        } else if (stage == 6) {
//            sizeKB = 5000; // 180~210分 (2MB)
//        }  else if (stage == 7) {
//            sizeKB = 5000;  // 120~150分 (⭐ 切換點)
//        } else if (stage == 8) {
//            sizeKB = 5000;  // 150~180分
//        } else if (stage == 9) {
//            sizeKB = 5000; // 180~210分 (2MB)
//        } else {
//        	sizeKB = 5000;
//        }
//
//        return generateFileInKB(sizeKB);
//    }
    
    private File generateFileInKB(long sizeKB) throws IOException {
        // 檔名改為顯示 KB，方便觀察日誌
        File file = new File(System.getProperty("java.io.tmpdir"),
                "fd_test_" + sizeKB + "KB_" + UUID.randomUUID() + ".dat");

        if (!file.exists()) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                long totalBytes = sizeKB * 1024L; // KB 轉成真實 Byte 數
                long written = 0;
                Random random = new Random();

                while (written < totalBytes) {
                    random.nextBytes(buffer);
                    int toWrite = (int) Math.min(buffer.length, totalBytes - written);
                    fos.write(buffer, 0, toWrite);
                    written += toWrite;
                }
            }
        }
        return file;
    }
    
    private File generateFile(long sizeMB) throws IOException {

        File file = new File(System.getProperty("java.io.tmpdir"),
        		"fd_test_" + sizeMB + "MB_" + UUID.randomUUID() + ".dat");
//    	File file = new File(System.getProperty("java.io.tmpdir"),
//        		"fd_test4.dat");
//    	System.out.println(
//    		    System.getProperty("java.io.tmpdir"));
        if (!file.exists()) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                long totalBytes = sizeMB * 1024L * 1024L;
//                long totalBytes = sizeMB * 1024L;
                long written = 0;
//                System.out.println("[]"+totalBytes);
                Random random = new Random();

                while (written < totalBytes) {
                    random.nextBytes(buffer); // ⭐ 不再是全0
                    int toWrite = (int)Math.min(buffer.length, totalBytes - written);
                    fos.write(buffer, 0, toWrite);
                    written += toWrite;
                }
            }
        }

        return file;
    }
    
    private void chooseFile(JTextField pathField, int index) {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            File selected = chooser.getSelectedFile();
            pathField.setText(selected.getAbsolutePath());
            if (index == 1) file1 = selected;
            if (index == 2) file2 = selected;
            if (index == 3) file3 = selected;
        }
    }
    
//    private JPanel createSendFDPanel() {
//        JPanel panel = new JPanel(new BorderLayout());
//        JTextField receiverField = new JTextField("LMRRO1", 10);
//        JTextField intervalField = new JTextField("20000", 5); //10s/ file
//        JTextField durationField = new JTextField("3600", 6); // 1 hour
//        JTextField concurrencyField = new JTextField("1", 5); // 同時傳送數量
//
//        JTextField filePath1 = new JTextField(20);
//        JTextField filePath2 = new JTextField(20);
//        JTextField filePath3 = new JTextField(20);
//
//        JButton selectFileBtn1 = new JButton("Select File 1");
//        JButton selectFileBtn2 = new JButton("Select File 2");
//        JButton selectFileBtn3 = new JButton("Select File 3");
//
//        selectFileBtn1.addActionListener(e -> {
//            JFileChooser chooser = new JFileChooser();
//            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
//                file1 = chooser.getSelectedFile();
//                filePath1.setText(file1.getAbsolutePath());
//            }
//        });
//
//        selectFileBtn2.addActionListener(e -> {
//            JFileChooser chooser = new JFileChooser();
//            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
//                file2 = chooser.getSelectedFile();
//                filePath2.setText(file2.getAbsolutePath());
//            }
//        });
//
//        
//        selectFileBtn3.addActionListener(e -> {
//            JFileChooser chooser = new JFileChooser();
//            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
//                file3 = chooser.getSelectedFile();
//                filePath3.setText(file3.getAbsolutePath());
//            }
//        });
//
//        
//        JButton sendFDBtnHTTP = new JButton("Start FD HTTP");
//        sendFDBtnHTTP.addActionListener(e -> {
//            try {
//                String receiver = receiverField.getText().trim();
//                long intervalMs = Long.parseLong(intervalField.getText().trim());
//                long totalDurationSec = Long.parseLong(durationField.getText().trim());
//
//                if (file1 == null || file2 == null || file3 == null) {
//                    JOptionPane.showMessageDialog(null, "Please select all 3 files.");
//                    return;
//                }
//
//                final long startNano = System.nanoTime();
//                ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
//
//                Runnable sendTask = () -> {
//                    try {
//                        long elapsedSec =
//                            (System.nanoTime() - startNano) / 1_000_000_000L;
//
//                        if (elapsedSec >= totalDurationSec) {
//                            scheduler.shutdown();
//                            System.out.println("FD HTTP finished.");
//                            return;
//                        }
//
//                        File targetFile = selectFileByTime(elapsedSec, totalDurationSec);
//
//                        // === 這裡換成你真正的 FD API ===
//                        session.sendFDHTTP(targetFile, "/home/mcpttserver/Desktop/FDfile/", receiver);
////                        session.sendFDmediaplane(targetFile, "/home/mcpttserver/Desktop/FDfile/", receiver);
////                        System.out.println(
////                            "Send file: " + targetFile.getName() +
////                            " to " + receiver +
////                            " at " + elapsedSec + " sec"
////                        );
//
//                    } catch (Exception ex) {
//                        ex.printStackTrace();
//                    }
//                };
//
//                scheduler.scheduleAtFixedRate(
//                    sendTask, 0, intervalMs, TimeUnit.MILLISECONDS);
//
//            } catch (Exception ex) {
//                ex.printStackTrace();
//            }
//        });
//
//        JButton sendFDBtnmediaplane = new JButton("Start FD media plane");
//        sendFDBtnmediaplane.addActionListener(e -> {
//            try {
//                String receiver = receiverField.getText().trim();
//                long intervalMs = Long.parseLong(intervalField.getText().trim());
//                long totalDurationSec = Long.parseLong(durationField.getText().trim());
//
//                if (file1 == null || file2 == null || file3 == null) {
//                    JOptionPane.showMessageDialog(null, "Please select all 3 files.");
//                    return;
//                }
//
//                final long startNano = System.nanoTime();
//                ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
//
//                Runnable sendTask = () -> {
//                    try {
//                        long elapsedSec =
//                            (System.nanoTime() - startNano) / 1_000_000_000L;
//
//                        if (elapsedSec >= totalDurationSec) {
//                            scheduler.shutdown();
//                            System.out.println("FD media plane finished.");
//                            return;
//                        }
//
//                        File targetFile = selectFileByTime(elapsedSec, totalDurationSec);
//
//                        // === 這裡換成你真正的 FD API ===
//                        session.sendFDmediaplane(targetFile, "/home/mcpttserver/Desktop/FDfile/", receiver);
//
//                    } catch (Exception ex) {
//                        ex.printStackTrace();
//                    }
//                };
//
//                scheduler.scheduleAtFixedRate(
//                    sendTask, 0, intervalMs, TimeUnit.MILLISECONDS);
//
//            } catch (Exception ex) {
//                ex.printStackTrace();
//            }
//        });
//
//        
//        JPanel configPanel = new JPanel(new GridLayout(6, 3));
//
//        configPanel.add(new JLabel("Receiver"));
//        configPanel.add(receiverField);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Interval (ms)"));
//        configPanel.add(intervalField);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Duration (sec)"));
//        configPanel.add(durationField);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(selectFileBtn1);
//        configPanel.add(filePath1);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(selectFileBtn2);
//        configPanel.add(filePath2);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(selectFileBtn3);
//        configPanel.add(filePath3);
//        configPanel.add(new JLabel(""));
//
//        configPanel.add(new JLabel("Concurrency"));
//        configPanel.add(concurrencyField);
//        configPanel.add(new JLabel(""));
//        
//        configPanel.add(sendFDBtnHTTP);
//        configPanel.add(sendFDBtnmediaplane); // 不需要時這行也可以註解
//        panel.add(configPanel, BorderLayout.SOUTH);
//
//        return panel;
//    }
    

    
//    private JPanel createSendMessagePanel() {
//        JPanel panel = new JPanel(new BorderLayout());
//
//        JTextArea messageArea = new JTextArea();
//
//        // === Button 1: 固定傳給 test3 ===
//        JButton sendBtnTest3 = new JButton("Send to LMRRO1");
//        sendBtnTest3.addActionListener(new ActionListener() {
//            public void actionPerformed(ActionEvent arg0) {
//                try {
//                    String receiver = "LMRRO1"; // 這個在下面按鈕會用到
//                    final Instant startTime = Instant.now();
//                    final long totalDurationSeconds = 60 * 5 * 1; // 1 小時
//
//                    ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
//                    char[] chars = new char[1000];
//                	  Arrays.fill(chars, 'A');
//                	  String SDSmessage = new String(chars);
//                    Runnable sendTask = new Runnable() {
//                        @Override
//                        public void run() {
//                            try {
//                                Instant now = Instant.now();
//                                long elapsedSeconds = Duration.between(startTime, now).getSeconds();
//
//                                if (elapsedSeconds >= totalDurationSeconds) {
//                                    scheduler.shutdown();
//                                    System.out.println("執行結束，排程停止。");
//                                    return;
//                                }
//
//                                // 傳給 test3
////                                session.receiveMessage("ddd", false, "test3", "IWF");
////                                session.receiveMessage("ddd", false, "test2", "IWF");
//                                session.receiveMessage(SDSmessage, false, "LMRRO1", "IWF");
////                                session.receiveMessage("ddd", false, "LMRRO2", "IWF");
//
//                            } catch (Exception e) {
//                                e.printStackTrace();
//                            }
//                        }
//                    };
//
//                    scheduler.scheduleAtFixedRate(sendTask, 0, 2, TimeUnit.MILLISECONDS);
//
//                } catch (Exception e) {
//                    e.printStackTrace();
//                }
//            }
//        });
//
//        /* === Button 2: 固定傳給 receiver (可隨時註解掉) === */
//        JButton sendBtnReceiver = new JButton("Send to nreceiver");
//        sendBtnReceiver.addActionListener(new ActionListener() {
//            public void actionPerformed(ActionEvent arg0) {
//                try {
//                    String receiver = "test2"; 
//                    final Instant startTime = Instant.now();
//                    final long totalDurationSeconds = 60 * 60 * 1; // 1 小時
//
//                    ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
//                    char[] chars = new char[1000];
//              	  Arrays.fill(chars, 'A');
//              	  String SDSmessage = new String(chars);
//                    Runnable sendTask = new Runnable() {
//                        @Override
//                        public void run() {
//                            try {
//                                Instant now = Instant.now();
//                                long elapsedSeconds = Duration.between(startTime, now).getSeconds();
//
//                                if (elapsedSeconds >= totalDurationSeconds) {
//                                    scheduler.shutdown();
//                                    System.out.println("執行結束，排程停止。");
//                                    return;
//                                }
//
//                                // 傳給 receiver
//                                session.receiveMessage(SDSmessage, false, receiver, "IWF");
//
//                            } catch (Exception e) {
//                                e.printStackTrace();
//                            }
//                        }
//                    };
//
//                    scheduler.scheduleAtFixedRate(sendTask, 0, 200, TimeUnit.MILLISECONDS);
//
//                } catch (Exception e) {
//                    e.printStackTrace();
//                }
//            }
//        });
//        // ↑↑↑ 要停用這個按鈕時，整段 sendBtnReceiver 直接註解掉即可
//
//
//        // === Panel Layout ===
//        JPanel btnPanel = new JPanel(new FlowLayout());
//        btnPanel.add(sendBtnTest3);
//        btnPanel.add(sendBtnReceiver); // 不需要時這行也可以註解
//
//        panel.add(new JScrollPane(messageArea), BorderLayout.CENTER);
//        panel.add(btnPanel, BorderLayout.SOUTH);
//
//        return panel;
//    }
    
    // === Login / Logout 面板 ===
    private JLabel regStateLabel;
    private JButton loginBtn;
    private JButton logoutBtn;

    private JPanel createSendMessagePanel() {
        JPanel panel = new JPanel(new BorderLayout());

        regStateLabel = new JLabel("", SwingConstants.CENTER);
        regStateLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));

        loginBtn = new JButton("Login");
        logoutBtn = new JButton("Logout");

        // 送 REGISTER / 登出流程都在背景執行緒，不卡 EDT；結果經 onRegStateChanged() 回來更新畫面
        loginBtn.addActionListener(e -> {
            loginBtn.setEnabled(false);
            affExecutor.execute(() -> session.login());
        });
        logoutBtn.addActionListener(e -> {
            logoutBtn.setEnabled(false);
            affExecutor.execute(() -> session.logout());
        });

        JPanel btnPanel = new JPanel(new FlowLayout());
        btnPanel.add(loginBtn);
        btnPanel.add(logoutBtn);

        panel.add(regStateLabel, BorderLayout.NORTH);
        panel.add(btnPanel, BorderLayout.CENTER);

        updateRegStateView(session.getRegState(), null);
        return panel;
    }

    /** 【回呼】登入狀態改變（由 UserSession 轉呼叫，非 EDT）。 */
    public void onRegStateChanged(MCDataClient.RegState state, String reason) {
        SwingUtilities.invokeLater(() -> updateRegStateView(state, reason));
        if (state == MCDataClient.RegState.FAILED) {
            appendAffMessage("Login failed" + (reason != null ? ": " + reason : ""));
        }
    }

    private void updateRegStateView(MCDataClient.RegState state, String reason) {
        if (regStateLabel == null) {
            return;
        }
        String text;
        switch (state) {
            case REGISTERED:    text = "狀態：已登入"; break;
            case REGISTERING:   text = "狀態：登入中…"; break;
            case UNREGISTERING: text = "狀態：登出中…"; break;
            case FAILED:        text = "狀態：登入失敗" + (reason != null ? "（" + reason + "）" : ""); break;
            default:            text = "狀態：未登入"; break;
        }
        regStateLabel.setText(text);
        loginBtn.setEnabled(state == MCDataClient.RegState.IDLE || state == MCDataClient.RegState.FAILED);
        logoutBtn.setEnabled(state == MCDataClient.RegState.REGISTERED || state == MCDataClient.RegState.REGISTERING);
    }
    
    public void showIncomingRequestDialog(
    		SIPRequest request,
            Consumer<IncomingRequestDecision> callback) {

        SwingUtilities.invokeLater(() -> {
            Object[] options = {"接受", "拒絕"};

            int result = JOptionPane.showOptionDialog(
                this,
                "收到來自 " + request.getFrom() + " 的請求，是否接受？",
                "Incoming SIP Request",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]
            );

            if (result == JOptionPane.YES_OPTION) {
                callback.accept(IncomingRequestDecision.ACCEPT);
            } else {
                callback.accept(IncomingRequestDecision.REJECT);
            }
        });
    }

    
	private JPanel creategroupmapPanel() {

        JPanel panel = new JPanel(new BorderLayout());

        groupTableModel = new DefaultTableModel(
                new Object[]{"Group Name", "LMR Group ID", "Group URI"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 1; // 只允許編輯 LMR ID
            }
        };

        groupTable = new JTable(groupTableModel);
        groupTable.setAutoCreateRowSorter(false);
        groupTable.getTableHeader().setReorderingAllowed(false);
        groupTable.getColumnModel().getColumn(2).setMinWidth(0);
        groupTable.getColumnModel().getColumn(2).setMaxWidth(0);
        groupTable.getColumnModel().getColumn(2).setWidth(0);
        
        panel.add(new JScrollPane(groupTable), BorderLayout.CENTER);

        JButton loadServerBtn = new JButton("Load Groups From Server");
        JButton saveBtn = new JButton("Save Mapping To TXT");

        loadServerBtn.addActionListener(e -> {
			try {
				loadGroupsFromServer();
			} catch (Throwable e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			}
		});
        saveBtn.addActionListener(e -> saveTableToTxt());

        JPanel btnPanel = new JPanel(new FlowLayout());
        btnPanel.add(loadServerBtn);
        btnPanel.add(saveBtn);

        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

	private void loadGroupsFromServer() throws Throwable {
	    session.getAllGroupDisplayName(session.getServerIp());
	    Map<String, String> serverGroupDict = session.getGroupdictionary();

	    // 單例 Manager
	    GroupMappingManager mappingManager = GroupMappingManager.getInstance();

	    groupTableModel.setRowCount(0);
	
	    for (Map.Entry<String, String> entry : serverGroupDict.entrySet()) {

	        String groupUri = entry.getValue();        
	        String displayName = entry.getKey();   
	        System.out.println("[]"+groupUri+", "+displayName);
	        // 透過 groupUri 從 Manager 取得對應 LMR ID
	        String lmrId = mappingManager.getLmrIdByGroupUri(groupUri);
	        if (lmrId == null) lmrId = "";

	        // UI 只顯示 displayName + LMR ID
	        groupTableModel.addRow(new Object[]{
	            displayName,
	            lmrId,
	            groupUri
	        });
	    }
	}


    
    private void saveTableToTxt() {

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(GROUP_MAP_FILE))) {

            for (int i = 0; i < groupTableModel.getRowCount(); i++) {

                String lmrId = (String) groupTableModel.getValueAt(i, 1);
//                if (lmrId == null || lmrId.trim().isEmpty()) continue;

                String groupUri = (String) groupTableModel.getValueAt(i, 2);
                System.out.println("[000]"+groupUri+ "," + lmrId);
                bw.write(groupUri+ "," + lmrId);
                bw.newLine();
            }
            
            JOptionPane.showMessageDialog(null, "Mapping saved successfully.");

        } catch (Exception e) {
            e.printStackTrace();
        }
        GroupMappingManager.getInstance().reload();
    }


    // === Aff / De-aff 共用狀態 ===
    /** aff / deaff / refresh 都在這條背景執行緒依序執行，不佔用 EDT（避免視窗凍結）。 */
    private final ExecutorService affExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aff-worker");
        t.setDaemon(true);
        return t;
    });
    private JTextArea affMessageArea;
    private Runnable affRefreshTask;
    /** MCData 傳送畫面的群組選單；內容是 server 認定已 affiliation 的群組，每次 Refresh 一起更新。 */
    private final List<JComboBox<String>> mcdataGroupCombos = new ArrayList<>();

    /** 一次 Refresh 的查詢結果：已加入 / 未加入的群組 display name。 */
    private static final class AffSnapshot {
        final List<String> affiliated = new ArrayList<String>();
        final List<String> notAffiliated = new ArrayList<String>();
    }

    /** 向 server 查詢全部群組與已 affiliation 的群組（會阻塞，不可在 EDT 呼叫）。查詢失敗丟例外。 */
    private AffSnapshot loadAffSnapshot() throws Throwable {
        Set<String> affiliatedIds = new HashSet<String>(
                session.getAffiliatedGroup(session.getDisplayName(), session.getServerIp()));
        if (session.getAllGroupDisplayName(session.getServerIp()).isEmpty()) {
            throw new IOException("GetAllGroupList returned no group");
        }
        AffSnapshot snap = new AffSnapshot();
        for (Map.Entry<String, String> entry : session.getGroupdictionary().entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            boolean joined = affiliatedIds.contains(entry.getValue().split("@")[0]);
            (joined ? snap.affiliated : snap.notAffiliated).add(entry.getKey());
        }
        return snap;
    }

    /** 更新所有 MCData 群組選單（EDT）。原選的群組已不在清單時改為不選，避免悄悄換成別的群組送出。 */
    private void updateMcdataGroupCombos(List<String> affiliatedNames) {
        for (JComboBox<String> combo : mcdataGroupCombos) {
            boolean wasEmpty = combo.getItemCount() == 0;
            Object selected = combo.getSelectedItem();
            combo.setModel(new DefaultComboBoxModel<String>(affiliatedNames.toArray(new String[0])));
            if (!wasEmpty) {
                combo.setSelectedIndex(affiliatedNames.indexOf(selected));   // -1 = 不選
            }
        }
    }

    /** MCData 畫面的 Refresh Groups：背景查詢；失敗時保留原選單並顯示訊息。 */
    private void refreshMcdataGroups(JComboBox<String> combo, JButton button) {
        button.setEnabled(false);
        affExecutor.execute(() -> {
            AffSnapshot snap = null;
            Throwable error = null;
            try {
                snap = loadAffSnapshot();
            } catch (Throwable ex) {
                ex.printStackTrace();
                error = ex;
            }
            final AffSnapshot result = snap;
            final Throwable failure = error;
            SwingUtilities.invokeLater(() -> {
                button.setEnabled(combo.isEnabled());   // One-to-One 模式下維持 disable
                if (result != null) {
                    updateMcdataGroupCombos(result.affiliated);
                } else {
                    JOptionPane.showMessageDialog(this, "更新群組失敗，保留原清單：" + failure);
                }
            });
        });
    }

    /** 在 EDT 上把訊息加到 aff/deaff 訊息區。可從任何執行緒呼叫。 */
    private void appendAffMessage(String text) {
        SwingUtilities.invokeLater(() -> {
            if (affMessageArea != null) {
                affMessageArea.append(text + "\n");
                affMessageArea.setCaretPosition(affMessageArea.getDocument().getLength());
            }
        });
    }

    /**
     * 【回呼】收到 affiliation / de-affiliation 結果（由 UserSession 轉呼叫，SIP 執行緒）。
     * 顯示結果並自動重新整理兩邊清單。
     */
    public void onAffResult(boolean isAffiliation, String groupName, String status, String text, boolean isWarning) {
        appendAffMessage((isWarning ? "[Warning] " : "") + text);
        Runnable refresh = affRefreshTask;
        if (refresh != null) {
            affExecutor.execute(refresh);
        }
    }

    private JPanel createAffDeaffPanel() {

        JPanel panel = new JPanel(new BorderLayout(5, 5));

        // === Group List Models ===
        DefaultListModel<String> affModel = new DefaultListModel<String>();
        DefaultListModel<String> deaffModel = new DefaultListModel<String>();

        JList<String> affGroupList = new JList<String>(affModel);
        JList<String> deaffGroupList = new JList<String>(deaffModel);

        // 允許多選
        affGroupList.setSelectionMode(
                ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        deaffGroupList.setSelectionMode(
                ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        // === Message Area ===
        JTextArea messageArea = new JTextArea(6, 40);
        messageArea.setEditable(false);
        affMessageArea = messageArea;

        // === Affiliation Panel ===
        JPanel affPanel = new JPanel(new BorderLayout(5, 5));
        affPanel.setBorder(
                BorderFactory.createTitledBorder("Affiliation"));

        affPanel.add(new JScrollPane(affGroupList), BorderLayout.CENTER);

        JButton affRefreshBtn = new JButton("Refresh");
        JButton affBtn = new JButton("Affiliation");

        JPanel affButtonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        affButtonPanel.add(affRefreshBtn);
        affButtonPanel.add(affBtn);

        affPanel.add(affButtonPanel, BorderLayout.SOUTH);

        // === De-affiliation Panel ===
        JPanel deaffPanel = new JPanel(new BorderLayout(5, 5));
        deaffPanel.setBorder(
                BorderFactory.createTitledBorder("De-affiliation"));

        deaffPanel.add(new JScrollPane(deaffGroupList), BorderLayout.CENTER);

        JButton deaffRefreshBtn = new JButton("Refresh");
        JButton deaffBtn = new JButton("De-affiliation");

        JPanel deaffButtonPanel =
                new JPanel(new FlowLayout(FlowLayout.RIGHT));

        deaffButtonPanel.add(deaffRefreshBtn);
        deaffButtonPanel.add(deaffBtn);

        deaffPanel.add(deaffButtonPanel, BorderLayout.SOUTH);

        // === Main Group List Layout ===
        JPanel groupPanel = new JPanel(new GridLayout(1, 2, 10, 0));

        groupPanel.add(affPanel);
        groupPanel.add(deaffPanel);

        final JButton[] allButtons = {affRefreshBtn, affBtn, deaffRefreshBtn, deaffBtn};

        // === Refresh Groups（背景執行緒抓資料，EDT 更新清單）===
        affRefreshTask = new Runnable() {
            @Override
            public void run() {
                try {
                    final AffSnapshot snap = loadAffSnapshot();
                    SwingUtilities.invokeLater(() -> {
                        affModel.clear();
                        deaffModel.clear();
                        for (String n : snap.notAffiliated) affModel.addElement(n);   // 尚未加入 -> Affiliation List
                        for (String n : snap.affiliated) deaffModel.addElement(n);    // 已加入 -> De-affiliation List
                        updateMcdataGroupCombos(snap.affiliated);
                        messageArea.append("Group list refreshed.\n");
                    });

                } catch (Throwable ex) {
                    ex.printStackTrace();
                    appendAffMessage("Failed to refresh group list, keep the previous list: " + ex);
                }
            }
        };

        ActionListener refreshAction = e -> runAffTask(allButtons, affRefreshTask);
        affRefreshBtn.addActionListener(refreshAction);
        deaffRefreshBtn.addActionListener(refreshAction);

        // === Affiliation Button ===
        affBtn.addActionListener(e ->
                sendAffRequests(affGroupList.getSelectedValuesList(), true, allButtons));

        // === De-affiliation Button ===
        deaffBtn.addActionListener(e ->
                sendAffRequests(deaffGroupList.getSelectedValuesList(), false, allButtons));

        // === Layout ===
        panel.add(groupPanel, BorderLayout.CENTER);
        panel.add(new JScrollPane(messageArea), BorderLayout.SOUTH);

        return panel;
    }

    /** 在 aff 背景執行緒執行 task；執行期間按鈕 disable，避免連按重送。 */
    private void runAffTask(JButton[] buttons, Runnable task) {
        for (JButton b : buttons) b.setEnabled(false);
        affExecutor.execute(() -> {
            try {
                task.run();
            } finally {
                SwingUtilities.invokeLater(() -> {
                    for (JButton b : buttons) b.setEnabled(true);
                });
            }
        });
    }

    /**
     * 對選取的群組逐一送出 affiliation / de-affiliation PUBLISH（一個群組一個 PUBLISH）。
     * 結果由 NOTIFY 回來後經 onAffResult() 顯示並自動 Refresh。
     */
    private void sendAffRequests(List<String> selectedGroups, boolean isAff, JButton[] buttons) {
        final String label = isAff ? "Affiliation" : "De-affiliation";
        if (selectedGroups.isEmpty()) {
            appendAffMessage("Please select group(s) for " + label + ".");
            return;
        }
        final List<String> groups = new ArrayList<String>(selectedGroups);
        runAffTask(buttons, () -> {
            HashMap<String, String> groupDict = session.getGroupdictionary();
            for (String displayName : groups) {
                String groupURI = groupDict.get(displayName);
                if (groupURI == null) {
                    appendAffMessage("Cannot find Group URI: " + displayName);
                    continue;
                }
                // PIDF 內會自動補 "@server"，這裡只傳 Group ID
                String groupID = groupURI.split("@")[0];
                try {
                    if (isAff) {
                        session.aff(groupID);
                    } else {
                        session.deaff(groupID);
                    }
                    appendAffMessage(label + " requested: " + displayName);
                } catch (Throwable ex) {
                    ex.printStackTrace();
                    appendAffMessage(label + " failed: " + displayName + " (" + ex.getMessage() + ")");
                }
            }
        });
    }


    
    private JPanel createGroupcallPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        // 文字顯示區域（可保留用於訊息顯示）
        JTextArea messageArea = new JTextArea();
        JScrollPane scrollPane = new JScrollPane(messageArea);

        // 你所屬群組的 ComboBox（顯示 display name）
        JComboBox<String> affiliatedGroupComboBox = new JComboBox<>();

        // 按鈕區域
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        // Group Call 按鈕
        JButton sendBtn = new JButton("set up Session");
        sendBtn.addActionListener(e -> {
            try {
                String selectedDisplayName = (String) affiliatedGroupComboBox.getSelectedItem();
                if (selectedDisplayName != null) {
                    HashMap<String, String> groupDict = session.getGroupdictionary();
                    String groupURI = groupDict.get(selectedDisplayName);
                    if (groupURI != null) {
                        String groupID = groupURI.split("@")[0]; // 移除 @IP
                        session.sendInvite(groupID, session.getServerIp(), 70);
//                        Thread.sleep(150);
//                        session.sendInvite("2024_3_21_435882", session.getServerIp(), 70);

                    	messageArea.append(groupURI+"set up Session\n");
                    } else {
                        messageArea.append("找不到對應群組 URI\n");
                    }
                }
            } catch (Throwable ex) {
                ex.printStackTrace();
            }
        });

        // Refresh 按鈕：更新 aff group + display name 到 ComboBox
        JButton refreshBtn = new JButton("Refresh Groups");
        refreshBtn.addActionListener(e -> {
            try {
                affiliatedGroupComboBox.removeAllItems();
                session.getAllGroupDisplayName(session.getServerIp());
                List<String> affiliatedGroups = session.getDirectoryGroupIds(session.getDisplayName(), session.getServerIp());
                HashMap<String, String> groupDict = session.getGroupdictionary();
                
                System.out.println("========== groupDict 所有內容 ==========");
                for (Map.Entry<String, String> entry : groupDict.entrySet()) {
                    System.out.println("DisplayName: " + entry.getKey() + " -> URI: " + entry.getValue());
                }
                System.out.println("========================================");

                for (String group : affiliatedGroups) {
                    String fullURI = group + "@"+session.getServerIp();
                    System.out.println("查詢 fullURI: " + fullURI);
                    List<String> displayNames = getKeyList(groupDict, fullURI); // 反查 key
                    if (!displayNames.isEmpty()) {
                        affiliatedGroupComboBox.addItem(displayNames.get(0)); // 加入 display name
                    } else {
                        affiliatedGroupComboBox.addItem(group); // fallback: URI 本身
                    }
                }

//                messageArea.append("已更新群組\n");

            } catch (Throwable ex) {
                ex.printStackTrace();
            }
        });
        
        JButton releaseBtn = new JButton("Release Session");
        releaseBtn.addActionListener(e -> {
            try {
            	releasesession();
            	messageArea.append("Release Session\n");
            } catch (Throwable ex) {
                ex.printStackTrace();
            }
        });


        // 頂部區塊：顯示 ComboBox 和 Refresh 按鈕
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.add(new JLabel("Group list:"));
        topPanel.add(affiliatedGroupComboBox);
        topPanel.add(refreshBtn);
        
        buttonPanel.add(releaseBtn);

        // 按鈕區塊
        buttonPanel.add(sendBtn);
//        buttonPanel.add(endBtn);

        // 組合主畫面
        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

	public void releasesession() {
		session.releasesession();
//		try {
////			user.EmergencyStateCancel(IWFUI.user.GroupName, ServerIP);
//			for (String key : SipClient.mediaSipSessionMap.keySet()) {
//				MediaSipSession session = SipClient.mediaSipSessionMap.get(key);
//				session.closeSession(session);
//			}
////			if (!SipClient.EMRmediaSipSessionMap.isEmpty()) {
////				MediaSipSession EMRmediaSipSession = null;
////				for (String key : SipClient.EMRmediaSipSessionMap.keySet()) {
////					EMRmediaSipSession = SipClient.EMRmediaSipSessionMap.get(key);
////					user.sendEMRBye(EMRmediaSipSession);
////				}
////			}
//		} catch (ParseException e2) {
//			e2.printStackTrace();
//		} catch (SipException e3) {
//			e3.printStackTrace();
//		} catch (ParserConfigurationException e4) {
//			e4.printStackTrace();
//		} catch (TransformerException e5) {
//			e5.printStackTrace();
//		}
	}

    
    public static List<String> getKeyList(Map<String, String> map, String value) {
        List<String> list = new ArrayList<>();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (entry.getValue().equals(value)) {
                list.add(entry.getKey());
            }
        }
        return list;
    }



	public void appendMessage(String text) {
		// 
		
	}
}

