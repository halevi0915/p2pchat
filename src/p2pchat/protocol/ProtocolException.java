package p2pchat.protocol;

/** A received line is not a valid protocol message. The connection layer drops such lines. */
public class ProtocolException extends Exception {
    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
