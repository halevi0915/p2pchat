package p2pchat.gui;

import java.nio.file.Path;
import java.util.List;
import p2pchat.model.Contact;
import p2pchat.model.ContactList;
import p2pchat.storage.ContactStorage;
import p2pchat.storage.StorageException;

/**
 * The user's contacts together with the file they live in. Every change is saved at once.
 * If saving fails the change is undone, so the list on screen never differs from what was reported.
 * No Swing in here, so it can be tested without a display.
 */
public final class ContactBook {
    private final ContactStorage storage = new ContactStorage();
    private final Path file;
    private ContactList contacts = new ContactList();

    public ContactBook(Path file) {
        this.file = file;
    }

    /**
     * Loads the file. A missing file is fine (empty list).
     *
     * @return null if all went well, otherwise a warning for the user; the list is empty then
     */
    public String load() {
        try {
            contacts = storage.load(file);
            return null;
        } catch (StorageException e) {
            contacts = new ContactList();
            return e.getMessage() + " Starting with an empty contact list.";
        }
    }

    public List<Contact> getAll() {
        return contacts.getAll();
    }

    public boolean isEmpty() {
        return contacts.isEmpty();
    }

    public Contact findByName(String name) {
        return contacts.findByName(name);
    }

    // True if some contact points to this host and port.
    public boolean hasAddress(String host, int port) {
        if (host == null) {
            return false;
        }
        for (Contact c : contacts.getAll()) {
            if (c.getPort() == port && c.getHost().equalsIgnoreCase(host.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Validates the three texts, adds the contact and saves.
     *
     * @throws InputException with a message for the user if something is wrong or the file cannot be written
     */
    public Contact add(String nameText, String hostText, String portText) throws InputException {
        String name = InputChecks.parseContactName(nameText);
        String host = InputChecks.parseHost(hostText);
        int port = InputChecks.parseJoinPort(portText);

        Contact contact;
        try {
            contact = new Contact(name, host, port);
        } catch (IllegalArgumentException e) {
            throw new InputException(e.getMessage());
        }
        if (!contacts.add(contact)) {
            throw new InputException("A contact named '" + name + "' already exists.");
        }
        try {
            storage.save(file, contacts);
        } catch (StorageException e) {
            contacts.remove(name);
            throw new InputException("Could not save the contact: " + e.getMessage());
        }
        return contact;
    }

    // Removes the contact and saves.
    public void remove(String name) throws InputException {
        Contact found = contacts.findByName(name);
        if (found == null) {
            throw new InputException("There is no contact named '" + name + "'.");
        }
        contacts.remove(found.getName());
        try {
            storage.save(file, contacts);
        } catch (StorageException e) {
            contacts.add(found);
            throw new InputException("Could not save the change: " + e.getMessage());
        }
    }
}
