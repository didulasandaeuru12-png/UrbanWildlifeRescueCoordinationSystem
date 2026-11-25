package main.model;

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
            throw new IllegalArgumentException("Incident status cannot be empty.");
        }

        String normalized = normalize(value);
        for (IncidentStatus status : values()) {
            if (status.name().equals(normalized)
                    || status.displayName.equalsIgnoreCase(value.trim())) {
                return status;
            }
        }

        throw new IllegalArgumentException("Invalid incident status: " + value);
    }

    private static String normalize(String value) {
        return value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
    }

    @Override
    public String toString() {
        return displayName;
    }
}
