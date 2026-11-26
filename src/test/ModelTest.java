package test;

import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Equipment;
import main.model.IncidentStatus;
import main.model.Mammal;
import main.model.Priority;
import main.model.Reptile;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.RescueTeamMember;
import main.model.Role;
import main.model.TeamStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelTest {
    @Test
    void animalSubclassesSupportPolymorphism() {
        Animal bird = new Bird("A-001", "Hornbill", 2, AnimalCondition.INJURED);
        Animal mammal = new Mammal("A-002", "Monkey", 4, AnimalCondition.DISPLACED);
        Animal reptile = new Reptile("A-003", "Python", 6, AnimalCondition.TRAPPED);

        assertInstanceOf(Bird.class, bird);
        assertInstanceOf(Mammal.class, mammal);
        assertInstanceOf(Reptile.class, reptile);
        assertEquals("Bird", bird.getAnimalType());
        assertEquals("Mammal", mammal.getAnimalType());
        assertEquals("Reptile", reptile.getAnimalType());
        assertTrue(bird.validateAnimal());
    }

    @Test
    void animalRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new Bird("", "Hornbill", 2, AnimalCondition.INJURED));
        assertThrows(IllegalArgumentException.class,
                () -> new Mammal("A-002", "Monkey", -1, AnimalCondition.DISPLACED));
        assertThrows(IllegalArgumentException.class,
                () -> new Reptile("A-003", "Python", 3, null));
    }

    @Test
    void animalConditionConversionsSupportDisplayAndCodeNames() {
        Animal bird = new Bird("A-001", "Hornbill", 2, AnimalCondition.INJURED);

        bird.updateCondition("trapped");
        assertEquals(AnimalCondition.TRAPPED, bird.getCondition());
        bird.updateCondition("abandoned");
        assertEquals(AnimalCondition.ABANDONED, bird.getCondition());
        assertEquals(AnimalCondition.DISPLACED,
                AnimalCondition.fromString("Displaced"));
        assertThrows(IllegalArgumentException.class,
                () -> bird.updateCondition("sick"));
    }

    @Test
    void enumConversionsAcceptNamesAndDisplayNames() {
        assertEquals(Priority.CRITICAL, Priority.fromString("critical"));
        assertEquals(Priority.HIGH, Priority.fromString("High"));
        assertEquals(IncidentStatus.IN_PROGRESS,
                IncidentStatus.fromString("in-progress"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT,
                IncidentStatus.fromString("Pending Assignment"));
        assertEquals(TeamStatus.UNAVAILABLE,
                TeamStatus.fromString("unavailable"));
        assertEquals(Role.RESCUE_TEAM_MEMBER,
                Role.fromString("Rescue Team Member"));
        assertThrows(IllegalArgumentException.class,
                () -> Priority.fromString("urgent"));
    }

    @Test
    void rescueIncidentStoresAnimalAndValidatesRequiredFields() {
        Animal bird = new Bird("A-001", "Hornbill", 2, AnimalCondition.INJURED);
        RescueIncident incident = new RescueIncident(
                "I-001", bird, "Colombo 07 rooftop", 1, true,
                "Climbing equipment", "+94123456789", Priority.CRITICAL);

        assertTrue(incident.validateIncident());
        assertEquals("I-001", incident.getIncidentId());
        assertEquals(AnimalCondition.INJURED, incident.getAnimalCondition());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(Priority.CRITICAL, incident.getPriority());

        incident.setAnimalCondition(AnimalCondition.TRAPPED);
        assertEquals(AnimalCondition.TRAPPED, incident.getAnimalCondition());
        assertThrows(IllegalArgumentException.class,
                () -> incident.setAnimalCount(0));
        assertThrows(IllegalArgumentException.class,
                () -> incident.setLocation(" "));
    }

    @Test
    void rescueIncidentAssignmentAndStatusRulesWork() {
        Animal bird = new Bird("A-001", "Hornbill", 2, AnimalCondition.INJURED);
        RescueIncident incident = new RescueIncident(
                "I-002", bird, "Galle Road", 2, true, "Carrier",
                "+94770000000", Priority.HIGH);
        RescueTeam team = new RescueTeam("T-001", "Colombo Team", 2);

        assertThrows(IllegalStateException.class,
                () -> incident.updateStatus(IncidentStatus.COMPLETED));
        assertThrows(IllegalStateException.class,
                () -> incident.updateStatus(IncidentStatus.IN_PROGRESS));

        incident.assignTeam(team);
        assertEquals(team, incident.getAssignedTeam());
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());

        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        incident.updateStatus(IncidentStatus.COMPLETED);
        assertEquals(IncidentStatus.COMPLETED, incident.getStatus());
    }

    @Test
    void rescueTeamTracksMembersCategoriesSkillsEquipmentAndWorkload() {
        RescueTeamMember member = new RescueTeamMember(
                "M-001", "Nimal", "Team Leader", "+94771111111");
        Equipment carrier = new Equipment(
                "E-001", "Animal Carrier", "Safe transport", 2);
        RescueTeam team = new RescueTeam(
                "T-001", "Colombo Rescue Team", 2);

        assertTrue(team.addTeamMember(member));
        assertTrue(team.addSupportedAnimalCategory("Bird"));
        assertTrue(team.addRescueSkill("High-rise rescue"));
        assertTrue(team.addEquipment(carrier));

        assertTrue(team.validateTeam());
        assertTrue(team.supportsAnimalCategory("bird"));
        assertTrue(team.hasRescueSkill("high-rise rescue"));
        assertTrue(team.hasEquipment("Animal Carrier"));
        assertTrue(team.assignIncident());
        assertEquals(1, team.getCurrentWorkload());
        assertEquals(TeamStatus.ASSIGNED, team.getTeamStatus());
        assertTrue(team.assignIncident());
        assertFalse(team.assignIncident());
        assertTrue(team.completeIncident());
        assertEquals(TeamStatus.ASSIGNED, team.getTeamStatus());
        assertTrue(team.completeIncident());
        assertEquals(TeamStatus.AVAILABLE, team.getTeamStatus());
        assertThrows(UnsupportedOperationException.class,
                () -> team.getTeamMembers().clear());
    }

    @Test
    void teamMemberAndEquipmentRejectInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeamMember("M-001", "", "Leader", "123"));
        assertThrows(IllegalArgumentException.class,
                () -> new Equipment("", "Carrier", "Transport", 1));
        assertThrows(IllegalArgumentException.class,
                () -> new Equipment("E-001", "Carrier", "Transport", -1));

        Equipment carrier = new Equipment(
                "E-001", "Animal Carrier", "Safe transport", 1);
        assertTrue(carrier.reserve());
        assertFalse(carrier.isAvailable());
        assertFalse(carrier.reserve());
        carrier.release();
        assertTrue(carrier.isAvailable());
    }

    @Test
    void teamRejectsInvalidCapacityAndWorkload() {
        RescueTeam team = new RescueTeam("T-001", "Colombo Team", 2);

        assertThrows(IllegalArgumentException.class,
                () -> team.setMaximumSimultaneousIncidents(0));
        assertThrows(IllegalArgumentException.class,
                () -> team.setCurrentWorkload(3));
        assertThrows(IllegalArgumentException.class,
                () -> team.setCurrentWorkload(-1));
    }
}
