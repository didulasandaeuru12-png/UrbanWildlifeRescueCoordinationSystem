package test;

import main.exception.InvalidAnimalTypeException;
import main.exception.InvalidPriorityException;
import main.exception.MissingLocationException;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Priority;
import main.model.IncidentStatus;
import main.service.IncidentManager;
import main.service.IncidentValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IncidentValidatorTest {
    private final IncidentValidator validator = new IncidentValidator();

    @Test
    void acceptsValidIncidentReportFields() {
        Animal bird = new Bird(
                "A-001",
                "Hornbill",
                2,
                AnimalCondition.INJURED
        );

        validator.validateReport(
                bird,
                "Colombo 07 rooftop",
                2,
                true,
                "Climbing equipment",
                "+94 77 123 4567",
                Priority.CRITICAL
        );

        assertEquals(
                "Colombo 07 rooftop",
                validator.validateLocation("  Colombo 07 rooftop  ")
        );
        assertEquals(
                "+94 77 123 4567",
                validator.validateReporterContact(" +94 77 123 4567 ")
        );
    }

    @Test
    void rejectsMissingLocation() {
        MissingLocationException exception = assertThrows(
                MissingLocationException.class,
                () -> validator.validateLocation(" ")
        );
        assertEquals("Incident location is required.", exception.getMessage());

        assertThrows(
                MissingLocationException.class,
                () -> validator.validateLocation("A")
        );
    }

    @Test
    void rejectsInvalidAnimalType() {
        assertThrows(
                InvalidAnimalTypeException.class,
                () -> validator.validateAnimalType(null)
        );

        Animal unsupportedAnimal = new Animal(
                "A-X",
                "Unknown",
                1,
                AnimalCondition.INJURED
        ) {
            @Override
            public String getAnimalType() {
                return "Unknown";
            }
        };

        assertThrows(
                InvalidAnimalTypeException.class,
                () -> validator.validateAnimalType(unsupportedAnimal)
        );
    }

    @Test
    void rejectsInvalidAnimalConditionAndPriority() {
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateAnimalCondition(null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validatePriority(null)
        );
        assertThrows(
                InvalidPriorityException.class,
                () -> Priority.fromString("urgent")
        );
        assertThrows(
                main.exception.InvalidStatusException.class,
                () -> IncidentStatus.fromString("finished-ish")
        );
        assertThrows(
                main.exception.InvalidStatusException.class,
                () -> main.model.TeamStatus.fromString("busy")
        );
    }

    @Test
    void rejectsInvalidAnimalCountAndImmediateDanger() {
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateAnimalCount(0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateAnimalCount(10001)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateImmediateDanger(null)
        );
    }

    @Test
    void rejectsInvalidSpecialRequirementsAndReporterContact() {
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateSpecialRequirements("x".repeat(501))
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateReporterContact(" ")
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateReporterContact("call-me-now")
        );
    }

    @Test
    void incidentManagerDoesNotStoreInvalidReport() {
        IncidentManager manager = new IncidentManager();
        Bird bird = new Bird(
                "A-001",
                "Hornbill",
                2,
                AnimalCondition.INJURED
        );

        assertThrows(
                MissingLocationException.class,
                () -> manager.createIncident(
                        "I-001",
                        bird,
                        "",
                        1,
                        true,
                        "",
                        "+94771234567",
                        Priority.HIGH
                )
        );
        assertEquals(0, manager.getIncidentCount());
    }
}
