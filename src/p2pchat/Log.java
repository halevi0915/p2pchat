package p2pchat;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// Writes to stderr so it never mixes with the chat output on stdout.
public final class Log {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static volatile boolean enabled = true;

    private Log() {}

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void log(String tag, String text) {
        if (!enabled) return;
        System.err.println(LocalTime.now().format(TIME) + " [" + tag + "] " + text);
    }
}
