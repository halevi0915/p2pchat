package p2pchat.network;

/**
 * A call to {@link ConnectionManager} was refused right away (wrong state, bad argument,
 * port in use, send failed). The message is written for the user and can go straight into a dialog.
 */
public class ConnectionException extends Exception {
    public ConnectionException(String message) {
        super(message);
    }

    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
