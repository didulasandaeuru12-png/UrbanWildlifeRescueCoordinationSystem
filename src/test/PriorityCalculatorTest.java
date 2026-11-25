package test;

import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Priority;
import main.model.RescueIncident;
import main.service.PriorityCalculator;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();

    @Test
    void criticalConditionAndImmediateDangerAreCritical() {
        RescueIncident incident = incident(
                AnimalCondition.INJURED, 1, true, "Unlisted location");

        assertEquals(8, calculator.calculateScore(incident));
        assertEquals(Priority.CRITICAL, calculator.calculatePriority(incident));
        assertEquals(Priority.CRITICAL, incident.getPriority());
    }

    @Test
    void animalCountCanIncreaseAnIncidentPriority() {
        RescueIncident singleAnimal = incident(
                AnimalCondition.DISPLACED, 1, false, "Unlisted location");
        RescueIncident groupOfAnimals = incident(
                AnimalCondition.INJURED, 5, false, "Unlisted location");

        assertEquals(Priority.MEDIUM, calculator.calculatePriority(singleAnimal));
        assertEquals(Priority.HIGH, calculator.calculatePriority(groupOfAnimals));
    }

    @Test
    void lowerConditionWithoutOtherRiskIsLow() {
        RescueIncident incident = incident(
                AnimalCondition.ABANDONED, 1, false, "Unlisted location");

        assertEquals(1, calculator.calculateScore(incident));
        assertEquals(Priority.LOW, calculator.calculatePriority(incident));
    }

    @Test
    void configuredLocationRiskContributesWithoutAssumingUnknownLocations() {
        Map<String, Integer> configuredRisk = new HashMap<>();
        configuredRisk.put("known flood zone", 3);

        PriorityCalculator configuredCalculator = new PriorityCalculator(
                PriorityCalculator.ScoringConfig.defaults()
                        .withLocationRiskPoints(configuredRisk)
        );
        RescueIncident configuredLocation = incident(
                AnimalCondition.INJURED, 1, false, "Known Flood Zone");
        RescueIncident unconfiguredLocation = incident(
                AnimalCondition.INJURED, 1, false, "Colombo");

        assertEquals(7, configuredCalculator.calculateScore(configuredLocation));
        assertEquals(4, configuredCalculator.calculateScore(unconfiguredLocation));
        assertEquals(
                Priority.HIGH,
                configuredCalculator.calculatePriority(configuredLocation)
        );
    }

    @Test
    void priorityThresholdsCanBeConfigured() {
        PriorityCalculator.ScoringConfig config =
                new PriorityCalculator.ScoringConfig(
                        defaultConditionPoints(),
                        4,
                        1,
                        2,
                        10,
                        6,
                        3,
                        Collections.emptyMap()
                );
        PriorityCalculator configuredCalculator = new PriorityCalculator(config);
        RescueIncident incident = incident(
                AnimalCondition.INJURED, 1, true, "Unknown");

        assertEquals(Priority.HIGH, configuredCalculator.calculatePriority(incident));
    }

    @Test
    void rejectsInvalidInputAndInvalidConfiguration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculatePriority(null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new PriorityCalculator.ScoringConfig(
                        defaultConditionPoints(),
                        4,
                        1,
                        2,
                        5,
                        8,
                        2,
                        Collections.emptyMap()
                )
        );
    }

    @Test
    void higherScoresNeverProduceLowerPriority() {
        RescueIncident lower = incident(
                AnimalCondition.DISPLACED, 1, false, "Unknown");
        RescueIncident higher = incident(
                AnimalCondition.INJURED, 1, true, "Unknown");

        assertTrue(calculator.calculateScore(higher) > calculator.calculateScore(lower));
        assertTrue(
                calculator.calculatePriority(higher).ordinal()
                        < calculator.calculatePriority(lower).ordinal()
        );
    }

    private static RescueIncident incident(
            AnimalCondition condition,
            int animalCount,
            boolean immediateDanger,
            String location
    ) {
        return new RescueIncident(
                "I-" + condition + "-" + animalCount + "-" + immediateDanger,
                new Bird("A-" + condition, "Bird", 1, condition),
                location,
                animalCount,
                immediateDanger,
                "",
                "+94770000000",
                Priority.LOW
        );
    }

    private static Map<AnimalCondition, Integer> defaultConditionPoints() {
        Map<AnimalCondition, Integer> points =
                new java.util.EnumMap<>(AnimalCondition.class);
        points.put(AnimalCondition.INJURED, 4);
        points.put(AnimalCondition.TRAPPED, 4);
        points.put(AnimalCondition.DISPLACED, 2);
        points.put(AnimalCondition.ABANDONED, 1);
        return points;
    }
}
