package test;

import main.cli.CliApp;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliAppTest {
    @TempDir
    Path temporaryDirectory;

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
                "+94770000000",
                "2",
                "3",
                "4",
                "T-MENU",
                "Bird Rescue",
                "2",
                "Bird",
                "climbing",
                "Carrier:safe animal transport",
                "5",
                "6",
                "INC-000001",
                "7",
                "INC-000001",
                "T-MENU",
                "8",
                "INC-000001",
                "In Progress",
                "9",
                "7",
                "4",
                "10",
                "11",
                ""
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
                fileManager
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
                "11. Exit"
        )) {
            assertTrue(output.contains(menuEntry), menuEntry);
        }
        assertTrue(output.contains("Incident reported successfully."));
        assertTrue(output.contains("Critical | INC-000001 | Colombo"));
        assertTrue(output.contains("Rescue team registered successfully."));
        assertTrue(output.contains("Suitable rescue teams for INC-000001"));
        assertTrue(output.contains("Team T-MENU assigned to incident INC-000001."));
        assertTrue(output.contains("Incident status updated to In Progress."));
        assertTrue(output.contains("Choose a report from 1 to 4."));
        assertTrue(output.contains("Report saved to:"));
        assertTrue(output.contains("There are no pending incidents."));
        assertTrue(output.contains("Goodbye."));

        RescueIncident incident = incidentManager.getIncident("INC-000001");
        assertEquals(IncidentStatus.IN_PROGRESS, incident.getStatus());
        assertEquals(Priority.CRITICAL, incident.getPriority());
        assertEquals(1, rescueTeamManager.findTeam("T-MENU")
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
        assertEquals("T-MENU", reloadedIncident.getAssignedTeam().getTeamId());
    }

    @Test
    void invalidMenuSelectionsAreReportedAndMenuContinues() {
        ByteArrayOutputStream consoleBytes = new ByteArrayOutputStream();
        String script = "hello\n12\n11\n";
        CliApp app = new CliApp(
                reader(script),
                new PrintStream(consoleBytes),
                new IncidentManager(),
                new PriorityCalculator(),
                new RescueTeamManager(),
                new TeamMatcher(),
                new ReportGenerator(
                        new IncidentManager(),
                        temporaryDirectory.resolve("reports")
                ),
                new FileManager(temporaryDirectory)
        );

        app.run();

        String output = consoleBytes.toString(StandardCharsets.UTF_8);
        assertEquals(2, output.split(
                "Invalid selection\\. Choose a number from 1 to 11\\.",
                -1
        ).length - 1);
        assertTrue(output.contains("Goodbye."));
    }

    @Test
    void rejectsDuplicateTeamIdsInTeamService() {
        RescueTeamManager teamManager = new RescueTeamManager();
        teamManager.registerTeam(new RescueTeam("T-DUP", "First", 2));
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
                "+94770000000",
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
                "+94770000000",
                "6",
                "INC-000001",
                "10",
                "11",
                ""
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
                fileManager
        );

        app.run();

        assertTrue(consoleBytes.toString(StandardCharsets.UTF_8)
                .contains("No suitable rescue teams found."));
        RescueIncident incident = manager.getIncident("INC-000001");
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(null, incident.getAssignedTeam());
        assertEquals(
                IncidentStatus.PENDING_ASSIGNMENT,
                new FileManager(temporaryDirectory)
                        .loadIncidents().get(0).getStatus()
        );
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
                "+94770000000",
                Priority.MEDIUM
        );
        manager.assignTeam(incident.getIncidentId(), team);
        fileManager.saveTeam(team);
        fileManager.saveIncident(incident);

        CliApp app = new CliApp(
                reader("8\nI-COMPLETE\nCompleted\n11\n"),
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
                "+94770000000",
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
