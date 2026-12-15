package main.cli;

import main.concurrent.IncidentProcessor;
import main.io.FileManager;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.Role;
import main.user.User;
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
// Stores the objects needed to run the CLI.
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

    // Handles cli app.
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
                // Handles otp service.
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
        // Checks that all required dependencies were provided.
        if (reader == null || console == null || incidentManager == null
                || priorityCalculator == null || rescueTeamManager == null
                || teamMatcher == null || reportGenerator == null
                || fileManager == null || otpService == null) {
            // Handles illegal argument exception.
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
    // Creates app and loads saved teams and incidents.
    public static CliApp createDefault(
            BufferedReader reader,
            PrintStream console
    ) {
        // Creates or calculates create default.
        return createDefault(Path.of("data"), reader, console);
    }

    // Creates or calculates create default.
    public static CliApp createDefault(
            Path dataDirectory,
            BufferedReader reader,
            PrintStream console
    ) {
        if (dataDirectory == null) {
            // Handles illegal argument exception.
            throw new IllegalArgumentException("Data directory cannot be null.");
        }
        FileManager fileManager = new FileManager(dataDirectory);
        PriorityCalculator priorityCalculator = new PriorityCalculator();
        IncidentManager incidentManager =
                // Handles incident manager.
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
                // Handles team matcher.
                new TeamMatcher(),
                // Handles report generator.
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
    // Starts the menu for the selected user role.
    public boolean runSession(Role role) {

        if (role == null) {
            throw new IllegalArgumentException("User role cannot be null.");
        }
        if (role == Role.PUBLIC_MEMBER) {
            runMenu(true, null);
            return false;
        }
        if (role == Role.RESCUE_TEAM_MEMBER) {
            console.println("Team member login requires an assigned team account.");
            return false;
        }
        return runMenu(false, role);
    }

    public boolean runSession(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Authenticated user cannot be null.");
        }
        if (user.getRole() == Role.PUBLIC_MEMBER) {
            runMenu(true, null);
            return false;
        }
        if (user.getRole() == Role.RESCUE_TEAM_MEMBER) {
            // The coursework uses one shared rescue-team account, so no single
            // roster entry identifies the person or team using these credentials.
            return runMenu(false, user.getRole());
        }
        return runMenu(false, user.getRole());
    }

    // Handles run public reporter.
    public void runPublicReporter() {
        runMenu(true, null);
    }
    // Builds the menu.
    private boolean runMenu(boolean publicReporter, Role role) {
        try (IncidentProcessor incidentProcessor = new IncidentProcessor(
                incidentManager,
                priorityCalculator,
                teamMatcher,
                2
        )) {
            MainMenu mainMenu = new MainMenu(
                    // Handles console input.
                    new ConsoleInput(reader, console),
                    // Handles console output.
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
