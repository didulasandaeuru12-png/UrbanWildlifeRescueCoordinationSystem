package test;

import main.cli.CliApp;
import main.exception.FileOperationException;
import main.exception.InvalidTeamException;
import main.io.FileManager;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
import main.service.ReportGenerator;
import main.service.RescueTeamManager;
import main.service.TeamMatcher;
import main.service.OtpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliAppTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void reportingRetriesInvalidAnimalTypeAndOtherMissingFields() {
        IncidentManager incidentManager = new IncidentManager();
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = String.join("\n",
                "1",
                "Dragon",
                "bIrD",
                "",
                "Hornbill",
                "-1",
                "0",
                "unknown-condition",
                "Injured",
                "",
                "Colombo",
                "0",
                "1",
                "maybe",
                "yes",
                "",
                "",
                "0770000000",
                "123456",
                "11",
                ""
        );
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory),
                new OtpService(() -> "123456")
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains(
                "Animal type must be Bird, Reptile or Mammal."));
        assertTrue(output.contains("Enter a whole number zero or greater."));
        assertTrue(output.contains("Enter a whole number greater than zero."));
        assertTrue(output.contains("Enter Yes or No."));
        assertTrue(output.contains("Incident reported successfully."));
        assertEquals(1, incidentManager.getIncidentCount());
        RescueIncident stored = incidentManager.getAllIncidents().get(0);
        assertEquals("Bird", stored.getAnimal().getAnimalType());
        assertEquals("Colombo", stored.getLocation());
        assertEquals(1, stored.getAnimalCount());
        assertTrue(stored.hasImmediateDanger());
        assertEquals("0770000000", stored.getReporterContact());
        assertTrue(Files.exists(temporaryDirectory.resolve("incidents.csv")));
    }

    @Test
    void incidentIsNotSavedWhenPhoneOtpVerificationFails() {
        IncidentManager incidentManager = new IncidentManager();
        FileManager fileManager = new FileManager(temporaryDirectory);
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = String.join("\n",
                "1",
                "Bird",
                "Hornbill",
                "1",
                "Injured",
                "Colombo",
                "1",
                "no",
                "",
                "0770000000",
                "000000",
                "000000",
                "000000",
                "2",
                "11",
                ""
        );
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                fileManager,
                new OtpService(() -> "123456")
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("phone verification failed"));
        assertEquals(0, incidentManager.getIncidentCount());
        assertFalse(Files.exists(temporaryDirectory.resolve("incidents.csv")));
        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("There are no incidents to display."));
    }

    @Test
    void exercisesEveryMainMenuOptionFromReportThroughExit() throws Exception {
        IncidentManager incidentManager = new IncidentManager();
        RescueTeamManager rescueTeamManager = new RescueTeamManager();
        PriorityCalculator priorityCalculator = new PriorityCalculator();
        FileManager fileManager = new FileManager(temporaryDirectory);
        ReportGenerator reportGenerator = new ReportGenerator(
                incidentManager,
                temporaryDirectory.resolve("reports")
        );
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        PrintStream console = new PrintStream(
                consoleBytes,
                true,
                StandardCharsets.UTF_8
        );
        String script = String.join("\n",
                "1",
                "Bird",
                "Hornbill",
                "0",
                "Injured",
                "Colombo",
                "1",
                "yes",
                "",
                "0770000000",
                "123456",
                "2",
                "3",
                "1",
                "4",
                "TEAM-0001",
                "Bird Rescue",
                "2",
                "Bird",
                "climbing",
                "no",
                "Carrier:safe animal transport",
                "5",
                "6",
                "Bird",
                "climbing",
                "Carrier",
                "7",
                "INC-1001",
                "TEAM-0001",
                "yes",
                "8",
                "INC-1001",
                "1",
                "yes",
                "9",
                "5",
                "2",
                "10",
                "11",
                "INC-1001",
                "13"
        );

        CliApp app = new CliApp(
                new BufferedReader(new java.io.InputStreamReader(
                        new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                        StandardCharsets.UTF_8
                )),
                console,
                incidentManager,
                priorityCalculator,
                rescueTeamManager,
                new TeamMatcher(),
                reportGenerator,
                fileManager,
                new OtpService(() -> "123456")
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        for (String menuEntry : List.of(
                "1. Report New Incident",
                "2. View All Incidents",
                "3. View Incident Priority",
                "4. Register Rescue Team",
                "5. View Rescue Teams",
                "6. Search Suitable Teams",
                "7. Assign Rescue Team",
                "8. Update Incident Status",
                "9. Generate Rescue Report",
                "10. View Pending Incidents",
                "11. View Incident Details",
                "13. Exit"
        )) {
            assertTrue(output.contains(menuEntry), menuEntry);
        }
        assertTrue(output.contains("Incident reported successfully."));
        assertTrue(output.contains("Critical | INC-1001 | Colombo"));
        assertTrue(output.contains("Rescue team registered successfully."));
        assertTrue(output.contains("Registered teams supporting Bird:"));
        assertTrue(output.contains("Suitable for this incident."));
        assertTrue(output.contains("Team TEAM-0001 assigned to incident INC-1001."));
        assertTrue(output.contains("Incident status updated to In Progress."));
        assertTrue(output.contains("Report saved to:"));
        assertTrue(output.contains("There are no pending incidents."));
        assertTrue(output.contains("Goodbye."));

        RescueIncident incident = incidentManager.getIncident("INC-1001");
        assertEquals(IncidentStatus.IN_PROGRESS, incident.getStatus());
        assertEquals(Priority.CRITICAL, incident.getPriority());
        assertEquals(1, rescueTeamManager.findTeam("TEAM-0001")
                .orElseThrow().getCurrentWorkload());
        assertTrue(Files.exists(temporaryDirectory.resolve("incidents.csv")));
        try (Stream<Path> reports =
                     Files.list(temporaryDirectory.resolve("reports"))) {
            assertEquals(1, reports.count());
        }

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        List<RescueTeam> reloadedTeams = restartedFileManager.loadTeams();
        RescueIncident reloadedIncident =
                restartedFileManager.loadIncidents().get(0);
        assertEquals(1, reloadedTeams.size());
        assertEquals(1, reloadedTeams.get(0).getCurrentWorkload());
        assertEquals(IncidentStatus.IN_PROGRESS, reloadedIncident.getStatus());
        assertEquals("TEAM-0001", reloadedIncident.getAssignedTeam().getTeamId());
    }

    @Test
    void invalidMenuSelectionsAreReportedAndMenuContinues() {
        IncidentManager incidentManager = new IncidentManager();
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = "hello\n0\n14\n2\n2\n13\n";
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertEquals(3, output.split(
                "Invalid selection\\. Choose a number from 1 to 13\\.",
                -1
        ).length - 1);
        assertEquals(2, output.split(
                "There are no incidents to display\\.",
                -1
        ).length - 1);
        assertTrue(output.contains("Goodbye."));
    }

    @Test
    void teamRegistrationRetriesEmptyAndMalformedInput() {
        IncidentManager incidentManager = new IncidentManager();
        RescueTeamManager teamManager = new RescueTeamManager();
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = String.join("\n",
                "4",
                "",
                "T-RETRY",
                "TEAM-0002",
                "",
                "Bird Rescue",
                "two",
                "Bird, Fish",
                "",
                "no",
                "1",
                "2",
                "2",
                "Bird, Mammal",
                "Carrier",
                "Carrier:safe transport",
                "5",
                "13"
        );
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                teamManager,
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Please enter a value."));
        assertTrue(output.contains(
                "Team ID must be TEAM- followed by exactly four digits."));
        assertTrue(output.contains("Maximum simultaneous incidents must be a positive integer"));
        assertTrue(output.contains("Supported categories must be Bird, Mammal, or Reptile"));
        assertTrue(output.contains("1. Maximum simultaneous incidents"));
        assertTrue(output.contains("2. Supported animal categories"));
        assertTrue(output.contains("Equipment must use the format name:usage."), output);
        assertTrue(output.contains("Rescue team registered successfully."));
        assertTrue(output.contains("Goodbye."));
        RescueTeam registered = teamManager.findTeam("TEAM-0002").orElseThrow();
        assertEquals(2, registered.getMaximumSimultaneousIncidents());
        assertEquals(2, registered.getSupportedAnimalCategories().size());
        assertTrue(registered.getSupportedAnimalCategories()
                .containsAll(List.of("Bird", "Mammal")));
        assertEquals(1, registered.getAvailableEquipment().size());
    }

    @Test
    void emptyInputStreamExitsGracefully() {
        IncidentManager incidentManager = new IncidentManager();
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        CliApp app = new CliApp(
                reader(""),
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("Input ended. Exiting."));
    }

    @Test
    void consoleReadFailureExitsInsteadOfRepeatingTheMenu() {
        IncidentManager incidentManager = new IncidentManager();
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        BufferedReader failingReader = new BufferedReader(new StringReader("")) {
            @Override
            public String readLine() throws IOException {
                throw new IOException("simulated console failure");
            }
        };
        CliApp app = new CliApp(
                failingReader,
                new PrintStream(consoleBytes),
                incidentManager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Error: Could not read console input."));
        assertEquals(1, output.split(
                "URBAN WILDLIFE RESCUE COORDINATION",
                -1
        ).length - 1);
    }

    @Test
    void rejectsDuplicateTeamIdsInTeamService() {
        RescueTeamManager teamManager = new RescueTeamManager();
        RescueTeam originalTeam = new RescueTeam("T-DUP", "First", 2);
        teamManager.registerTeam(originalTeam);
        assertThrows(
                IllegalArgumentException.class,
                () -> originalTeam.setTeamId("T-CHANGED")
        );
        assertEquals(originalTeam, teamManager.findTeam("T-DUP").orElseThrow());
        assertThrows(
                InvalidTeamException.class,
                () -> teamManager.registerTeam(
                        new RescueTeam("T-DUP", "Second", 3)
                )
        );
    }

    @Test
    void pendingIncidentMenuOptionDisplaysExistingPendingIncidents() {
        IncidentManager manager = new IncidentManager();
        manager.createIncident(
                "I-PENDING",
                new Bird(
                        "A-PENDING",
                        "Owl",
                        1,
                        AnimalCondition.INJURED
                ),
                "Kandy",
                1,
                false,
                "",
                "0770000000",
                Priority.MEDIUM
        );
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        CliApp app = new CliApp(
                reader("10\n11\n"),
                new PrintStream(consoleBytes),
                manager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        manager,
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("Incident ID: I-PENDING"));
    }

    @Test
    void noSuitableTeamLeavesReportedIncidentPendingAndSaved() {
        IncidentManager manager = new IncidentManager();
        FileManager fileManager = new FileManager(temporaryDirectory);
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = String.join("\n",
                "1",
                "Bird",
                "Owl",
                "1",
                "Injured",
                "Kandy",
                "1",
                "no",
                "skill:climbing",
                "0770000000",
                "123456",
                "6",
                "Bird",
                "climbing",
                "",
                "10",
                "11",
                "INC-1001",
                "13"
        );
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                manager,
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        manager,
                        temporaryDirectory.resolve("reports")
                ),
                fileManager,
                new OtpService(() -> "123456")
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("No available teams match those search criteria."));
        RescueIncident incident = manager.getIncident("INC-1001");
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
        assertEquals(
                IncidentStatus.PENDING_ASSIGNMENT,
                new FileManager(temporaryDirectory)
                        .loadIncidents().get(0).getStatus()
        );
    }

    @Test
    void invalidAssignmentIsReportedAndCliContinuesWithoutChangingState() {
        IncidentManager manager = new IncidentManager();
        FileManager fileManager = new FileManager(temporaryDirectory);
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        RescueIncident incident = manager.createIncident(
                "I-ERROR-ASSIGN", new Bird("A-ERR", "Owl", 1,
                        AnimalCondition.INJURED), "Kandy", 1, false,
                "equipment:carrier", "0770000000", Priority.MEDIUM);
        RescueTeam unsuitable = new RescueTeam("T-ERR", "No Carrier", 2);
        unsuitable.addSupportedAnimalCategory("Bird");
        RescueTeamManager teams = new RescueTeamManager(List.of(unsuitable));
        fileManager.saveIncident(incident);

        CliApp app = new CliApp(
                reader("7\nI-ERROR-ASSIGN\n13\n"),
                new PrintStream(consoleBytes), manager, new PriorityCalculator(),
                teams, new TeamMatcher(),
                new ReportGenerator(manager, temporaryDirectory.resolve("reports")),
                fileManager);
        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("No suitable team is available."));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
        assertEquals(0, unsuitable.getCurrentWorkload());
        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8).contains("Goodbye"));
    }

    @Test
    void assignmentPersistenceFailureRollsBackIncidentAndTeamState() {
        IncidentManager manager = new IncidentManager();
        FileManager initialFileManager = new FileManager(temporaryDirectory);
        RescueTeam team = new RescueTeam("T-WRITE-FAIL", "Rescue Team", 2);
        team.addSupportedAnimalCategory("Bird");
        RescueIncident incident = manager.createIncident(
                "I-WRITE-FAIL",
                new Bird("A-WRITE-FAIL", "Owl", 1, AnimalCondition.INJURED),
                "Kandy",
                1,
                false,
                "",
                "0770000000",
                Priority.MEDIUM
        );
        initialFileManager.saveTeam(team);
        initialFileManager.saveIncident(incident);

        FileManager failingFileManager = new FileManager(temporaryDirectory) {
            @Override
            public synchronized void updateTeam(RescueTeam updatedTeam) {
                throw new FileOperationException(
                        "Simulated team persistence failure."
                );
            }
        };
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        CliApp app = new CliApp(
                reader("7\nI-WRITE-FAIL\nT-WRITE-FAIL\nyes\n11\nI-WRITE-FAIL\n13\n"),
                new PrintStream(consoleBytes),
                manager,
                new PriorityCalculator(),
                new RescueTeamManager(List.of(team)),
                new TeamMatcher(),
                new ReportGenerator(
                        manager,
                        temporaryDirectory.resolve("reports")
                ),
                failingFileManager
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("Simulated team persistence failure."));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
        assertEquals(0, team.getCurrentWorkload());

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        RescueTeam restoredTeam = restartedFileManager.loadTeams().get(0);
        RescueIncident restoredIncident =
                restartedFileManager.loadIncidents().get(0);
        assertEquals(0, restoredTeam.getCurrentWorkload());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT,
                restoredIncident.getStatus());
        assertEquals(null, restoredIncident.getAssignedTeam());
    }

    @Test
    void statusPersistenceFailureRestoresIncidentAndTeamState() {
        IncidentManager manager = new IncidentManager();
        FileManager initialFileManager = new FileManager(temporaryDirectory);
        RescueTeam team = new RescueTeam("T-STATUS-FAIL", "Rescue Team", 2);
        team.addSupportedAnimalCategory("Bird");
        RescueIncident incident = manager.createIncident(
                "I-STATUS-FAIL",
                new Bird("A-STATUS-FAIL", "Owl", 1, AnimalCondition.INJURED),
                "Kandy",
                1,
                false,
                "",
                "0770000000",
                Priority.MEDIUM
        );
        manager.assignTeam(incident.getIncidentId(), team);
        manager.updateIncidentStatus(
                incident.getIncidentId(),
                IncidentStatus.IN_PROGRESS
        );
        initialFileManager.saveTeam(team);
        initialFileManager.saveIncident(incident);

        FileManager failingFileManager = new FileManager(temporaryDirectory) {
            @Override
            public synchronized void updateTeam(RescueTeam updatedTeam) {
                throw new FileOperationException(
                        "Simulated team persistence failure."
                );
            }
        };
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        CliApp app = new CliApp(
                reader("8\nI-STATUS-FAIL\n2\nyes\n11\nI-STATUS-FAIL\n13\n"),
                new PrintStream(consoleBytes),
                manager,
                new PriorityCalculator(),
                new RescueTeamManager(List.of(team)),
                new TeamMatcher(),
                new ReportGenerator(
                        manager,
                        temporaryDirectory.resolve("reports")
                ),
                failingFileManager
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("Simulated team persistence failure."));
        assertEquals(IncidentStatus.IN_PROGRESS, incident.getStatus());
        assertEquals(1, team.getCurrentWorkload());

        FileManager restartedFileManager = new FileManager(temporaryDirectory);
        RescueTeam restoredTeam = restartedFileManager.loadTeams().get(0);
        RescueIncident restoredIncident =
                restartedFileManager.loadIncidents().get(0);
        assertEquals(1, restoredTeam.getCurrentWorkload());
        assertEquals(IncidentStatus.IN_PROGRESS, restoredIncident.getStatus());
        assertEquals("T-STATUS-FAIL",
                restoredIncident.getAssignedTeam().getTeamId());
    }

    @Test
    void completingIncidentReleasesAndPersistsTeamWorkload() {
        IncidentManager manager = new IncidentManager();
        FileManager fileManager = new FileManager(temporaryDirectory);
        RescueTeam team = new RescueTeam("T-COMPLETE", "Rescue Team", 2);
        team.addSupportedAnimalCategory("Bird");
        RescueIncident incident = manager.createIncident(
                "I-COMPLETE",
                new Bird(
                        "A-COMPLETE",
                        "Owl",
                        1,
                        AnimalCondition.INJURED
                ),
                "Kandy",
                1,
                false,
                "",
                "0770000000",
                Priority.MEDIUM
        );
        manager.assignTeam(incident.getIncidentId(), team);
        fileManager.saveTeam(team);
        fileManager.saveIncident(incident);

        CliApp app = new CliApp(
                reader("8\nI-COMPLETE\n2\nyes\n"),
                new PrintStream(new ByteArrayOutputStream()),
                manager,
                new PriorityCalculator(),
                new RescueTeamManager(List.of(team)),
                new TeamMatcher(),
                new ReportGenerator(
                        manager,
                        temporaryDirectory.resolve("reports")
                ),
                fileManager
        );

        app.run();

        RescueTeam reloadedTeam =
                new FileManager(temporaryDirectory).loadTeams().get(0);
        assertEquals(IncidentStatus.COMPLETED, incident.getStatus());
        assertEquals(0, reloadedTeam.getCurrentWorkload());
        assertEquals(main.model.TeamStatus.AVAILABLE, reloadedTeam.getTeamStatus());
    }

    @Test
    void defaultApplicationLoadsSavedDataAfterRestart() {
        FileManager fileManager = new FileManager(temporaryDirectory);
        RescueTeam team = new RescueTeam("T-RESTART", "Restart Team", 2);
        team.addSupportedAnimalCategory("Bird");
        RescueIncident incident = new RescueIncident(
                "I-RESTART",
                new Bird(
                        "A-RESTART",
                        "Owl",
                        1,
                        AnimalCondition.INJURED
                ),
                "Galle",
                1,
                false,
                "",
                "0770000000",
                Priority.MEDIUM
        );
        fileManager.saveTeam(team);
        fileManager.saveIncident(incident);

        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        CliApp restartedApp = CliApp.createDefault(
                temporaryDirectory,
                reader("2\n5\n11\n"),
                new PrintStream(consoleBytes)
        );

        restartedApp.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Incident ID: I-RESTART"));
        assertTrue(output.contains("Restart Team"));
    }

    private static BufferedReader reader(String script) {
        return new BufferedReader(new java.io.InputStreamReader(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8
        ));
    }
}
