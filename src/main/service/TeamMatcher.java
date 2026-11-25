package main.service;

import main.model.Equipment;
import main.model.RescueIncident;
import main.model.RescueTeam;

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
        String animalType = incident.getAnimal().getAnimalType();
        List<String> requirements = parseRequirements(
                incident.getSpecialRequirements()
        );

        List<RescueTeam> matches = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (team != null
                    && team.validateTeam()
                    && team.supportsAnimalCategory(animalType)
                    && team.canAcceptIncident()
                    && hasRequiredCapabilities(team, requirements)) {
                matches.add(team);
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

    private static List<String> parseRequirements(String specialRequirements) {
        if (specialRequirements == null || specialRequirements.trim().isEmpty()) {
            return Collections.emptyList();
        }

        List<String> requirements = new ArrayList<>();
        for (String part : specialRequirements.split("[,;\\r\\n]+")) {
            String requirement = normalize(part);
            if (!requirement.isEmpty()) {
                requirements.add(requirement);
            }
        }
        return requirements;
    }

    private static boolean hasRequiredCapabilities(
            RescueTeam team,
            List<String> requirements
    ) {
        for (String requirement : requirements) {
            if (!teamHasSkill(team, requirement)
                    && !teamHasAvailableEquipment(team, requirement)) {
                return false;
            }
        }
        return true;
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
            if (equipment.isAvailable()
                    && (matchesCapability(equipment.getName(), requirement)
                    || matchesCapability(equipment.getUsage(), requirement))) {
                return true;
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
}
