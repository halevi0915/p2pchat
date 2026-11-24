package p2pchat.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MessageTest {

    @Test
    void keepsItsValues() {
        Message m = new Message("alice", "hi", 42L);
        assertEquals("alice", m.getSender());
        assertEquals("hi", m.getText());
        assertEquals(42L, m.getTimestamp());
    }

    @Test
    void shortConstructorUsesCurrentTime() {
        long before = System.currentTimeMillis();
        Message m = new Message("alice", "hi");
        long after = System.currentTimeMillis();
        assertTrue(m.getTimestamp() >= before && m.getTimestamp() <= after);
    }

    @Test
    void rejectsNulls() {
        assertThrows(NullPointerException.class, () -> new Message(null, "x", 1));
        assertThrows(NullPointerException.class, () -> new Message("a", null, 1));
    }

    @Test
    void equalsComparesAllFields() {
        assertEquals(new Message("a", "x", 1), new Message("a", "x", 1));
        assertNotEquals(new Message("a", "x", 1), new Message("a", "x", 2));
        assertNotEquals(new Message("a", "x", 1), new Message("b", "x", 1));
    }
}
