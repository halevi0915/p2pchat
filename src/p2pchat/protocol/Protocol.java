package p2pchat.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Converts between {@link ProtocolMessage} and one line of JSON text.
 * The connection layer appends the '\n' and splits the stream into lines.
 */
public final class Protocol {
    // Compact output (no pretty printing): a message must never contain a raw newline.
    // Newlines inside chat text are escaped as \n by Gson.
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private Protocol() {}

    /** The JSON text of the message; always a single line. */
    public static String encode(ProtocolMessage message) {
        return GSON.toJson(message);
    }

    /**
     * Parses one received line.
     *
     * @throws ProtocolException if the line is not valid JSON, not an object, has an unknown or
     *         missing type, or lacks a field its type requires. Unknown extra fields are ignored.
     */
    public static ProtocolMessage parse(String line) throws ProtocolException {
        if (line == null || line.isBlank()) {
            throw new ProtocolException("empty line");
        }

        JsonElement root;
        try {
            root = JsonParser.parseString(line);
        } catch (JsonParseException e) {
            throw new ProtocolException("not valid JSON", e);
        }
        if (!root.isJsonObject()) {
            throw new ProtocolException("JSON root is not an object");
        }

        ProtocolMessage message;
        try {
            message = GSON.fromJson(root, ProtocolMessage.class);
        } catch (JsonParseException e) {
            throw new ProtocolException("invalid field value: " + e.getMessage(), e);
        }

        // Gson turns an unknown enum value into null instead of failing.
        if (message == null || message.getType() == null) {
            throw new ProtocolException("missing or unknown type");
        }
        switch (message.getType()) {
            case HELLO -> requireText(message.getUsername(), "username");
            case CHAT -> {
                requireText(message.getUsername(), "username");
                requireText(message.getContent(), "content");
            }
            case BYE -> { }
        }
        return message;
    }

    private static void requireText(String value, String field) throws ProtocolException {
        if (value == null || value.isBlank()) {
            throw new ProtocolException("missing field: " + field);
        }
    }
}
