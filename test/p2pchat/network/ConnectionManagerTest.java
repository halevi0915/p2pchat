package p2pchat.network;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import p2pchat.Config;
import p2pchat.Log;
import p2pchat.model.Message;
import p2pchat.protocol.MessageType;
import p2pchat.protocol.Protocol;
import p2pchat.protocol.ProtocolMessage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real sockets on localhost: two ConnectionManagers talk to each other, or one talks to a "raw"
 * socket that the test controls by hand (to send garbage, vanish, stay silent...).
 * Hosting uses port 0 (the system picks a free port) so tests never collide.
 */
@Timeout(value = 20, unit = TimeUnit.SECONDS)
class ConnectionManagerTest {
    private static final String LOCALHOST = "127.0.0.1";
    private static final long WAIT_MS = 4000;

    // ------------------------------------------------------------------ test helpers

    // Records every callback as a short string such as "STATE:CONNECTED" or "MSG:alice:hi".
    static class Recorder implements ConnectionListener {
        private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        private final List<String> all = new CopyOnWriteArrayList<>();
        volatile Message lastMessage;

        private void record(String event) {
            all.add(event);
            queue.add(event);
        }

        @Override public void onStateChanged(ConnectionState s) { record("STATE:" + s); }
        @Override public void onPeerConnected(String name) { record("PEER:" + name); }
        @Override public void onMessageReceived(Message m) { lastMessage = m; record("MSG:" + m.getSender() + ":" + m.getText()); }
        @Override public void onDisconnected(DisconnectReason r) { record("DISC:" + r); }
        @Override public void onError(String message) { record("ERR:" + message); }

        // Waits for the next event that starts with the prefix; earlier events are skipped.
        String await(String prefix) throws InterruptedException {
            long end = System.currentTimeMillis() + WAIT_MS;
            while (true) {
                long left = end - System.currentTimeMillis();
                String event = left > 0 ? queue.poll(left, TimeUnit.MILLISECONDS) : null;
                if (event == null) {
                    fail("Timed out waiting for '" + prefix + "'. Events so far: " + all);
                }
                if (event.startsWith(prefix)) {
                    return event;
                }
            }
        }

        long count(String prefix) {
            return all.stream().filter(e -> e.startsWith(prefix)).count();
        }
    }

    // A manager together with its recorder.
    static final class Peer {
        final Recorder events;
        final ConnectionManager manager;

        Peer(String name) { this(name, new Recorder()); }
        Peer(String name, Recorder events) { this.events = events; manager = new ConnectionManager(name, events); }
        Peer(String name, int handshakeTimeoutMs) { events = new Recorder(); manager = new ConnectionManager(name, events, handshakeTimeoutMs); }
    }

    private final List<Peer> peers = new ArrayList<>();
    private final List<AutoCloseable> things = new ArrayList<>();

    private Peer peer(String name) {
        Peer p = new Peer(name);
        peers.add(p);
        return p;
    }

    private <T extends AutoCloseable> T track(T closeable) {
        things.add(closeable);
        return closeable;
    }

    @BeforeAll
    static void silenceLog() {
        Log.setEnabled(false);
        // The Swing test only needs the event thread, not a screen. Without this, a DISPLAY that points
        // to nowhere (typical on WSL or over SSH) makes AWT fail. Must be set before AWT starts.
        System.setProperty("java.awt.headless", "true");
    }

    @AfterEach
    void cleanUp() throws Exception {
        for (Peer p : peers) {
            p.manager.disconnect();
        }
        for (AutoCloseable c : things) {
            c.close();
        }
    }

    // alice hosts, bob connects, both finished the handshake.
    private Peer[] connectedPair() throws Exception {
        Peer alice = peer("alice");
        Peer bob = peer("bob");
        int port = alice.manager.startHosting(0);
        bob.manager.connect(LOCALHOST, port, 2000);
        alice.events.await("PEER:bob");
        bob.events.await("PEER:alice");
        return new Peer[]{alice, bob};
    }

