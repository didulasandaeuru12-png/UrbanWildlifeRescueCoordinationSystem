package main.exception;

public class InvalidStatusException extends IllegalArgumentException {
    public InvalidStatusException(String message) {
        super(message);
    }

    public InvalidStatusException(String message, Throwable cause) {
        super(message, cause);
    }
}
