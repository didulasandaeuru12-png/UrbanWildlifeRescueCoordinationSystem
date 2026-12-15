package main.service;

import main.util.AppLogger;

import main.exception.DuplicateIncidentException;
import main.exception.MissingEquipmentException;
import main.exception.TeamUnavailableException;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Collection;

public class IncidentManager {
    private final Map<String, RescueIncident> incidents = new LinkedHashMap<>();
    private final IncidentValidator incidentValidator = new IncidentValidator();
    private final TeamMatcher teamMatcher = new TeamMatcher();
    private final PriorityCalculator priorityCalculator;
    private long nextIncidentNumber = 1001;

    public IncidentManager() {
        this(new PriorityCalculator());
    }

    public IncidentManager(PriorityCalculator priorityCalculator) {
        if (priorityCalculator == null) {
            throw new IllegalArgumentException(
                    "Priority calculator cannot be null."
            );
        }
        this.priorityCalculator = priorityCalculator;
    }

    public RescueIncident createIncident(
            Animal animal,
            String location,
            int animalCount,
            boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority
    ) {
        return createIncident(
                generateUniqueIncidentId(),
                animal,
                location,
                animalCount,
                immediateDanger,
                specialRequirements,
                reporterContact,
                priority
        );
    }

    public synchronized RescueIncident createIncident(
            String incidentId,
            Animal animal,
            String location,
            int animalCount,
            boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority
    ) {
        String normalizedId = validateIncidentId(incidentId);
        try {
            incidentValidator.validateReport(
                    animal,
                    location,
                    animalCount,
                    immediateDanger,
                    specialRequirements,
                    reporterContact,
                    priority
            );
        } catch (RuntimeException exception) {
            AppLogger.warning("INCIDENT_VALIDATION_FAILED",
                    "Incident: " + normalizedId + " | " + exception.getMessage());
            AppLogger.error("INCIDENT_CREATION_FAILED",
                    "Incident: " + normalizedId, exception);
            throw exception;
        }

        if (incidents.containsKey(normalizedId)) {
            AppLogger.warning("DUPLICATE_INCIDENT_ID",
                    "Incident: " + normalizedId);
            AppLogger.warning("INCIDENT_CREATION_FAILED",
                    "Incident: " + normalizedId + " | Duplicate ID");
            throw new DuplicateIncidentException(
                    "An incident with ID '" + normalizedId + "' already exists."
            );
        }

        RescueIncident incident = new RescueIncident(
                normalizedId,
                animal,
                location,
                animalCount,
                immediateDanger,
                specialRequirements,
                reporterContact,
                priority
        );

        try {
            validateIncident(incident);
        } catch (RuntimeException exception) {
            AppLogger.error("INCIDENT_CREATION_FAILED",
                    "Incident: " + normalizedId, exception);
            throw exception;
        }
        incidents.put(normalizedId, incident);
        advanceIncidentNumber(normalizedId);
        return incident;
    }

    public synchronized RescueIncident addIncident(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }

