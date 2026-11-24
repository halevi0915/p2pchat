package p2pchat.protocol;

import java.util.Objects;

/**
 * One message on the wire. A single flat class keeps Gson usage trivial; which fields are
 * required depends on the type (see {@link Protocol#parse}):
 * <pre>
 * {"type":"hello","username":"alice","timestamp":1732180000000}
 * {"type":"chat","username":"alice","content":"hi!","timestamp":1732180005000}
 * {"type":"bye","timestamp":1732180100000}
 * </pre>
 * Field names follow Roomy's packets ({@code type}, {@code username}, {@code content}).
 * Fields are not final because Gson fills them by reflection.
 */
public final class ProtocolMessage {
    private MessageType type;
    private String username;
    private String content;
    private long timestamp;

    private ProtocolMessage() {}   // used by Gson

    private ProtocolMessage(MessageType type, String username, String content, long timestamp) {
        this.type = type;
        this.username = username;
        this.content = content;
        this.timestamp = timestamp;
    }

    public static ProtocolMessage hello(String username) {
        return new ProtocolMessage(MessageType.HELLO, username, null, System.currentTimeMillis());
    }

    public static ProtocolMessage chat(String username, String content, long timestamp) {
        return new ProtocolMessage(MessageType.CHAT, username, content, timestamp);
    }

    public static ProtocolMessage bye() {
        return new ProtocolMessage(MessageType.BYE, null, null, System.currentTimeMillis());
    }

    public MessageType getType() { return type; }
    public String getUsername() { return username; }
    public String getContent() { return content; }
    public long getTimestamp() { return timestamp; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ProtocolMessage)) return false;
        ProtocolMessage m = (ProtocolMessage) o;
        return timestamp == m.timestamp && type == m.type
                && Objects.equals(username, m.username) && Objects.equals(content, m.content);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, username, content, timestamp);
    }

    @Override
    public String toString() {
        return Protocol.encode(this);
    }
}
