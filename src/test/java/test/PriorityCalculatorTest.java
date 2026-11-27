package test;

import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Priority;
import main.model.RescueIncident;
import main.service.PriorityCalculator;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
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

    @Test
    void defaultConditionDangerAndAnimalCountWeightsApplyAtBoundaries() {
        assertEquals(4, calculator.calculateScore(
                incident(AnimalCondition.INJURED, 1, false, "Unknown")));
        assertEquals(4, calculator.calculateScore(
                incident(AnimalCondition.TRAPPED, 1, false, "Unknown")));
        assertEquals(2, calculator.calculateScore(
                incident(AnimalCondition.DISPLACED, 1, false, "Unknown")));
        assertEquals(1, calculator.calculateScore(
                incident(AnimalCondition.ABANDONED, 1, false, "Unknown")));
        assertEquals(8, calculator.calculateScore(
                incident(AnimalCondition.INJURED, 1, true, "Unknown")));
        assertEquals(5, calculator.calculateScore(
                incident(AnimalCondition.INJURED, 2, false, "Unknown")));
        assertEquals(5, calculator.calculateScore(
                incident(AnimalCondition.INJURED, 4, false, "Unknown")));
        assertEquals(6, calculator.calculateScore(
                incident(AnimalCondition.INJURED, 5, false, "Unknown")));
    }

    @Test
    void classifiesScoresAtAndImmediatelyBelowEachDefaultThreshold() {
        Map<String, Integer> riskPoints = Map.of(
                "score-1", 0,
                "score-2", 1,
                "score-4", 3,
                "score-5", 4,
                "score-7", 6,
                "score-8", 7
        );
        PriorityCalculator configuredCalculator = new PriorityCalculator(
                PriorityCalculator.ScoringConfig.defaults()
                        .withLocationRiskPoints(riskPoints)
        );

        assertEquals(Priority.LOW, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-1")));
        assertEquals(Priority.MEDIUM, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-2")));
        assertEquals(Priority.MEDIUM, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-4")));
        assertEquals(Priority.HIGH, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-5")));
        assertEquals(Priority.HIGH, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-7")));
        assertEquals(Priority.CRITICAL, configuredCalculator.calculatePriority(
                incident(AnimalCondition.ABANDONED, 1, false, "score-8")));
    }

    @Test
    void locationRiskMatchingDoesNotDependOnDefaultLocale() {
        PriorityCalculator configuredCalculator = new PriorityCalculator(
                PriorityCalculator.ScoringConfig.defaults()
                        .withLocationRiskPoints(Map.of("istanbul", 3))
        );
        Locale originalLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals(7, configuredCalculator.calculateScore(
                    incident(AnimalCondition.INJURED, 1, false, "ISTANBUL")));
        } finally {
            Locale.setDefault(originalLocale);
        }
    }

    @Test
    void scoreOverflowSaturatesInsteadOfDowngradingPriority() {
        Map<AnimalCondition, Integer> conditionPoints = defaultConditionPoints();
        conditionPoints.put(AnimalCondition.INJURED, Integer.MAX_VALUE);
        PriorityCalculator configuredCalculator = new PriorityCalculator(
                new PriorityCalculator.ScoringConfig(
                        conditionPoints,
                        1,
                        0,
                        0,
                        Integer.MAX_VALUE,
                        Integer.MAX_VALUE - 1,
                        Integer.MAX_VALUE - 2,
                        Collections.emptyMap()
                )
        );
        RescueIncident incident = incident(
                AnimalCondition.INJURED, 1, true, "Unknown");

        assertEquals(Integer.MAX_VALUE, configuredCalculator.calculateScore(incident));
        assertEquals(Priority.CRITICAL,
                configuredCalculator.calculatePriority(incident));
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
