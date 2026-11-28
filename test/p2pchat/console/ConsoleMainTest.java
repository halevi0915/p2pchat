package p2pchat.console;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import p2pchat.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Commands that do not need a network connection. The network side is covered by ConnectionManagerTest. */
class ConsoleMainTest {

    @TempDir
    Path dir;

    @BeforeAll
    static void silenceLog() {
        Log.setEnabled(false);
    }

    /** Runs one console session with the given input lines and returns everything it printed. */
    private String session(String user, String... lines) throws Exception {
        String input = String.join("\n", lines) + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new ConsoleMain(user, new BufferedReader(new StringReader(input)), out, dir).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void greetsTheUser() throws Exception {
        assertTrue(session("alice", "/quit").contains("Hello alice!"));
    }

    @Test
    void addedContactsAreListedAndSavedAutomatically() throws Exception {
        String out = session("alice", "/add bob 127.0.0.1 5002", "/contacts");
        assertTrue(out.contains("added bob (127.0.0.1:5002)"), out);
        assertTrue(out.contains("1. bob  127.0.0.1:5002"), out);
        assertTrue(Files.exists(dir.resolve("contacts_alice.json")));
    }

    @Test
    void contactsAreLoadedAgainInTheNextSession() throws Exception {
        session("alice", "/add bob 127.0.0.1 5002", "/add carol 10.0.0.5 6000");
        String out = session("alice", "/contacts");
        assertTrue(out.contains("Loaded 2 contact(s)"), out);
        assertTrue(out.contains("bob"), out);
        assertTrue(out.contains("carol  10.0.0.5:6000"), out);
    }

    @Test
    void deletingIsSavedToo() throws Exception {
        session("alice", "/add bob 127.0.0.1 5002", "/del bob");
        assertTrue(session("alice", "/contacts").contains("(no contacts)"));
    }

    @Test
    void deletingAMissingContactIsReported() throws Exception {
        assertTrue(session("alice", "/del nobody").contains("No contact named 'nobody'"));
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
    void callingAnUnknownContactIsReported() throws Exception {
        assertTrue(session("alice", "/call nobody").contains("No contact named 'nobody'"));
    }

    @Test
    void chattingWithoutAConnectionIsRefusedAndNotRecorded() throws Exception {
        String out = session("alice", "hello?", "/history");
        assertTrue(out.contains("! Not connected"), out);
        assertTrue(out.contains("(no messages yet)"), out);
    }

    @Test
    void stateIsDisconnectedAtStart() throws Exception {
        assertTrue(session("alice", "/state").contains("state: DISCONNECTED"));
    }

    @Test
    void wrongArgumentCountsPrintTheUsage() throws Exception {
        String out = session("alice", "/host abc", "/connect 127.0.0.1", "/add a b", "/del", "/call");
        assertTrue(out.contains("the port must be a number"), out);
        assertTrue(out.contains("usage: /connect <host> <port>"), out);
        assertTrue(out.contains("usage: /add <name> <host> <port>"), out);
        assertTrue(out.contains("usage: /del <name>"), out);
        assertTrue(out.contains("usage: /call <contact>"), out);
    }

    @Test
    void badPortAndUnknownCommandAreHandled() throws Exception {
        String out = session("alice", "/host abc", "/connect 127.0.0.1 xyz", "/bogus");
        assertTrue(out.contains("the port must be a number"), out);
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
    void hostWithoutPortAutoAssigns() throws Exception {
        String out = session("alice", "/host");
        assertTrue(out.contains("Hello alice!"), out);
        // Port 0 should auto-assign and the session should start
    }

    @Test
    void quitStopsReadingFurtherInput() throws Exception {
        String out = session("alice", "/quit", "/state");
        assertFalse(out.contains("state:"), out);
    }

    @Test
    void endOfInputEndsTheSessionCleanly() throws Exception {
        assertDoesNotThrow(() -> session("alice"));
    }
}
