package p2pchat.network;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.BindException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import p2pchat.Config;
import p2pchat.Log;
import p2pchat.model.Message;
import p2pchat.model.Username;
import p2pchat.protocol.MessageType;
import p2pchat.protocol.Protocol;
import p2pchat.protocol.ProtocolException;
import p2pchat.protocol.ProtocolMessage;

/**
 * Owns the single peer-to-peer connection: host mode (wait for the peer) or client mode
 * (connect to the peer), the HELLO handshake, chat messages and the goodbye.
 * It knows nothing about Swing; everything it does is reported through a ConnectionListener.
 *
 * Threads:
 *  the caller's thread (GUI): startHosting, connect, sendChat, disconnect
 *  host mode: an accept thread waits for the peer, then becomes the reader thread
 *  client mode: a connect thread opens the socket, then becomes the reader thread.
 *
 * The rules that keep it correct:
 *  One lock guards the state and the current session.
 *  Every way a connection can end (user, BYE, read error, write error, failed handshake) goes through endSession, which runs at most once per session
 *  Listener callbacks are made outside the lock.
 *  Writes are serialised with a separate per-session write lock.
 */
public class ConnectionManager {
    private final String username;
    private final ConnectionListener listener;
    private final int handshakeTimeoutMs;

    private final Object lock = new Object();
    private ConnectionState state = ConnectionState.DISCONNECTED;   // guarded by lock
    private ServerSocket serverSocket;                              // guarded by lock, only while LISTENING
    private Session session;                                        // guarded by lock, while CONNECTING/CONNECTED
    private volatile Thread acceptThread;                           // the thread blocked in accept() while LISTENING

    // State of one TCP connection. A new one is created for every host/connect attempt.
    private static final class Session {
        final Socket socket;
        final Object writeLock = new Object();
        volatile LineReader in;
        volatile BufferedWriter out;
        volatile Thread readerThread;
        // The three flags below are guarded by ConnectionManager.lock.
        boolean established;   // handshake finished
        boolean closing;       // the local user asked to close
        boolean closed;        // endSession already ran

        Session(Socket socket) {
            this.socket = socket;
        }
    }

    public ConnectionManager(String username, ConnectionListener listener) {
        this(username, listener, Config.HANDSHAKE_TIMEOUT_MS);
    }

    // Package-private: lets tests use a short handshake timeout.
    ConnectionManager(String username, ConnectionListener listener, int handshakeTimeoutMs) {
        if (!Username.isValid(username)) {
            throw new IllegalArgumentException("Invalid user name: " + Username.RULES);
        }
        this.username = username;
        this.listener = Objects.requireNonNull(listener, "listener");
        this.handshakeTimeoutMs = handshakeTimeoutMs;
    }

    public String getUsername() {
        return username;
    }

    public ConnectionState getState() {
        synchronized (lock) {
            return state;
        }
    }

    // ------------------------------------------------------------------ public actions

    /**
     * Host mode: start waiting for one peer. The port is bound before this method returns,
     * so "port already in use" is reported immediately as an exception.
     *
     * @param port the port to listen on; 0 lets the system pick a free one (used by tests)
     * @return the port that is actually used
     * @throws ConnectionException if not DISCONNECTED, the port is invalid or cannot be bound
     */
    public int startHosting(int port) throws ConnectionException {
        if (port < 0 || port > 65535) {
            throw new ConnectionException("Invalid port: " + port);
        }
        ServerSocket ss;
        synchronized (lock) {
            requireDisconnected();
            try {
                ss = new ServerSocket(port);
            } catch (BindException e) {
                throw new ConnectionException("Port " + port + " is already in use", e);
            } catch (IOException e) {
                throw new ConnectionException("Cannot listen on port " + port + ": " + e.getMessage(), e);
            }
            serverSocket = ss;
            state = ConnectionState.LISTENING;
        }
        int boundPort = ss.getLocalPort();
        Log.log("LISTENING", "port " + boundPort);
        fireState(ConnectionState.LISTENING);
        acceptThread = startThread("accept", () -> acceptOnce(ss));
        return boundPort;
    }

