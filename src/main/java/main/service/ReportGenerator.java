package main.service;

import main.util.AppLogger;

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
import java.time.LocalDate;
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
        return generateCompletedIncidentsReport(null);
    }

    public Path generateCompletedIncidentsReport(LocalDate reportDate) {
        return generateIncidentReport(
                "Completed Incidents",
                "completed-incidents",
                incident -> incident.getStatus() == IncidentStatus.COMPLETED,
                reportDate
        );
    }

    public Path generateCompletedIncidentReport() {
        return generateCompletedIncidentsReport();
    }

    public Path generatePendingIncidentsReport() {
        return generatePendingIncidentsReport(null);
    }

    public Path generatePendingIncidentsReport(LocalDate reportDate) {
        return generateIncidentReport(
                "Pending Incidents",
                "pending-incidents",
                incident -> incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT,
                reportDate
        );
    }

    public Path generatePendingIncidentReport() {
        return generatePendingIncidentsReport();
    }

    public Path generateAssignedIncidentsReport() {
        return generateAssignedIncidentsReport(null);
    }

    public Path generateAssignedIncidentsReport(LocalDate reportDate) {
        return generateIncidentReport(
                "Assigned Incidents",
                "assigned-incidents",
                incident -> incident.getStatus() == IncidentStatus.ASSIGNED
                        || incident.getStatus() == IncidentStatus.IN_PROGRESS,
                reportDate
        );
    }

    public Path generatePrioritySummaryReport() {
        return generatePrioritySummaryReport(null);
    }

    public Path generatePrioritySummaryReport(LocalDate reportDate) {
        List<RescueIncident> incidents = incidentManager.getAllIncidents();
        Map<Priority, Integer> counts = new EnumMap<>(Priority.class);
        for (Priority priority : Priority.values()) {
            counts.put(priority, 0);
        }
        for (RescueIncident incident : incidents) {
            if (reportDate != null && !incident.getReportedDate().equals(reportDate)) {
                continue;
            }
            counts.put(incident.getPriority(), counts.get(incident.getPriority()) + 1);
        }
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();

        List<String> lines = new ArrayList<>();
        lines.add("Report date: " + (reportDate == null ? "All dates" : reportDate));
        lines.add("Incidents included: " + total);
        lines.add("");
        for (Priority priority : Priority.values()) {
            lines.add(priority.getDisplayName() + ": " + counts.get(priority));
        }
        return writeReport("Incident Priority Summary", "priority-summary", lines);
    }

    public Path generateDailySummaryReport(LocalDate reportDate) {
        if (reportDate == null) {
            throw new IllegalArgumentException("Report date cannot be null.");
        }
        List<RescueIncident> incidentsForDate = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (incident.getReportedDate().equals(reportDate)) {
                incidentsForDate.add(incident);
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add("Report date: " + reportDate);
        lines.add("Incidents included: " + incidentsForDate.size());
        lines.add("");
        if (incidentsForDate.isEmpty()) {
            lines.add("No incidents were reported on this date.");
        } else {
            for (int index = 0; index < incidentsForDate.size(); index++) {
                lines.add(formatIncident(index + 1, incidentsForDate.get(index)));
                lines.add("");
            }
        }
        return writeReport("Daily Rescue Summary", "daily-summary", lines);
    }

    private Path generateIncidentReport(
            String title,
            String filenamePrefix,
            Predicate<RescueIncident> filter,
            LocalDate reportDate
    ) {
        List<RescueIncident> matchingIncidents = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (filter.test(incident)
                    && (reportDate == null
                    || incident.getReportedDate().equals(reportDate))) {
                matchingIncidents.add(incident);
            }
        }

        List<String> lines = new ArrayList<>();
        lines.add("Report date: " + (reportDate == null ? "All dates" : reportDate));
        lines.add("");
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
                + (incident.getRejectionReason().isEmpty() ? ""
                : "   Rejection reason: " + incident.getRejectionReason()
                + System.lineSeparator())
                + "   Reported date: " + incident.getReportedDate()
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
            AppLogger.info("REPORT_GENERATED", "File: " + reportPath);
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

                }
            }
        }
    }

    private static String yesNo(boolean value) {
        return value ? "Yes" : "No";
    }
}
