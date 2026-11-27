package main.model;

import main.exception.InvalidStatusException;

import java.util.Locale;

public enum IncidentStatus {
    PENDING_ASSIGNMENT("Pending Assignment"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    REJECTED("Rejected");

    private final String displayName;

    IncidentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static IncidentStatus fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidStatusException("Incident status cannot be empty.");
        }

        String normalized = normalize(value);
        for (IncidentStatus status : values()) {
            if (status.name().equals(normalized)
                    || status.displayName.equalsIgnoreCase(value.trim())) {
                return status;
            }
        }

        throw new InvalidStatusException("Invalid incident status: " + value);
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
