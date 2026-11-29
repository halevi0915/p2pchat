package p2pchat.gui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import p2pchat.network.ConnectionState;
import p2pchat.network.DisconnectReason;

// All the sentences the GUI builds from backend values. Plain functions, no Swing.
public final class Texts {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String DOT = " \u00b7 ";

    private Texts() {}

    // HH:mm in the local time zone.
    public static String time(long epochMillis) {
        return time(epochMillis, ZoneId.systemDefault());
    }

    public static String time(long epochMillis, ZoneId zone) {
        return TIME.withZone(zone).format(Instant.ofEpochMilli(epochMillis));
    }

    public static String stateTitle(ConnectionState state) {
        return switch (state) {
            case DISCONNECTED -> "Not connected";
            case LISTENING -> "Waiting for a peer";
            case CONNECTING -> "Connecting\u2026";
            case CONNECTED -> "Connected";
        };
    }

    /**
     * The second line of the status bar.
     *
     * @param peer     the peer's name, or null if not known (yet)
     * @param endpoint where the connection goes, e.g. "joined 127.0.0.1:5001"; null if not known
     */
    public static String statusDetail(ConnectionState state, String peer, String endpoint) {
        return switch (state) {
            case DISCONNECTED -> "Host a chat or join one to start talking";
            case LISTENING -> endpoint != null ? endpoint : "Waiting for someone to connect";
            case CONNECTING -> endpoint != null ? endpoint : "Setting up the connection\u2026";
            case CONNECTED -> "Peer: " + (peer != null ? peer : "\u2026") + (endpoint != null ? DOT + endpoint : "");
        };
    }

    // What to tell the user when an established connection has ended. peer may be null.
    public static String disconnectNotice(DisconnectReason reason, String peer) {
        String who = peer != null ? peer : "The other side";
        return switch (reason) {
            case LOCAL_CLOSE -> "You disconnected.";
            case PEER_LEFT -> who + " left the chat.";
            case CONNECTION_LOST -> "Connection lost: " + who + " disappeared without saying goodbye.";
        };
    }

    // Only a lost connection is a problem; leaving on purpose (either side) is normal.
    public static boolean isProblem(DisconnectReason reason) {
        return reason == DisconnectReason.CONNECTION_LOST;
    }
}
