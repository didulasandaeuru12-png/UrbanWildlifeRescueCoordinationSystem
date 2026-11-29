package main.cli;

import main.concurrent.IncidentProcessor;
import main.io.FileManager;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.Role;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
import main.service.ReportGenerator;
import main.service.RescueTeamManager;
import main.service.TeamMatcher;
import main.service.OtpService;

import java.io.BufferedReader;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class CliApp {
    private final BufferedReader reader;
    private final PrintStream console;
    private final IncidentManager incidentManager;
    private final PriorityCalculator priorityCalculator;
    private final RescueTeamManager rescueTeamManager;
    private final TeamMatcher teamMatcher;
    private final ReportGenerator reportGenerator;
    private final FileManager fileManager;
    private final OtpService otpService;

    public CliApp(
            BufferedReader reader,
            PrintStream console,
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            RescueTeamManager rescueTeamManager,
            TeamMatcher teamMatcher,
            ReportGenerator reportGenerator,
            FileManager fileManager
    ) {
        this(reader, console, incidentManager, priorityCalculator,
                rescueTeamManager, teamMatcher, reportGenerator, fileManager,
                new OtpService());
    }

    public CliApp(
            BufferedReader reader,
            PrintStream console,
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            RescueTeamManager rescueTeamManager,
            TeamMatcher teamMatcher,
            ReportGenerator reportGenerator,
            FileManager fileManager,
            OtpService otpService
    ) {
        if (reader == null || console == null || incidentManager == null
                || priorityCalculator == null || rescueTeamManager == null
                || teamMatcher == null || reportGenerator == null
                || fileManager == null || otpService == null) {
            throw new IllegalArgumentException(
                    "Application dependencies cannot be null."
            );
        }
        this.reader = reader;
        this.console = console;
        this.incidentManager = incidentManager;
        this.priorityCalculator = priorityCalculator;
        this.rescueTeamManager = rescueTeamManager;
        this.teamMatcher = teamMatcher;
        this.reportGenerator = reportGenerator;
        this.fileManager = fileManager;
        this.otpService = otpService;
    }

    public static CliApp createDefault(
            BufferedReader reader,
            PrintStream console
    ) {
        return createDefault(Path.of("data"), reader, console);
    }

    public static CliApp createDefault(
            Path dataDirectory,
            BufferedReader reader,
            PrintStream console
    ) {
        if (dataDirectory == null) {
            throw new IllegalArgumentException("Data directory cannot be null.");
        }
        FileManager fileManager = new FileManager(dataDirectory);
        PriorityCalculator priorityCalculator = new PriorityCalculator();
        IncidentManager incidentManager =
                new IncidentManager(priorityCalculator);

        List<RescueTeam> teams = Files.exists(dataDirectory.resolve("teams.csv"))
                ? fileManager.loadTeams()
                : List.of();
        RescueTeamManager rescueTeamManager = new RescueTeamManager(teams);

        if (Files.exists(dataDirectory.resolve("incidents.csv"))) {
            for (RescueIncident incident : fileManager.loadIncidents()) {
                incidentManager.addIncident(incident);
            }
        }

        return new CliApp(
                reader,
                console,
                incidentManager,
                priorityCalculator,
                rescueTeamManager,
                new TeamMatcher(),
                new ReportGenerator(
                        incidentManager,
                        dataDirectory.resolve("reports")
                ),
                fileManager
        );
    }

    public void run() {
        runMenu(false, null);
    }

    public void run(Role role) {
        runSession(role);
    }

    public boolean runSession(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("User role cannot be null.");
        }
        if (role == Role.PUBLIC_MEMBER) {
            runMenu(true, null);
            return false;
        }
        return runMenu(false, role);
    }

    public void runPublicReporter() {
        runMenu(true, null);
    }

    private boolean runMenu(boolean publicReporter, Role role) {
        try (IncidentProcessor incidentProcessor = new IncidentProcessor(
                incidentManager,
                priorityCalculator,
                teamMatcher,
                2
        )) {
            MainMenu mainMenu = new MainMenu(
                    new ConsoleInput(reader, console),
                    new ConsoleOutput(console),
                    incidentManager,
                    rescueTeamManager,
                    incidentProcessor,
                    reportGenerator,
                    fileManager,
                    otpService
            );
            if (publicReporter) {
                mainMenu.runPublicReporter();
            } else if (role != null) {
                mainMenu.run(role);
            } else {
                mainMenu.run();
            }
            return mainMenu.wasLoggedOut();
        }
    }
}
