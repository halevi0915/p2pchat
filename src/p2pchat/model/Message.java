package p2pchat.model;

import java.util.Objects;

/** One chat message (immutable). The timestamp is the sending time in epoch milliseconds. */
public final class Message {
    private final String sender;
    private final String text;
    private final long timestamp;

    public Message(String sender, String text, long timestamp) {
        this.sender = Objects.requireNonNull(sender, "sender");
        this.text = Objects.requireNonNull(text, "text");
        this.timestamp = timestamp;
    }

    /** Creates a message stamped with the current time. */
    public Message(String sender, String text) {
        this(sender, text, System.currentTimeMillis());
    }

    public String getSender() { return sender; }
    public String getText() { return text; }
    public long getTimestamp() { return timestamp; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Message)) return false;
        Message m = (Message) o;
        return timestamp == m.timestamp && sender.equals(m.sender) && text.equals(m.text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sender, text, timestamp);
    }

    @Override
    public String toString() {
        return sender + ": " + text;
    }
}
