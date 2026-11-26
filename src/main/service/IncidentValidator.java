package main.service;

import main.exception.InvalidAnimalTypeException;
import main.exception.InvalidPriorityException;
import main.exception.MissingLocationException;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Mammal;
import main.model.Priority;
import main.model.Reptile;

public class IncidentValidator {
    private static final int MAX_SPECIAL_REQUIREMENTS_LENGTH = 500;
    private static final int MAX_ANIMALS_PER_INCIDENT = 10000;

    public void validateAnimalType(Animal animal) {
        if (animal == null) {
            throw new InvalidAnimalTypeException(
                    "Animal type is required."
            );
        }
        if (!(animal instanceof Bird)
                && !(animal instanceof Reptile)
                && !(animal instanceof Mammal)) {
            throw new InvalidAnimalTypeException(
                    "Unsupported animal type: " + animal.getClass().getSimpleName()
                            + ". Use Bird, Reptile or Mammal."
            );
        }
        if (!animal.validateAnimal()) {
            throw new InvalidAnimalTypeException(
                    "Animal information is incomplete or invalid."
            );
        }
    }

    public AnimalCondition validateAnimalCondition(AnimalCondition condition) {
        if (condition == null) {
            throw new IllegalArgumentException(
                    "Animal condition is required."
            );
        }
        return condition;
    }

    public String validateLocation(String location) {
        if (location == null || location.trim().isEmpty()) {
            throw new MissingLocationException(
                    "Incident location is required."
            );
        }
        String normalized = location.trim();
        if (normalized.length() < 3) {
            throw new MissingLocationException(
                    "Incident location must contain at least 3 characters."
            );
        }
        if (normalized.length() > 255) {
            throw new MissingLocationException(
                    "Incident location must not exceed 255 characters."
            );
        }
        return normalized;
    }

    public int validateAnimalCount(int animalCount) {
        if (animalCount <= 0) {
            throw new IllegalArgumentException(
                    "Number of animals must be at least 1."
            );
        }
        if (animalCount > MAX_ANIMALS_PER_INCIDENT) {
            throw new IllegalArgumentException(
                    "Number of animals must not exceed "
                            + MAX_ANIMALS_PER_INCIDENT + "."
            );
        }
        return animalCount;
    }

    public boolean validateImmediateDanger(Boolean immediateDanger) {
        if (immediateDanger == null) {
            throw new IllegalArgumentException(
                    "Immediate danger must be answered with Yes or No."
            );
        }
        return immediateDanger;
    }

    public String validateSpecialRequirements(String specialRequirements) {
        if (specialRequirements == null) {
            return "";
        }
        String normalized = specialRequirements.trim();
        if (normalized.length() > MAX_SPECIAL_REQUIREMENTS_LENGTH) {
            throw new IllegalArgumentException(
                    "Special requirements must not exceed "
                            + MAX_SPECIAL_REQUIREMENTS_LENGTH + " characters."
            );
        }
        return normalized;
    }

    public String validateReporterContact(String reporterContact) {
        if (reporterContact == null || reporterContact.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Reporter contact details are required."
            );
        }

        String normalized = reporterContact.trim();
        String digits = normalized.replaceAll("[^0-9]", "");

        if (normalized.matches("^[+]?[0-9][0-9\\s-]{6,18}[0-9]$")
                && digits.length() >= 7
                && digits.length() <= 15) {
            return normalized;
        }

        throw new IllegalArgumentException(
                "Reporter contact details must contain 7 to 15 digits "
                        + "and may include a leading + sign, spaces or hyphens."
        );
    }

    public void validatePriority(Priority priority) {
        if (priority == null) {
            throw new InvalidPriorityException(
                    "Incident priority is required."
            );
        }
    }

    public void validateReport(
            Animal animal,
            String location,
            int animalCount,
            Boolean immediateDanger,
            String specialRequirements,
            String reporterContact,
            Priority priority
    ) {
        validateAnimalType(animal);
        validateAnimalCondition(animal.getCondition());
        validateLocation(location);
        validateAnimalCount(animalCount);
        validateImmediateDanger(immediateDanger);
        validateSpecialRequirements(specialRequirements);
        validateReporterContact(reporterContact);
        validatePriority(priority);
    }
}
