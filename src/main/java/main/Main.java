package main;

import main.cli.CliApp;
import main.cli.ConsoleInput;
import main.service.AuthService;
import main.user.User;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.Optional;

public class Main {
    public static void main(String[] args) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        ConsoleInput input = new ConsoleInput(reader, System.out);
        System.out.println("Urban Wildlife Rescue Coordination System");
        System.out.println("1. Report an incident as a Public Reporter (no login)");
        System.out.println("2. Login as staff or a rescue team member");
        int entryChoice = input.readMenuSelection();
        if (entryChoice == 1) {
            CliApp.createDefault(reader, System.out).runPublicReporter();
            return;
        }
        if (entryChoice != 2) {
            System.out.println("Choose 1 for public reporting or 2 to log in.");
            return;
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
            System.out.println("Login could not be completed: "
                    + exception.getMessage());
            return;
        }
        if (authenticatedUser.isEmpty()) {
            System.out.println("Login failed. Check your username and password.");
            return;
        }

        User user = authenticatedUser.get();
        System.out.println("Login successful. Welcome, " + user.getUsername()
                + " (" + user.getRole().getDisplayName() + ").");
        CliApp.createDefault(
                reader,
                System.out
        ).run();
    }
}
