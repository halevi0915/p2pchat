package p2pchat.model;

import java.util.Objects;

/**
 * A saved friend: name, host (IP or host name) and port.
 *
 * <p>The field names ({@code name}, {@code host}, {@code port}) are exactly the keys of the
 * contacts JSON file. The fields are not {@code final} on purpose: Gson fills them by
 * reflection and bypasses the constructor, which is why {@link #isValid()} exists - the
 * storage layer uses it to check every contact it loads.
 */
public final class Contact {
    private String name;
    private String host;
    private int port;

    public Contact(String name, String host, int port) {
        this.name = requireText(name, "Name");
        this.host = requireText(host, "Host");
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535");
        }
        this.port = port;
    }

    private static String requireText(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(what + " must not be empty");
        }
        return value.trim();
    }

    /** True if all fields hold usable values (false e.g. for a contact loaded from a broken file). */
    public boolean isValid() {
        return name != null && !name.isBlank()
                && host != null && !host.isBlank()
                && port >= 1 && port <= 65535;
    }

    public String getName() { return name; }
    public String getHost() { return host; }
    public int getPort() { return port; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Contact)) return false;
        Contact c = (Contact) o;
        return port == c.port && Objects.equals(name, c.name) && Objects.equals(host, c.host);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, host, port);
    }

    @Override
    public String toString() {
        return name + " (" + host + ":" + port + ")";
    }
}