    /**
     * Client mode: connect to a peer. Returns immediately; the result arrives through the listener
     * onStateChanged(CONNECTED) + onPeerConnected, or onError.
     *
     * @throws ConnectionException if not DISCONNECTED or the arguments are invalid
     */
    public void connect(String host, int port, int timeoutMs) throws ConnectionException {
        if (host == null || host.isBlank()) {
            throw new ConnectionException("Host must not be empty");
        }
        if (port < 1 || port > 65535) {
            throw new ConnectionException("Invalid port: " + port);
        }
        if (timeoutMs < 0) {
            throw new ConnectionException("Invalid timeout: " + timeoutMs);
        }
        String target = host.trim();
        Session s;
        synchronized (lock) {
            requireDisconnected();
            s = new Session(new Socket());
            session = s;
            state = ConnectionState.CONNECTING;
        }
        Log.log("CONNECTING", target + ":" + port);
        fireState(ConnectionState.CONNECTING);
        startThread("connect", () -> connectAndRun(s, target, port, timeoutMs));
    }

    /**
     * Sends a chat message to the peer.
     *
     * @return the message as it was sent (the GUI adds it to its own chat history)
     * @throws ConnectionException if not connected, the text is empty or too long, or writing fails
     */
    public Message sendChat(String text) throws ConnectionException {
        if (text == null || text.isBlank()) {
            throw new ConnectionException("The message is empty");
        }
        if (text.length() > Config.MAX_TEXT_LENGTH) {
            throw new ConnectionException("The message is too long (max " + Config.MAX_TEXT_LENGTH + " characters)");
        }
        Session s;
        synchronized (lock) {
            if (state != ConnectionState.CONNECTED) {
                throw new ConnectionException("Not connected");
            }
            s = session;
        }
        Message sent = new Message(username, text);
        try {
            write(s, ProtocolMessage.chat(username, text, sent.getTimestamp()));
        } catch (IOException e) {
            endSession(s, DisconnectReason.CONNECTION_LOST, null);
            throw new ConnectionException("Sending failed, connection lost: " + e.getMessage(), e);
        }
        return sent;
    }

    /**
     * Ends whatever is going on: stops waiting (LISTENING), aborts a connection attempt (CONNECTING)
     * or says goodbye and closes (CONNECTED). Does nothing when already DISCONNECTED.
     * Takes at most Config.CLOSE_GRACE_MS (waiting for the peer / for the port to be released).
     */
    public void disconnect() {
        ServerSocket stopListening = null;
        Session s = null;
        boolean wasEstablished = false;
        synchronized (lock) {
            switch (state) {
                case DISCONNECTED -> { return; }
                case LISTENING -> {
                    stopListening = serverSocket;
                    serverSocket = null;
                    state = ConnectionState.DISCONNECTED;
                }
                case CONNECTING, CONNECTED -> {
                    s = session;
                    if (s.closing) {
                        return;                       // a second disconnect() is already doing the work
                    }
                    s.closing = true;
                    wasEstablished = s.established;
                }
            }
        }

        if (stopListening != null) {
            // Closing the ServerSocket makes the blocked accept() throw; that thread sees that it
            // was cancelled (serverSocket != ss) and exits quietly.
            closeQuietly(stopListening);
            awaitAcceptThreadExit();
            Log.log("DISCONNECTED", "stopped waiting");
            fireState(ConnectionState.DISCONNECTED);
            return;
        }

        if (wasEstablished) {
            sayGoodbye(s);
        }
        endSession(s, DisconnectReason.LOCAL_CLOSE, null);
    }

    // ------------------------------------------------------------------ worker threads

