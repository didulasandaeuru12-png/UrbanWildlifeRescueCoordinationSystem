package main.service;

import main.exception.FileOperationException;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

public class ReportGenerator {
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final IncidentManager incidentManager;
    private final Path reportsDirectory;

    public ReportGenerator(IncidentManager incidentManager) {
        this(incidentManager, Path.of("data", "reports"));
    }

    public ReportGenerator(
            IncidentManager incidentManager,
            Path reportsDirectory
    ) {
        if (incidentManager == null) {
            throw new IllegalArgumentException("Incident manager cannot be null.");
        }
        if (reportsDirectory == null) {
            throw new IllegalArgumentException("Reports directory cannot be null.");
        }
        this.incidentManager = incidentManager;
        this.reportsDirectory = reportsDirectory;
    }

    public Path generateCompletedIncidentsReport() {
        return generateIncidentReport(
                "Completed Incidents",
                "completed-incidents",
                incident -> incident.getStatus() == IncidentStatus.COMPLETED
        );
    }

    public Path generateCompletedIncidentReport() {
        return generateCompletedIncidentsReport();
    }

    public Path generatePendingIncidentsReport() {
        return generateIncidentReport(
                "Pending Incidents",
                "pending-incidents",
                incident -> incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT
        );
    }

    public Path generatePendingIncidentReport() {
        return generatePendingIncidentsReport();
    }

    public Path generateAssignedIncidentsReport() {
        return generateIncidentReport(
                "Assigned Incidents",
                "assigned-incidents",
                incident -> incident.getStatus() == IncidentStatus.ASSIGNED
                        || incident.getStatus() == IncidentStatus.IN_PROGRESS
        );
    }

    public Path generatePrioritySummaryReport() {
        List<RescueIncident> incidents = incidentManager.getAllIncidents();
        Map<Priority, Integer> counts = new EnumMap<>(Priority.class);
        for (Priority priority : Priority.values()) {
            counts.put(priority, 0);
        }
        for (RescueIncident incident : incidents) {
            counts.put(incident.getPriority(), counts.get(incident.getPriority()) + 1);
        }

        List<String> lines = new ArrayList<>();
        lines.add("Incidents included: " + incidents.size());
        lines.add("");
        for (Priority priority : Priority.values()) {
            lines.add(priority.getDisplayName() + ": " + counts.get(priority));
        }
        return writeReport("Incident Priority Summary", "priority-summary", lines);
    }

    private Path generateIncidentReport(
            String title,
            String filenamePrefix,
            Predicate<RescueIncident> filter
    ) {
        List<RescueIncident> matchingIncidents = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (filter.test(incident)) {
                matchingIncidents.add(incident);
            }
        }

        List<String> lines = new ArrayList<>();
        lines.add("Incidents included: " + matchingIncidents.size());
        lines.add("");
        if (matchingIncidents.isEmpty()) {
            lines.add("No incidents match this report.");
        } else {
            for (int index = 0; index < matchingIncidents.size(); index++) {
                lines.add(formatIncident(index + 1, matchingIncidents.get(index)));
                lines.add("");
            }
        }
        return writeReport(title, filenamePrefix, lines);
    }

    private static String formatIncident(int number, RescueIncident incident) {
        return number + ". Incident ID: " + incident.getIncidentId()
                + System.lineSeparator()
                + "   Animal: " + incident.getAnimal().getAnimalType()
                + " - " + incident.getAnimal().getSpecies()
                + System.lineSeparator()
                + "   Condition: " + incident.getAnimalCondition()
                + System.lineSeparator()
                + "   Location: " + incident.getLocation()
                + System.lineSeparator()
                + "   Number of animals: " + incident.getAnimalCount()
                + System.lineSeparator()
                + "   Immediate danger: " + yesNo(incident.hasImmediateDanger())
                + System.lineSeparator()
                + "   Special requirements: "
                + (incident.getSpecialRequirements().isEmpty()
                ? "None"
                : incident.getSpecialRequirements())
                + System.lineSeparator()
                + "   Priority: " + incident.getPriority()
                + System.lineSeparator()
                + "   Status: " + incident.getStatus()
                + System.lineSeparator()
                + "   Assigned team: "
                + (incident.getAssignedTeam() == null
                ? "None"
                : incident.getAssignedTeam().getTeamName()
                        + " (" + incident.getAssignedTeam().getTeamId() + ")");
    }

    private Path writeReport(
            String title,
            String filenamePrefix,
            List<String> reportLines
    ) {
        Path temporaryFile = null;
        Path reportPath = reportsDirectory.resolve(
                filenamePrefix + "-"
                        + LocalDateTime.now().format(TIMESTAMP_FORMAT)
                        + "-" + UUID.randomUUID().toString().substring(0, 8)
                        + ".txt"
        );
        try {
            Files.createDirectories(reportsDirectory);
            temporaryFile = Files.createTempFile(
                    reportsDirectory,
                    filenamePrefix + "-",
                    ".tmp"
            );

            List<String> lines = new ArrayList<>();
            lines.add(title);
            lines.add("Generated: " + LocalDateTime.now());
            lines.add("=".repeat(Math.max(8, title.length())));
            lines.addAll(reportLines);
            Files.write(temporaryFile, lines, StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporaryFile,
                        reportPath,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, reportPath);
            }
            return reportPath;
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not write report file in " + reportsDirectory + ".",
                    exception
            );
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    throw new FileOperationException(
                            "Could not remove temporary report file: "
                                    + temporaryFile,
                            exception
                    );
                }
            }
        }
    }

    private static String yesNo(boolean value) {
        return value ? "Yes" : "No";
    }
}
