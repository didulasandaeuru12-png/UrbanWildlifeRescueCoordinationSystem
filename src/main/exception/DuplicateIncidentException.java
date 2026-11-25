package main.exception;

public class DuplicateIncidentException extends RuntimeException {
    public DuplicateIncidentException(String message) {
        super(message);
    }

    public DuplicateIncidentException(String message, Throwable cause) {
        super(message, cause);
    }
}
