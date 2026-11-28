package main.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class RescueTeam {
    private String teamId;
    private String teamName;
    private final Set<RescueTeamMember> teamMembers = new LinkedHashSet<>();
    private final Set<String> supportedAnimalCategories = new LinkedHashSet<>();
    private final Set<String> rescueSkills = new LinkedHashSet<>();
    private final List<Equipment> availableEquipment = new ArrayList<>();
    private TeamStatus teamStatus;
    private int maximumSimultaneousIncidents;
    private int currentWorkload;

    public RescueTeam(
            String teamId,
            String teamName,
            TeamStatus teamStatus,
            int maximumSimultaneousIncidents
    ) {
        setTeamId(teamId);
        setTeamName(teamName);
        setMaximumSimultaneousIncidents(maximumSimultaneousIncidents);
        setCurrentWorkload(0);
        setTeamStatus(teamStatus);
    }

    public RescueTeam(
            String teamId,
            String teamName,
            int maximumSimultaneousIncidents
    ) {
        this(teamId, teamName, TeamStatus.AVAILABLE, maximumSimultaneousIncidents);
    }

    public synchronized boolean validateTeam() {
        if (teamId == null || teamId.trim().isEmpty()
                || teamName == null || teamName.trim().isEmpty()
                || teamStatus == null
                || maximumSimultaneousIncidents <= 0
                || currentWorkload < 0
                || currentWorkload > maximumSimultaneousIncidents) {
            return false;
        }

        for (RescueTeamMember member : teamMembers) {
            if (!member.validateMember()) {
                return false;
            }
        }

        for (Equipment equipment : availableEquipment) {
            if (!equipment.validateEquipment()) {
                return false;
            }
        }
        return true;
    }

    public synchronized boolean isAvailable() {
        return teamStatus != TeamStatus.UNAVAILABLE
                && currentWorkload < maximumSimultaneousIncidents;
    }

    public synchronized boolean canAcceptIncident() {
        return isAvailable();
    }

    public synchronized boolean addTeamMember(RescueTeamMember member) {
        if (member == null) {
            throw new IllegalArgumentException("Team member cannot be null.");
        }
        if (!member.validateMember()) {
            throw new IllegalArgumentException("Team member contains invalid details.");
        }
        return teamMembers.add(member);
    }

    public synchronized boolean removeTeamMember(RescueTeamMember member) {
        return member != null && teamMembers.remove(member);
    }

    public synchronized boolean addSupportedAnimalCategory(String category) {
        String normalized = validateCategory(category, "Supported animal category");
        return supportedAnimalCategories.add(normalized);
    }

    public synchronized boolean removeSupportedAnimalCategory(String category) {
        if (category == null) {
            return false;
        }
        String normalized = category.trim();
        return supportedAnimalCategories.removeIf(
                supportedCategory -> supportedCategory.equalsIgnoreCase(normalized)
        );
    }

    public synchronized boolean supportsAnimalCategory(String category) {
        if (category == null) {
            return false;
        }
        String normalized = category.trim();
        for (String supportedCategory : supportedAnimalCategories) {
            if (supportedCategory.equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean addRescueSkill(String skill) {
        String normalized = validateCategory(skill, "Rescue skill");
        return rescueSkills.add(normalized);
    }

    public synchronized boolean removeRescueSkill(String skill) {
        if (skill == null) {
            return false;
        }
        String normalized = skill.trim();
        return rescueSkills.removeIf(
                rescueSkill -> rescueSkill.equalsIgnoreCase(normalized)
        );
    }

    public synchronized boolean hasRescueSkill(String skill) {
        if (skill == null) {
            return false;
        }
        String normalized = skill.trim();
        for (String rescueSkill : rescueSkills) {
            if (rescueSkill.equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean addEquipment(Equipment equipment) {
        if (equipment == null) {
            throw new IllegalArgumentException("Equipment cannot be null.");
        }
        if (!equipment.validateEquipment()) {
            throw new IllegalArgumentException("Equipment contains invalid details.");
        }
        if (availableEquipment.contains(equipment)) {
            return false;
        }
        return availableEquipment.add(equipment);
    }

    public synchronized Equipment addEquipment(String name, String usage) {
        int equipmentNumber = availableEquipment.size() + 1;
        String equipmentId = teamId + "-E" + equipmentNumber;
        while (containsEquipmentId(equipmentId)) {
            equipmentId = teamId + "-E" + ++equipmentNumber;
        }
        Equipment equipment = new Equipment(equipmentId, name, usage);
        addEquipment(equipment);
        return equipment;
    }

    public synchronized Optional<Equipment> getEquipmentByName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return Optional.empty();
        }
        for (Equipment equipment : availableEquipment) {
            if (equipment.getName().equalsIgnoreCase(name.trim())) {
                return Optional.of(equipment);
            }
        }
        return Optional.empty();
    }

    public synchronized boolean updateEquipment(
            String equipmentId,
            String name,
            String usage,
            int quantity
    ) {
        if (equipmentId == null || equipmentId.trim().isEmpty()) {
            return false;
        }
        for (int index = 0; index < availableEquipment.size(); index++) {
            Equipment existing = availableEquipment.get(index);
            if (existing.getEquipmentId().equalsIgnoreCase(equipmentId.trim())) {
                Equipment replacement = new Equipment(
                        existing.getEquipmentId(), name, usage, quantity);
                availableEquipment.set(index, replacement);
                return true;
            }
        }
        return false;
    }

    private boolean containsEquipmentId(String equipmentId) {
        for (Equipment equipment : availableEquipment) {
            if (equipment.getEquipmentId().equals(equipmentId)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean removeEquipment(Equipment equipment) {
        return equipment != null && availableEquipment.remove(equipment);
    }

    public synchronized boolean hasEquipment(String equipmentName) {
        if (equipmentName == null) {
            return false;
        }
        String normalized = equipmentName.trim();
        for (Equipment equipment : availableEquipment) {
            if (equipment.isAvailable()
                    && equipment.getName().equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean assignIncident() {
        if (!canAcceptIncident()) {
            return false;
        }
        currentWorkload++;
        if (teamStatus != TeamStatus.UNAVAILABLE) {
            teamStatus = TeamStatus.ASSIGNED;
        }
        return true;
    }

    public synchronized boolean completeIncident() {
        if (currentWorkload <= 0) {
            return false;
        }
        currentWorkload--;
        if (teamStatus != TeamStatus.UNAVAILABLE) {
            teamStatus = currentWorkload == 0
                    ? TeamStatus.AVAILABLE
                    : TeamStatus.ASSIGNED;
        }
        return true;
    }

    public synchronized String getTeamId() {
        return teamId;
    }

    public synchronized void setTeamId(String teamId) {
        if (teamId == null || teamId.trim().isEmpty()) {
            throw new IllegalArgumentException("Team ID cannot be empty.");
        }
        String normalizedId = teamId.trim();
        if (this.teamId != null && !this.teamId.equals(normalizedId)) {
            throw new IllegalArgumentException(
                    "Team ID cannot be changed after creation."
            );
        }
        this.teamId = normalizedId;
    }

    public synchronized String getTeamName() {
        return teamName;
    }

    public synchronized void setTeamName(String teamName) {
        if (teamName == null || teamName.trim().isEmpty()) {
            throw new IllegalArgumentException("Team name cannot be empty.");
        }
        this.teamName = teamName.trim();
    }


    public synchronized void updateTeamProfile(
            String teamName,
            int maximumSimultaneousIncidents
    ) {
        setTeamName(teamName);
        setMaximumSimultaneousIncidents(maximumSimultaneousIncidents);
    }

    public synchronized boolean updateAvailableEquipment(Equipment equipment) {
        return addEquipment(equipment);
    }

    public synchronized void updateTeamStatus(TeamStatus status) {
        setTeamStatus(status);
    }

    public synchronized Set<RescueTeamMember> getTeamMembers() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(teamMembers));
    }

    public synchronized Set<String> getSupportedAnimalCategories() {
        return Collections.unmodifiableSet(
                new LinkedHashSet<>(supportedAnimalCategories)
        );
    }

    public synchronized Set<String> getRescueSkills() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(rescueSkills));
    }

    public synchronized List<Equipment> getAvailableEquipment() {
        return Collections.unmodifiableList(new ArrayList<>(availableEquipment));
    }

    public synchronized TeamStatus getTeamStatus() {
        return teamStatus;
    }

    public synchronized void setTeamStatus(TeamStatus teamStatus) {
        if (teamStatus == null) {
            throw new IllegalArgumentException("Team status cannot be null.");
        }
        this.teamStatus = teamStatus;
    }

    public synchronized int getMaximumSimultaneousIncidents() {
        return maximumSimultaneousIncidents;
    }

    public synchronized void setMaximumSimultaneousIncidents(
            int maximumSimultaneousIncidents
    ) {
        if (maximumSimultaneousIncidents <= 0) {
            throw new IllegalArgumentException(
                    "Maximum simultaneous incidents must be at least 1."
            );
        }
        if (currentWorkload > maximumSimultaneousIncidents) {
            throw new IllegalArgumentException(
                    "Maximum capacity cannot be lower than the current workload."
            );
        }
        this.maximumSimultaneousIncidents = maximumSimultaneousIncidents;
    }

    public synchronized int getCurrentWorkload() {
        return currentWorkload;
    }

    public synchronized void setCurrentWorkload(int currentWorkload) {
        if (currentWorkload < 0) {
            throw new IllegalArgumentException("Current workload cannot be negative.");
        }
        if (maximumSimultaneousIncidents > 0
                && currentWorkload > maximumSimultaneousIncidents) {
            throw new IllegalArgumentException(
                    "Current workload cannot exceed maximum simultaneous incidents."
            );
        }
        this.currentWorkload = currentWorkload;
        if (teamStatus != TeamStatus.UNAVAILABLE) {
            teamStatus = currentWorkload == 0
                    ? TeamStatus.AVAILABLE
                    : TeamStatus.ASSIGNED;
        }
    }

    private static String validateCategory(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }
        return value.trim();
    }

    @Override
    public synchronized String toString() {
        return teamName + " (Team ID: " + teamId
                + ", Status: " + teamStatus
                + ", Workload: " + currentWorkload + "/"
                + maximumSimultaneousIncidents
                + ", Members: " + teamMembers.size()
                + ", Equipment: " + availableEquipment.size() + ")";
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof RescueTeam)) {
            return false;
        }
        RescueTeam other = (RescueTeam) object;
        return Objects.equals(teamId, other.teamId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(teamId);
    }
}
