package main.model;

import main.exception.InvalidPriorityException;

import java.util.Locale;

public enum Priority {
    CRITICAL("Critical"),
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    private final String displayName;

    Priority(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Priority fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidPriorityException("Priority cannot be empty.");
        }

        String normalized = normalize(value);
        for (Priority priority : values()) {
            if (priority.name().equals(normalized)
                    || priority.displayName.equalsIgnoreCase(value.trim())) {
                return priority;
            }
        }

        throw new InvalidPriorityException("Invalid priority: " + value);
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
