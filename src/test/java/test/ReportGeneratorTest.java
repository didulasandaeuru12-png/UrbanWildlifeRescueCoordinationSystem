package test;

import main.exception.FileOperationException;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.service.IncidentManager;
import main.service.ReportGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportGeneratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void generatesStatusReportsWithRelevantIncidentDetails() throws IOException {
        IncidentManager manager = new IncidentManager();
        RescueTeam team = new RescueTeam("T-001", "City Rescue Team", 3);
        manager.addIncident(createIncident(
                "I-COMPLETE", IncidentStatus.COMPLETED, Priority.CRITICAL, team));
        manager.addIncident(createIncident(
                "I-PENDING", IncidentStatus.PENDING_ASSIGNMENT, Priority.LOW, null));
        manager.addIncident(createIncident(
                "I-ASSIGNED", IncidentStatus.ASSIGNED, Priority.HIGH, team));
        manager.addIncident(createIncident(
                "I-PROGRESS", IncidentStatus.IN_PROGRESS, Priority.MEDIUM, team));

        ReportGenerator generator = new ReportGenerator(
                manager,
                temporaryDirectory.resolve("reports")
        );

        String completed = Files.readString(
                generator.generateCompletedIncidentsReport());
        assertTrue(completed.contains("Completed Incidents"));
        assertTrue(completed.contains("I-COMPLETE"));
        assertTrue(completed.contains("Hornbill"));
        assertFalse(completed.contains("I-PENDING"));

        String pending = Files.readString(
                generator.generatePendingIncidentReport());
        assertTrue(pending.contains("I-PENDING"));
        assertFalse(pending.contains("I-ASSIGNED"));

        String assigned = Files.readString(
                generator.generateAssignedIncidentsReport());
        assertTrue(assigned.contains("I-ASSIGNED"));
        assertTrue(assigned.contains("I-PROGRESS"));
        assertFalse(assigned.contains("I-COMPLETE"));
        assertTrue(assigned.contains("City Rescue Team"));
    }

    @Test
    void generatesPrioritySummaryForAllPriorities() throws IOException {
        IncidentManager manager = new IncidentManager();
        manager.addIncident(createIncident(
                "I-CRITICAL", IncidentStatus.PENDING_ASSIGNMENT,
                Priority.CRITICAL, null));
        manager.addIncident(createIncident(
                "I-HIGH", IncidentStatus.PENDING_ASSIGNMENT,
                Priority.HIGH, null));
        manager.addIncident(createIncident(
                "I-MEDIUM", IncidentStatus.PENDING_ASSIGNMENT,
                Priority.MEDIUM, null));
        manager.addIncident(createIncident(
                "I-LOW", IncidentStatus.PENDING_ASSIGNMENT,
                Priority.LOW, null));

        String report = Files.readString(
                new ReportGenerator(manager, temporaryDirectory)
                        .generatePrioritySummaryReport()
        );

        assertTrue(report.contains("Incidents included: 4"));
        assertTrue(report.contains("Critical: 1"));
        assertTrue(report.contains("High: 1"));
        assertTrue(report.contains("Medium: 1"));
        assertTrue(report.contains("Low: 1"));
    }

    @Test
    void reportsWhenThereAreNoMatchingIncidents() throws IOException {
        ReportGenerator generator = new ReportGenerator(
                new IncidentManager(),
                temporaryDirectory
        );

        String pendingReport = Files.readString(
                generator.generatePendingIncidentsReport());
        String summaryReport = Files.readString(
                generator.generatePrioritySummaryReport());

        assertTrue(pendingReport.contains("Incidents included: 0"));
        assertTrue(pendingReport.contains("No incidents match this report."));
        assertTrue(summaryReport.contains("Critical: 0"));
        assertTrue(summaryReport.contains("Low: 0"));
    }

    @Test
    void reportsFileWritingFailures() throws IOException {
        Path reportsPath = temporaryDirectory.resolve("not-a-directory");
        Files.writeString(reportsPath, "file");
        ReportGenerator generator = new ReportGenerator(
                new IncidentManager(),
                reportsPath
        );

        assertThrows(
                FileOperationException.class,
                generator::generatePendingIncidentsReport
        );
    }

    @Test
    void generatedReportsMatchCurrentApplicationRecordsAndUseUniqueFiles() throws IOException {
        IncidentManager manager = new IncidentManager();
        RescueTeam team = new RescueTeam("T-VERIFY", "Central Wildlife Team", 2);
        RescueIncident completed = createIncident(
                "I-VERIFY-C", IncidentStatus.COMPLETED, Priority.CRITICAL, team);
        RescueIncident pending = createIncident(
                "I-VERIFY-P", IncidentStatus.PENDING_ASSIGNMENT, Priority.LOW, null);
        manager.addIncident(completed);
        manager.addIncident(pending);
        Path reports = temporaryDirectory.resolve("nested").resolve("reports");
        ReportGenerator generator = new ReportGenerator(manager, reports);

        Path completedPath = generator.generateCompletedIncidentsReport();
        Path pendingPath = generator.generatePendingIncidentsReport();
        Path summaryPath = generator.generatePrioritySummaryReport();
        Path secondPendingPath = generator.generatePendingIncidentsReport();

        assertTrue(Files.isDirectory(reports));
        assertTrue(Files.exists(completedPath));
        assertTrue(completedPath.getFileName().toString().startsWith("completed-incidents-"));
        assertFalse(pendingPath.equals(secondPendingPath));
        List<String> completedLines = Files.readAllLines(completedPath);
        assertTrue(completedLines.stream().anyMatch(line -> line.contains("I-VERIFY-C")));
        assertFalse(Files.readString(completedPath).contains("I-VERIFY-P"));
        assertTrue(Files.readString(pendingPath).contains("I-VERIFY-P"));
        assertTrue(Files.readString(summaryPath).contains("Critical: 1"));
        assertTrue(Files.readString(summaryPath).contains("Low: 1"));
    }

    private RescueIncident createIncident(
            String id,
            IncidentStatus status,
            Priority priority,
            RescueTeam assignedTeam
    ) {
        return new RescueIncident(
                id,
                new Bird("A-" + id, "Hornbill", 2, AnimalCondition.INJURED),
                "Colombo",
                1,
                true,
                "Climbing equipment",
                "+94770000000",
                priority,
                status,
                assignedTeam
        );
    }
}
