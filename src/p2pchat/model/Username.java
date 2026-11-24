package p2pchat.model;

import p2pchat.Config;

/**
 * Rules for the user's own name (taken from Roomy's SessionManager.is_username_valid):
 * not empty, at most {@link Config#USERNAME_MAX_LEN} characters, letters or digits only.
 * The restriction also makes the name safe to use inside the contacts file name.
 */
public final class Username {
    /** Human readable description, ready to show in a dialog. */
    public static final String RULES =
            "1-" + Config.USERNAME_MAX_LEN + " letters or digits, no spaces";

    private Username() {}

    public static boolean isValid(String name) {
        if (name == null || name.isEmpty() || name.length() > Config.USERNAME_MAX_LEN) {
            return false;
        }
        return name.chars().allMatch(Character::isLetterOrDigit);
    }
}
