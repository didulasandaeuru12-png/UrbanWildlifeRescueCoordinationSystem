package test;

import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Equipment;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.TeamStatus;
import main.service.TeamMatcher;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamMatcherTest {
    private final TeamMatcher matcher = new TeamMatcher();

    @Test
    void matchesCategorySkillsEquipmentAndAvailableCapacity() {
        RescueIncident incident = incident("Bird", "Climbing; carrier");
        RescueTeam suitable = team("T-001", TeamStatus.AVAILABLE, 2, 0);
        suitable.addSupportedAnimalCategory("Bird");
        suitable.addRescueSkill("High-rise climbing");
        suitable.addEquipment(
                new Equipment("E-001", "Animal Carrier", "Safe animal transport")
        );

        RescueTeam wrongCategory = team("T-002", TeamStatus.AVAILABLE, 2, 0);
        wrongCategory.addSupportedAnimalCategory("Mammal");
        wrongCategory.addRescueSkill("High-rise climbing");
        wrongCategory.addEquipment(
                new Equipment("E-002", "Animal Carrier", "Safe animal transport")
        );

        RescueTeam missingEquipment = team("T-003", TeamStatus.AVAILABLE, 2, 0);
        missingEquipment.addSupportedAnimalCategory("Bird");
        missingEquipment.addRescueSkill("High-rise climbing");

        assertEquals(
                List.of(suitable),
                matcher.findSuitableTeams(
                        incident,
                        List.of(wrongCategory, missingEquipment, suitable)
                )
        );
    }

    @Test
    void excludesUnavailableAndAtCapacityTeams() {
        RescueIncident incident = incident("Bird", "");
        RescueTeam unavailable = team(
                "T-001", TeamStatus.UNAVAILABLE, 3, 0);
        unavailable.addSupportedAnimalCategory("Bird");

        RescueTeam atCapacity = team(
                "T-002", TeamStatus.AVAILABLE, 1, 1);
        atCapacity.addSupportedAnimalCategory("Bird");

        assertTrue(
                matcher.findSuitableTeams(
                        incident,
                        List.of(unavailable, atCapacity)
                ).isEmpty()
        );
    }

    @Test
    void ranksByLowestWorkloadRatioThenRemainingCapacityAndId() {
        RescueIncident incident = incident("Bird", "");
        RescueTeam higherLoad = team(
                "T-001", TeamStatus.ASSIGNED, 4, 2);
        higherLoad.addSupportedAnimalCategory("Bird");
        RescueTeam lowerLoad = team(
                "T-003", TeamStatus.AVAILABLE, 2, 0);
        lowerLoad.addSupportedAnimalCategory("Bird");
        RescueTeam equalLoadWithMoreCapacity = team(
                "T-002", TeamStatus.ASSIGNED, 4, 0);
        equalLoadWithMoreCapacity.addSupportedAnimalCategory("Bird");

        assertEquals(
                List.of(equalLoadWithMoreCapacity, lowerLoad, higherLoad),
                matcher.findSuitableTeams(
                        incident,
                        List.of(higherLoad, lowerLoad, equalLoadWithMoreCapacity)
                )
        );
    }

    @Test
    void returnsEmptyWhenNoTeamMatchesRequirements() {
        RescueIncident incident = incident("Bird", "water rescue");
        RescueTeam team = team("T-001", TeamStatus.AVAILABLE, 2, 0);
        team.addSupportedAnimalCategory("Bird");
        team.addRescueSkill("Climbing");

        List<RescueTeam> result =
                matcher.findSuitableTeams(incident, List.of(team));

        assertTrue(result.isEmpty());
        assertEquals(
                "No suitable rescue teams found.",
                matcher.formatMatchingTeams(result)
        );
    }

    @Test
    void matchesEquipmentUsageAsWellAsName() {
        RescueIncident incident = incident("Bird", "safe animal transport");
        RescueTeam team = team("T-001", TeamStatus.AVAILABLE, 2, 0);
        team.addSupportedAnimalCategory("Bird");
        team.addEquipment(
                new Equipment("E-001", "Carrier", "Safe animal transport")
        );

        assertEquals(
                List.of(team),
                matcher.matchTeamToIncident(incident, List.of(team))
        );
        assertTrue(matcher.viewMatchingTeamList(incident, List.of(team))
                .contains("Suitable rescue teams:"));
    }

    @Test
    void mandatoryRequirementsDoNotMatchInsideUnrelatedWords() {
        RescueIncident incident = incident(
                "Bird", "skill:art; equipment:net");

        RescueTeam falsePositive = team(
                "T-FALSE", TeamStatus.AVAILABLE, 2, 0);
        falsePositive.addSupportedAnimalCategory("Bird");
        falsePositive.addRescueSkill("Cartography");
        falsePositive.addEquipment(
                new Equipment("E-FALSE", "Internet kit", "Online connectivity")
        );

        RescueTeam suitable = team("T-VALID", TeamStatus.AVAILABLE, 2, 0);
        suitable.addSupportedAnimalCategory("Bird");
        suitable.addRescueSkill("Wildlife art");
        suitable.addEquipment(
                new Equipment("E-VALID", "Rescue Net", "Animal capture")
        );

        assertEquals(
                List.of(suitable),
                matcher.findSuitableTeams(incident, List.of(falsePositive, suitable))
        );
        assertThrows(
                main.exception.InvalidTeamException.class,
                () -> matcher.validateTeamForIncident(incident, falsePositive)
        );
    }

    @Test
    void rejectsNullOrInvalidInputs() {
        assertThrows(
                IllegalArgumentException.class,
                () -> matcher.findSuitableTeams(null, List.of())
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> matcher.findSuitableTeams(incident("Bird", ""), null)
        );
    }

    private static RescueIncident incident(
            String animalCategory,
            String requirements
    ) {
        return new RescueIncident(
                "I-" + animalCategory + requirements.hashCode(),
                new Bird("A-" + animalCategory, "Bird", 1, AnimalCondition.INJURED),
                "Colombo",
                1,
                false,
                requirements,
                "+94770000000",
                Priority.MEDIUM
        );
    }

    private static RescueTeam team(
            String id,
            TeamStatus status,
            int capacity,
            int workload
    ) {
        RescueTeam team = new RescueTeam(id, id + " team", status, capacity);
        team.setCurrentWorkload(workload);
        return team;
    }
}
