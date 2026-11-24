package p2pchat.network;

/** Why an established connection ended. The GUI shows a different notice for each. */
public enum DisconnectReason {
    /** We closed it ourselves (Disconnect menu, window closed). */
    LOCAL_CLOSE,
    /** The peer said goodbye properly (received a BYE message). */
    PEER_LEFT,
    /** The connection broke without a goodbye: peer crashed, cable pulled, read/write error. */
    CONNECTION_LOST
}
