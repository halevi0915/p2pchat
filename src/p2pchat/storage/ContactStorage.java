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

/**
 * Saves and loads the contact list as a JSON array of {"name","host","port"} objects.
 * Note: after a corrupt load, the next save overwrites the broken file.
 */
public final class ContactStorage {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    // contacts_<username>.json: anything else in the username other than letters, digits, '-' and '_' become '_' for safety reasons.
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

    /**
     * Loads the contact list from a file.
     *
     * @return the loaded contacts, or an empty list if the file does not exist
     * @throws StorageException if the file cannot be read or is corrupt: not valid JSON, not an
     *         array, empty, an invalid entry, or a duplicate name. The caller shows the message
     *         and continues with an empty list.
     */
    public ContactList load(Path file) throws StorageException {
        if (!Files.exists(file)) { return new ContactList(); }

        String json;
        try {
            json = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Cannot read contacts file " + file + ": " + e.getMessage(), e);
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
                throw new StorageException("Contacts file contains a duplicate name '" + contact.getName() + "' (" + file + ")");
            }
        }
        return list;
    }

    /**
     * Saves the contact list to a file, creating missing folders.
     *
     * @throws StorageException if the file cannot be written
     */
    public void save(Path file, ContactList list) throws StorageException {
        String json = gson.toJson(list.getAll().toArray(new Contact[0]));
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Cannot write contacts file " + file + ": " + e.getMessage(), e);
        }
    }
}
