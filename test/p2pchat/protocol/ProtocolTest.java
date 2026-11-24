package p2pchat.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolTest {

    @Test
    void helloRoundTrip() throws Exception {
        ProtocolMessage original = ProtocolMessage.hello("alice");
        ProtocolMessage parsed = Protocol.parse(Protocol.encode(original));
        assertEquals(original, parsed);
        assertEquals(MessageType.HELLO, parsed.getType());
        assertEquals("alice", parsed.getUsername());
    }

    @Test
    void chatRoundTrip() throws Exception {
        ProtocolMessage original = ProtocolMessage.chat("alice", "szia!", 1732180005000L);
        ProtocolMessage parsed = Protocol.parse(Protocol.encode(original));
        assertEquals(original, parsed);
        assertEquals("szia!", parsed.getContent());
        assertEquals(1732180005000L, parsed.getTimestamp());
    }

    @Test
    void byeRoundTrip() throws Exception {
        ProtocolMessage original = ProtocolMessage.bye();
        assertEquals(original, Protocol.parse(Protocol.encode(original)));
    }

    @Test
    void encodedFormMatchesTheDocumentedWireFormat() {
        assertEquals("{\"type\":\"chat\",\"username\":\"alice\",\"content\":\"hi\",\"timestamp\":5}",
                Protocol.encode(ProtocolMessage.chat("alice", "hi", 5)));
        // null fields are left out
        String bye = Protocol.encode(ProtocolMessage.bye());
        assertTrue(bye.startsWith("{\"type\":\"bye\",\"timestamp\":"));
        assertFalse(bye.contains("username"));
    }

    @Test
    void encodedMessageIsAlwaysOneLine() throws Exception {
        String text = "line one\nline two\r\nwith \"quotes\", a backslash \\, a tab\t, ünïcödé ő ű and \u2028 separator";
        String line = Protocol.encode(ProtocolMessage.chat("alice", text, 1));

        assertFalse(line.contains("\n"));
        assertFalse(line.contains("\r"));
        assertEquals(text, Protocol.parse(line).getContent());
    }

    @Test
    void htmlCharactersAreNotMangled() throws Exception {
        String text = "<b>Tom & Jerry's</b> = fun";
        assertEquals(text, Protocol.parse(Protocol.encode(ProtocolMessage.chat("a", text, 1))).getContent());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "not json",
            "{",
            "{}",                                                    // no type
            "[]",                                                    // array, not object
            "[{\"type\":\"chat\"}]",
            "\"chat\"",                                              // a JSON string
            "42",
            "null",
            "{\"type\":\"nonsense\",\"username\":\"a\"}",            // unknown type
            "{\"type\":null,\"username\":\"a\"}",
            "{\"type\":5}",
            "{\"type\":\"chat\",\"username\":\"a\"}",                // chat without content
            "{\"type\":\"chat\",\"username\":\"a\",\"content\":\"\"}",   // empty content
            "{\"type\":\"chat\",\"content\":\"hi\"}",                // chat without username
            "{\"type\":\"hello\"}",                                  // hello without username
            "{\"type\":\"hello\",\"username\":\"  \"}",
            "{\"type\":\"chat\",\"username\":\"a\",\"content\":\"x\",\"timestamp\":\"yesterday\"}",
            "{\"type\":\"chat\",\"username\":{\"a\":1},\"content\":\"x\"}"
    })
    void rejectsInvalidInput(String line) {
        assertThrows(ProtocolException.class, () -> Protocol.parse(line));
    }

    @Test
    void unknownExtraFieldsAreIgnored() throws Exception {
        ProtocolMessage m = Protocol.parse(
                "{\"type\":\"chat\",\"username\":\"a\",\"content\":\"hi\",\"timestamp\":7,\"color\":\"red\",\"v\":2}");
        assertEquals("hi", m.getContent());
    }

    @Test
    void byeNeedsNoOtherFields() throws Exception {
        assertEquals(MessageType.BYE, Protocol.parse("{\"type\":\"bye\"}").getType());
    }

    @Test
    void missingTimestampBecomesZero() throws Exception {
        assertEquals(0L, Protocol.parse("{\"type\":\"hello\",\"username\":\"a\"}").getTimestamp());
    }
}
