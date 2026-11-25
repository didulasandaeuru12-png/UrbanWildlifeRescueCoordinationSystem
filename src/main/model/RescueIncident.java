package main.model;

import java.util.Objects;

public class RescueIncident {
    private String incidentId;
    private Animal animal;
    private String location;
    private int animalCount;
    private boolean immediateDanger;
    private String specialRequirements;
    private String reporterContact;
    private Priority priority;
    private IncidentStatus status;
    private RescueTeam assignedTeam;

    public RescueIncident(
            String incidentId,
            Animal animal,
            String location,
            int animalCount,
            boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority
    ) {
        this(
                incidentId,
                animal,
                location,
                animalCount,
                immediateDanger,
                specialRequirements,
                reporterContact,
                priority,
                IncidentStatus.PENDING_ASSIGNMENT,
                null
        );
    }

    public RescueIncident(
            String incidentId,
            Animal animal,
            String location,
            int animalCount,
            boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority,
            IncidentStatus status,
            RescueTeam assignedTeam
    ) {
        setIncidentId(incidentId);
        setAnimal(animal);
        setLocation(location);
        setAnimalCount(animalCount);
        setImmediateDanger(immediateDanger);
        setSpecialRequirements(specialRequirements);
        setReporterContact(reporterContact);
        setPriority(priority);
        setAssignedTeam(assignedTeam);
        setStatus(status);
    }

    public boolean validateIncident() {
        return incidentId != null && !incidentId.trim().isEmpty()
                && animal != null && animal.validateAnimal()
                && location != null && !location.trim().isEmpty()
                && animalCount > 0
                && reporterContact != null && !reporterContact.trim().isEmpty()
                && priority != null
                && status != null;
    }

    public void assignTeam(RescueTeam team) {
        if (team == null) {
            throw new IllegalArgumentException("Assigned rescue team cannot be null.");
        }
        if (status == IncidentStatus.COMPLETED || status == IncidentStatus.REJECTED) {
            throw new IllegalStateException(
                    "A rescue team cannot be assigned to a completed or rejected incident."
            );
        }
        setAssignedTeam(team);
        setStatus(IncidentStatus.ASSIGNED);
    }

    public void clearAssignedTeam() {
        assignedTeam = null;
        if (status != IncidentStatus.COMPLETED
                && status != IncidentStatus.REJECTED) {
            status = IncidentStatus.PENDING_ASSIGNMENT;
        }
    }

    public void updateStatus(IncidentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Incident status cannot be null.");
        }

        if (newStatus == IncidentStatus.ASSIGNED
                || newStatus == IncidentStatus.IN_PROGRESS) {
            if (assignedTeam == null) {
                throw new IllegalStateException(
                        "An assigned or in-progress incident must have a rescue team."
                );
            }
        }

        if (newStatus == IncidentStatus.COMPLETED
                && status != IncidentStatus.ASSIGNED
                && status != IncidentStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "An incident can only be completed after it has been assigned."
            );
        }

        setStatus(newStatus);
    }

    public AnimalCondition getAnimalCondition() {
        return animal == null ? null : animal.getCondition();
    }

    public void setAnimalCondition(AnimalCondition condition) {
        if (animal == null) {
            throw new IllegalStateException(
                    "Cannot set the condition because no animal is associated with this incident."
            );
        }
        animal.setCondition(condition);
    }

    public String getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(String incidentId) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident ID cannot be empty.");
        }
        this.incidentId = incidentId.trim();
    }

    public Animal getAnimal() {
        return animal;
    }

    public void setAnimal(Animal animal) {
        if (animal == null) {
            throw new IllegalArgumentException("Incident animal cannot be null.");
        }
        if (!animal.validateAnimal()) {
            throw new IllegalArgumentException("Incident animal contains invalid details.");
        }
        this.animal = animal;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        if (location == null || location.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident location cannot be empty.");
        }
        this.location = location.trim();
    }

    public int getAnimalCount() {
        return animalCount;
    }

    public void setAnimalCount(int animalCount) {
        if (animalCount <= 0) {
            throw new IllegalArgumentException("Number of animals must be at least 1.");
        }
        this.animalCount = animalCount;
    }

    public boolean hasImmediateDanger() {
        return immediateDanger;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }

    public String getSpecialRequirements() {
        return specialRequirements;
    }

    public void setSpecialRequirements(String specialRequirements) {
        this.specialRequirements = specialRequirements == null
                ? ""
                : specialRequirements.trim();
    }

    public String getReporterContact() {
        return reporterContact;
    }

    public void setReporterContact(String reporterContact) {
        if (reporterContact == null || reporterContact.trim().isEmpty()) {
            throw new IllegalArgumentException("Reporter contact cannot be empty.");
        }
        this.reporterContact = reporterContact.trim();
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Incident priority cannot be null.");
        }
        this.priority = priority;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Incident status cannot be null.");
        }
        if ((status == IncidentStatus.ASSIGNED
                || status == IncidentStatus.IN_PROGRESS)
                && assignedTeam == null) {
            throw new IllegalArgumentException(
                    "Assigned or in-progress incidents require a rescue team."
            );
        }
        this.status = status;
    }

    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public void setAssignedTeam(RescueTeam assignedTeam) {
        if (assignedTeam != null
                && (status == IncidentStatus.COMPLETED
                || status == IncidentStatus.REJECTED)) {
            throw new IllegalStateException(
                    "A completed or rejected incident cannot be assigned a rescue team."
            );
        }
        this.assignedTeam = assignedTeam;
    }

    public String getIncidentSummary() {
        return "Incident ID: " + incidentId
                + ", Animal: " + animal.getDetails()
                + ", Location: " + location
                + ", Animal Count: " + animalCount
                + ", Immediate Danger: " + immediateDanger
                + ", Special Requirements: "
                + (specialRequirements.isEmpty() ? "None" : specialRequirements)
                + ", Reporter Contact: " + reporterContact
                + ", Priority: " + priority
                + ", Status: " + status
                + ", Assigned Team: "
                + (assignedTeam == null ? "None" : assignedTeam);
    }

    @Override
    public String toString() {
        return getIncidentSummary();
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof RescueIncident)) {
            return false;
        }
        RescueIncident other = (RescueIncident) object;
        return Objects.equals(incidentId, other.incidentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(incidentId);
    }
}
