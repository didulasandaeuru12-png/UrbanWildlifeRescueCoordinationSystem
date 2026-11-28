package main.user;

public class RescueCoordinator extends OrganizationStaff {
    private final String coordinatorId;

    public RescueCoordinator(
            String coordinatorId,
            String name,
            String password,
            String contactNumber
    ) {
        super(coordinatorId, name, password, contactNumber);
        this.coordinatorId = coordinatorId.trim();
    }

    public String getCoordinatorId() {
        return coordinatorId;
    }

    public String getDetails() {
        return "Rescue coordinator " + coordinatorId + ": " + getName();
    }
}
