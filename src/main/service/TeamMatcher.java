package main.service;

import main.exception.InvalidTeamException;
import main.exception.MissingEquipmentException;
import main.exception.TeamUnavailableException;
import main.model.Equipment;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.TeamStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class TeamMatcher {
    public List<RescueTeam> findSuitableTeams(
            RescueIncident incident,
            Collection<RescueTeam> teams
    ) {
        validateInputs(incident, teams);

        List<RescueTeam> matches = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (team == null) {
                continue;
            }
            synchronized (team) {
                try {
                    validateTeamForIncident(incident, team);
                    matches.add(team);
                } catch (InvalidTeamException
                         | MissingEquipmentException
                         | TeamUnavailableException exception) {
                    // Ineligible teams are omitted from the recommended match list.
                }
            }
        }

        matches.sort(
                Comparator.comparingDouble(
                                (RescueTeam team) ->
                                        team.getCurrentWorkload()
                                                / (double) team.getMaximumSimultaneousIncidents()
                        )
                        .thenComparing(
                                Comparator.comparingInt(
                                                (RescueTeam team) ->
                                                        team.getMaximumSimultaneousIncidents()
                                                                - team.getCurrentWorkload()
                                        )
                                        .reversed()
                        )
                        .thenComparing(RescueTeam::getTeamId)
        );
        return Collections.unmodifiableList(matches);
    }

    public void validateTeamForIncident(
            RescueIncident incident,
            RescueTeam team
    ) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }
        if (!incident.validateIncident()) {
            throw new IllegalArgumentException(
                    "Cannot match teams for an incomplete or invalid incident."
            );
        }
        if (team == null) {
            throw new InvalidTeamException("Rescue team cannot be null.");
        }
        if (!team.validateTeam()) {
            throw new InvalidTeamException(
                    "Rescue team '" + team.getTeamId()
                            + "' contains invalid information."
            );
        }
        String animalType = incident.getAnimal().getAnimalType();
        if (!team.supportsAnimalCategory(animalType)) {
            throw new InvalidTeamException(
                    "Rescue team '" + team.getTeamId()
                            + "' does not handle animal type " + animalType + "."
            );
        }
        if (team.getTeamStatus() == TeamStatus.UNAVAILABLE
                || team.getCurrentWorkload()
                >= team.getMaximumSimultaneousIncidents()) {
            throw new TeamUnavailableException(
                    "Rescue team '" + team.getTeamId()
                            + "' is unavailable or at maximum workload."
            );
        }

        for (Requirement requirement :
                parseRequirements(incident.getSpecialRequirements())) {
            if (requirement.type == RequirementType.EQUIPMENT) {
                if (!teamHasAvailableEquipment(team, requirement.value)) {
                    throw new MissingEquipmentException(
                            "Rescue team '" + team.getTeamId()
                                    + "' lacks required equipment: "
                                    + requirement.value + "."
                    );
                }
            } else if (requirement.type == RequirementType.SKILL) {
                if (!teamHasSkill(team, requirement.value)) {
                    throw new InvalidTeamException(
                            "Rescue team '" + team.getTeamId()
                                    + "' lacks required skill: "
                                    + requirement.value + "."
                    );
                }
            } else if (!teamHasSkill(team, requirement.value)
                    && !teamHasAvailableEquipment(team, requirement.value)) {
                throw new InvalidTeamException(
                        "Rescue team '" + team.getTeamId()
                                + "' lacks required skill or equipment: "
                                + requirement.value + "."
                );
            }
        }
    }

    public List<RescueTeam> matchTeamToIncident(
            RescueIncident incident,
            Collection<RescueTeam> teams
    ) {
        return findSuitableTeams(incident, teams);
    }

    public String formatMatchingTeams(List<RescueTeam> teams) {
        if (teams == null) {
            throw new IllegalArgumentException("Matching team list cannot be null.");
        }
        if (teams.isEmpty()) {
            return "No suitable rescue teams found.";
        }

        StringBuilder output = new StringBuilder("Suitable rescue teams:");
        for (int index = 0; index < teams.size(); index++) {
            RescueTeam team = teams.get(index);
            if (team == null) {
                throw new IllegalArgumentException(
                        "Matching team list cannot contain null entries."
                );
            }
            output.append(System.lineSeparator())
                    .append(index + 1)
                    .append(". ")
                    .append(team);
        }
        return output.toString();
    }

    public String viewMatchingTeamList(
            RescueIncident incident,
            Collection<RescueTeam> teams
    ) {
        return formatMatchingTeams(findSuitableTeams(incident, teams));
    }

    private static void validateInputs(
            RescueIncident incident,
            Collection<RescueTeam> teams
    ) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }
        if (!incident.validateIncident()) {
            throw new IllegalArgumentException(
                    "Cannot match teams for an incomplete or invalid incident."
            );
        }
        if (teams == null) {
            throw new IllegalArgumentException("Rescue team collection cannot be null.");
        }
    }

    private static List<Requirement> parseRequirements(String specialRequirements) {
        if (specialRequirements == null || specialRequirements.trim().isEmpty()) {
            return Collections.emptyList();
        }

        List<Requirement> requirements = new ArrayList<>();
        for (String part : specialRequirements.split("[,;\\r\\n]+")) {
            String requirement = part.trim();
            if (requirement.isEmpty()) {
                continue;
            }

            String normalized = requirement.toLowerCase(Locale.ROOT);
            if (normalized.startsWith("equipment:")) {
                requirements.add(new Requirement(
                        RequirementType.EQUIPMENT,
                        normalize(requirement.substring("equipment:".length()))
                ));
            } else if (normalized.startsWith("skill:")) {
                requirements.add(new Requirement(
                        RequirementType.SKILL,
                        normalize(requirement.substring("skill:".length()))
                ));
            } else {
                requirements.add(new Requirement(
                        RequirementType.ANY,
                        normalize(requirement)
                ));
            }
        }
        return requirements;
    }

    private static boolean teamHasSkill(RescueTeam team, String requirement) {
        for (String skill : team.getRescueSkills()) {
            if (matchesCapability(skill, requirement)) {
                return true;
            }
        }
        return false;
    }

    private static boolean teamHasAvailableEquipment(
            RescueTeam team,
            String requirement
    ) {
        for (Equipment equipment : team.getAvailableEquipment()) {
            synchronized (equipment) {
                if (equipment.isAvailable()
                        && (matchesCapability(equipment.getName(), requirement)
                        || matchesCapability(equipment.getUsage(), requirement))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesCapability(
            String capability,
            String requirement
    ) {
        String normalizedCapability = normalize(capability);
        return normalizedCapability.equals(requirement)
                || normalizedCapability.contains(requirement);
    }

    private static String normalize(String value) {
        return value.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private enum RequirementType {
        ANY,
        SKILL,
        EQUIPMENT
    }

    private static final class Requirement {
        private final RequirementType type;
        private final String value;

        private Requirement(RequirementType type, String value) {
            if (value.isEmpty()) {
                throw new IllegalArgumentException(
                        "Capability requirement cannot be empty."
                );
            }
            this.type = type;
            this.value = value;
        }
    }
}