    // Host mode, accept thread: wait for exactly one peer, then serve it.
    private void acceptOnce(ServerSocket ss) {
        Socket peer;
        try {
            peer = ss.accept();
        } catch (IOException e) {
            synchronized (lock) {
                if (serverSocket != ss) {
                    return;                           // cancelled by disconnect(): expected, stay quiet
                }
                serverSocket = null;
                state = ConnectionState.DISCONNECTED;
            }
            closeQuietly(ss);
            Log.log("ERROR", "accept failed: " + e);
            notifyListener(l -> l.onError("Waiting for a connection failed: " + describe(e)));
            fireState(ConnectionState.DISCONNECTED);
            return;
        }

        Session s = new Session(peer);
        synchronized (lock) {
            if (serverSocket != ss) {                 // disconnect() won the race: drop the late peer
                closeQuietly(peer);
                return;
            }
            serverSocket = null;
            session = s;
            state = ConnectionState.CONNECTING;
        }
        closeQuietly(ss);                             // only one peer is served
        Log.log("CONNECTED", "peer " + peer.getRemoteSocketAddress() + " (handshake)");
        fireState(ConnectionState.CONNECTING);
        runSession(s);
    }

    // Client mode, connect thread: open the socket, then serve it.
    private void connectAndRun(Session s, String host, int port, int timeoutMs) {
        try {
            s.socket.connect(new InetSocketAddress(host, port), timeoutMs);
        } catch (IOException e) {
            failSession(s, "Cannot connect to " + host + ":" + port + " (" + describe(e) + ")");
            return;
        }
        Log.log("CONNECTED", "socket to " + host + ":" + port + " (handshake)");
        runSession(s);
    }

    // Both modes, same thread continues: handshake, then read messages until the connection ends.
    private void runSession(Session s) {
        s.readerThread = Thread.currentThread();
        String peerName;
        try {
            s.in = new LineReader(new InputStreamReader(s.socket.getInputStream(), StandardCharsets.UTF_8), Config.MAX_LINE_LENGTH);
            s.out = new BufferedWriter(new OutputStreamWriter(s.socket.getOutputStream(), StandardCharsets.UTF_8));
            write(s, ProtocolMessage.hello(username));
            peerName = awaitHello(s);
            s.socket.setSoTimeout(0);                 // handshake is over: wait for messages without a time limit
        } catch (IOException e) {
            failSession(s, "Handshake failed: " + describe(e));
            return;
        }

        synchronized (lock) {
            if (s.closed || s.closing) {
                return;                               // cancelled while handshaking; disconnect() cleans up
            }
            s.established = true;
            state = ConnectionState.CONNECTED;
        }
        Log.log("HELLO", "peer is " + peerName);
        fireState(ConnectionState.CONNECTED);
        notifyListener(l -> l.onPeerConnected(peerName));

        readLoop(s);
    }

    // Waits for the peer's HELLO. Garbage lines are dropped, but the total wait is limited.
    private String awaitHello(Session s) throws IOException {
        long deadline = System.currentTimeMillis() + handshakeTimeoutMs;
        while (true) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                throw new SocketTimeoutException("no HELLO received in time");
            }
            s.socket.setSoTimeout((int) remaining);

            String line;
            try {
                line = s.in.readLine();
            } catch (LineTooLongException e) {
                Log.log("DROPPED", e.getMessage());
                continue;
            }
            if (line == null) {
                throw new EOFException("peer closed the connection");
            }

