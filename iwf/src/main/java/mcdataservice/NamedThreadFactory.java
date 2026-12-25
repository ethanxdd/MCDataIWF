package mcdataservice;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** 建立有名稱與流水號的執行緒，供 {@link MsrpThreadPoolManager} 使用。 */
public class NamedThreadFactory implements ThreadFactory {

    private final String baseName;
    private final AtomicInteger count = new AtomicInteger(1);

    public NamedThreadFactory(String baseName) {
        this.baseName = baseName;
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread t = new Thread(r);
        t.setName(baseName + "-" + count.getAndIncrement());
        return t;
    }
}