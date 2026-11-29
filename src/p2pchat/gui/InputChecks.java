package p2pchat.gui;

import p2pchat.Config;
import p2pchat.model.Username;

/**
 * Checks what the user typed into the GUI fields. No Swing in here, so it can be tested without a display.
 * Every message is written for the user and can be shown as it is.
 */
public final class InputChecks {
    public static final int CONTACT_NAME_MAX = 24;

    private InputChecks() {}

    /**
     * @return null if the user name is acceptable (surrounding spaces are ignored), otherwise what is wrong with it
     */
    public static String usernameError(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Please enter a username.";
        }
        String name = raw.trim();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isWhitespace(c)) {
                return "Spaces are not allowed in a username.";
            }
            if (!Character.isLetterOrDigit(c)) {
                return "The character '" + c + "' is not allowed. Use letters and digits only.";
            }
        }
        if (name.length() > Config.USERNAME_MAX_LEN) {
            return "Too long: " + name.length() + " characters, the maximum is " + Config.USERNAME_MAX_LEN + ".";
        }
        return Username.isValid(name) ? null : "Invalid username. Use " + Username.RULES + ".";
    }

    /**
     * Port to listen on. An empty field is fine and means "let the system pick a free port" (returns 0).
     */
    public static int parseHostPort(String text) throws InputException {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return parsePortNumber(text.trim(), 0);
    }

    // Port to connect to. It must be given.
    public static int parseJoinPort(String text) throws InputException {
        if (text == null || text.isBlank()) {
            throw new InputException("Please enter the port.");
        }
        return parsePortNumber(text.trim(), 1);
    }

    public static String parseHost(String text) throws InputException {
        if (text == null || text.isBlank()) {
            throw new InputException("Please enter the IP address or host name.");
        }
        String host = text.trim();
        for (int i = 0; i < host.length(); i++) {
            if (Character.isWhitespace(host.charAt(i))) {
                throw new InputException("The address must not contain spaces.");
            }
        }
        return host;
    }

    public static String parseContactName(String text) throws InputException {
        if (text == null || text.isBlank()) {
            throw new InputException("Please enter a name.");
        }
        String name = text.trim();
        if (name.length() > CONTACT_NAME_MAX) {
            throw new InputException("The name is too long (max " + CONTACT_NAME_MAX + " characters).");
        }
        return name;
    }

    private static int parsePortNumber(String text, int min) throws InputException {
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i)) || text.charAt(i) > '9') {
                throw new InputException("The port must be a number.");
            }
        }
        if (text.length() > 6) {
            throw new InputException("The port must be between " + min + " and 65535.");
        }
        int port = Integer.parseInt(text);
        if (port < min || port > 65535) {
            throw new InputException("The port must be between " + min + " and 65535.");
        }
        return port;
    }
}
