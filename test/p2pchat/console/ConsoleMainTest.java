package p2pchat.console;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import p2pchat.Log;
import p2pchat.protocol.MessageType;
import p2pchat.protocol.Protocol;
import p2pchat.protocol.ProtocolMessage;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PipedReader;
import java.io.PipedWriter;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// The console client. Most tests use no network; chatsWithARealPeer talks to a raw socket.
class ConsoleMainTest {

    @TempDir
    Path dir;

    @BeforeAll
    static void silenceLog() {
        Log.setEnabled(false);
    }

    // Runs one console session with the given input lines and returns everything it printed.
    private String session(String user, String... lines) throws Exception {
        String input = String.join("\n", lines) + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new ConsoleMain(user, new BufferedReader(new StringReader(input)), out, dir).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void greetsTheUserAndStartsDisconnected() throws Exception {
        String out = session("alice", "/state");
        assertTrue(out.contains("Hello alice!"), out);
        assertTrue(out.contains("state: DISCONNECTED"), out);
    }

    @Test
    void addedContactsAreListedSavedAndLoadedInTheNextSession() throws Exception {
        String out = session("alice", "/add bob 127.0.0.1 5002", "/add carol 10.0.0.5 6000", "/contacts");
        assertTrue(out.contains("added bob (127.0.0.1:5002)"), out);
        assertTrue(out.contains("1. bob  127.0.0.1:5002"), out);
        assertTrue(Files.exists(dir.resolve("contacts_alice.json")));

        out = session("alice", "/contacts");
        assertTrue(out.contains("Loaded 2 contact(s)"), out);
        assertTrue(out.contains("2. carol  10.0.0.5:6000"), out);
    }

    @Test
    void deletingIsSavedAndAMissingContactIsReported() throws Exception {
        session("alice", "/add bob 127.0.0.1 5002", "/del bob");
        String out = session("alice", "/contacts", "/del nobody");
        assertTrue(out.contains("(no contacts)"), out);
        assertTrue(out.contains("No contact named 'nobody'"), out);
    }

    @Test
    void duplicateNamesAreRefusedIgnoringLetterCase() throws Exception {
        String out = session("alice", "/add Bob h 1", "/add bob h 2", "/contacts");
        assertTrue(out.contains("already exists"), out);
        assertTrue(out.contains("1. Bob  h:1"), out);
        assertFalse(out.contains("2."), out);
    }

    @Test
    void invalidContactDataIsRefused() throws Exception {
        String out = session("alice", "/add x h 0", "/add x h 70000", "/add x h abc", "/contacts");
        assertTrue(out.contains("Port must be between 1 and 65535"), out);
        assertTrue(out.contains("the port must be a number"), out);
        assertTrue(out.contains("(no contacts)"), out);
    }

    @Test
    void eachUserHasHisOwnContactFile() throws Exception {
        session("alice", "/add bob h 1");
        session("bob", "/add alice h 2");
        assertTrue(Files.exists(dir.resolve("contacts_alice.json")));
        assertTrue(Files.exists(dir.resolve("contacts_bob.json")));
        assertFalse(session("bob", "/contacts").contains("1. bob"));
    }

    @Test
    void corruptContactsFileIsReportedAndTheProgramContinuesWithAnEmptyList() throws Exception {
        Files.writeString(dir.resolve("contacts_alice.json"), "this is not json");
        String out = session("alice", "/contacts");
        assertTrue(out.contains("corrupt"), out);
        assertTrue(out.contains("empty contact list"), out);
        assertTrue(out.contains("(no contacts)"), out);
    }

    @Test
    void commandsThatNeedAConnectionAreRefused() throws Exception {
        String out = session("alice", "/call nobody", "hello?", "/history");
        assertTrue(out.contains("No contact named 'nobody'"), out);
        assertTrue(out.contains("! Not connected"), out);
        assertTrue(out.contains("(no messages yet)"), out);            // the refused message was not recorded
    }

    @Test
    void badArgumentsAndUnknownCommandsAreReported() throws Exception {
        String out = session("alice", "/host abc", "/host 1 2", "/connect 127.0.0.1", "/connect 127.0.0.1 xyz",
                "/add a b", "/del", "/call", "/bogus");
        assertTrue(out.contains("the port must be a number"), out);
        assertTrue(out.contains("usage: /host [port]"), out);
        assertTrue(out.contains("usage: /connect <host> <port>"), out);
        assertTrue(out.contains("usage: /add <name> <host> <port>"), out);
        assertTrue(out.contains("usage: /del <name>"), out);
        assertTrue(out.contains("usage: /call <contact>"), out);
        assertTrue(out.contains("unknown command"), out);
    }

    @Test
    void helpListsTheCommands() throws Exception {
        String out = session("alice", "/help");
        for (String cmd : new String[]{"/host", "/connect", "/call", "/contacts", "/add", "/del", "/history", "/clear", "/quit"}) {
            assertTrue(out.contains(cmd), cmd + " missing from help");
        }
    }

    @Test
    void hostWithoutPortStartsListeningOnAFreePort() throws Exception {
        assertTrue(session("alice", "/host", "/state").contains("\nstate: LISTENING"));
    }

    @Test
    void hostOnABusyPortIsReported() throws Exception {
        try (ServerSocket busy = new ServerSocket(0)) {
            assertTrue(session("alice", "/host " + busy.getLocalPort()).contains("already in use"));
        }
    }

    @Test
    void quitStopsReadingFurtherInput() throws Exception {
        assertFalse(session("alice", "/quit", "/state").contains("state:"));
    }

    @Test
    void mainKeepsAskingForAUserNameUntilItIsValid() throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream("not valid!\nalice\n/quit\n".getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
            ConsoleMain.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        String out = bytes.toString(StandardCharsets.UTF_8);
        assertEquals(2, out.split("User name \\(", -1).length - 1, out);        // asked twice
        assertTrue(out.contains("Hello alice!"), out);
    }

    // A whole conversation: the console connects to a raw socket played by the test.
    @Test
    void chatsWithARealPeer() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PipedWriter keyboard = new PipedWriter();
        ConsoleMain console = new ConsoleMain("alice", new BufferedReader(new PipedReader(keyboard)),
                new PrintStream(bytes, true, StandardCharsets.UTF_8), dir);
        Thread thread = new Thread(() -> {
            try {
                console.run();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        thread.start();

        try (ServerSocket server = new ServerSocket(0)) {
            type(keyboard, "/add bob 127.0.0.1 " + server.getLocalPort());
            type(keyboard, "/connect 127.0.0.1 " + server.getLocalPort());
            try (Socket peer = server.accept()) {
                BufferedReader fromConsole = new BufferedReader(new InputStreamReader(peer.getInputStream(), StandardCharsets.UTF_8));
                Writer toConsole = new OutputStreamWriter(peer.getOutputStream(), StandardCharsets.UTF_8);

                assertEquals("alice", Protocol.parse(fromConsole.readLine()).getUsername());
                toConsole.write(Protocol.encode(ProtocolMessage.hello("bob")) + "\n");
                toConsole.flush();
                awaitOutput(bytes, "* connected with bob");

                type(keyboard, "hi bob");
                assertEquals("hi bob", Protocol.parse(fromConsole.readLine()).getContent());
                awaitOutput(bytes, "[me] hi bob");              // printed after the message was recorded
                toConsole.write(Protocol.encode(ProtocolMessage.chat("bob", "hi alice", 1)) + "\n");
                toConsole.flush();
                awaitOutput(bytes, "[bob] hi alice");

                type(keyboard, "/history");
                awaitOutput(bytes, "bob: hi alice");
                String out = bytes.toString(StandardCharsets.UTF_8);
                assertTrue(out.indexOf("alice: hi bob") < out.indexOf("bob: hi alice"), out);   // oldest first

                type(keyboard, "/clear");
                type(keyboard, "/history");
                awaitOutput(bytes, "(no messages yet)");

                type(keyboard, "/disconnect");
                assertEquals(MessageType.BYE, Protocol.parse(fromConsole.readLine()).getType());
                awaitOutput(bytes, "* you closed the connection");
            }

            type(keyboard, "/call bob");                       // a saved contact; this time the peer hangs up at once
            server.accept().close();
            awaitOutput(bytes, "! Handshake failed");
        }

        type(keyboard, "/quit");
        thread.join(5000);
        assertFalse(thread.isAlive());
    }

    // The peer vanishes without a BYE: the console must report the "connection lost" wording,
    // not the "you closed the connection" (LOCAL_CLOSE) one.
    @Test
    void reportsConnectionLostWhenThePeerVanishesWithoutSayingBye() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PipedWriter keyboard = new PipedWriter();
        ConsoleMain console = new ConsoleMain("alice", new BufferedReader(new PipedReader(keyboard)),
                new PrintStream(bytes, true, StandardCharsets.UTF_8), dir);
        Thread thread = new Thread(() -> {
            try {
                console.run();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        thread.start();

        try (ServerSocket server = new ServerSocket(0)) {
            type(keyboard, "/connect 127.0.0.1 " + server.getLocalPort());
            try (Socket peer = server.accept()) {
                BufferedReader fromConsole = new BufferedReader(new InputStreamReader(peer.getInputStream(), StandardCharsets.UTF_8));
                Writer toConsole = new OutputStreamWriter(peer.getOutputStream(), StandardCharsets.UTF_8);

                assertEquals("alice", Protocol.parse(fromConsole.readLine()).getUsername());
                toConsole.write(Protocol.encode(ProtocolMessage.hello("bob")) + "\n");
                toConsole.flush();
                awaitOutput(bytes, "* connected with bob");
            }                                                  // peer socket closes here: EOF, no BYE

            awaitOutput(bytes, "* connection lost (the other side vanished)");
        }

        type(keyboard, "/quit");
        thread.join(5000);
        assertFalse(thread.isAlive());
    }

    private static void type(Writer keyboard, String line) throws IOException {
        keyboard.write(line + "\n");
        keyboard.flush();
    }

    private static void awaitOutput(ByteArrayOutputStream bytes, String text) throws InterruptedException {
        long end = System.currentTimeMillis() + 4000;
        while (!bytes.toString(StandardCharsets.UTF_8).contains(text)) {
            if (System.currentTimeMillis() > end) {
                fail("Timed out waiting for '" + text + "'. Output so far:\n" + bytes.toString(StandardCharsets.UTF_8));
            }
            Thread.sleep(20);
        }
    }
}
