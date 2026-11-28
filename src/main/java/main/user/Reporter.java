package main.user;

public class Reporter {
    private final String reporterId;
    private String contactNumber;

    public Reporter(String reporterId, String contactNumber) {
        if (reporterId == null || reporterId.trim().isEmpty()) {
            throw new IllegalArgumentException("Reporter ID is required.");
        }
        this.reporterId = reporterId.trim();
        setContactNumber(contactNumber);
    }

    public String getReporterId() {
        return reporterId;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public final void setContactNumber(String contactNumber) {
        if (contactNumber == null || !contactNumber.matches("[0-9+() -]{7,20}")) {
            throw new IllegalArgumentException("A valid contact number is required.");
        }
        this.contactNumber = contactNumber.trim();
    }

    public boolean validateContact(String contactNumber) {
        return contactNumber != null
                && contactNumber.matches("[0-9+() -]{7,20}");
    }

    public String getReporter() {
        return reporterId;
    }
}
