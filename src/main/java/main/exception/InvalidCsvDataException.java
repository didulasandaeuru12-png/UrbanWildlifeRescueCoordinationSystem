package main.exception;

public class InvalidCsvDataException extends RuntimeException {
    public InvalidCsvDataException(String message) {
        super(message);
    }

    public InvalidCsvDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
