package main.model;

import main.exception.InvalidStatusException;

import java.util.Locale;

public enum TeamStatus {
    AVAILABLE("Available"),
    ASSIGNED("Assigned"),
    UNAVAILABLE("Unavailable");

    private final String displayName;

    TeamStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static TeamStatus fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidStatusException("Team status cannot be empty.");
        }

        String normalized = normalize(value);
        for (TeamStatus status : values()) {
            if (status.name().equals(normalized)
                    || status.displayName.equalsIgnoreCase(value.trim())) {
                return status;
            }
        }

        throw new InvalidStatusException("Invalid team status: " + value);
    }

    private static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
    }

    @Override
    public String toString() {
        return displayName;
    }
}