    // A raw socket connected to a hosting manager; has already sent its HELLO and been accepted.
    private Socket rawClientOf(Peer host, String rawName) throws Exception {
        int port = host.manager.startHosting(0);
        Socket raw = track(new Socket(LOCALHOST, port));
        sendRaw(raw, Protocol.encode(ProtocolMessage.hello(rawName)));
        host.events.await("PEER:" + rawName);
        return raw;
    }

    private static void sendRaw(Socket socket, String line) throws IOException {
        Writer w = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
        w.write(line + "\n");
        w.flush();
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    // ------------------------------------------------------------------ happy path

    @Test
    void hostAndClientHandshakeAndChatBothWays() throws Exception {
        Peer alice = peer("alice");
        Peer bob = peer("bob");

        int port = alice.manager.startHosting(0);
        assertEquals(ConnectionState.LISTENING, alice.manager.getState());
        alice.events.await("STATE:LISTENING");

        bob.manager.connect(LOCALHOST, port, 2000);
        assertEquals("PEER:bob", alice.events.await("PEER:"));
        assertEquals("PEER:alice", bob.events.await("PEER:"));
        assertEquals(ConnectionState.CONNECTED, alice.manager.getState());
        assertEquals(ConnectionState.CONNECTED, bob.manager.getState());

        Message sent = alice.manager.sendChat("Szia Béla! Árvíztűrő tükörfúrógép");
        assertEquals("alice", sent.getSender());
        bob.events.await("MSG:alice:Szia Béla! Árvíztűrő tükörfúrógép");

        bob.manager.sendChat("two\nlines \"quoted\"");
        alice.events.await("MSG:bob:two\nlines \"quoted\"");
    }

    @Test
    void manyMessagesArriveInOrder() throws Exception {
        Peer[] p = connectedPair();
        for (int i = 0; i < 50; i++) {
            p[0].manager.sendChat("m" + i);
        }
        for (int i = 0; i < 50; i++) {
            assertEquals("MSG:alice:m" + i, p[1].events.await("MSG:"));
        }
    }

    @Test
    void sendChatReturnsTheMessageWithItsTimestamp() throws Exception {
        Peer[] p = connectedPair();
        long before = System.currentTimeMillis();
        Message sent = p[0].manager.sendChat("hi");
        assertTrue(sent.getTimestamp() >= before);
        assertEquals("hi", sent.getText());
    }

    // ------------------------------------------------------------------ disconnecting

    @Test
    void gracefulDisconnectIsReportedAsPeerLeftOnTheOtherSide() throws Exception {
        Peer[] p = connectedPair();

        p[0].manager.disconnect();

        assertEquals(ConnectionState.DISCONNECTED, p[0].manager.getState());
        assertEquals("DISC:LOCAL_CLOSE", p[0].events.await("DISC:"));
        assertEquals("DISC:PEER_LEFT", p[1].events.await("DISC:"));
        p[1].events.await("STATE:DISCONNECTED");
        assertEquals(ConnectionState.DISCONNECTED, p[1].manager.getState());
    }

    @Test
    void gracefulDisconnectWorksFromTheClientSideToo() throws Exception {
        Peer[] p = connectedPair();
        p[1].manager.disconnect();
        assertEquals("DISC:LOCAL_CLOSE", p[1].events.await("DISC:"));
        assertEquals("DISC:PEER_LEFT", p[0].events.await("DISC:"));
    }

    @Test
    void gracefulDisconnectRightAfterSendingStillDeliversTheMessageAndTheBye() throws Exception {
        Peer[] p = connectedPair();
        p[0].manager.sendChat("last words");
        p[0].manager.disconnect();
        p[1].events.await("MSG:alice:last words");
        assertEquals("DISC:PEER_LEFT", p[1].events.await("DISC:"));
    }

    @Test
    void peerVanishingWithoutByeIsReportedAsConnectionLost() throws Exception {
        Peer alice = peer("alice");
        Socket raw = rawClientOf(alice, "rawpeer");

        raw.close();                                   // no BYE

        assertEquals("DISC:CONNECTION_LOST", alice.events.await("DISC:"));
        alice.events.await("STATE:DISCONNECTED");
        assertEquals(ConnectionState.DISCONNECTED, alice.manager.getState());
    }

    @Test
    void managerIsUsableAgainAfterTheConnectionEnded() throws Exception {
        Peer[] p = connectedPair();
        p[0].manager.disconnect();
        p[1].events.await("DISC:");

        int port = p[1].manager.startHosting(0);       // roles swapped on purpose
        p[0].manager.connect(LOCALHOST, port, 2000);
        p[1].events.await("PEER:alice");
        p[0].events.await("PEER:bob");                 // each side finishes its handshake on its own thread
        p[0].manager.sendChat("second round");
        p[1].events.await("MSG:alice:second round");
    }

    @Test
    void disconnectWhenAlreadyDisconnectedDoesNothing() {
        Peer alice = peer("alice");
        alice.manager.disconnect();
        alice.manager.disconnect();
        assertEquals(0, alice.events.all.size());
    }

    @Test
    void bothSidesDisconnectingAtTheSameTimeEndsEachSessionExactlyOnce() throws Exception {
        Peer[] p = connectedPair();
        Thread t1 = new Thread(p[0].manager::disconnect);
        Thread t2 = new Thread(p[1].manager::disconnect);
        t1.start();
        t2.start();
        t1.join();
        t2.join();

        p[0].events.await("STATE:DISCONNECTED");
        p[1].events.await("STATE:DISCONNECTED");
        Thread.sleep(300);                             // give a (buggy) second event time to show up
        assertEquals(1, p[0].events.count("DISC:"), p[0].events.all.toString());
        assertEquals(1, p[1].events.count("DISC:"), p[1].events.all.toString());
        assertEquals(0, p[0].events.count("ERR:"));
        assertEquals(0, p[1].events.count("ERR:"));
    }

    // ------------------------------------------------------------------ errors when starting

    @Test
    void hostingOnABusyPortFailsImmediatelyAndLeavesTheManagerUsable() throws Exception {
        Peer alice = peer("alice");
        Peer bob = peer("bob");
        int port = alice.manager.startHosting(0);

        ConnectionException e = assertThrows(ConnectionException.class, () -> bob.manager.startHosting(port));
        assertTrue(e.getMessage().contains("already in use"), e.getMessage());
        assertEquals(ConnectionState.DISCONNECTED, bob.manager.getState());

        assertTrue(bob.manager.startHosting(0) > 0);   // still works
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ConnectionManager("not valid!", new Recorder()));

        Peer alice = peer("alice");
        assertThrows(ConnectionException.class, () -> alice.manager.startHosting(-1));
        assertThrows(ConnectionException.class, () -> alice.manager.startHosting(65536));
        assertThrows(ConnectionException.class, () -> alice.manager.connect(LOCALHOST, 0, 1000));
        assertThrows(ConnectionException.class, () -> alice.manager.connect(LOCALHOST, 70000, 1000));
        assertThrows(ConnectionException.class, () -> alice.manager.connect(LOCALHOST, 5000, -1));
        assertThrows(ConnectionException.class, () -> alice.manager.connect("", 5000, 1000));
        assertThrows(ConnectionException.class, () -> alice.manager.connect("   ", 5000, 1000));
        assertThrows(ConnectionException.class, () -> alice.manager.connect(null, 5000, 1000));
        assertEquals(ConnectionState.DISCONNECTED, alice.manager.getState());
    }

