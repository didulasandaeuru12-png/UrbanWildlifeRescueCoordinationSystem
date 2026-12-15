package main.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class LoginAttemptLogger {
    private static final Path LOG_FILE = Path.of("logs", "login.log");

    private LoginAttemptLogger() {
    }

    public static void recordFailure(String username) {
        recordAttempt("LOGIN_FAILED", username);
    }

    public static void recordSuccess(String username) {
        recordAttempt("LOGIN_SUCCESS", username);
    }

    private static synchronized void recordAttempt(String result, String username) {
        String safeUsername = username == null || username.isBlank()
                ? "<blank>"
                : username.replaceAll("[\\p{Cntrl}]", "_")
                        .replace("\"", "\\\"");
        String level = "LOGIN_FAILED".equals(result) ? "WARNING" : "INFO";
        String entry = Instant.now() + " | " + level + " | " + result
                + " | Username: " + safeUsername + System.lineSeparator();
        try {
            Files.createDirectories(LOG_FILE.getParent());
            Files.writeString(
                    LOG_FILE,
                    entry,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            System.err.println("Could not write login attempt to " + LOG_FILE + ".");
        }
    }
}
