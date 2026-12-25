package org.nycu.mc.iwf.main;

import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 非同步行式 log：呼叫端只把字串放進佇列（不開檔、不加鎖），
 * 由單一背景執行緒批次寫入，檔案保持開啟。時間戳由呼叫端在事件當下取得，
 * 因此寫入延遲不影響實驗數據。程式結束時自動 flush。
 */
public final class AsyncLineLogger {

    private static final class Entry {
        final String path;
        final String line;
        Entry(String path, String line) { this.path = path; this.line = line; }
    }

    private static final LinkedBlockingQueue<Entry> QUEUE = new LinkedBlockingQueue<>();
    private static final Map<String, BufferedWriter> WRITERS = new HashMap<>();
    private static final Thread WORKER;

    static {
        WORKER = new Thread(AsyncLineLogger::runLoop, "AsyncLineLogger");
        WORKER.setDaemon(true);
        WORKER.start();
        Runtime.getRuntime().addShutdownHook(new Thread(AsyncLineLogger::drainAndClose, "AsyncLineLogger-flush"));
    }

    private AsyncLineLogger() {}

    /** 加入一行（line 需自帶換行）。 */
    public static void write(String path, String line) {
        QUEUE.offer(new Entry(path, line));
    }

    private static void runLoop() {
        List<Entry> batch = new ArrayList<>(1024);
        while (true) {
            try {
                Entry first = QUEUE.poll(200, TimeUnit.MILLISECONDS);
                if (first == null) {
                    continue;
                }
                batch.add(first);
                QUEUE.drainTo(batch, 4096);
                writeBatch(batch);
                batch.clear();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Throwable t) {
                t.printStackTrace();
                batch.clear();
            }
        }
    }

    private static synchronized void writeBatch(List<Entry> batch) {
        for (Entry e : batch) {
            try {
                writerFor(e.path).write(e.line);
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
        for (BufferedWriter w : WRITERS.values()) {
            try {
                w.flush();
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
    }

    private static BufferedWriter writerFor(String path) throws IOException {
        BufferedWriter w = WRITERS.get(path);
        if (w == null) {
            if (WRITERS.size() >= 16) {
                // 每次實驗換資料夾，舊檔案不再寫入：全部關掉，需要時會以附加模式重開
                for (BufferedWriter old : WRITERS.values()) {
                    old.close();
                }
                WRITERS.clear();
            }
            w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(path, true), StandardCharsets.UTF_8), 64 * 1024);
            WRITERS.put(path, w);
        }
        return w;
    }

    private static synchronized void drainAndClose() {
        List<Entry> rest = new ArrayList<>();
        QUEUE.drainTo(rest);
        writeBatch(rest);
        for (BufferedWriter w : WRITERS.values()) {
            try {
                w.close();
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
        WRITERS.clear();
    }
}