    @Test
    void connectingToNobodyReportsAnErrorAndGoesBackToDisconnected() throws Exception {
        Peer bob = peer("bob");
        int deadPort = freePort();

        bob.manager.connect(LOCALHOST, deadPort, 2000);

        String error = bob.events.await("ERR:");
        assertTrue(error.contains("Cannot connect"), error);
        bob.events.await("STATE:DISCONNECTED");
        assertEquals(ConnectionState.DISCONNECTED, bob.manager.getState());
        assertEquals(0, bob.events.count("DISC:"));    // never established, so no "disconnected" event
    }

    @Test
    void unknownHostReportsAnError() throws Exception {
        Peer bob = peer("bob");
        bob.manager.connect("no-such-host.invalid", 5000, 2000);
        assertTrue(bob.events.await("ERR:").contains("Cannot connect"));
    }

    @Test
    void cannotHostOrConnectWhileListening() throws Exception {
        Peer alice = peer("alice");
        alice.manager.startHosting(0);
        assertThrows(ConnectionException.class, () -> alice.manager.startHosting(0));
        assertThrows(ConnectionException.class, () -> alice.manager.connect(LOCALHOST, 1234, 1000));
        assertEquals(ConnectionState.LISTENING, alice.manager.getState());
    }

    @Test
    void cannotHostOrConnectWhileConnected() throws Exception {
        Peer[] p = connectedPair();
        assertThrows(ConnectionException.class, () -> p[0].manager.startHosting(0));
        assertThrows(ConnectionException.class, () -> p[1].manager.connect(LOCALHOST, 1234, 1000));
        assertEquals(ConnectionState.CONNECTED, p[0].manager.getState());
    }

