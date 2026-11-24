package p2pchat.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatHistoryTest {

    @Test
    void keepsOrder() {
        ChatHistory history = new ChatHistory();
        Message first = new Message("a", "1", 1);
        Message second = new Message("b", "2", 2);
        history.add(first);
        history.add(second);
        assertEquals(List.of(first, second), history.getAll());
        assertEquals(2, history.size());
    }

    @Test
    void clearEmptiesIt() {
        ChatHistory history = new ChatHistory();
        history.add(new Message("a", "1", 1));
        history.clear();
        assertEquals(0, history.size());
        assertTrue(history.getAll().isEmpty());
    }

    @Test
    void returnedListCannotBeModified() {
        ChatHistory history = new ChatHistory();
        history.add(new Message("a", "1", 1));
        List<Message> all = history.getAll();
        assertThrows(UnsupportedOperationException.class, () -> all.add(new Message("b", "2", 2)));
    }

    @Test
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new ChatHistory().add(null));
    }
}
