package main.exception;

public class InvalidTeamException extends IllegalArgumentException {
    public InvalidTeamException(String message) {
        super(message);
    }

    public InvalidTeamException(String message, Throwable cause) {
        super(message, cause);
    }
}
