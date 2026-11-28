package p2pchat.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The contact list. Names are unique, compared case-insensitively ("Alice" == "alice").
 * Insertion order is kept. Thread-safe: all operations are synchronized.
 */
public final class ContactList {
    private final List<Contact> contacts = new ArrayList<>();

    /** Adds the contact; returns false (and changes nothing) if the name already exists. */
    public boolean add(Contact contact) {
        Objects.requireNonNull(contact, "contact");
        synchronized (contacts) {
            if (findByName(contact.getName()) != null) { return false; }
            contacts.add(contact);
            return true;
        }
    }

    /** Removes the contact with this name; returns false if there is none. */
    public boolean remove(String name) {
        synchronized (contacts) {
            Contact found = findByName(name);
            if (found == null) { return false; }
            contacts.remove(found);
            return true;
        }
    }

    public Contact findByName(String name) {
        if (name == null) { return null; }
        synchronized (contacts) {
            for (Contact c : contacts) {
                if (c.getName().equalsIgnoreCase(name.trim())) { return c; }
            }
        }
        return null;
    }

    /** Unmodifiable snapshot of the current contacts. */
    public List<Contact> getAll() {
        synchronized (contacts) {
            return List.copyOf(contacts);
        }
    }

    public int size() {
        synchronized (contacts) {
            return contacts.size();
        }
    }
    public boolean isEmpty() {
        synchronized (contacts) {
            return contacts.isEmpty();
        }
    }
}
