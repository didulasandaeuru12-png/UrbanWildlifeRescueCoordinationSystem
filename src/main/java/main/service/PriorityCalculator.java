package main.service;

import main.util.AppLogger;

import main.model.AnimalCondition;
import main.model.Priority;
import main.model.RescueIncident;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class PriorityCalculator {
    private final ScoringConfig config;

    public PriorityCalculator() {
        this(ScoringConfig.defaults());
    }

    public PriorityCalculator(ScoringConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Scoring configuration cannot be null.");
        }
        this.config = config;
    }

    public Priority calculatePriority(RescueIncident incident) {
        if (incident == null) {
            IllegalArgumentException exception =
                    new IllegalArgumentException("Incident cannot be null.");
            AppLogger.error("PRIORITY_CALCULATION_FAILED",
                    "Incident: <unknown>", exception);
            throw exception;
        }
        synchronized (incident) {
            try {
                int score = calculateScore(incident);
                Priority priority = config.priorityForScore(score);
                incident.setPriority(priority);
                AppLogger.info("PRIORITY_CALCULATED", "Incident: "
                        + incident.getIncidentId() + " | Priority: " + priority
                        + " | Score: " + score);
                return priority;
            } catch (RuntimeException exception) {
                AppLogger.error("PRIORITY_CALCULATION_FAILED",
                        "Incident: " + incident.getIncidentId(), exception);
                throw exception;
            }
        }
    }

    public int calculateScore(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }
        synchronized (incident) {
            if (!incident.validateIncident()) {
                throw new IllegalArgumentException(
                        "Cannot calculate priority for an incomplete or invalid incident."
                );
            }

            int score = config.conditionPoints.get(incident.getAnimalCondition());
            if (incident.hasImmediateDanger()) {
                score = addWithoutOverflow(score, config.immediateDangerPoints);
            }
            if (incident.getAnimalCount() >= 5) {
                score = addWithoutOverflow(score, config.fiveOrMoreAnimalPoints);
            } else if (incident.getAnimalCount() >= 2) {
                score = addWithoutOverflow(score, config.twoToFourAnimalPoints);
            }

            Integer configuredLocationPoints =
                    config.locationRiskPoints.get(
                            normalizeLocation(incident.getLocation()));
            if (configuredLocationPoints != null) {
                score = addWithoutOverflow(score, configuredLocationPoints);
            }
            return score;
        }
    }

    private static int addWithoutOverflow(int score, int additionalPoints) {
        if (score > Integer.MAX_VALUE - additionalPoints) {
            return Integer.MAX_VALUE;
        }
        return score + additionalPoints;
    }

    private static String normalizeLocation(String location) {
        return location.trim().toLowerCase(Locale.ROOT);
    }

    public static final class ScoringConfig {
        private final Map<AnimalCondition, Integer> conditionPoints;
        private final int immediateDangerPoints;
        private final int twoToFourAnimalPoints;
        private final int fiveOrMoreAnimalPoints;
        private final int criticalThreshold;
        private final int highThreshold;
        private final int mediumThreshold;
        private final Map<String, Integer> locationRiskPoints;

        public ScoringConfig(
                Map<AnimalCondition, Integer> conditionPoints,
                int immediateDangerPoints,
                int twoToFourAnimalPoints,
                int fiveOrMoreAnimalPoints,
                int criticalThreshold,
                int highThreshold,
                int mediumThreshold,
                Map<String, Integer> locationRiskPoints
        ) {
            this.conditionPoints = copyConditionPoints(conditionPoints);
            this.immediateDangerPoints = validateNonNegative(
                    immediateDangerPoints, "Immediate danger points");
            this.twoToFourAnimalPoints = validateNonNegative(
                    twoToFourAnimalPoints, "Two-to-four animals points");
            this.fiveOrMoreAnimalPoints = validateNonNegative(
                    fiveOrMoreAnimalPoints, "Five-or-more animals points");
            if (criticalThreshold <= highThreshold
                    || highThreshold <= mediumThreshold
                    || mediumThreshold < 0) {
                throw new IllegalArgumentException(
                        "Priority thresholds must satisfy critical > high > medium >= 0."
                );
            }
            this.criticalThreshold = criticalThreshold;
            this.highThreshold = highThreshold;
            this.mediumThreshold = mediumThreshold;
            this.locationRiskPoints = copyLocationPoints(locationRiskPoints);
        }

        public static ScoringConfig defaults() {
            Map<AnimalCondition, Integer> conditionPoints =
                    new EnumMap<>(AnimalCondition.class);
            conditionPoints.put(AnimalCondition.INJURED, 4);
            conditionPoints.put(AnimalCondition.TRAPPED, 4);
            conditionPoints.put(AnimalCondition.DISPLACED, 2);
            conditionPoints.put(AnimalCondition.ABANDONED, 1);

            return new ScoringConfig(
                    conditionPoints,
                    4,
                    1,
                    2,
                    8,
                    5,
                    2,
                    Collections.emptyMap()
            );
        }

        public ScoringConfig withLocationRiskPoints(
                Map<String, Integer> configuredLocationRiskPoints
        ) {
            return new ScoringConfig(
                    conditionPoints,
                    immediateDangerPoints,
                    twoToFourAnimalPoints,
                    fiveOrMoreAnimalPoints,
                    criticalThreshold,
                    highThreshold,
                    mediumThreshold,
                    configuredLocationRiskPoints
            );
        }

        private Priority priorityForScore(int score) {
            if (score >= criticalThreshold) {
                return Priority.CRITICAL;
            }
            if (score >= highThreshold) {
                return Priority.HIGH;
            }
            if (score >= mediumThreshold) {
                return Priority.MEDIUM;
            }
            return Priority.LOW;
        }

        private static Map<AnimalCondition, Integer> copyConditionPoints(
                Map<AnimalCondition, Integer> points
        ) {
            if (points == null) {
                throw new IllegalArgumentException(
                        "Animal condition points cannot be null.");
            }
            EnumMap<AnimalCondition, Integer> copy =
                    new EnumMap<>(AnimalCondition.class);
            for (AnimalCondition condition : AnimalCondition.values()) {
                Integer value = points.get(condition);
                if (value == null || value < 0) {
                    throw new IllegalArgumentException(
                            "A non-negative score is required for " + condition + "."
                    );
                }
                copy.put(condition, value);
            }
            return Collections.unmodifiableMap(copy);
        }

        private static Map<String, Integer> copyLocationPoints(
                Map<String, Integer> points
        ) {
            if (points == null) {
                throw new IllegalArgumentException(
                        "Location risk points cannot be null.");
            }
            Map<String, Integer> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> entry : points.entrySet()) {
                String location = entry.getKey();
                Integer score = entry.getValue();
                if (location == null || location.trim().isEmpty()) {
                    throw new IllegalArgumentException(
                            "Configured risk locations cannot be empty.");
                }
                if (score == null || score < 0) {
                    throw new IllegalArgumentException(
                            "Location risk points must be non-negative.");
                }
                copy.put(normalizeLocation(location), score);
            }
            return Collections.unmodifiableMap(copy);
        }

        private static int validateNonNegative(int value, String name) {
            if (value < 0) {
                throw new IllegalArgumentException(name + " cannot be negative.");
            }
            return value;
        }
    }
}
