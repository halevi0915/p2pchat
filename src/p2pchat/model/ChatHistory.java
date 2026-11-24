package p2pchat.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The messages of the current conversation, oldest first. Not thread-safe (use from the GUI thread). */
public final class ChatHistory {
    private final List<Message> messages = new ArrayList<>();

    public void add(Message message) {
        messages.add(Objects.requireNonNull(message, "message"));
    }

    /** Unmodifiable snapshot, oldest message first. */
    public List<Message> getAll() {
        return List.copyOf(messages);
    }

    public void clear() { messages.clear(); }
    public int size() { return messages.size(); }
}