    @Test
    void cannotConnectTwiceWhileAnAttemptIsRunning() throws Exception {
        ServerSocket silent = track(new ServerSocket(0));
        Peer bob = peer("bob");
        bob.manager.connect(LOCALHOST, silent.getLocalPort(), 2000);
        assertThrows(ConnectionException.class, () -> bob.manager.connect(LOCALHOST, silent.getLocalPort(), 2000));
    }

    // ------------------------------------------------------------------ sending

    @Test
    void sendingWhileNotConnectedIsRefused() throws Exception {
        Peer alice = peer("alice");
        assertThrows(ConnectionException.class, () -> alice.manager.sendChat("hi"));
        alice.manager.startHosting(0);
        assertThrows(ConnectionException.class, () -> alice.manager.sendChat("hi"));   // listening is not connected
    }

    @Test
    void emptyAndTooLongMessagesAreRefused() throws Exception {
        Peer[] p = connectedPair();
        assertThrows(ConnectionException.class, () -> p[0].manager.sendChat(""));
        assertThrows(ConnectionException.class, () -> p[0].manager.sendChat("   "));
        assertThrows(ConnectionException.class, () -> p[0].manager.sendChat(null));
        assertThrows(ConnectionException.class, () -> p[0].manager.sendChat("x".repeat(Config.MAX_TEXT_LENGTH + 1)));
        assertEquals(ConnectionState.CONNECTED, p[0].manager.getState());

        p[0].manager.sendChat("x".repeat(Config.MAX_TEXT_LENGTH));                      // the limit itself is fine
        p[1].events.await("MSG:alice:" + "x".repeat(Config.MAX_TEXT_LENGTH));
    }

    @Test
    void worstCaseEscapedTextStillFitsInOneLine() throws Exception {
        Peer[] p = connectedPair();
        String nasty = "\u0001".repeat(Config.MAX_TEXT_LENGTH);                          // each char becomes a 6 char escape
        p[0].manager.sendChat(nasty);
        p[1].events.await("MSG:alice:" + nasty);
    }

    // ------------------------------------------------------------------ cancelling

    @Test
    void disconnectWhileListeningCancelsTheWaitAndFreesThePort() throws Exception {
        Peer alice = peer("alice");
        Peer bob = peer("bob");
        int port = alice.manager.startHosting(0);

        alice.manager.disconnect();

        assertEquals(ConnectionState.DISCONNECTED, alice.manager.getState());
        alice.events.await("STATE:DISCONNECTED");
        assertThrows(IOException.class, () -> track(new Socket(LOCALHOST, port)));   // nobody is listening any more
        assertEquals(port, bob.manager.startHosting(port));    // the same port can be taken again right away
        Thread.sleep(200);
        assertEquals(0, alice.events.count("ERR:"), "cancelling must not look like an error");
        assertEquals(0, alice.events.count("DISC:"));
    }

