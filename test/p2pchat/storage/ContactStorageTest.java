package p2pchat.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import p2pchat.model.Contact;
import p2pchat.model.ContactList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ContactStorageTest {
    private final ContactStorage storage = new ContactStorage();

    @TempDir
    Path dir;

    private Path write(String content) throws IOException {
        Path file = dir.resolve("contacts_test.json");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void saveThenLoadGivesTheSameList() throws Exception {
        ContactList list = new ContactList();
        list.add(new Contact("alice", "127.0.0.1", 5001));
        list.add(new Contact("bob", "192.168.1.20", 5002));
        Path file = dir.resolve("contacts_me.json");

        storage.save(file, list);
        ContactList loaded = storage.load(file);

        assertEquals(list.getAll(), loaded.getAll());
    }

    @Test
    void missingFileGivesEmptyList() throws Exception {
        ContactList loaded = storage.load(dir.resolve("does_not_exist.json"));
        assertTrue(loaded.isEmpty());
    }

    @Test
    void emptyListIsSavedAsEmptyArrayAndLoadsBack() throws Exception {
        Path file = dir.resolve("contacts_x.json");
        storage.save(file, new ContactList());
        assertEquals("[]", Files.readString(file).trim());
        assertTrue(storage.load(file).isEmpty());
    }

    @Test
    void fileUsesTheSpecifiedFieldNames() throws Exception {
        ContactList list = new ContactList();
        list.add(new Contact("test", "127.0.0.1", 5001));
        Path file = dir.resolve("c.json");
        storage.save(file, list);
        String json = Files.readString(file);
        assertTrue(json.contains("\"name\": \"test\""));
        assertTrue(json.contains("\"host\": \"127.0.0.1\""));
        assertTrue(json.contains("\"port\": 5001"));
    }

    @Test
    void acceptsTheSpecExample() throws Exception {
        Path file = write("[{\"name\": \"test\", \"host\": \"127.0.0.1\", \"port\": 5001}]");
        ContactList loaded = storage.load(file);
        assertEquals(new Contact("test", "127.0.0.1", 5001), loaded.findByName("test"));
    }

    @Test
    void nonAsciiNamesSurviveARoundTrip() throws Exception {
        ContactList list = new ContactList();
        list.add(new Contact("Árpád", "localhost", 6000));
        list.add(new Contact("Zoë & <Co>", "localhost", 6001));
        Path file = dir.resolve("contacts_utf.json");
        storage.save(file, list);
        assertEquals(list.getAll(), storage.load(file).getAll());
    }

    @Test
    void toleratesUtf8Bom() throws Exception {
        Path file = write("\uFEFF[{\"name\":\"a\",\"host\":\"h\",\"port\":1}]");
        assertEquals(1, storage.load(file).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",                                              // empty file
            "   \n ",                                        // only whitespace
            "this is not json",                              // garbage
            "{}",                                            // object instead of array
            "[",                                             // truncated
            "[] trailing",                                   // junk after the array
            "[null]",                                        // null element
            "[{\"name\":\"a\",\"host\":\"h\"}]",             // missing port
            "[{\"name\":\"a\",\"port\":5001}]",              // missing host
            "[{\"host\":\"h\",\"port\":5001}]",              // missing name
            "[{\"name\":\"a\",\"host\":\"h\",\"port\":0}]",  // port out of range
            "[{\"name\":\"a\",\"host\":\"h\",\"port\":\"x\"}]", // port not a number
            "[{\"name\":\" \",\"host\":\"h\",\"port\":5}]",  // blank name
            "[{\"name\":\"a\",\"host\":\"h\",\"port\":5},{\"name\":\"A\",\"host\":\"h\",\"port\":6}]" // duplicate name
    })
    void corruptFileThrowsStorageException(String content) throws Exception {
        Path file = write(content);
        assertThrows(StorageException.class, () -> storage.load(file));
    }

    @Test
    void invalidUtf8ThrowsStorageException() throws Exception {
        Path file = dir.resolve("contacts_bin.json");
        Files.write(file, new byte[]{(byte) 0xC3, (byte) 0x28, (byte) 0xFF});
        assertThrows(StorageException.class, () -> storage.load(file));
    }

    @Test
    void savingCreatesMissingFolders() throws Exception {
        Path file = dir.resolve("sub/dir/contacts_a.json");
        storage.save(file, new ContactList());
        assertTrue(Files.exists(file));
    }

    @Test
    void savingOverwritesAndLeavesNoTempFile() throws Exception {
        Path file = dir.resolve("contacts_a.json");
        ContactList list = new ContactList();
        list.add(new Contact("a", "h", 1));
        storage.save(file, list);
        list.add(new Contact("b", "h", 2));
        storage.save(file, list);

        assertEquals(2, storage.load(file).size());
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void savingToANonEmptyDirectoryPathFailsAndLeavesNoTempFile() throws Exception {
        Path target = Files.createDirectory(dir.resolve("contacts_dir.json"));
        Files.writeString(target.resolve("inside.txt"), "x");

        assertThrows(StorageException.class, () -> storage.save(target, new ContactList()));
        assertFalse(Files.exists(dir.resolve("contacts_dir.json.tmp")));
    }

    @Test
    void fileNameIsBuiltFromTheUserName() {
        assertEquals("contacts_alice.json", ContactStorage.fileNameFor("alice"));
        assertEquals("contacts_Árpád.json", ContactStorage.fileNameFor("Árpád"));
    }

    @Test
    void unsafeCharactersInFileNameAreReplaced() {
        assertEquals("contacts_a_b.json", ContactStorage.fileNameFor("a/b"));
        assertEquals("contacts_a_b_c.json", ContactStorage.fileNameFor("a\\b:c"));
        assertEquals("contacts____.json", ContactStorage.fileNameFor("../"));
    }

    @Test
    void fileNameRejectsEmptyUserName() {
        assertThrows(IllegalArgumentException.class, () -> ContactStorage.fileNameFor(""));
        assertThrows(IllegalArgumentException.class, () -> ContactStorage.fileNameFor(null));
    }
}
