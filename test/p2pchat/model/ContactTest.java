package p2pchat.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ContactTest {

    @Test
    void validContact() {
        Contact c = new Contact("test", "127.0.0.1", 5001);
        assertEquals("test", c.getName());
        assertEquals("127.0.0.1", c.getHost());
        assertEquals(5001, c.getPort());
        assertTrue(c.isValid());
    }

    @Test
    void trimsNameAndHost() {
        Contact c = new Contact("  bob ", " localhost ", 80);
        assertEquals("bob", c.getName());
        assertEquals("localhost", c.getHost());
    }

    @Test
    void rejectsBlankName() {
        assertThrows(IllegalArgumentException.class, () -> new Contact("", "127.0.0.1", 5001));
        assertThrows(IllegalArgumentException.class, () -> new Contact("   ", "127.0.0.1", 5001));
        assertThrows(IllegalArgumentException.class, () -> new Contact(null, "127.0.0.1", 5001));
    }

    @Test
    void rejectsBlankHost() {
        assertThrows(IllegalArgumentException.class, () -> new Contact("a", "", 5001));
        assertThrows(IllegalArgumentException.class, () -> new Contact("a", null, 5001));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 65536, 70000})
    void rejectsPortOutOfRange(int port) {
        assertThrows(IllegalArgumentException.class, () -> new Contact("a", "127.0.0.1", port));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 65535})
    void acceptsPortBoundaries(int port) {
        assertEquals(port, new Contact("a", "127.0.0.1", port).getPort());
    }
}
