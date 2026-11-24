package p2pchat.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsernameTest {

    @ParameterizedTest
    @ValueSource(strings = {"alice", "Bob2", "Árpád", "a", "1234567890"})
    void acceptsLettersAndDigits(String name) {
        assertTrue(Username.isValid(name));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "al ice", "a/b", "a.b", "a_b", "12345678901", "bob!"})
    void rejectsEverythingElse(String name) {
        assertFalse(Username.isValid(name));
    }

    @Test
    void rulesTextMentionsTheLimit() {
        assertTrue(Username.RULES.contains("10"));
    }
}
