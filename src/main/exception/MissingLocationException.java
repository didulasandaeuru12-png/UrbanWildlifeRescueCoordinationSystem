package main.exception;

public class MissingLocationException extends IllegalArgumentException {
    public MissingLocationException(String message) {
        super(message);
    }
}
