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
        IncidentCriteria criteria = snapshotIncident(incident);
        if (teams == null) {
            throw new IllegalArgumentException(
                    "Rescue team collection cannot be null."
            );
        }

        List<RankedTeam> matches = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (team == null) {
                continue;
            }
            synchronized (team) {
                try {
                    validateTeamForIncident(criteria, team);
                    matches.add(new RankedTeam(
                            team,
                            team.getCurrentWorkload(),
                            team.getMaximumSimultaneousIncidents(),
                            team.getTeamId()
                    ));
                } catch (InvalidTeamException
                         | MissingEquipmentException
                         | TeamUnavailableException exception) {
                    // Ineligible teams are omitted from the recommended match list.
                }
            }
        }

        matches.sort(
                Comparator.comparingDouble(
                                RankedTeam::getWorkloadRatio
                        )
                        .thenComparing(
                                Comparator.comparingInt(
                                                RankedTeam::getAvailableCapacity
                                        )
                                        .reversed()
                        )
                        .thenComparing(match -> match.teamId)
        );
        List<RescueTeam> rankedTeams = new ArrayList<>(matches.size());
        for (RankedTeam match : matches) {
            rankedTeams.add(match.team);
        }
        return Collections.unmodifiableList(rankedTeams);
    }

    public void validateTeamForIncident(
            RescueIncident incident,
            RescueTeam team
    ) {
        if (team == null) {
            throw new InvalidTeamException("Rescue team cannot be null.");
        }
        IncidentCriteria criteria = snapshotIncident(incident);
        synchronized (team) {
            validateTeamForIncident(criteria, team);
        }
    }

    private static IncidentCriteria snapshotIncident(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }
        synchronized (incident) {
            if (!incident.validateIncident()) {
                throw new IllegalArgumentException(
                        "Cannot match teams for an incomplete or invalid incident."
                );
            }
            return new IncidentCriteria(
                    incident.getAnimal().getAnimalType(),
                    parseRequirements(incident.getSpecialRequirements())
            );
        }
    }

    private static void validateTeamForIncident(
            IncidentCriteria criteria,
            RescueTeam team
    ) {
        if (!team.validateTeam()) {
            throw new InvalidTeamException(
                    "Rescue team '" + team.getTeamId()
                            + "' contains invalid information."
            );
        }
        if (!team.supportsAnimalCategory(criteria.animalType)) {
            throw new InvalidTeamException(
                    "Rescue team '" + team.getTeamId()
                                    + "' does not handle animal type "
                                    + criteria.animalType + "."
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

        for (Requirement requirement : criteria.requirements) {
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
        return Collections.unmodifiableList(requirements);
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
        return (" " + normalizedCapability + " ")
                .contains(" " + requirement + " ");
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

    private static final class IncidentCriteria {
        private final String animalType;
        private final List<Requirement> requirements;

        private IncidentCriteria(
                String animalType,
                List<Requirement> requirements
        ) {
            this.animalType = animalType;
            this.requirements = requirements;
        }
    }

    private static final class RankedTeam {
        private final RescueTeam team;
        private final int workload;
        private final int maximumWorkload;
        private final String teamId;

        private RankedTeam(
                RescueTeam team,
                int workload,
                int maximumWorkload,
                String teamId
        ) {
            this.team = team;
            this.workload = workload;
            this.maximumWorkload = maximumWorkload;
            this.teamId = teamId;
        }

        private double getWorkloadRatio() {
            return workload / (double) maximumWorkload;
        }

        private int getAvailableCapacity() {
            return maximumWorkload - workload;
        }
    }
}
