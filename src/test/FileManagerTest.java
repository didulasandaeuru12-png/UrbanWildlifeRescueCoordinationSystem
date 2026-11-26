package test;

import main.exception.DuplicateIncidentException;
import main.exception.FileOperationException;
import main.exception.InvalidCsvDataException;
import main.model.AnimalCondition;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.Bird;
import main.model.Equipment;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.TeamStatus;
import main.io.FileManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileManagerTest {
    private static final String INCIDENT_HEADER =
            "incidentId,animalId,animalType,species,animalAge,animalCondition,"
                    + "location,animalCount,immediateDanger,specialRequirements,"
                    + "reporterContact,priority,status,assignedTeamId";
    private static final String TEAM_HEADER =
            "teamId,teamName,supportedAnimalCategories,rescueSkills,equipment,"
                    + "maxSimultaneousIncidents,currentWorkload,status,members";

    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsValidTeamAndIncidentRecords() throws IOException {
        Path teamsCsv = temporaryDirectory.resolve("teams.csv");
        Files.write(
                teamsCsv,
                List.of(
                        TEAM_HEADER,
                        "T-001,City Rescue Team,Bird;Mammal,climbing;"
                                + "animal handling,"
                                + "\"E-001|Animal Carrier|Safe transport|2\","
                                + "3,0,Available,"
                                + "\"M-001|Nimal|Team Leader|+94770000000\""
                )
        );

        FileManager fileManager = new FileManager(temporaryDirectory);
        List<RescueTeam> teams = fileManager.loadTeams(teamsCsv);

        assertEquals(1, teams.size());
        RescueTeam team = teams.get(0);
        assertEquals("T-001", team.getTeamId());
        assertTrue(team.supportsAnimalCategory("bird"));
        assertTrue(team.hasRescueSkill("climbing"));
        assertEquals(1, team.getTeamMembers().size());
        assertEquals(1, team.getAvailableEquipment().size());

        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");
        Files.write(
                incidentsCsv,
                List.of(
                        INCIDENT_HEADER,
                        "I-001,A-001,Bird,Hornbill,2,Injured,"
                                + "\"Colombo, 07\",1,true,"
                                + "\"climbing; Animal Carrier\",+94771234567,"
                                + "Critical,Assigned,T-001"
                )
        );

        List<RescueIncident> incidents =
                fileManager.loadIncidents(incidentsCsv);
        assertEquals(1, incidents.size());
        RescueIncident incident = incidents.get(0);
        assertEquals("I-001", incident.getIncidentId());
        assertEquals("Colombo, 07", incident.getLocation());
        assertEquals(AnimalCondition.INJURED, incident.getAnimalCondition());
        assertEquals(Priority.CRITICAL, incident.getPriority());
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
        assertEquals(team, incident.getAssignedTeam());
    }

    @Test
    void loadsUnassignedIncidentAndAnimalSubtypes() throws IOException {
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");
        Files.write(
                incidentsCsv,
                List.of(
                        INCIDENT_HEADER,
                        "I-002,A-002,Reptile,Python,3,Trapped,Park,1,false,"
                                + ",+94771234567,High,Pending Assignment,"
                )
        );

        RescueIncident incident =
                new FileManager().loadIncidents(incidentsCsv).get(0);

        assertEquals("Reptile", incident.getAnimal().getAnimalType());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
    }

    @Test
    void rejectsIncorrectHeadersAndMalformedColumnCounts() throws IOException {
        Path badHeader = temporaryDirectory.resolve("bad-header.csv");
        Files.write(badHeader, List.of("id,location", "I-001,Colombo"));
        assertThrows(
                InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(badHeader)
        );

        Path badColumns = temporaryDirectory.resolve("bad-columns.csv");
        Files.write(badColumns, List.of(INCIDENT_HEADER, "I-001,Bird"));
        assertThrows(
                InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(badColumns)
        );
    }

    @Test
    void rejectsInvalidValuesAndDuplicateIncidentIds() throws IOException {
        Path invalidRecord = temporaryDirectory.resolve("invalid.csv");
        Files.write(
                invalidRecord,
                List.of(
                        INCIDENT_HEADER,
                        "I-001,A-001,Dragon,Dragon,1,Injured,Colombo,1,false,"
                                + ",+94771234567,High,Pending Assignment,"
                )
        );
        assertThrows(
                InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(invalidRecord)
        );

        Path duplicateRecords = temporaryDirectory.resolve("duplicates.csv");
        String row = "I-001,A-001,Bird,Hornbill,2,Injured,Colombo,1,false,"
                + ",+94771234567,High,Pending Assignment,";
        Files.write(duplicateRecords, List.of(INCIDENT_HEADER, row, row));
        assertThrows(
                DuplicateIncidentException.class,
                () -> new FileManager().loadIncidents(duplicateRecords)
        );
    }

    @Test
    void rejectsMalformedTeamDataAndDuplicateTeamIds() throws IOException {
        Path teamsCsv = temporaryDirectory.resolve("teams-invalid.csv");
        String row = "T-001,Team,Bird,climbing,,2,0,Available,";
        Files.write(teamsCsv, List.of(TEAM_HEADER, row, row));
        assertThrows(
                InvalidCsvDataException.class,
                () -> new FileManager().loadTeams(teamsCsv)
        );
    }

    @Test
    void reportsMissingAndEmptyFiles() throws IOException {
        FileManager fileManager = new FileManager(temporaryDirectory);

        assertThrows(
                FileOperationException.class,
                () -> fileManager.loadIncidents(
                        temporaryDirectory.resolve("missing.csv"))
        );

        Path emptyCsv = temporaryDirectory.resolve("empty.csv");
        Files.write(emptyCsv, new byte[0]);
        assertThrows(
                InvalidCsvDataException.class,
                () -> fileManager.loadTeams(emptyCsv)
        );
    }

    @Test
    void savesNewIncidentsWithoutOverwritingExistingRecords() throws IOException {
        FileManager fileManager = new FileManager(temporaryDirectory);
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");

        RescueIncident first = createIncident("I-SAVE-1", "Colombo, 07");
        RescueIncident second = createIncident("I-SAVE-2", "Galle");
        fileManager.saveIncident(incidentsCsv, first);
        fileManager.saveIncident(incidentsCsv, second);

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        List<RescueIncident> loaded =
                restartedFileManager.loadIncidents(incidentsCsv);

        assertEquals(2, loaded.size());
        assertEquals("Colombo, 07", loaded.get(0).getLocation());
        assertEquals(first, loaded.get(0));
        assertEquals(second, loaded.get(1));
        assertThrows(
                DuplicateIncidentException.class,
                () -> fileManager.saveIncident(incidentsCsv, first)
        );
        assertEquals(2, restartedFileManager.loadIncidents(incidentsCsv).size());
    }

    @Test
    void persistsAssignmentAndStatusAcrossFileManagerRestart() throws IOException {
        Path teamsCsv = temporaryDirectory.resolve("teams.csv");
        Files.write(
                teamsCsv,
                List.of(TEAM_HEADER,
                        "T-001,Rescue Team,Bird,climbing,,2,0,Available,")
        );
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");

        FileManager fileManager = new FileManager(temporaryDirectory);
        RescueTeam team = fileManager.loadTeams(teamsCsv).get(0);
        RescueIncident incident = createIncident("I-PERSIST", "Colombo");
        fileManager.saveIncident(incidentsCsv, incident);

        incident.assignTeam(team);
        fileManager.saveTeamAssignment(incidentsCsv, incident);
        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        fileManager.saveIncidentStatus(incidentsCsv, incident);

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        List<RescueTeam> reloadedTeams =
                restartedFileManager.loadTeams(teamsCsv);
        RescueIncident reloadedIncident =
                restartedFileManager.loadIncidents(incidentsCsv).get(0);

        assertEquals(IncidentStatus.IN_PROGRESS, reloadedIncident.getStatus());
        assertEquals("T-001", reloadedIncident.getAssignedTeam().getTeamId());
        assertEquals(reloadedTeams.get(0), reloadedIncident.getAssignedTeam());
    }

    @Test
    void savesAndUpdatesTeamsWithoutLosingTheirCapabilities() throws IOException {
        FileManager fileManager = new FileManager(temporaryDirectory);
        RescueTeam team = new RescueTeam("T-TEAM-SAVE", "Bird Rescue", 2);
        team.addSupportedAnimalCategory("Bird");
        team.addRescueSkill("Climbing");
        team.addEquipment(new Equipment(
                "E-TEAM-SAVE",
                "Animal Carrier",
                "Safe animal transport",
                2
        ));
        team.addTeamMember(new main.model.RescueTeamMember(
                "M-TEAM-SAVE",
                "Alex",
                "Rescuer",
                "+94770000000"
        ));

        fileManager.saveTeam(team);
        team.assignIncident();
        fileManager.updateTeam(team);

        RescueTeam reloaded = new FileManager(temporaryDirectory)
                .loadTeams().get(0);
        assertEquals(1, reloaded.getCurrentWorkload());
        assertEquals(main.model.TeamStatus.ASSIGNED, reloaded.getTeamStatus());
        assertTrue(reloaded.supportsAnimalCategory("bird"));
        assertTrue(reloaded.hasRescueSkill("climbing"));
        assertTrue(reloaded.hasEquipment("Animal Carrier"));
        assertEquals(1, reloaded.getTeamMembers().size());

        assertThrows(
                main.exception.InvalidTeamException.class,
                () -> fileManager.saveTeam(team)
        );
    }

    @Test
    void rejectsUpdateForUnknownIncidentAndAssignmentWithoutTeam() throws IOException {
        FileManager fileManager = new FileManager(temporaryDirectory);
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");
        RescueIncident incident = createIncident("I-UNKNOWN", "Colombo");

        assertThrows(
                InvalidCsvDataException.class,
                () -> fileManager.updateIncident(incidentsCsv, incident)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> fileManager.saveTeamAssignment(incident)
        );
    }

    @Test
    void reportsWriteFailures() throws IOException {
        Path blockingFile = temporaryDirectory.resolve("not-a-directory");
        Files.writeString(blockingFile, "block");
        FileManager fileManager = new FileManager(temporaryDirectory);

        assertThrows(
                FileOperationException.class,
                () -> fileManager.saveIncident(
                        blockingFile.resolve("incidents.csv"),
                        createIncident("I-WRITE-FAIL", "Colombo")
                )
        );
    }

    private RescueIncident createIncident(String id, String location) {
        return new RescueIncident(
                id,
                new Bird("A-" + id, "Hornbill", 2, AnimalCondition.INJURED),
                location,
                1,
                false,
                "Climbing equipment",
                "+94771234567",
                Priority.HIGH
        );
    }
}
