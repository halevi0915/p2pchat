package p2pchat.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The messages of the current conversation, oldest first. Thread-safe: all operations are synchronized. */
public final class ChatHistory {
    private final List<Message> messages = new ArrayList<>();

    public void add(Message message) {
        Objects.requireNonNull(message, "message");
        synchronized (messages) {
            messages.add(message);
        }
    }

    /** Unmodifiable snapshot, oldest message first. */
    public List<Message> getAll() {
        synchronized (messages) {
            return List.copyOf(messages);
        }
    }

    public void clear() {
        synchronized (messages) {
            messages.clear();
        }
    }
    public int size() {
        synchronized (messages) {
            return messages.size();
        }
    }
}
