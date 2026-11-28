package p2pchat.model;

import p2pchat.Config;

// not empty, at most Config.USERNAME_MAX_LEN characters, letters or digits only.
public final class Username {
    public static final String RULES = "1-" + Config.USERNAME_MAX_LEN + " letters or digits, no spaces";
    private Username() {}

    public static boolean isValid(String name) {
        if (name == null || name.isEmpty() || name.length() > Config.USERNAME_MAX_LEN) { return false; }
        return name.chars().allMatch(Character::isLetterOrDigit);
    }
}