            ProtocolMessage message;
            try {
                message = Protocol.parse(line);
            } catch (ProtocolException e) {
                Log.log("DROPPED", "malformed message during handshake: " + e.getMessage());
                continue;
            }
            if (message.getType() != MessageType.HELLO) {
                throw new IOException("expected HELLO but received " + message.getType());
            }
            return message.getUsername();
        }
    }

    // The receive loop. Bad lines are dropped and the connection stays up.
    private void readLoop(Session s) {
        try {
            while (true) {
                String line;
                try {
                    line = s.in.readLine();
                } catch (LineTooLongException e) {
                    Log.log("DROPPED", e.getMessage());
                    continue;
                }
                if (line == null) {                   // end of stream without a BYE
                    endSession(s, DisconnectReason.CONNECTION_LOST, null);
                    return;
                }

                ProtocolMessage message;
                try {
                    message = Protocol.parse(line);
                } catch (ProtocolException e) {
                    Log.log("DROPPED", "malformed message: " + e.getMessage());
                    continue;
                }

                switch (message.getType()) {
                    case CHAT -> deliver(message);
                    case BYE -> {
                        endSession(s, DisconnectReason.PEER_LEFT, null);
                        return;
                    }
                    case HELLO -> Log.log("IGNORED", "unexpected HELLO");
                }
            }
        } catch (IOException e) {
            // Includes the exception we cause ourselves by closing the socket in endSession();
            // in that case the session is already closed and this call does nothing.
            endSession(s, DisconnectReason.CONNECTION_LOST, null);
        }
    }

    private void deliver(ProtocolMessage m) {
        long time = m.getTimestamp() > 0 ? m.getTimestamp() : System.currentTimeMillis();
        Message message = new Message(m.getUsername(), m.getContent(), time);
        notifyListener(l -> l.onMessageReceived(message));
    }

    // ------------------------------------------------------------------ closing

    /**
     * The one and only place where a session ends. Safe to call from any thread, any number of
     * times: only the first call does anything.
     *
     * @param reason reported for an established session (forced to LOCAL_CLOSE if the user asked to close)
     * @param error  reported through onError if the session never got established; may be null
     */
    private void endSession(Session s, DisconnectReason reason, String error) {
        boolean wasEstablished;
        boolean closedByUser;
        synchronized (lock) {
            if (s.closed) {
                return;
            }
            s.closed = true;
            wasEstablished = s.established;
            closedByUser = s.closing;
            if (session == s) {
                session = null;
                state = ConnectionState.DISCONNECTED;
            }
            lock.notifyAll();                         // wakes sayGoodbye()
        }
        closeQuietly(s.socket);

        if (wasEstablished) {
            DisconnectReason finalReason = closedByUser ? DisconnectReason.LOCAL_CLOSE : reason;
            Log.log("DISCONNECTED", String.valueOf(finalReason));
            notifyListener(l -> l.onDisconnected(finalReason));
        } else if (error != null && !closedByUser) {  // a cancelled attempt is not an error
            Log.log("ERROR", error);
            notifyListener(l -> l.onError(error));
        }
        fireState(ConnectionState.DISCONNECTED);
    }

    // Ends a session that never got established, reporting the error.
    private void failSession(Session s, String error) {
        endSession(s, null, error);
    }

    /**
     * Sends BYE, then waits briefly for the peer to close its side before we close ours.
     * Closing a socket that still has unread incoming data makes TCP send a reset instead of a
     * normal close, and the reset can destroy our BYE before the peer reads it (then the peer
     * would report CONNECTION_LOST instead of PEER_LEFT).
     */
    private void sayGoodbye(Session s) {
        try {
            write(s, ProtocolMessage.bye());
            s.socket.shutdownOutput();                // sends FIN right behind the BYE
        } catch (IOException e) {
            return;                                   // peer already gone, closing is all that is left
        }
        if (Thread.currentThread() == s.readerThread) {
            return;                                   // called from a callback: our own thread cannot wait for itself
        }
        synchronized (lock) {
            long end = System.currentTimeMillis() + Config.CLOSE_GRACE_MS;
            try {
                while (!s.closed) {
                    long left = end - System.currentTimeMillis();
                    if (left <= 0) {
                        break;
                    }
                    lock.wait(left);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private void write(Session s, ProtocolMessage message) throws IOException {
        synchronized (s.writeLock) {                  // GUI thread and handshake/reader thread may both write
            s.out.write(Protocol.encode(message));
            s.out.write('\n');
            s.out.flush();
        }
    }

    // Must be called with lock held.
    private void requireDisconnected() throws ConnectionException {
        switch (state) {
            case DISCONNECTED -> { }
            case LISTENING -> throw new ConnectionException("Already waiting for a connection. Disconnect first.");
            case CONNECTING -> throw new ConnectionException("A connection attempt is already in progress.");
            case CONNECTED -> throw new ConnectionException("Already connected. Disconnect first.");
        }
    }

    private void fireState(ConnectionState newState) {
        notifyListener(l -> l.onStateChanged(newState));
    }

    // A buggy listener must not kill our worker threads.
    private void notifyListener(Consumer<ConnectionListener> call) {
        try {
            call.accept(listener);
        } catch (RuntimeException e) {
            Log.log("LISTENER ERROR", e.toString());
        }
    }

    /**
     * close() on a ServerSocket returns while another thread is still blocked in accept(), and the
     * operating system keeps the port until that thread has left the call. Waiting for the accept
     * thread guarantees that the port is really free when disconnect() returns.
     */
    private void awaitAcceptThreadExit() {
        Thread t = acceptThread;
        if (t == null || t == Thread.currentThread()) {
            return;
        }
        try {
            t.join(Config.CLOSE_GRACE_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Thread startThread(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void closeQuietly(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException ignored) {}
    }

    private static String describe(IOException e) {
        if (e instanceof SocketTimeoutException) return "timed out";
        if (e instanceof UnknownHostException) return "unknown host";
        if (e instanceof ConnectException) return "connection refused or unreachable";
        if (e instanceof EOFException) return "peer closed the connection";
        return String.valueOf(e.getMessage());
    }

    // ------------------------------------------------------------------ Swing helpers

    /**
     * A {@link ConnectionListener} that automatically wraps callbacks in
     * {@link SwingUtilities#invokeLater} for safe use on the Event Dispatch Thread.
     */
    public static class SwingListener implements ConnectionListener {
        private final Consumer<ConnectionState> onStateChanged;
        private final Consumer<String> onPeerConnected;
        private final Consumer<Message> onMessageReceived;
        private final Consumer<DisconnectReason> onDisconnected;
        private final Consumer<String> onError;

        public SwingListener(
                Consumer<ConnectionState> onStateChanged,
                Consumer<String> onPeerConnected,
                Consumer<Message> onMessageReceived,
                Consumer<DisconnectReason> onDisconnected,
                Consumer<String> onError) {
            this.onStateChanged = onStateChanged;
            this.onPeerConnected = onPeerConnected;
            this.onMessageReceived = onMessageReceived;
            this.onDisconnected = onDisconnected;
            this.onError = onError;
        }

        @Override
        public void onStateChanged(ConnectionState state) {
            SwingUtilities.invokeLater(() -> onStateChanged.accept(state));
        }

        @Override
        public void onPeerConnected(String peerName) {
            SwingUtilities.invokeLater(() -> onPeerConnected.accept(peerName));
        }

        @Override
        public void onMessageReceived(Message message) {
            SwingUtilities.invokeLater(() -> onMessageReceived.accept(message));
        }

        @Override
        public void onDisconnected(DisconnectReason reason) {
            SwingUtilities.invokeLater(() -> onDisconnected.accept(reason));
        }

        @Override
        public void onError(String message) {
            SwingUtilities.invokeLater(() -> onError.accept(message));
        }
    }

    /**
     * Convenience factory to create a SwingListener with lambda callbacks.
     * The GUI thread is assumed to be the Event Dispatch Thread.
     */
    public static ConnectionListener swingListener(
            Consumer<ConnectionState> onStateChanged,
            Consumer<String> onPeerConnected,
            Consumer<Message> onMessageReceived,
            Consumer<DisconnectReason> onDisconnected,
            Consumer<String> onError) {
        return new SwingListener(
                s -> { onStateChanged.accept(s); },
                name -> { onPeerConnected.accept(name); },
                msg -> { onMessageReceived.accept(msg); },
                reason -> { onDisconnected.accept(reason); },
                err -> { onError.accept(err); });
    }
}
