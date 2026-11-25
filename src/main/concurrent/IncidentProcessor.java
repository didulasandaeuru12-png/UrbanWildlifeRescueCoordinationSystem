package main.concurrent;

import main.model.Animal;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
import main.service.TeamMatcher;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class IncidentProcessor implements AutoCloseable {
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 30;

    private final IncidentManager incidentManager;
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;
    private final ExecutorService executor;

    public IncidentProcessor(
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            int workerCount
    ) {
        this(
                incidentManager,
                priorityCalculator,
                new TeamMatcher(),
                workerCount
        );
    }

    public IncidentProcessor(
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            TeamMatcher teamMatcher,
            int workerCount
    ) {
        if (incidentManager == null) {
            throw new IllegalArgumentException("Incident manager cannot be null.");
        }
        if (priorityCalculator == null) {
            throw new IllegalArgumentException("Priority calculator cannot be null.");
        }
        if (teamMatcher == null) {
            throw new IllegalArgumentException("Team matcher cannot be null.");
        }
        if (workerCount <= 0) {
            throw new IllegalArgumentException("Worker count must be at least 1.");
        }
        this.incidentManager = incidentManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
        this.executor = Executors.newFixedThreadPool(workerCount);
    }

    public synchronized Future<RescueIncident> processReportAsync(
            IncomingReport report
    ) {
        if (report == null) {
            throw new IllegalArgumentException("Incoming report cannot be null.");
        }
        return executor.submit(createProcessingTask(report));
    }

    public synchronized List<Future<RescueIncident>> processReports(
            Collection<IncomingReport> reports
    ) {
        if (reports == null) {
            throw new IllegalArgumentException("Incoming reports cannot be null.");
        }

        List<IncomingReport> reportSnapshot = new ArrayList<>(reports);
        if (reportSnapshot.contains(null)) {
            throw new IllegalArgumentException(
                    "Incoming reports cannot contain null entries."
            );
        }

        List<Future<RescueIncident>> futures =
                new ArrayList<>(reportSnapshot.size());
        for (IncomingReport report : reportSnapshot) {
            futures.add(executor.submit(createProcessingTask(report)));
        }
        return Collections.unmodifiableList(futures);
    }

    public synchronized List<Future<RescueIncident>> calculatePriorities(
            Collection<RescueIncident> incidents
    ) {
        List<RescueIncident> incidentSnapshot =
                copyAndValidateIncidents(incidents);
        List<Future<RescueIncident>> futures =
                new ArrayList<>(incidentSnapshot.size());
        for (RescueIncident incident : incidentSnapshot) {
            futures.add(executor.submit(() -> {
                synchronized (incident) {
                    priorityCalculator.calculatePriority(incident);
                    return incident;
                }
            }));
        }
        return Collections.unmodifiableList(futures);
    }

    public synchronized List<Future<TeamSearchResult>> searchSuitableTeams(
            Collection<RescueIncident> pendingIncidents,
            Collection<RescueTeam> teams
    ) {
        List<RescueIncident> incidentSnapshot =
                copyAndValidateIncidents(pendingIncidents);
        if (teams == null) {
            throw new IllegalArgumentException("Rescue team collection cannot be null.");
        }
        List<RescueTeam> teamSnapshot = new ArrayList<>(teams);

        for (RescueIncident incident : incidentSnapshot) {
            if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                    || incident.getAssignedTeam() != null) {
                throw new IllegalArgumentException(
                        "Team searches require unassigned pending incidents."
                );
            }
        }

        List<Future<TeamSearchResult>> futures =
                new ArrayList<>(incidentSnapshot.size());
        for (RescueIncident incident : incidentSnapshot) {
            futures.add(executor.submit(() -> {
                synchronized (incident) {
                    if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                            || incident.getAssignedTeam() != null) {
                        throw new IllegalStateException(
                                "Incident '" + incident.getIncidentId()
                                        + "' is no longer pending assignment."
                        );
                    }
                    return new TeamSearchResult(
                            incident.getIncidentId(),
                            teamMatcher.findSuitableTeams(incident, teamSnapshot)
                    );
                }
            }));
        }
        return Collections.unmodifiableList(futures);
    }

    public synchronized void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(
                    SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                if (!executor.awaitTermination(
                        SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Incident processing tasks did not stop after shutdown."
                    );
                }
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Interrupted while waiting for incident processing to stop.",
                    exception
            );
        }
    }

    public boolean isShutdown() {
        return executor.isShutdown();
    }

    @Override
    public void close() {
        shutdown();
    }

    private Callable<RescueIncident> createProcessingTask(
            IncomingReport report
    ) {
        return () -> {
            String incidentId = incidentManager.generateUniqueIncidentId();
            RescueIncident incident = new RescueIncident(
                    incidentId,
                    report.animal,
                    report.location,
                    report.animalCount,
                    report.immediateDanger,
                    report.specialRequirements,
                    report.reporterContact,
                    Priority.LOW
            );
            priorityCalculator.calculatePriority(incident);
            return incidentManager.addIncident(incident);
        };
    }

    private static List<RescueIncident> copyAndValidateIncidents(
            Collection<RescueIncident> incidents
    ) {
        if (incidents == null) {
            throw new IllegalArgumentException("Incident collection cannot be null.");
        }
        List<RescueIncident> snapshot = new ArrayList<>(incidents);
        if (snapshot.contains(null)) {
            throw new IllegalArgumentException(
                    "Incident collection cannot contain null entries."
            );
        }
        return snapshot;
    }

    public static final class TeamSearchResult {
        private final String incidentId;
        private final List<RescueTeam> suitableTeams;

        private TeamSearchResult(
                String incidentId,
                List<RescueTeam> suitableTeams
        ) {
            this.incidentId = incidentId;
            this.suitableTeams = Collections.unmodifiableList(
                    new ArrayList<>(suitableTeams)
            );
        }

        public String getIncidentId() {
            return incidentId;
        }

        public List<RescueTeam> getSuitableTeams() {
            return suitableTeams;
        }
    }

    public static final class IncomingReport {
        private final Animal animal;
        private final String location;
        private final int animalCount;
        private final boolean immediateDanger;
        private final String specialRequirements;
        private final String reporterContact;

        public IncomingReport(
                Animal animal,
                String location,
                int animalCount,
                boolean immediateDanger,
                String specialRequirements,
                String reporterContact
        ) {
            this.animal = animal;
            this.location = location;
            this.animalCount = animalCount;
            this.immediateDanger = immediateDanger;
            this.specialRequirements = specialRequirements;
            this.reporterContact = reporterContact;
        }
    }
}
