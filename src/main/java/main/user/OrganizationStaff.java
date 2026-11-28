package main.user;

public class OrganizationStaff extends Reporter {
    private final String staffId;
    private final String name;
    private final String password;

    public OrganizationStaff(
            String staffId,
            String name,
            String password,
            String contactNumber
    ) {
        super(staffId, contactNumber);
        if (name == null || name.trim().isEmpty()
                || password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                    "Staff name and password are required."
            );
        }
        this.staffId = staffId.trim();
        this.name = name.trim();
        this.password = password;
    }

    public String getStaffId() {
        return staffId;
    }

    public String getName() {
        return name;
    }

    public String getPassword() {
        return password;
    }

    public OrganizationStaff getStaffById(String requestedId) {
        return staffId.equals(requestedId) ? this : null;
    }
}
