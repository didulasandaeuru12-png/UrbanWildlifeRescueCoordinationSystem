package main.model;

import java.util.Objects;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
    private List<String> reservedEquipmentIds = new ArrayList<>();
    private LocalDate reportedDate = LocalDate.now();
    private String rejectionReason = "";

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
        this.assignedTeam = assignedTeam;
        validateStatusShape(status, assignedTeam);
        this.status = status;
    }

    public synchronized boolean validateIncident() {
        return incidentId != null && !incidentId.trim().isEmpty()
                && animal != null && animal.validateAnimal()
                && location != null && !location.trim().isEmpty()
                && animalCount > 0
                && reporterContact != null && !reporterContact.trim().isEmpty()
                && priority != null
                && status != null;
    }


    public synchronized void reportIncident() {
        if (!validateIncident()) {
            throw new IllegalStateException(
                    "Cannot report an incomplete or invalid incident."
            );
        }
    }


    public synchronized String viewIncident() {
        return getIncidentSummary();
    }

    public synchronized void assignTeam(RescueTeam team) {
        if (team == null) {
            throw new IllegalArgumentException("Assigned rescue team cannot be null.");
        }
        if (status != IncidentStatus.PENDING_ASSIGNMENT || assignedTeam != null) {
            throw new IllegalStateException(
                    "Only an unassigned pending incident can be assigned a rescue team."
            );
        }
        assignedTeam = team;
        status = IncidentStatus.ASSIGNED;
    }

    public synchronized void clearAssignedTeam() {
        assignedTeam = null;
        if (status != IncidentStatus.COMPLETED
                && status != IncidentStatus.REJECTED) {
            status = IncidentStatus.PENDING_ASSIGNMENT;
        }
    }

    public synchronized void updateStatus(IncidentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Incident status cannot be null.");
        }

        if ((status == IncidentStatus.COMPLETED
                || status == IncidentStatus.REJECTED)
                && newStatus != status) {
            throw new IllegalStateException(
                    "A completed or rejected incident cannot be reopened."
            );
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

    public synchronized void updateStatus(String newStatus) {
        updateStatus(IncidentStatus.fromString(newStatus));
    }

    public synchronized AnimalCondition getAnimalCondition() {
        return animal == null ? null : animal.getCondition();
    }

    public synchronized void setAnimalCondition(AnimalCondition condition) {
        if (animal == null) {
            throw new IllegalStateException(
                    "Cannot set the condition because no animal is associated with this incident."
            );
        }
        animal.setCondition(condition);
    }

    public synchronized String getIncidentId() {
        return incidentId;
    }

    public synchronized void setIncidentId(String incidentId) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident ID cannot be empty.");
        }
        String normalizedId = incidentId.trim();
        if (this.incidentId != null && !this.incidentId.equals(normalizedId)) {
            throw new IllegalArgumentException(
                    "Incident ID cannot be changed after creation."
            );
        }
        this.incidentId = normalizedId;
    }

    public synchronized Animal getAnimal() {
        return animal;
    }

    public synchronized void setAnimal(Animal animal) {
        if (animal == null) {
            throw new IllegalArgumentException("Incident animal cannot be null.");
        }
        if (!animal.validateAnimal()) {
            throw new IllegalArgumentException("Incident animal contains invalid details.");
        }
        this.animal = animal;
    }

    public synchronized String getLocation() {
        return location;
    }

    public synchronized void setLocation(String location) {
        if (location == null || location.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident location cannot be empty.");
        }
        this.location = location.trim();
    }

    public synchronized int getAnimalCount() {
        return animalCount;
    }

    public synchronized void setAnimalCount(int animalCount) {
        if (animalCount <= 0) {
            throw new IllegalArgumentException("Number of animals must be at least 1.");
        }
        this.animalCount = animalCount;
    }

    public synchronized boolean hasImmediateDanger() {
        return immediateDanger;
    }

    public synchronized boolean isImmediateDanger() {
        return immediateDanger;
    }

    public synchronized void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }

    public synchronized String getSpecialRequirements() {
        return specialRequirements;
    }

    public synchronized void setSpecialRequirements(String specialRequirements) {
        this.specialRequirements = specialRequirements == null
                ? ""
                : specialRequirements.trim();
    }

    public synchronized String getReporterContact() {
        return reporterContact;
    }

    public synchronized void setReporterContact(String reporterContact) {
        if (reporterContact == null || reporterContact.trim().isEmpty()) {
            throw new IllegalArgumentException("Reporter contact cannot be empty.");
        }
        this.reporterContact = reporterContact.trim();
    }

    public synchronized Priority getPriority() {
        return priority;
    }

    public synchronized void setPriority(Priority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Incident priority cannot be null.");
        }
        this.priority = priority;
    }

    public synchronized IncidentStatus getStatus() {
        return status;
    }

    private synchronized void setStatus(IncidentStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Incident status cannot be null.");
        }
        if ((this.status == IncidentStatus.COMPLETED
                || this.status == IncidentStatus.REJECTED)
                && status != this.status) {
            throw new IllegalStateException(
                    "A completed or rejected incident cannot be reopened."
            );
        }
        validateStatusShape(status, assignedTeam);
        this.status = status;
    }

    //Restores a previous status when a coordinated manager operation rolls back.
    public synchronized void restoreStatus(IncidentStatus status) {
        validateStatusShape(status, assignedTeam);
        this.status = status;
    }

    private static void validateStatusShape(
            IncidentStatus status,
            RescueTeam assignedTeam
    ) {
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
        if (status == IncidentStatus.PENDING_ASSIGNMENT
                && assignedTeam != null) {
            throw new IllegalArgumentException(
                    "Pending incidents cannot have an assigned rescue team."
            );
        }
    }

    public synchronized RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public synchronized List<String> getReservedEquipmentIds() {
        return Collections.unmodifiableList(
                new ArrayList<>(reservedEquipmentIds));
    }

    public synchronized void setReservedEquipmentIds(List<String> equipmentIds) {
        if (equipmentIds == null) {
            throw new IllegalArgumentException(
                    "Reserved equipment IDs cannot be null.");
        }
        if (!equipmentIds.isEmpty()
                && (assignedTeam == null
                || (status != IncidentStatus.ASSIGNED
                && status != IncidentStatus.IN_PROGRESS))) {
            throw new IllegalStateException(
                    "Equipment can only be reserved for an active assigned incident.");
        }
        List<String> copy = new ArrayList<>(equipmentIds.size());
        for (String equipmentId : equipmentIds) {
            if (equipmentId == null || equipmentId.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "Reserved equipment IDs cannot be empty.");
            }
            String normalizedId = equipmentId.trim();
            if (normalizedId.contains(";") || normalizedId.contains("\n")
                    || normalizedId.contains("\r")) {
                throw new IllegalArgumentException(
                        "Reserved equipment IDs cannot contain delimiters or line breaks.");
            }
            copy.add(normalizedId);
        }
        reservedEquipmentIds = copy;
    }

    public synchronized LocalDate getReportedDate() {
        return reportedDate;
    }

    public synchronized void setReportedDate(LocalDate reportedDate) {
        if (reportedDate == null) {
            throw new IllegalArgumentException("Reported date cannot be null.");
        }
        this.reportedDate = reportedDate;
    }

    public synchronized String getRejectionReason() {
        return rejectionReason;
    }

    public synchronized void setRejectionReason(String rejectionReason) {
        if (rejectionReason == null) {
            throw new IllegalArgumentException("Rejection reason cannot be null.");
        }
        this.rejectionReason = rejectionReason.trim();
    }

    public synchronized void setAssignedTeam(RescueTeam assignedTeam) {
        if (assignedTeam != null
                && (status == IncidentStatus.COMPLETED
                || status == IncidentStatus.REJECTED)) {
            throw new IllegalStateException(
                    "A completed or rejected incident cannot be assigned a rescue team."
            );
        }
        validateStatusShape(status, assignedTeam);
        this.assignedTeam = assignedTeam;
    }

    //Restores assignment and status together during a manager rollback.
    public synchronized void restoreAssignment(
            RescueTeam assignedTeam,
            IncidentStatus status
    ) {
        validateStatusShape(status, assignedTeam);
        this.assignedTeam = assignedTeam;
        this.status = status;
    }

    public synchronized String getIncidentSummary() {
        return "Incident ID: " + incidentId
                + ", Animal: " + animal.getDetails()
                + ", Location: " + location
                + ", Animal Count: " + animalCount
                + ", Immediate Danger: " + immediateDanger
                + ", Special Requirements: "
                + (specialRequirements.isEmpty() ? "None" : specialRequirements)
                + ", Reporter Contact: " + reporterContact
                + ", Reported Date: " + reportedDate
                + ", Priority: " + priority
                + ", Status: " + status
                + (rejectionReason.isEmpty() ? ""
                : ", Rejection Reason: " + rejectionReason)
                + ", Assigned Team: "
                + (assignedTeam == null ? "None" : assignedTeam);
    }

    @Override
    public synchronized String toString() {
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
