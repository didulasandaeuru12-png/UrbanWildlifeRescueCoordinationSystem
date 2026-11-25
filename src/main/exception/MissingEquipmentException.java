package main.exception;

public class MissingEquipmentException extends IllegalStateException {
    public MissingEquipmentException(String message) {
        super(message);
    }

    public MissingEquipmentException(String message, Throwable cause) {
        super(message, cause);
    }
}
