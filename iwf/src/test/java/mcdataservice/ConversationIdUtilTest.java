package mcdataservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** 向量由 App 端規則產生，兩邊必須完全相同 */
class ConversationIdUtilTest {

    private static void pair(String expected, String a, String b) {
        assertEquals(expected, ConversationIdUtil.forOneToOne(a, b));
        assertEquals(expected, ConversationIdUtil.forOneToOne("sip:" + b + "@10.0.0.1", a + "@example.com"));
    }

    @Test
    void oneToOneVectors() {
        pair("8440cca7-6890-54e4-a6af-d1a9defc5577", "test1", "test2");
        pair("d42424f0-e40c-57d5-a6d2-90ebc0e00581", "Test1", "test2");
        pair("222f279c-95a4-5317-b9c7-70661dd8ff14", "test10", "test2");
        pair("4c4a41bf-e238-53c2-abb5-7300543c2f62", "a", "B");
        pair("b9594612-96ce-5d90-b226-a75b18281f27", "alice", "user_1");
        pair("366e0c02-aacf-55b5-a336-7af5ae791cea", "alice", "\u738b\u5c0f\u660e");
    }

    @Test
    void groupVectors() {
        assertEquals("3540a515-4ec2-51ab-b639-382dd9f95f8e", ConversationIdUtil.forGroup("2024_3_5_237858@example.com"));
        assertEquals("6b5b45bb-6dc8-556f-8599-b446b7a01a8c", ConversationIdUtil.forGroup("sip:Group1@example.com"));
        assertThrows(IllegalArgumentException.class, () -> ConversationIdUtil.forGroup("Group1"));
    }

    @Test
    void sentAndReceivedMessagesBelongToTheSameConversation() {
        SdsConversation sent = SdsConversation.of(true, "test1", "Group1", "example.com");
        assertEquals("6b5b45bb-6dc8-556f-8599-b446b7a01a8c", sent.id);
        String group = "<mcdatainfo><mcdata-Params><request-type>group-sds</request-type><mcdata-request-uri type=\"Normal\">"
                + "<mcdataURI>Group1@example.com</mcdataURI></mcdata-request-uri></mcdata-Params></mcdatainfo>"
                + "<sendermcdatauserID>test2@example.com</sendermcdatauserID>";
        assertEquals(sent.id, SdsConversation.ofReceived("test1", group, "x", "example.com").id);

        String one = "<request-type>one-to-one-sds</request-type><sendermcdatauserID>test2@example.com</sendermcdatauserID>";
        SdsConversation c = SdsConversation.ofReceived("test1", one, "Group1", "example.com");
        assertEquals("8440cca7-6890-54e4-a6af-d1a9defc5577", c.id);
        assertEquals("test2", c.target);
        assertNotEquals(c.id, sent.id);
    }
}