    @Test
    void disconnectDuringTheHandshakeAbortsQuietly() throws Exception {
        ServerSocket silent = track(new ServerSocket(0));      // accepts at TCP level, never says HELLO
        Peer bob = peer("bob");
        bob.manager.connect(LOCALHOST, silent.getLocalPort(), 2000);
        bob.events.await("STATE:CONNECTING");

        bob.manager.disconnect();

        assertEquals(ConnectionState.DISCONNECTED, bob.manager.getState());
        bob.events.await("STATE:DISCONNECTED");
        Thread.sleep(200);
        assertEquals(0, bob.events.count("ERR:"), bob.events.all.toString());
        assertEquals(0, bob.events.count("DISC:"));
    }

    // ------------------------------------------------------------------ misbehaving peers

    @Test
    void garbageLinesAreDroppedAndTheConnectionStaysUp() throws Exception {
        Peer alice = peer("alice");
        Socket raw = rawClientOf(alice, "rawpeer");

        sendRaw(raw, "this is not json");
        sendRaw(raw, "{\"type\":\"nonsense\"}");
        sendRaw(raw, "{\"type\":\"chat\",\"username\":\"rawpeer\"}");          // chat without content
        sendRaw(raw, "[1,2,3]");
        sendRaw(raw, "");
        sendRaw(raw, "x".repeat(Config.MAX_LINE_LENGTH + 500));                 // oversized line
        sendRaw(raw, Protocol.encode(ProtocolMessage.hello("again")));          // second HELLO
        sendRaw(raw, "{\"type\":\"chat\",\"username\":\"rawpeer\",\"content\":\"still alive\",\"timestamp\":1}");

        alice.events.await("MSG:rawpeer:still alive");
        assertEquals(ConnectionState.CONNECTED, alice.manager.getState());
        assertEquals(0, alice.events.count("DISC:"));
        assertEquals(0, alice.events.count("ERR:"));
        assertEquals(1, alice.events.count("MSG:"));
    }

    @Test
    void messageWithoutTimestampGetsTheLocalTime() throws Exception {
        Peer alice = peer("alice");
        Socket raw = rawClientOf(alice, "rawpeer");
        long before = System.currentTimeMillis();
        sendRaw(raw, "{\"type\":\"chat\",\"username\":\"rawpeer\",\"content\":\"no time\"}");
        alice.events.await("MSG:rawpeer:no time");
        assertTrue(alice.events.lastMessage.getTimestamp() >= before);
    }

    @Test
    void rawPeerReceivesAProperHelloAndByeAsJsonLines() throws Exception {
        Peer alice = peer("alice");
        Socket raw = rawClientOf(alice, "rawpeer");
        BufferedReader in = new BufferedReader(new InputStreamReader(raw.getInputStream(), StandardCharsets.UTF_8));

        ProtocolMessage hello = Protocol.parse(in.readLine());
        assertEquals("alice", hello.getUsername());

        alice.manager.sendChat("hej");
        ProtocolMessage chat = Protocol.parse(in.readLine());
        assertEquals("hej", chat.getContent());
        assertEquals("alice", chat.getUsername());

        alice.manager.disconnect();
        ProtocolMessage bye = Protocol.parse(in.readLine());
        assertEquals(MessageType.BYE, bye.getType());
        assertNull(in.readLine(), "the connection must be closed after the BYE");
    }

    @Test
    void handshakeFailsIfThePeerNeverSendsHello() throws Exception {
        ServerSocket silent = track(new ServerSocket(0));
        Peer bob = new Peer("bob", 300);                       // short handshake timeout
        peers.add(bob);

        bob.manager.connect(LOCALHOST, silent.getLocalPort(), 2000);

        String error = bob.events.await("ERR:");
        assertTrue(error.contains("Handshake failed"), error);
        bob.events.await("STATE:DISCONNECTED");
        assertEquals(ConnectionState.DISCONNECTED, bob.manager.getState());
    }

