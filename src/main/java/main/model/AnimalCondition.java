package main.model;

import java.util.Locale;

public enum AnimalCondition {
    INJURED("Injured"),
    TRAPPED("Trapped"),
    DISPLACED("Displaced"),
    ABANDONED("Abandoned");

    private final String displayName;

    AnimalCondition(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static AnimalCondition fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Animal condition cannot be empty.");
        }

        String normalized = normalize(value);
        for (AnimalCondition condition : values()) {
            if (condition.name().equals(normalized)
                    || condition.displayName.equalsIgnoreCase(value.trim())) {
                return condition;
            }
        }

        throw new IllegalArgumentException("Invalid animal condition: " + value);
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
