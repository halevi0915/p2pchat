package p2pchat.network;

/** What the connection manager is doing right now. The GUI enables/disables controls by this. */
public enum ConnectionState {
    /** Nothing is going on. Hosting and connecting are allowed. */
    DISCONNECTED,
    /** Host mode: waiting for the other side to connect. */
    LISTENING,
    /** TCP connection is being opened (client) or just arrived (host); waiting for the HELLO exchange. */
    CONNECTING,
    /** Handshake done, messages can be sent and received. */
    CONNECTED
}
