package p2pchat.network;

import p2pchat.model.Message;

/**
 * Receives everything that happens on a ConnectionManager.
 *
 * Threading: all methods are called on background threads, never on the Swing thread.
 * A GUI implementation must wrap its work in SwingUtilities.invokeLater.
 * Callbacks are never made while the manager holds its internal lock, so it is safe to call
 * the manager (for example {@code disconnect()}) from inside a callback.
 */
public interface ConnectionListener {

    // The state changed (also reported for the very first change after a call).
    void onStateChanged(ConnectionState state);

    // The handshake finished: the peer introduced itself with this name.
    void onPeerConnected(String peerName);

    // A chat message arrived from the peer.
    void onMessageReceived(Message message);

    // An established connection ended (exactly once per connection).
    void onDisconnected(DisconnectReason reason);

    // Something failed in the background (connect refused, handshake failed, accept failed).
    void onError(String message);
}
