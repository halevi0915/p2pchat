package p2pchat.network;

// A call to ConnectionManager was refused right away (wrong state, bad argument, port in use, send failed).
public class ConnectionException extends Exception {
    public ConnectionException(String message) {
        super(message);
    }

    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
