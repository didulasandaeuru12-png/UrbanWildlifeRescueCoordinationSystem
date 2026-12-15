package main;

import main.cli.CliApp;
import main.cli.ConsoleInput;
import main.service.AuthService;
import main.service.LoginAttemptLogger;
import main.util.AppLogger;
import main.user.User;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.Optional;

public class Main {
    public static void main(String[] args) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        ConsoleInput input = new ConsoleInput(reader, System.out);
        while (true) {
            System.out.println("Urban Wildlife Rescue Coordination System");
            System.out.println("1. Report an incident as a Public Reporter (no login)");
            System.out.println("2. Staff / Coordinator / Team login");
            System.out.println("3. Exit");
            int entryChoice = input.readMenuSelection();
            if (entryChoice == 1) {
                CliApp app = createAppOrReportStartupFailure(reader);
                if (app != null) {
                    app.runPublicReporter();
                }
                return;
            }
            if (entryChoice == 3) {
                System.out.println("Goodbye.");
                return;
            }
            if (entryChoice != 2) {
                System.out.println(
                        "Choose 1 for public reporting, 2 to log in, or 3 to exit.");
                continue;
            }

            System.out.println("Login");
            String username = input.readRequired("Username: ");
            String password = input.readRequired("Password: ");

            Optional<User> authenticatedUser;
            try {
                authenticatedUser = new AuthService(
                        Path.of("data", "users.csv")
                ).authenticate(username, password);
            } catch (RuntimeException exception) {
                AppLogger.error("APPLICATION_EXCEPTION",
                        "Login operation could not be completed", exception);
                System.out.println("Login could not be completed: "
                        + exception.getMessage());
                return;
            }
            if (authenticatedUser.isEmpty()) {
                LoginAttemptLogger.recordFailure(username);
                System.out.println("Login failed. Check your username and password.");
                continue;
            }

            User user = authenticatedUser.get();
            LoginAttemptLogger.recordSuccess(user.getUsername());
            System.out.println("Login successful. Welcome, " + user.getUsername()
                    + " (" + user.getRole().getDisplayName() + ").");
            CliApp app = createAppOrReportStartupFailure(reader);
            if (app == null) {
                return;
            }
            boolean loggedOut = app.runSession(user);
            if (!loggedOut) {
                return;
            }
        }
    }

    private static CliApp createAppOrReportStartupFailure(
            BufferedReader reader
    ) {
        try {
            return CliApp.createDefault(reader, System.out);
        } catch (RuntimeException exception) {
            AppLogger.error("APPLICATION_STARTUP_FAILED",
                    "Could not load application data", exception);
            System.out.println("Startup failed. The application data could not "
                    + "be loaded: " + exception.getMessage());
            return null;
        }
    }
}
