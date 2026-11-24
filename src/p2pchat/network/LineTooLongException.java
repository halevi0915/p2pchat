package p2pchat.network;

/** A received line exceeded the maximum length. The rest of that line has already been skipped. */
class LineTooLongException extends Exception {
    LineTooLongException(int maxLength) {
        super("line longer than " + maxLength + " characters");
    }
}
