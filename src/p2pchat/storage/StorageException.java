package p2pchat.storage;

/** Thrown when the contacts file cannot be read, is corrupt, or cannot be written. */
public class StorageException extends Exception {
    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
