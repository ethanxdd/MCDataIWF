package org.nycu.mc.iwf.main;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.prefs.Preferences;

/**
 * 每次實驗一個資料夾：<log 位置>\yyyyMMdd_HHmmss_標籤\
 *   experiment.txt        實驗設定（對象、大小、速率…）與開始／結束時間
 *   events.csv            所有收送事件（見 TransferLog）
 *   media_timing.csv      media plane 每筆傳送的各階段時間（見 TransferLog.writeTiming）
 *   fd_http_log.txt、fd_httpend_log.txt   舊格式，內容不變
 *
 * log 位置依序採用：-Diwf.logDir=路徑 → 畫面上「log 位置」選過的（每台電腦／VM 各自記住）
 * → D:\IWF_experiment_logs（有 D 槽時）→ 執行目錄下的 IWF_experiment_logs。
 * 發送端按 Start 時自動開新資料夾；接收端第一次寫 log 時自動開，之後可按「新實驗資料夾」換新的。
 */
public final class ExperimentLog {

    private static final DateTimeFormatter DIR_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter TEXT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private static volatile String dir;    // 目前實驗的資料夾，結尾含分隔字元
    private static int active = 0;         // 進行中的壓測數

    private ExperimentLog() {}

    /** 目前實驗資料夾裡的檔案路徑；還沒有資料夾就先建立。 */
    static String path(String fileName) {
        String d = dir;
        if (d == null) {
            synchronized (ExperimentLog.class) {
                if (dir == null) {
                    open("receive");
                }
                d = dir;
            }
        }
        return d + fileName;
    }

    /** 壓測開始。同一個程式裡已有壓測在跑時沿用同一個資料夾，只補記設定。 */
    public static synchronized String begin(String label, String settings) {
        if (active++ == 0) {
            open(label);
        }
        note("begin", settings);
        return dir;
    }

    /** 壓測結束。之後才到的紀錄仍寫在同一個資料夾，直到下一次實驗開始。 */
    public static synchronized void end(String summary) {
        if (active > 0) {
            active--;
        }
        note("end", summary);
    }

    /** 手動換新資料夾（主要給接收端用）。壓測進行中不換，回傳 null。 */
    public static synchronized String newFolder(String label) {
        if (active > 0) {
            return null;
        }
        open(label);
        return dir;
    }

    /** 目前的 log 位置（各次實驗資料夾的上一層） */
    public static String root() {
        String r = System.getProperty("iwf.logDir");
        if (r == null) {
            r = prefs().get(PREF_KEY, null);
        }
        if (r == null) {
            r = new File("D:\\").isDirectory() ? "D:\\IWF_experiment_logs" : "IWF_experiment_logs";
        }
        return new File(r).getAbsolutePath();
    }

    /** 設定並記住 log 位置，下一個實驗資料夾開始生效。不能寫入時回傳 false，不改設定。 */
    public static boolean setRoot(File folder) {
        try {
            folder.mkdirs();
            File t = File.createTempFile("iwf", ".tmp", folder);   // 實際寫一次，確認共用資料夾可寫
            t.delete();
            prefs().put(PREF_KEY, folder.getAbsolutePath());
            System.clearProperty("iwf.logDir");
            return true;
        } catch (java.io.IOException | RuntimeException e) {
            return false;
        }
    }

    private static final String PREF_KEY = "logDir";

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(ExperimentLog.class);
    }

    private static void note(String what, String text) {
        AsyncLineLogger.write(dir + "experiment.txt",
                what + " " + LocalDateTime.now().format(TEXT_TIME) + "  " + text + "\n");
    }

    private static void open(String label) {
        String root = root();
        String safe = label == null ? "" : label.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        String name = LocalDateTime.now().format(DIR_TIME) + (safe.isEmpty() ? "" : "_" + safe);
        File f = new File(root, name);
        for (int i = 2; f.exists(); i++) {
            f = new File(root, name + "_" + i);
        }
        if (!f.mkdirs()) {
            System.err.println("[LOG] 無法建立 " + f + "，改寫到執行目錄");
            f = new File("IWF_experiment_logs", f.getName());
            f.mkdirs();
        }
        String d = f.getAbsolutePath() + File.separator;
        AsyncLineLogger.write(d + TransferLog.FILE, TransferLog.HEADER);
        AsyncLineLogger.write(d + TransferLog.TIMING_FILE, TransferLog.TIMING_HEADER);
        dir = d;
        System.out.println("[LOG] 本次實驗資料夾: " + d);
    }
}
