package p2pchat.gui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import p2pchat.model.Contact;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ContactBookTest {
    @TempDir
    Path dir;

    private Path file;
    private ContactBook book;

    @BeforeEach
    void setUp() {
        file = dir.resolve("contacts_me.json");
        book = new ContactBook(file);
    }

    @Test
    void missingFileGivesAnEmptyListWithoutWarning() {
        assertNull(book.load());
        assertTrue(book.isEmpty());
    }

    @Test
    void corruptFileGivesAnEmptyListAndAWarning() throws Exception {
        Files.writeString(file, "{ this is not json");
        String warning = book.load();
        assertNotNull(warning);
        assertTrue(warning.contains("empty"));
        assertTrue(book.isEmpty());
    }

    @Test
    void addedContactIsKeptAndSavedImmediately() throws Exception {
        Contact c = book.add("  bob ", " 127.0.0.1 ", "5002");
        assertEquals(new Contact("bob", "127.0.0.1", 5002), c);
        assertEquals(1, book.getAll().size());

        ContactBook reloaded = new ContactBook(file);
        assertNull(reloaded.load());
        assertEquals(book.getAll(), reloaded.getAll());
    }

    @Test
    void duplicateNameIsRejectedAndNothingChanges() throws Exception {
        book.add("bob", "127.0.0.1", "5002");
        InputException e = assertThrows(InputException.class, () -> book.add("bob", "10.0.0.2", "6000"));
        assertTrue(e.getMessage().contains("already exists"));
        assertEquals(1, book.getAll().size());
        assertEquals(5002, book.findByName("bob").getPort());
    }

    @Test
    void invalidInputIsRejectedWithAMessage() {
        assertThrows(InputException.class, () -> book.add("", "127.0.0.1", "5002"));
        assertThrows(InputException.class, () -> book.add("bob", "", "5002"));
        assertThrows(InputException.class, () -> book.add("bob", "127.0.0.1", ""));
        assertThrows(InputException.class, () -> book.add("bob", "127.0.0.1", "abc"));
        assertThrows(InputException.class, () -> book.add("bob", "127.0.0.1", "0"));
        assertTrue(book.isEmpty());
        assertFalse(Files.exists(file), "nothing should have been written");
    }

    @Test
    void removeDeletesAndSaves() throws Exception {
        book.add("bob", "127.0.0.1", "5002");
        book.add("eve", "127.0.0.1", "5003");
        book.remove("bob");
        assertNull(book.findByName("bob"));

        ContactBook reloaded = new ContactBook(file);
        reloaded.load();
        assertEquals(1, reloaded.getAll().size());
        assertNotNull(reloaded.findByName("eve"));
    }

    @Test
    void removingAnUnknownContactIsAnError() {
        assertThrows(InputException.class, () -> book.remove("nobody"));
    }

    @Test
    void failedSaveUndoesTheAdd() {
        // the "file" is a directory, so writing to it fails
        ContactBook broken = new ContactBook(dir);
        InputException e = assertThrows(InputException.class, () -> broken.add("bob", "127.0.0.1", "5002"));
        assertTrue(e.getMessage().contains("Could not save"));
        assertTrue(broken.isEmpty(), "the contact must not stay in the list if it could not be saved");
    }

    @Test
    void hasAddressMatchesHostAndPort() throws Exception {
        book.add("bob", "Example.com", "5002");
        assertTrue(book.hasAddress("example.com", 5002));
        assertFalse(book.hasAddress("example.com", 5003));
        assertFalse(book.hasAddress("other.com", 5002));
        assertFalse(book.hasAddress(null, 5002));
    }
}
