package mcdataservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SdsRoutingManagerTest {

    private final SdsRoutingManager m = new SdsRoutingManager();
    private final long t0 = System.nanoTime() / 1_000_000;

    private boolean add(String conversation, int n, String prefix, long at) {
        boolean result = false;
        for (int i = 0; i < n; i++) {
            result = m.record(conversation, prefix + i, at);
        }
        return result;
    }

    @Test
    void switchesAtTheSixthMessage() {
        assertFalse(add("alice", 5, "a", t0));
        assertTrue(m.record("alice", "x", t0 + 3000));
    }

    @Test
    void messagesOlderThanThreeSecondsDoNotCount() {
        add("alice", 5, "a", t0);
        assertFalse(m.record("alice", "x", t0 + 3001));
    }

    @Test
    void everyConversationHasItsOwnWindow() {
        add("alice", 5, "a", t0);
        add("bob", 5, "b", t0);
        assertTrue(m.record("bob", "x", t0));
        assertFalse(m.record("carol", "x", t0));
    }

    @Test
    void sameMessageCountsOnce() {
        String id = "3F0C1F4E-6b0e-4a3c-9f64-0a1b2c3d4e5f";
        add("alice", 4, "a", t0);
        assertFalse(m.record("alice", id, t0));
        assertFalse(m.record("alice", id.replace("-", "").toLowerCase(), t0 + 10));
    }

    @Test
    void pauseOnlyAffectsThatConversationAndIsNeverShortened() {
        m.pause("alice", 60000, t0);
        m.pause("alice", 10000, t0);
        assertFalse(add("alice", 6, "a", t0 + 59000));
        assertTrue(add("bob", 6, "b", t0 + 59000));
        assertTrue(m.record("alice", "x", t0 + 60000));
    }

    @Test
    void resetStartsCountingAgain() {
        add("alice", 6, "a", t0);
        m.reset("alice");
        assertFalse(add("alice", 5, "b", t0));
        assertTrue(m.record("alice", "x", t0));
    }

    @Test
    void idleConversationsAreRemoved() {
        for (int i = 0; i < 500; i++) {
            m.record("u" + i, "m", t0);
        }
        m.record("alice", "m", t0 + 60_000);
        assertEquals(1, m.conversations());
    }

    @Test
    void duplicateFilterIgnoresUuidFormatAndForgetsTheOldest() {
        SdsDuplicateFilter f = new SdsDuplicateFilter(2);
        assertTrue(f.add("AB-1"));
        assertFalse(f.add("ab1"));
        f.add("2");
        f.add("3");
        assertFalse(f.contains("ab1"));
        assertTrue(f.contains("3"));
    }
}
