package test;

import main.exception.DuplicateIncidentException;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.service.IncidentManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentManagerTest {
    @Test
    void createsIncidentWithUniqueGeneratedId() {
        IncidentManager manager = new IncidentManager();

        RescueIncident first = manager.createIncident(
                createBird(),
                "Colombo 07",
                1,
                true,
                "Climbing equipment",
                "+94123456789",
                Priority.CRITICAL
        );
        RescueIncident second = manager.createIncident(
                createBird(),
                "Galle",
                2,
                false,
                "Animal carrier",
                "+94770000000",
                Priority.MEDIUM
        );

        assertEquals("INC-000001", first.getIncidentId());
        assertEquals("INC-000002", second.getIncidentId());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, first.getStatus());
        assertEquals(2, manager.getIncidentCount());
    }

    @Test
    void preventsDuplicateIncidentIds() {
        IncidentManager manager = new IncidentManager();

        manager.createIncident(
                "I-DUPLICATE",
                createBird(),
                "Colombo",
                1,
                true,
                "",
                "+94770000000",
                Priority.HIGH
        );

        DuplicateIncidentException exception = assertThrows(
                DuplicateIncidentException.class,
                () -> manager.createIncident(
                        "I-DUPLICATE",
                        createBird(),
                        "Kandy",
                        1,
                        false,
                        "",
                        "+94771111111",
                        Priority.LOW
                )
        );

        assertTrue(exception.getMessage().contains("I-DUPLICATE"));
        assertEquals(1, manager.getIncidentCount());
    }

    @Test
    void retrievesIncidentByIdAndRetrievesAllIncidents() {
        IncidentManager manager = new IncidentManager();
        RescueIncident incident = manager.createIncident(
                "I-001",
                createBird(),
                "Nugegoda",
                1,
                false,
                "",
                "+94770000000",
                Priority.LOW
        );

        Optional<RescueIncident> found = manager.findIncident("I-001");

        assertTrue(found.isPresent());
        assertEquals(incident, found.get());
        assertEquals(incident, manager.getIncident("I-001"));
        assertTrue(manager.findIncident("unknown").isEmpty());

        List<RescueIncident> incidents = manager.getAllIncidents();
        assertEquals(1, incidents.size());
        assertThrows(
                UnsupportedOperationException.class,
                () -> incidents.clear()
        );
    }

    @Test
    void sortsIncidentsByPriorityAndKeepsEqualPrioritiesInInsertionOrder() {
        IncidentManager manager = new IncidentManager();
        RescueIncident highFirst = createIncident(
                manager, "I-HIGH-1", Priority.HIGH);
        RescueIncident low = createIncident(
                manager, "I-LOW", Priority.LOW);
        RescueIncident critical = createIncident(
                manager, "I-CRITICAL", Priority.CRITICAL);
        RescueIncident highSecond = createIncident(
                manager, "I-HIGH-2", Priority.HIGH);
        RescueIncident medium = createIncident(
                manager, "I-MEDIUM", Priority.MEDIUM);

        List<RescueIncident> sorted = manager.getIncidentsByPriority();

        assertEquals(
                List.of(critical, highFirst, highSecond, medium, low),
                sorted
        );
        assertThrows(
                UnsupportedOperationException.class,
                () -> sorted.clear()
        );
    }

    @Test
    void sortedIncidentViewReflectsPriorityUpdates() {
        IncidentManager manager = new IncidentManager();
        RescueIncident incident = createIncident(
                manager, "I-CHANGE", Priority.LOW);
        RescueIncident otherIncident = createIncident(
                manager, "I-OTHER", Priority.MEDIUM);

        manager.updateIncident(
                incident.getIncidentId(),
                "Updated location",
                1,
                false,
                "",
                "+94770000000",
                Priority.CRITICAL
        );

        assertEquals(
                List.of(incident, otherIncident),
                manager.getIncidentsByPriority()
        );
    }

    @Test
    void validatesIncidentCreation() {
        IncidentManager manager = new IncidentManager();

        assertThrows(
                IllegalArgumentException.class,
                () -> manager.createIncident(
                        "I-EMPTY",
                        createBird(),
                        " ",
                        1,
                        false,
                        "",
                        "+94770000000",
                        Priority.MEDIUM
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> manager.createIncident(
                        "I-COUNT",
                        createBird(),
                        "Colombo",
                        0,
                        false,
                        "",
                        "+94770000000",
                        Priority.MEDIUM
                )
        );
        assertEquals(0, manager.getIncidentCount());
    }

    @Test
    void updatesIncidentDetailsAndStatus() {
        IncidentManager manager = new IncidentManager();
        RescueIncident incident = manager.createIncident(
                "I-UPDATE",
                createBird(),
                "Colombo",
                1,
                false,
                "",
                "+94770000000",
                Priority.MEDIUM
        );

        RescueIncident updated = manager.updateIncident(
                "I-UPDATE",
                "Colombo Fort",
                3,
                true,
                "Bird cage",
                "+94771111111",
                Priority.CRITICAL
        );

        assertEquals("Colombo Fort", updated.getLocation());
        assertEquals(3, updated.getAnimalCount());
        assertTrue(updated.hasImmediateDanger());
        assertEquals("Bird cage", updated.getSpecialRequirements());
        assertEquals(Priority.CRITICAL, updated.getPriority());

        RescueTeam team = new RescueTeam("T-001", "Colombo Team", 2);
        RescueIncident assigned = manager.assignTeam("I-UPDATE", team);
        assertEquals(IncidentStatus.ASSIGNED, assigned.getStatus());
        assertEquals(team, assigned.getAssignedTeam());

        RescueIncident inProgress = manager.updateIncidentStatus(
                "I-UPDATE",
                IncidentStatus.IN_PROGRESS
        );
        assertEquals(IncidentStatus.IN_PROGRESS, inProgress.getStatus());

        RescueIncident completed = manager.updateIncidentStatus(
                "I-UPDATE",
                IncidentStatus.COMPLETED
        );
        assertEquals(IncidentStatus.COMPLETED, completed.getStatus());
    }

    @Test
    void updatesAnimalConditionAndSupportsRemoval() {
        IncidentManager manager = new IncidentManager();
        manager.createIncident(
                "I-CONDITION",
                createBird(),
                "Kandy",
                1,
                false,
                "",
                "+94770000000",
                Priority.LOW
        );

        RescueIncident updated = manager.updateAnimalCondition(
                "I-CONDITION",
                AnimalCondition.TRAPPED
        );

        assertEquals(AnimalCondition.TRAPPED, updated.getAnimalCondition());
        assertTrue(manager.removeIncident("I-CONDITION"));
        assertFalse(manager.removeIncident("I-CONDITION"));
        assertEquals(0, manager.getIncidentCount());
    }

    @Test
    void rejectsMissingIncidentAndUnavailableTeamAssignment() {
        IncidentManager manager = new IncidentManager();

        assertThrows(
                IllegalArgumentException.class,
                () -> manager.getIncident("missing")
        );

        RescueIncident incident = manager.createIncident(
                "I-TEAM",
                createBird(),
                "Jaffna",
                1,
                true,
                "",
                "+94770000000",
                Priority.HIGH
        );
        RescueTeam unavailableTeam = new RescueTeam(
                "T-UNAVAILABLE",
                "Unavailable Team",
                main.model.TeamStatus.UNAVAILABLE,
                1
        );

        assertThrows(
                IllegalStateException.class,
                () -> manager.assignTeam("I-TEAM", unavailableTeam)
        );
        assertEquals(
                IncidentStatus.PENDING_ASSIGNMENT,
                incident.getStatus()
        );
    }

    private Animal createBird() {
        return new Bird(
                "A-" + System.nanoTime(),
                "Hornbill",
                2,
                AnimalCondition.INJURED
        );
    }

    private RescueIncident createIncident(
            IncidentManager manager,
            String incidentId,
            Priority priority
    ) {
        return manager.createIncident(
                incidentId,
                createBird(),
                "Colombo",
                1,
                false,
                "",
                "+94770000000",
                priority
        );
    }
}
