package main.model;

import java.util.Locale;

public enum Role {
    PUBLIC_MEMBER("Public Member"),
    ORGANIZATION_STAFF("Organization Staff"),
    RESCUE_COORDINATOR("Rescue Coordinator"),
    RESCUE_TEAM_MEMBER("Rescue Team Member");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Role fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Role cannot be empty.");
        }

        String normalized = normalize(value);
        for (Role role : values()) {
            if (role.name().equals(normalized)
                    || role.displayName.equalsIgnoreCase(value.trim())) {
                return role;
            }
        }

        throw new IllegalArgumentException("Invalid role: " + value);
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
