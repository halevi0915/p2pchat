package p2pchat.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import p2pchat.Config;
import p2pchat.model.Contact;
import p2pchat.model.ContactList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Saves and loads the contact list as a JSON array of {@code {"name","host","port"}} objects.
 *
 * <p>Rules (spec section 3.5):
 * <ul>
 *   <li>missing file: empty list, no error;</li>
 *   <li>corrupt file (not JSON, not an array, empty, an invalid entry, a duplicate name):
 *       {@link StorageException}. The caller shows the message and continues with an empty list.</li>
 * </ul>
 * Note: after a corrupt load, the next save overwrites the broken file.
 */
public final class ContactStorage {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** {@code contacts_<username>.json}; characters other than letters, digits, '-' and '_' become '_'. */
    public static String fileNameFor(String username) {
        if (username == null || username.isEmpty()) {
            throw new IllegalArgumentException("username must not be empty");
        }
        StringBuilder sb = new StringBuilder(Config.CONTACTS_FILE_PREFIX);
        for (char ch : username.toCharArray()) {
            boolean safe = Character.isLetterOrDigit(ch) || ch == '-' || ch == '_';
            sb.append(safe ? ch : '_');
        }
        return sb.append(Config.CONTACTS_FILE_SUFFIX).toString();
    }

    public ContactList load(Path file) throws StorageException {
        if (!Files.exists(file)) {
            return new ContactList();
        }

        String json;
        try {
            json = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Cannot read contacts file " + file + ": " + e.getMessage(), e);
        }
        if (json.startsWith("\uFEFF")) {            // UTF-8 BOM written by some Windows editors
            json = json.substring(1);
        }

        Contact[] loaded;
        try {
            loaded = gson.fromJson(json, Contact[].class);
        } catch (JsonParseException e) {
            throw new StorageException("Contacts file is corrupt (" + file + "): " + e.getMessage(), e);
        }
        if (loaded == null) {                         // Gson returns null for an empty / blank file
            throw new StorageException("Contacts file is empty (" + file + ")");
        }

        ContactList list = new ContactList();
        for (Contact contact : loaded) {
            if (contact == null || !contact.isValid()) {
                throw new StorageException("Contacts file contains an invalid entry (" + file + ")");
            }
            if (!list.add(contact)) {
                throw new StorageException("Contacts file contains a duplicate name '"
                        + contact.getName() + "' (" + file + ")");
            }
        }
        return list;
    }

    public void save(Path file, ContactList list) throws StorageException {
        String json = gson.toJson(list.getAll().toArray(new Contact[0]));
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            // Write a temp file first, then replace: a crash while writing cannot destroy the old file.
            Files.writeString(temp, json, StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // best effort cleanup
            }
            throw new StorageException("Cannot write contacts file " + file + ": " + e.getMessage(), e);
        }
    }
}
