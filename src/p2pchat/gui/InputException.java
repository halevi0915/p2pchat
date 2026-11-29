package p2pchat.gui;

// A value typed by the user is not acceptable. The message is meant to be shown to the user as it is.
public class InputException extends Exception {
    public InputException(String message) {
        super(message);
    }
}