        synchronized (incident) {
            String normalizedId = validateIncidentId(incident.getIncidentId());
            try {
                validateIncidentReport(incident);
            } catch (RuntimeException exception) {
                AppLogger.warning("INCIDENT_VALIDATION_FAILED",
                        "Incident: " + normalizedId + " | " + exception.getMessage());
                throw exception;
            }
            if (incidents.containsKey(normalizedId)) {
                AppLogger.warning("DUPLICATE_INCIDENT_ID",
                        "Incident: " + normalizedId);
                throw new DuplicateIncidentException(
                        "An incident with ID '" + normalizedId + "' already exists."
                );
            }

            validateIncident(incident);
            incident.setIncidentId(normalizedId);
            incidents.put(normalizedId, incident);
            advanceIncidentNumber(normalizedId);
            return incident;
        }
    }

    public synchronized String generateUniqueIncidentId() {
        while (true) {
            String incidentId = String.format("INC-%04d", nextIncidentNumber++);
            if (!incidents.containsKey(incidentId)) {
                return incidentId;
            }
        }
    }

    private void advanceIncidentNumber(String incidentId) {
        if (!incidentId.startsWith("INC-")) {
            return;
        }
        try {
            long number = Long.parseLong(incidentId.substring(4));
            if (number >= nextIncidentNumber && number < Long.MAX_VALUE) {
                nextIncidentNumber = number + 1;
            }
        } catch (NumberFormatException ignored) {
            // Custom incident IDs do not affect the generated numeric sequence.
        }
    }

    public synchronized Optional<RescueIncident> findIncident(String incidentId) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(incidents.get(incidentId.trim()));
    }

    public RescueIncident getIncident(String incidentId) {
        Optional<RescueIncident> incident = findIncident(incidentId);
        if (incident.isEmpty()) {
            throw new IllegalArgumentException(
                    "No incident found with ID '" + incidentId + "'."
            );
        }
        return incident.get();
    }

    public synchronized List<RescueIncident> getAllIncidents() {
        return Collections.unmodifiableList(
                new ArrayList<>(incidents.values())
        );
    }

    public synchronized List<RescueIncident> getIncidentsByPriority() {
        List<PrioritySnapshot> prioritySnapshots =
                new ArrayList<>(incidents.size());
        for (RescueIncident incident : incidents.values()) {
            synchronized (incident) {
                prioritySnapshots.add(
                        new PrioritySnapshot(incident, incident.getPriority())
                );
            }
        }
        prioritySnapshots.sort(
                Comparator.comparingInt(snapshot -> snapshot.priority.ordinal())
        );
        List<RescueIncident> sortedIncidents =
                new ArrayList<>(prioritySnapshots.size());
        for (PrioritySnapshot snapshot : prioritySnapshots) {
            sortedIncidents.add(snapshot.incident);
        }
        return Collections.unmodifiableList(sortedIncidents);
    }

    public synchronized RescueIncident updateIncident(
            String incidentId,
            String location,
            int animalCount,
            boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority
    ) {
        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            incidentValidator.validateLocation(location);
            incidentValidator.validateAnimalCount(animalCount);
            incidentValidator.validateImmediateDanger(immediateDanger);
            incidentValidator.validateSpecialRequirements(specialRequirements);
            incidentValidator.validateReporterContact(reporterContact);
            incidentValidator.validatePriority(priority);

            incident.setLocation(location);
            incident.setAnimalCount(animalCount);
            incident.setImmediateDanger(immediateDanger);
            incident.setSpecialRequirements(specialRequirements);
            incident.setReporterContact(reporterContact);
            incident.setPriority(priority);
            validateIncident(incident);
            return incident;
        }
    }

    public synchronized RescueIncident updateIncident(
            RescueIncident updatedIncident
    ) {
        if (updatedIncident == null) {
            throw new IllegalArgumentException("Updated incident cannot be null.");
        }

        synchronized (updatedIncident) {
            String incidentId =
                    validateIncidentId(updatedIncident.getIncidentId());
            if (!incidents.containsKey(incidentId)) {
                throw new IllegalArgumentException(
                        "No incident found with ID '" + incidentId + "'."
                );
            }

            validateIncident(updatedIncident);
            validateIncidentReport(updatedIncident);
            incidents.put(incidentId, updatedIncident);
            return updatedIncident;
        }
    }

    public synchronized RescueIncident updateIncidentStatus(
            String incidentId,
            IncidentStatus status
    ) {
        try {
            RescueIncident incident = getIncident(incidentId);
            synchronized (incident) {
                IncidentStatus previousStatus = incident.getStatus();
                RescueTeam assignedTeam = incident.getAssignedTeam();
                boolean releasesTeam = assignedTeam != null
                        && previousStatus != IncidentStatus.COMPLETED
                        && previousStatus != IncidentStatus.REJECTED
                        && (status == IncidentStatus.COMPLETED
                        || status == IncidentStatus.REJECTED);

                if (!releasesTeam) {
                    incident.updateStatus(status);
                    validateIncident(incident);
                    AppLogger.info("INCIDENT_STATUS_UPDATED",
                            "Incident: " + incidentId + " | Status: " + status);
                    return incident;
                }

                synchronized (assignedTeam) {
                    int previousWorkload = assignedTeam.getCurrentWorkload();
                    main.model.TeamStatus previousTeamStatus =
                            assignedTeam.getTeamStatus();
                    List<String> previousReservations =
                            incident.getReservedEquipmentIds();
                    boolean equipmentReleased = false;
                    try {
                        incident.updateStatus(status);
                        teamMatcher.releaseReservedEquipment(
                                assignedTeam, previousReservations);
                        incident.setReservedEquipmentIds(List.of());
                        equipmentReleased = true;
                        if (!assignedTeam.completeIncident()) {
                            throw new IllegalStateException(
                                    "Assigned team workload is inconsistent for incident '"
                                            + incidentId + "'."
                            );
                        }
                        validateIncident(incident);
                        AppLogger.info("INCIDENT_STATUS_UPDATED",
                                "Incident: " + incidentId + " | Status: " + status);
                        return incident;
                    } catch (RuntimeException exception) {
                        incident.restoreStatus(previousStatus);
                        if (equipmentReleased) {
                            teamMatcher.restoreEquipmentReservations(
                                    assignedTeam, previousReservations);
                            incident.setReservedEquipmentIds(previousReservations);
                        }
                        assignedTeam.setCurrentWorkload(previousWorkload);
                        assignedTeam.setTeamStatus(previousTeamStatus);
                        throw exception;
                    }
                }
            }
        } catch (RuntimeException exception) {
            AppLogger.warning("INCIDENT_STATUS_UPDATE_FAILED",
                    "Incident: " + incidentId + " | Status: " + status
                            + " | Reason: " + exception.getMessage());
            throw exception;
        }
    }

    public synchronized void restoreIncidentStatus(
            String incidentId,
            IncidentStatus previousStatus,
            RescueTeam assignedTeam,
            int previousTeamWorkload,
            main.model.TeamStatus previousTeamStatus,
            List<String> previousEquipmentReservations
    ) {
        if (previousStatus == null || previousTeamWorkload < 0
                || previousEquipmentReservations == null
                || (assignedTeam != null && previousTeamStatus == null)) {
            throw new IllegalArgumentException(
                    "Previous incident and team state must be valid."
            );
        }

        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            if (incident.getAssignedTeam() != assignedTeam) {
                throw new IllegalStateException(
                        "Incident assignment changed while restoring its status."
                );
            }
            if (assignedTeam == null) {
                incident.restoreStatus(previousStatus);
                validateIncident(incident);
                return;
            }

            synchronized (assignedTeam) {
                IncidentStatus currentStatus = incident.getStatus();
                boolean equipmentWasReleased =
                        (currentStatus == IncidentStatus.COMPLETED
                                || currentStatus == IncidentStatus.REJECTED)
                                && previousStatus != IncidentStatus.COMPLETED
                                && previousStatus != IncidentStatus.REJECTED;
                incident.restoreStatus(previousStatus);
                if (equipmentWasReleased) {
                    teamMatcher.restoreEquipmentReservations(
                            assignedTeam, previousEquipmentReservations);
                    incident.setReservedEquipmentIds(previousEquipmentReservations);
                }
                assignedTeam.setCurrentWorkload(previousTeamWorkload);
                assignedTeam.setTeamStatus(previousTeamStatus);
                validateIncident(incident);
            }
        }
    }

    public synchronized RescueIncident updateAnimalCondition(
            String incidentId,
            AnimalCondition condition
    ) {
        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            incidentValidator.validateAnimalCondition(condition);
            AnimalCondition previousCondition = incident.getAnimalCondition();
            Priority previousPriority = incident.getPriority();
            try {
                incident.setAnimalCondition(condition);
                priorityCalculator.calculatePriority(incident);
                validateIncident(incident);
                return incident;
            } catch (RuntimeException exception) {
                incident.setAnimalCondition(previousCondition);
                incident.setPriority(previousPriority);
                throw exception;
            }
        }
    }

    public synchronized RescueIncident assignTeam(
            String incidentId,
            RescueTeam team
    ) {
        if (team == null) {
            throw new IllegalArgumentException("Rescue team cannot be null.");
        }

        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                    || incident.getAssignedTeam() != null) {
                throw new IllegalStateException(
                        "Only an unassigned pending incident can be assigned."
                );
            }

            synchronized (team) {
                try {
                    teamMatcher.validateTeamForIncident(incident, team);
                } catch (RuntimeException exception) {
                    logAssignmentFailure(incidentId, team, exception);
                    throw exception;
                }
                int previousWorkload = team.getCurrentWorkload();
                main.model.TeamStatus previousTeamStatus = team.getTeamStatus();
                List<String> reservedEquipmentIds = List.of();
                try {
                    reservedEquipmentIds = teamMatcher.reserveRequiredEquipment(
                            incident, team);
                    if (!team.assignIncident()) {
                        throw new TeamUnavailableException(
                                "Team '" + team.getTeamId()
                                        + "' became unavailable before assignment."
                        );
                    }
                    incident.assignTeam(team);
                    incident.setReservedEquipmentIds(reservedEquipmentIds);
                    validateIncident(incident);
                    AppLogger.info("TEAM_ASSIGNED", "Incident: "
                            + incidentId + " | Team: " + team.getTeamId());
                    return incident;
                } catch (RuntimeException exception) {
                    logAssignmentFailure(incidentId, team, exception);
                    if (team.equals(incident.getAssignedTeam())) {
                        incident.clearAssignedTeam();
                    }
                    if (!reservedEquipmentIds.isEmpty()) {
                        teamMatcher.releaseReservedEquipment(
                                team, reservedEquipmentIds);
                    }
                    incident.setReservedEquipmentIds(List.of());
                    team.setCurrentWorkload(previousWorkload);
                    team.setTeamStatus(previousTeamStatus);
                    throw exception;
                }
            }
        }
    }

    private static void logAssignmentFailure(
            String incidentId,
            RescueTeam team,
            RuntimeException exception
    ) {
        String details = "Incident: " + incidentId + " | Team: "
                + team.getTeamId() + " | Reason: " + exception.getMessage();
        if (exception instanceof TeamUnavailableException) {
            AppLogger.warning("TEAM_UNAVAILABLE", details);
        }
        if (exception instanceof MissingEquipmentException) {
            AppLogger.warning("TEAM_EQUIPMENT_MISMATCH", details);
        }
        AppLogger.warning("TEAM_ASSIGNMENT_FAILED", details);
    }

    public synchronized RescueIncident unassignTeam(String incidentId) {
        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            RescueTeam team = incident.getAssignedTeam();
            if (team == null || incident.getStatus() != IncidentStatus.ASSIGNED) {
                throw new IllegalStateException(
                        "Only an assigned incident can have its team unassigned."
                );
            }

            synchronized (team) {
                int previousWorkload = team.getCurrentWorkload();
                main.model.TeamStatus previousTeamStatus = team.getTeamStatus();
                List<String> previousReservations =
                        incident.getReservedEquipmentIds();
                boolean equipmentReleased = false;
                try {
                    teamMatcher.releaseReservedEquipment(team, previousReservations);
                    incident.setReservedEquipmentIds(List.of());
                    equipmentReleased = true;
                    incident.clearAssignedTeam();
                    if (!team.completeIncident()) {
                        throw new IllegalStateException(
                                "Assigned team workload is inconsistent for incident '"
                                        + incidentId + "'."
                        );
                    }
                    validateIncident(incident);
                    return incident;
                } catch (RuntimeException exception) {
                    incident.restoreAssignment(team, IncidentStatus.ASSIGNED);
                    if (equipmentReleased) {
                        teamMatcher.restoreEquipmentReservations(
                                team, previousReservations);
                        incident.setReservedEquipmentIds(previousReservations);
                    }
                    team.setCurrentWorkload(previousWorkload);
                    team.setTeamStatus(previousTeamStatus);
                    throw exception;
                }
            }
        }
    }

    public synchronized Optional<RescueTeam> assignBestSuitableTeam(
            String incidentId,
            Collection<RescueTeam> availableTeams
    ) {
        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                    || incident.getAssignedTeam() != null) {
                throw new IllegalStateException(
                        "Only an unassigned pending incident can be assigned."
                );
            }
        }

        List<RescueTeam> suitableTeams =
                teamMatcher.findSuitableTeams(incident, availableTeams);
        if (suitableTeams.isEmpty()) {
            return Optional.empty();
        }

        RescueTeam selectedTeam = suitableTeams.get(0);
        assignTeam(incidentId, selectedTeam);
        return Optional.of(selectedTeam);
    }

    public synchronized boolean removeIncident(String incidentId) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            return false;
        }
        return incidents.remove(incidentId.trim()) != null;
    }

    public synchronized int getIncidentCount() {
        return incidents.size();
    }

    private String validateIncidentId(String incidentId) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident ID cannot be empty.");
        }
        return incidentId.trim();
    }

    private void validateIncident(RescueIncident incident) {
        if (!incident.validateIncident()) {
            throw new IllegalArgumentException(
                    "Incident information is incomplete or invalid."
            );
        }
    }

    private void validateIncidentReport(RescueIncident incident) {
        incidentValidator.validateReport(
                incident.getAnimal(),
                incident.getLocation(),
                incident.getAnimalCount(),
                incident.hasImmediateDanger(),
                incident.getSpecialRequirements(),
                incident.getReporterContact(),
                incident.getPriority()
        );
    }

    private static final class PrioritySnapshot {
        private final RescueIncident incident;
        private final Priority priority;

        private PrioritySnapshot(
                RescueIncident incident,
                Priority priority
        ) {
            this.incident = incident;
            this.priority = priority;
        }
    }
}
