package main.exception;

public class TeamUnavailableException extends IllegalStateException {
    public TeamUnavailableException(String message) {
        super(message);
    }

    public TeamUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
