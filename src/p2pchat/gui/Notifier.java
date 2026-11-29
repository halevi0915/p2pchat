package p2pchat.gui;

// Where small, short-lived messages for the user go (the status bar).
interface Notifier {
    void info(String text);

    void error(String text);
}