    @Test
    void handshakeFailsIfTheFirstValidMessageIsNotHello() throws Exception {
        ServerSocket server = track(new ServerSocket(0));
        Peer bob = peer("bob");
        bob.manager.connect(LOCALHOST, server.getLocalPort(), 2000);

        Socket accepted = track(server.accept());
        sendRaw(accepted, "garbage first is fine, it is dropped");
        sendRaw(accepted, "x".repeat(Config.MAX_LINE_LENGTH + 1));              // so is an oversized line
        sendRaw(accepted, Protocol.encode(ProtocolMessage.chat("evil", "no hello for you", 1)));

        String error = bob.events.await("ERR:");
        assertTrue(error.contains("expected HELLO"), error);
        assertEquals(0, bob.events.count("PEER:"));
    }

    @Test
    void handshakeFailsIfThePeerClosesImmediately() throws Exception {
        ServerSocket server = track(new ServerSocket(0));
        Peer bob = peer("bob");
        bob.manager.connect(LOCALHOST, server.getLocalPort(), 2000);

        server.accept().close();

        assertTrue(bob.events.await("ERR:").contains("Handshake failed"));
    }

    @Test
    void onceAPeerIsAcceptedNobodyElseCanConnect() throws Exception {
        Peer alice = peer("alice");
        Socket first = rawClientOf(alice, "first");
        int port = first.getPort();

        assertThrows(IOException.class, () -> track(new Socket(LOCALHOST, port)));
        assertEquals(ConnectionState.CONNECTED, alice.manager.getState());
    }

    // ------------------------------------------------------------------ listeners

    @Test
    void swingListenerRunsEveryCallbackOnTheEventDispatchThread() throws Exception {
        CountDownLatch onEdt = new CountDownLatch(5);
        Runnable hit = () -> { if (SwingUtilities.isEventDispatchThread()) onEdt.countDown(); };
        ConnectionListener listener = ConnectionManager.swingListener(
                state -> hit.run(), name -> hit.run(), message -> hit.run(), reason -> hit.run(), error -> hit.run());

        listener.onStateChanged(ConnectionState.CONNECTED);       // called from this (the test) thread
        listener.onPeerConnected("bob");
        listener.onMessageReceived(new Message("bob", "hi"));
        listener.onDisconnected(DisconnectReason.PEER_LEFT);
        listener.onError("oops");

        assertTrue(onEdt.await(WAIT_MS, TimeUnit.MILLISECONDS));
    }

    @Test
    void aListenerThatThrowsDoesNotBreakTheConnection() throws Exception {
        Peer alice = new Peer("alice", new Recorder() {
            @Override public void onMessageReceived(Message m) {
                super.onMessageReceived(m);
                throw new IllegalStateException("buggy listener");
            }
        });
        peers.add(alice);
        Socket raw = rawClientOf(alice, "rawpeer");

        sendRaw(raw, Protocol.encode(ProtocolMessage.chat("rawpeer", "one", 1)));
        sendRaw(raw, Protocol.encode(ProtocolMessage.chat("rawpeer", "two", 2)));

        alice.events.await("MSG:rawpeer:one");
        alice.events.await("MSG:rawpeer:two");
        assertEquals(ConnectionState.CONNECTED, alice.manager.getState());
    }

    @Test
    void disconnectingFromInsideACallbackEndsTheConnection() throws Exception {
        Peer[] self = new Peer[1];
        self[0] = new Peer("alice", new Recorder() {
            @Override public void onPeerConnected(String name) {
                super.onPeerConnected(name);
                self[0].manager.disconnect();                     // runs on the manager's own reader thread
            }
        });
        peers.add(self[0]);
        rawClientOf(self[0], "rawpeer");

        assertEquals("DISC:LOCAL_CLOSE", self[0].events.await("DISC:"));
        assertEquals(ConnectionState.DISCONNECTED, self[0].manager.getState());
    }
}
