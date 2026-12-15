package main.concurrent;

import main.model.Animal;
import main.model.Bird;
import main.model.IncidentStatus;
import main.model.Mammal;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.Reptile;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
import main.service.TeamMatcher;
import main.util.AppLogger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class IncidentProcessor implements AutoCloseable {
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 30;
    private static final int DEFAULT_QUEUE_CAPACITY = 256;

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
                workerCount,
                DEFAULT_QUEUE_CAPACITY
        );
    }

    public IncidentProcessor(
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            int workerCount,
            int queueCapacity
    ) {
        this(
                incidentManager,
                priorityCalculator,
                new TeamMatcher(),
                workerCount,
                queueCapacity
        );
    }

    public IncidentProcessor(
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            TeamMatcher teamMatcher,
            int workerCount
    ) {
        this(
                incidentManager,
                priorityCalculator,
                teamMatcher,
                workerCount,
                DEFAULT_QUEUE_CAPACITY
        );
    }

    public IncidentProcessor(
            IncidentManager incidentManager,
            PriorityCalculator priorityCalculator,
            TeamMatcher teamMatcher,
            int workerCount,
            int queueCapacity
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
        if (queueCapacity <= 0) {
            throw new IllegalArgumentException("Queue capacity must be at least 1.");
        }
        this.incidentManager = incidentManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
        this.executor = new ThreadPoolExecutor(
                workerCount,
                workerCount,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                new CallerRunsBackpressure()
        );
    }

    //process report
    public synchronized Future<RescueIncident> processReportAsync(
            IncomingReport report
    ) {
        if (report == null) {
            throw new IllegalArgumentException("Incoming report cannot be null.");
        }
        return executor.submit(trackedTask(
                "Incident processing", createProcessingTask(report)));
    }

    // process reports
    public synchronized List<Future<RescueIncident>> processReports(
            Collection<IncomingReport> reports
    ) {
        List<IncomingReport> reportSnapshot =
                copyAndValidateEntries(reports, "Incoming reports");

        List<Future<RescueIncident>> futures =
                new ArrayList<>(reportSnapshot.size());
        for (IncomingReport report : reportSnapshot) {
            futures.add(executor.submit(trackedTask(
                    "Incident processing", createProcessingTask(report))));
        }
        return Collections.unmodifiableList(futures);
    }

    // calculate priorities with incident priority types.
    public synchronized List<Future<RescueIncident>> calculatePriorities(
            Collection<RescueIncident> incidents
    ) {
        List<RescueIncident> incidentSnapshot =
                copyAndValidateIncidents(incidents);
        List<Future<RescueIncident>> futures =
                new ArrayList<>(incidentSnapshot.size());
        for (RescueIncident incident : incidentSnapshot) {
            futures.add(executor.submit(trackedTask(
                    "Priority calculation | Incident: " + incident.getIncidentId(), () -> {
                synchronized (incident) {
                    priorityCalculator.calculatePriority(incident);
                    return incident;
                }
            })));
        }
        return Collections.unmodifiableList(futures);
    }

    //search suitable teams.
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
            futures.add(executor.submit(trackedTask(
                    "Team search | Incident: " + incident.getIncidentId(), () -> {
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
            })));
        }
        return Collections.unmodifiableList(futures);
    }

    // Updates shutdown.
    public synchronized void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(
                    SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                cancelQueuedTasks(executor.shutdownNow());
                if (!executor.awaitTermination(
                        SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Incident processing tasks did not stop after shutdown."
                    );
                }
            }
        } catch (InterruptedException exception) {
            cancelQueuedTasks(executor.shutdownNow());
            try {
                if (!executor.awaitTermination(
                        SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    exception.addSuppressed(new IllegalStateException(
                            "Incident processing tasks did not stop after interruption."
                    ));
                }
            } catch (InterruptedException secondInterruption) {
                exception.addSuppressed(secondInterruption);
            }
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Interrupted while waiting for incident processing to stop.",
                    exception
            );
        }
    }

    // Returns is shutdown.
    public boolean isShutdown() {
        return executor.isShutdown();
    }

    @Override
    // Handles close.
    public void close() {
        shutdown();
    }

    // Handles create processing task.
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

    //Logs task execution status
    private static <T> Callable<T> trackedTask(
            String description,
            Callable<T> task
    ) {
        return () -> {
            AppLogger.info("TASK_STARTED", description + " | Thread: "
                    + Thread.currentThread().getName());
            try {
                T result = task.call();
                AppLogger.info("TASK_COMPLETED", description);
                return result;
            } catch (Exception exception) {
                AppLogger.error("TASK_FAILED", description, exception);
                throw exception;
            }
        };
    }

    // copy and validate incidents.
    private static List<RescueIncident> copyAndValidateIncidents(
            Collection<RescueIncident> incidents
    ) {
        return copyAndValidateEntries(incidents, "Incident collection");
    }

    //copy and validate entries.
    private static <T> List<T> copyAndValidateEntries(
            Collection<T> entries,
            String collectionName
    ) {
        if (entries == null) {
            throw new IllegalArgumentException(collectionName + " cannot be null.");
        }
        List<T> snapshot = new ArrayList<>(entries);
        if (snapshot.contains(null)) {
            throw new IllegalArgumentException(
                    collectionName + " cannot contain null entries."
            );
        }
        return snapshot;
    }

    // Returns cancel queued tasks.
    private static void cancelQueuedTasks(List<Runnable> queuedTasks) {
        for (Runnable queuedTask : queuedTasks) {
            if (queuedTask instanceof Future<?>) {
                ((Future<?>) queuedTask).cancel(false);
            }
        }
    }

    private static final class CallerRunsBackpressure
            implements RejectedExecutionHandler {
        @Override
        //rejected execution.
        public void rejectedExecution(
                Runnable task,
                ThreadPoolExecutor executor
        ) {
            if (executor.isShutdown()) {
                throw new RejectedExecutionException(
                        "Incident processor has been shut down."
                );
            }
            task.run();
        }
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

        // Returns get incident id.
        public String getIncidentId() {
            return incidentId;
        }

        // Returns get suitable teams.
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
            this.animal = snapshotAnimal(animal);
            this.location = location;
            this.animalCount = animalCount;
            this.immediateDanger = immediateDanger;
            this.specialRequirements = specialRequirements;
            this.reporterContact = reporterContact;
        }

        //snapshot animal.
        private static Animal snapshotAnimal(Animal animal) {
            if (animal == null) {
                return null;
            }
            synchronized (animal) {
                if (animal instanceof Bird) {
                    return new Bird(
                            animal.getAnimalId(),
                            animal.getSpecies(),
                            animal.getAge(),
                            animal.getCondition()
                    );
                }
                if (animal instanceof Reptile) {
                    return new Reptile(
                            animal.getAnimalId(),
                            animal.getSpecies(),
                            animal.getAge(),
                            animal.getCondition()
                    );
                }
                if (animal instanceof Mammal) {
                    return new Mammal(
                            animal.getAnimalId(),
                            animal.getSpecies(),
                            animal.getAge(),
                            animal.getCondition()
                    );
                }
                throw new IllegalArgumentException(
                        "Unsupported incoming animal class: "
                                + animal.getClass().getName() + "."
                );
            }
        }
    }
}
