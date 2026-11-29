package p2pchat.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class InputChecksTest {

    // ---- username

    @ParameterizedTest
    @ValueSource(strings = {"alice", "Bob7", "a", "1234567890", "  alice  "})
    void validUsernamesHaveNoError(String name) {
        assertNull(InputChecks.usernameError(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void emptyUsernameAsksForOne(String name) {
        assertEquals("Please enter a username.", InputChecks.usernameError(name));
    }

    @Test
    void nullUsernameIsTreatedAsEmpty() {
        assertEquals("Please enter a username.", InputChecks.usernameError(null));
    }

    @Test
    void usernameWithSpaceSaysSpacesAreNotAllowed() {
        assertTrue(InputChecks.usernameError("my name").contains("Spaces"));
    }

    @Test
    void usernameWithSymbolNamesTheCharacter() {
        String error = InputChecks.usernameError("bob_1");
        assertNotNull(error);
        assertTrue(error.contains("'_'"));
    }

    @Test
    void tooLongUsernameSaysHowLong() {
        String error = InputChecks.usernameError("abcdefghijk");
        assertNotNull(error);
        assertTrue(error.contains("11"));
        assertTrue(error.contains("10"));
    }

    // ---- ports

    @Test
    void emptyHostPortMeansAnyFreePort() throws Exception {
        assertEquals(0, InputChecks.parseHostPort(""));
        assertEquals(0, InputChecks.parseHostPort("   "));
        assertEquals(0, InputChecks.parseHostPort(null));
    }

    @Test
    void hostPortIsParsed() throws Exception {
        assertEquals(5001, InputChecks.parseHostPort(" 5001 "));
        assertEquals(65535, InputChecks.parseHostPort("65535"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "12a", "-5", "+5", "5.5", "70000", "99999999999"})
    void badHostPortsAreRejected(String text) {
        assertThrows(InputException.class, () -> InputChecks.parseHostPort(text));
    }

    @Test
    void joinPortIsRequired() {
        InputException e = assertThrows(InputException.class, () -> InputChecks.parseJoinPort(""));
        assertTrue(e.getMessage().contains("port"));
        assertThrows(InputException.class, () -> InputChecks.parseJoinPort(null));
    }

    @Test
    void joinPortZeroIsRejectedButAllowedForHosting() throws Exception {
        assertThrows(InputException.class, () -> InputChecks.parseJoinPort("0"));
        assertEquals(0, InputChecks.parseHostPort("0"));
    }

    @Test
    void joinPortIsParsed() throws Exception {
        assertEquals(1, InputChecks.parseJoinPort("1"));
        assertEquals(5002, InputChecks.parseJoinPort(" 5002"));
    }

    @Test
    void nonNumericPortSaysItMustBeANumber() {
        InputException e = assertThrows(InputException.class, () -> InputChecks.parseJoinPort("http"));
        assertTrue(e.getMessage().contains("number"));
    }

    // ---- host and contact name

    @Test
    void hostIsTrimmed() throws Exception {
        assertEquals("127.0.0.1", InputChecks.parseHost("  127.0.0.1 "));
    }

    @Test
    void emptyHostIsRejected() {
        assertThrows(InputException.class, () -> InputChecks.parseHost(" "));
        assertThrows(InputException.class, () -> InputChecks.parseHost(null));
    }

    @Test
    void hostWithSpaceIsRejected() {
        assertThrows(InputException.class, () -> InputChecks.parseHost("127.0.0.1 5001"));
    }

    @Test
    void contactNameIsTrimmedAndLimited() throws Exception {
        assertEquals("Anna Kiss", InputChecks.parseContactName("  Anna Kiss "));
        assertThrows(InputException.class, () -> InputChecks.parseContactName(""));
        assertThrows(InputException.class,
                () -> InputChecks.parseContactName("x".repeat(InputChecks.CONTACT_NAME_MAX + 1)));
        assertEquals(InputChecks.CONTACT_NAME_MAX,
                InputChecks.parseContactName("x".repeat(InputChecks.CONTACT_NAME_MAX)).length());
    }
}
