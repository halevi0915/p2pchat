package p2pchat;

/**
 * Central place for tunable constants (the Java counterpart of Roomy's conf.py).
 */
public final class Config {
    private Config() {}

    /** Longest allowed own user name (same rule as Roomy: USERNAME_MAX_LEN). */
    public static final int USERNAME_MAX_LEN = 10;

    /** Longest chat text in characters. Keeps one JSON line well below MAX_LINE_LENGTH. */
    public static final int MAX_TEXT_LENGTH = 1000;

    /** Longest accepted protocol line in characters (Roomy: MAX_MSG_SIZE). Longer lines are dropped. */
    public static final int MAX_LINE_LENGTH = 8192;

    /** Default timeout for opening a TCP connection (client mode). */
    public static final int CONNECT_TIMEOUT_MS = 5000;

    /** How long the peer may take to send its HELLO after the TCP connection is up. */
    public static final int HANDSHAKE_TIMEOUT_MS = 5000;

    /** After sending BYE we wait this long for the peer to close its side before we close ours. */
    public static final int CLOSE_GRACE_MS = 500;

    public static final String CONTACTS_FILE_PREFIX = "contacts_";
    public static final String CONTACTS_FILE_SUFFIX = ".json";
}
