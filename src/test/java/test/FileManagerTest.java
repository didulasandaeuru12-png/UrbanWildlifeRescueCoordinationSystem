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
import main.model.Role;
import main.model.TeamStatus;
import main.io.FileManager;
import main.service.IncidentManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
                                + "3,1,Assigned,"
                                + "\"M-001|Nimal|Team Leader|0770000000\""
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
                                + "\"climbing; Animal Carrier\",0771234567,"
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
                                + ",0771234567,High,Pending Assignment,"
                )
        );

        RescueIncident incident =
                new FileManager().loadIncidents(incidentsCsv).get(0);

        assertEquals("Reptile", incident.getAnimal().getAnimalType());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
    }

    @Test
    void loadsCsvAndEnumValuesIndependentlyOfDefaultLocale() throws IOException {
        Path teamsCsv = temporaryDirectory.resolve("teams.csv");
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");
        Files.write(
                teamsCsv,
                List.of(
                        TEAM_HEADER,
                        "T-TR,Rescue Team,Bird,,,2,1,Assigned,"
                )
        );
        Files.write(
                incidentsCsv,
                List.of(
                        INCIDENT_HEADER,
                        "I-TR,A-TR,Bird,Hornbill,2,Injured,Colombo,1,true,,"
                                + "0771234567,Critical,In Progress,T-TR"
                )
        );

        Locale originalLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            FileManager fileManager = new FileManager(temporaryDirectory);
            RescueTeam team = fileManager.loadTeams(teamsCsv).get(0);
            RescueIncident incident =
                    fileManager.loadIncidents(incidentsCsv).get(0);

            assertEquals(TeamStatus.ASSIGNED, team.getTeamStatus());
            assertEquals("Bird", incident.getAnimal().getAnimalType());
            assertEquals(AnimalCondition.INJURED, incident.getAnimalCondition());
            assertEquals(Priority.CRITICAL, incident.getPriority());
            assertEquals(IncidentStatus.IN_PROGRESS, incident.getStatus());
            assertEquals(Role.ORGANIZATION_STAFF,
                    Role.fromString("Organization Staff"));
        } finally {
            Locale.setDefault(originalLocale);
        }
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
                                + ",0771234567,High,Pending Assignment,"
                )
        );
        assertThrows(
                InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(invalidRecord)
        );

        Path duplicateRecords = temporaryDirectory.resolve("duplicates.csv");
        String row = "I-001,A-001,Bird,Hornbill,2,Injured,Colombo,1,false,"
                + ",0771234567,High,Pending Assignment,";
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

        Path headerOnly = temporaryDirectory.resolve("header-only.csv");
        Files.writeString(headerOnly, TEAM_HEADER + "\n", java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(0, fileManager.loadTeams(headerOnly).size());
    }

    @Test
    void rejectsBlankRecordsInvalidTypesAndMalformedQuoting() throws IOException {
        Path blankRecord = temporaryDirectory.resolve("blank-record.csv");
        Files.writeString(blankRecord, INCIDENT_HEADER + "\n,,,,,,,,,,,,,\n");
        assertThrows(InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(blankRecord));

        Path invalidNumber = temporaryDirectory.resolve("invalid-number.csv");
        Files.writeString(invalidNumber, INCIDENT_HEADER + "\n"
                + "I-1,A-1,Bird,Hornbill,nope,Injured,Colombo,1,false,,"
                + "0771234567,High,Pending Assignment,\n");
        assertThrows(InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(invalidNumber));

        Path malformed = temporaryDirectory.resolve("malformed.csv");
        Files.writeString(malformed, INCIDENT_HEADER + "\n"
                + "I-1,A-1,Bird,\"unclosed,2,Injured,Colombo,1,false,,"
                + "0771234567,High,Pending Assignment,\n");
        assertThrows(InvalidCsvDataException.class,
                () -> new FileManager().loadIncidents(malformed));
    }

    @Test
    void readsUtf8AndSkipsBlankLinesWithoutLosingValidRecords() throws IOException {
        Path incidentsCsv = temporaryDirectory.resolve("utf8.csv");
        Files.writeString(incidentsCsv, "\uFEFF" + INCIDENT_HEADER + "\n\n"
                + "I-UTF,A-UTF,Bird,\"Hornbill é\",2,Injured,Colombo,1,false,,"
                + "0771234567,High,Pending Assignment,\n",
                java.nio.charset.StandardCharsets.UTF_8);

        List<RescueIncident> loaded = new FileManager().loadIncidents(incidentsCsv);
        assertEquals(1, loaded.size());
        assertEquals("Hornbill é", loaded.get(0).getAnimal().getSpecies());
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
    void concurrentFileManagersPreserveIncidentAndTeamCsvRecords()
            throws Exception {
        Path incidentsCsv = temporaryDirectory.resolve("concurrent-incidents.csv");
        Path teamsCsv = temporaryDirectory.resolve("concurrent-teams.csv");
        int recordCount = 24;
        Files.writeString(
                incidentsCsv,
                INCIDENT_HEADER + "\n",
                java.nio.charset.StandardCharsets.UTF_8
        );
        Files.writeString(
                teamsCsv,
                TEAM_HEADER + "\n",
                java.nio.charset.StandardCharsets.UTF_8
        );
        ExecutorService writers = Executors.newFixedThreadPool(9);
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);
        AtomicBoolean writesComplete = new AtomicBoolean();

        try {
            Future<?> reader = writers.submit(() -> {
                while (!writesComplete.get()) {
                    new FileManager(temporaryDirectory).loadIncidents(incidentsCsv);
                    new FileManager(temporaryDirectory).loadTeams(teamsCsv);
                    Thread.yield();
                }
                return null;
            });
            List<Future<?>> writes = new java.util.ArrayList<>();
            for (int index = 0; index < recordCount; index++) {
                final int record = index;
                writes.add(writers.submit(() -> {
                    ready.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "CSV writers did not start together.");
                    }

                    FileManager writer = new FileManager(temporaryDirectory);
                    writer.saveIncident(
                            incidentsCsv,
                            createIncident("I-CONCURRENT-" + record, "City " + record)
                    );
                    RescueTeam team = new RescueTeam(
                            "T-CONCURRENT-" + record,
                            "Team " + record,
                            2
                    );
                    team.addSupportedAnimalCategory("Bird");
                    writer.saveTeam(teamsCsv, team);
                    return null;
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> write : writes) {
                write.get(15, TimeUnit.SECONDS);
            }
            writesComplete.set(true);
            reader.get(5, TimeUnit.SECONDS);
        } finally {
            writesComplete.set(true);
            start.countDown();
            writers.shutdownNow();
            assertTrue(writers.awaitTermination(5, TimeUnit.SECONDS));
        }

        assertEquals(recordCount,
                new FileManager(temporaryDirectory)
                        .loadIncidents(incidentsCsv).size());
        assertEquals(recordCount,
                new FileManager(temporaryDirectory)
                        .loadTeams(teamsCsv).size());
        assertEquals(recordCount + 1, Files.readAllLines(incidentsCsv).size());
        assertEquals(recordCount + 1, Files.readAllLines(teamsCsv).size());
    }

    @Test
    void persistsAssignmentAndStatusAcrossFileManagerRestart() throws IOException {
        Path teamsCsv = temporaryDirectory.resolve("teams.csv");
        Files.write(
                teamsCsv,
                List.of(TEAM_HEADER,
                        "T-001,Rescue Team,Bird,climbing equipment,,2,0,Available,")
        );
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");

        FileManager fileManager = new FileManager(temporaryDirectory);
        RescueTeam team = fileManager.loadTeams(teamsCsv).get(0);
        RescueIncident incident = createIncident("I-PERSIST", "Colombo");
        IncidentManager manager = new IncidentManager();
        manager.addIncident(incident);
        fileManager.saveIncident(incidentsCsv, incident);

        RescueIncident assigned =
                manager.assignTeam(incident.getIncidentId(), team);
        fileManager.updateTeam(team);
        fileManager.saveTeamAssignment(assigned);
        RescueIncident inProgress = manager.updateIncidentStatus(
                incident.getIncidentId(),
                IncidentStatus.IN_PROGRESS
        );
        fileManager.saveIncidentStatus(inProgress);

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        List<RescueTeam> reloadedTeams =
                restartedFileManager.loadTeams(teamsCsv);
        RescueIncident reloadedIncident =
                restartedFileManager.loadIncidents(incidentsCsv).get(0);

        assertEquals(IncidentStatus.IN_PROGRESS, reloadedIncident.getStatus());
        assertEquals("T-001", reloadedIncident.getAssignedTeam().getTeamId());
        assertEquals(reloadedTeams.get(0), reloadedIncident.getAssignedTeam());
        assertEquals(1, reloadedTeams.get(0).getCurrentWorkload());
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
                "0770000000"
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
    void preservesMultipleRecordsAcrossIncidentAndTeamUpdatesAndRestart() throws IOException {
        Path incidents = temporaryDirectory.resolve("round-trip-incidents.csv");
        Path teams = temporaryDirectory.resolve("round-trip-teams.csv");
        FileManager writer = new FileManager(temporaryDirectory);
        RescueIncident first = createIncident("I-ROUND-1", "Colombo");
        RescueIncident second = createIncident("I-ROUND-2", "Kandy");
        writer.saveIncident(incidents, first);
        writer.saveIncident(incidents, second);

        RescueTeam team = new RescueTeam("T-ROUND", "Rescue Team", 2);
        team.addSupportedAnimalCategory("Bird");
        writer.saveTeam(teams, team);
        team.assignIncident();
        writer.updateTeam(teams, team);

        first.assignTeam(team);
        writer.saveTeamAssignment(incidents, first);
        first.updateStatus(IncidentStatus.IN_PROGRESS);
        writer.saveIncidentStatus(incidents, first);

        FileManager restarted = new FileManager(temporaryDirectory);
        RescueTeam restoredTeam = restarted.loadTeams(teams).get(0);
        List<RescueIncident> restoredIncidents = restarted.loadIncidents(incidents);
        assertEquals(1, restoredTeam.getCurrentWorkload());
        assertEquals(2, restoredIncidents.size());
        assertEquals(IncidentStatus.IN_PROGRESS, restoredIncidents.get(0).getStatus());
        assertEquals("T-ROUND", restoredIncidents.get(0).getAssignedTeam().getTeamId());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, restoredIncidents.get(1).getStatus());
        assertEquals(INCIDENT_HEADER
                        + ",reportedDate,rejectionReason,reservedEquipmentIds",
                Files.readAllLines(incidents).get(0));
        assertEquals(TEAM_HEADER, Files.readAllLines(teams).get(0));
    }

    @Test
    void failedUpdateLeavesOriginalCsvBytesIntact() throws IOException {
        Path incidents = temporaryDirectory.resolve("unchanged.csv");
        FileManager writer = new FileManager(temporaryDirectory);
        RescueIncident saved = createIncident("I-UNCHANGED", "Colombo");
        writer.saveIncident(incidents, saved);
        byte[] before = Files.readAllBytes(incidents);

        RescueIncident unknown = createIncident("I-NOT-SAVED", "Galle");
        assertThrows(InvalidCsvDataException.class,
                () -> writer.updateIncident(incidents, unknown));
        assertTrue(java.util.Arrays.equals(before, Files.readAllBytes(incidents)));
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

    @Test
    void removesTemporaryCsvWhenSerializationFails() throws IOException {
        FileManager fileManager = new FileManager(temporaryDirectory);
        Path incidentsCsv = temporaryDirectory.resolve("incidents.csv");
        RescueIncident invalidForCsv = createIncident("I-LINEBREAK", "Colombo");
        invalidForCsv.setSpecialRequirements("Needs\nseparate line");

        assertThrows(
                IllegalArgumentException.class,
                () -> fileManager.saveIncident(incidentsCsv, invalidForCsv)
        );
        assertFalse(Files.exists(incidentsCsv));
        try (Stream<Path> files = Files.list(temporaryDirectory)) {
            assertFalse(files.anyMatch(path -> {
                String name = path.getFileName().toString();
                return name.startsWith("incidents.csv") && name.endsWith(".tmp");
            }));
        }
    }

    private RescueIncident createIncident(String id, String location) {
        return new RescueIncident(
                id,
                new Bird("A-" + id, "Hornbill", 2, AnimalCondition.INJURED),
                location,
                1,
                false,
                "Climbing equipment",
                "0771234567",
                Priority.HIGH
        );
    }
}
