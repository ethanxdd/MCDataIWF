package mcdataservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** server 的 INVITE 在少見的時間點失敗時，仍然只會有一個最終回應。不使用網路。 */
@Timeout(20)
class SdsSessionManagerTest {

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final CountDownLatch reserving = new CountDownLatch(1);
    private final CountDownLatch go = new CountDownLatch(1);
    private final SdsSessionManager manager = new SdsSessionManager(new SdsRoutingManager(), new SdsSessionManager.Signalling() {
        @Override
        public String localIp() {
            reserving.countDown();
            try {
                go.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "127.0.0.1";
        }

        @Override
        public String serverIp() {
            return "127.0.0.1";
        }

        @Override
        public String newCallId() {
            return "own";
        }

        @Override
        public void invite(String callId, String conversation, boolean group, String target, String selfPath) {
            calls.add("invite");
        }

        @Override
        public void cancel(String callId) {
            calls.add("cancel");
        }

        @Override
        public void bye(String callId) {
            calls.add("bye");
        }

        @Override
        public void answer(Object invite, String selfPath) {
            calls.add("answer");
        }

        @Override
        public void reject(Object invite, int code) {
            calls.add("reject " + invite + " " + code);
        }

        @Override
        public void received(String callId, String messageId, byte[] body) {
        }
    }, "tester");

    private Object field(String name) throws Exception {
        Field f = SdsSessionManager.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(manager);
    }

    private void waitForCall(String call) throws InterruptedException {
        for (int i = 0; i < 1000 && !calls.contains(call); i++) {
            Thread.sleep(5);
        }
        assertTrue(calls.contains(call), calls.toString());
    }

    @Test
    void connectionLostBeforeTheAnswerIsRejected() throws Exception {
        manager.onInvite("theirs", "c1", "conv", false, "bob", "a=path:msrp://127.0.0.1:1/x;tcp\r\na=x-mcdata-shared:1\r\n");
        reserving.await();
        SdsMsrpLink.Listener leg = (SdsMsrpLink.Listener) ((Map<?, ?>) field("legs")).get("conv");
        leg.onClosed("closed_by_server", Collections.<SdsOutgoing>emptyList());
        assertEquals(Collections.singletonList("reject theirs 500"), calls);
        assertEquals(0, manager.size());
        go.countDown();
        Thread.sleep(700);   // 不會再回 200，也不會對沒有建立的對話送 BYE
        assertEquals(Collections.singletonList("reject theirs 500"), calls);
    }

    @Test
    void heldInviteIsRejectedWhenTheSessionLimitIsReached() throws Exception {
        go.countDown();
        manager.open("conv", false, "bob");
        waitForCall("invite");
        manager.onInvite("theirs", "c1", "conv", false, "bob", "");
        AtomicInteger total = (AtomicInteger) field("LEGS");
        total.addAndGet(100000);   // 其他使用者用完了名額
        try {
            manager.onInviteFailed("own", 480);
            assertEquals("[invite, reject theirs 486]", calls.toString());
            assertEquals(0, manager.size());
        } finally {
            total.addAndGet(-100000);
        }
    }
}
