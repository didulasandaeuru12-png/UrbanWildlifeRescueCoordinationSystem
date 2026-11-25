package test;

import main.concurrent.IncidentProcessor;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.TeamStatus;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
import main.service.TeamMatcher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcurrencyTest {
    @Test
    void processesMultipleReportsConcurrentlyAndStoresUniqueIncidents()
            throws Exception {
        IncidentManager manager = new IncidentManager();
        PriorityCalculator calculator = new PriorityCalculator();
        CountDownLatch workersStarted = new CountDownLatch(2);
        PriorityCalculator blockingCalculator = new PriorityCalculator() {
            @Override
            public Priority calculatePriority(RescueIncident incident) {
                workersStarted.countDown();
                try {
                    if (!workersStarted.await(3, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Reports did not execute concurrently.");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Priority calculation was interrupted.", exception);
                }
                return calculator.calculatePriority(incident);
            }
        };

        try (IncidentProcessor processor =
                     new IncidentProcessor(manager, blockingCalculator, 2)) {
            List<Future<RescueIncident>> futures = processor.processReports(
                    List.of(
                            report("A-1", "Colombo", true),
                            report("A-2", "Galle", false)
                    )
            );

            RescueIncident first = futures.get(0).get(5, TimeUnit.SECONDS);
            RescueIncident second = futures.get(1).get(5, TimeUnit.SECONDS);

            assertNotEquals(first.getIncidentId(), second.getIncidentId());
            assertEquals(2, manager.getIncidentCount());
            assertEquals(Priority.CRITICAL, first.getPriority());
            assertTrue(first.getIncidentId().startsWith("INC-"));
            assertTrue(second.getIncidentId().startsWith("INC-"));
        }
    }

    @Test
    void exposesIndividualTaskFailuresWithoutStoringInvalidReports()
            throws Exception {
        IncidentManager manager = new IncidentManager();
        try (IncidentProcessor processor =
                     new IncidentProcessor(manager, new PriorityCalculator(), 2)) {
            Future<RescueIncident> failedFuture =
                    processor.processReportAsync(
                            new IncidentProcessor.IncomingReport(
                                    new Bird("A-BAD", "Hornbill", 1,
                                            AnimalCondition.INJURED),
                                    "Colombo",
                                    1,
                                    false,
                                    "",
                                    "not-a-phone-number"
                            )
                    );

            ExecutionException failure = assertThrows(
                    ExecutionException.class,
                    failedFuture::get
            );
            assertTrue(failure.getCause() instanceof IllegalArgumentException);
            assertEquals(0, manager.getIncidentCount());
        }
    }

    @Test
    void gracefullyShutsDownAndRejectsLaterWork() {
        IncidentProcessor processor = new IncidentProcessor(
                new IncidentManager(),
                new PriorityCalculator(),
                1
        );

        processor.shutdown();

        assertTrue(processor.isShutdown());
        assertThrows(
                java.util.concurrent.RejectedExecutionException.class,
                () -> processor.processReportAsync(report("A-3", "Kandy", false))
        );
    }

    @Test
    void rejectsInvalidProcessorConfigurationAndReportBatches() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new IncidentProcessor(
                        new IncidentManager(),
                        new PriorityCalculator(),
                        0
                )
        );

        try (IncidentProcessor processor = new IncidentProcessor(
                new IncidentManager(),
                new PriorityCalculator(),
                1
        )) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> processor.processReports(null)
            );
            assertThrows(
                    IllegalArgumentException.class,
                    () -> processor.processReports(
                            java.util.Arrays.asList((IncidentProcessor.IncomingReport) null)
                    )
            );
        }
    }

    @Test
    void calculatesPrioritiesForMultipleIncidentsConcurrently() throws Exception {
        IncidentManager manager = new IncidentManager();
        RescueIncident first = createIncident(manager, "I-PRIORITY-1", true);
        RescueIncident second = createIncident(manager, "I-PRIORITY-2", false);
        CountDownLatch workersStarted = new CountDownLatch(2);
        PriorityCalculator calculator = new PriorityCalculator() {
            @Override
            public Priority calculatePriority(RescueIncident incident) {
                waitForOtherWorker(workersStarted);
                return super.calculatePriority(incident);
            }
        };

        try (IncidentProcessor processor =
                     new IncidentProcessor(manager, calculator, 2)) {
            List<Future<RescueIncident>> futures =
                    processor.calculatePriorities(List.of(first, second));

            assertEquals(first, futures.get(0).get(5, TimeUnit.SECONDS));
            assertEquals(second, futures.get(1).get(5, TimeUnit.SECONDS));
            assertEquals(Priority.CRITICAL, first.getPriority());
            assertEquals(Priority.MEDIUM, second.getPriority());
        }
    }

    @Test
    void searchesTeamsForMultiplePendingIncidentsConcurrently() throws Exception {
        IncidentManager manager = new IncidentManager();
        RescueIncident first = createIncident(manager, "I-TEAM-1", false);
        RescueIncident second = createIncident(manager, "I-TEAM-2", false);
        RescueTeam team = new RescueTeam(
                "T-SEARCH",
                "Bird rescue team",
                TeamStatus.AVAILABLE,
                3
        );
        team.addSupportedAnimalCategory("Bird");
        CountDownLatch searchesStarted = new CountDownLatch(2);
        TeamMatcher blockingMatcher = new TeamMatcher() {
            @Override
            public List<RescueTeam> findSuitableTeams(
                    RescueIncident incident,
                    java.util.Collection<RescueTeam> teams
            ) {
                waitForOtherWorker(searchesStarted);
                return super.findSuitableTeams(incident, teams);
            }
        };

        try (IncidentProcessor processor = new IncidentProcessor(
                manager,
                new PriorityCalculator(),
                blockingMatcher,
                2
        )) {
            List<Future<IncidentProcessor.TeamSearchResult>> futures =
                    processor.searchSuitableTeams(
                            List.of(first, second),
                            List.of(team)
                    );

            IncidentProcessor.TeamSearchResult firstResult =
                    futures.get(0).get(5, TimeUnit.SECONDS);
            IncidentProcessor.TeamSearchResult secondResult =
                    futures.get(1).get(5, TimeUnit.SECONDS);

            assertEquals("I-TEAM-1", firstResult.getIncidentId());
            assertEquals("I-TEAM-2", secondResult.getIncidentId());
            assertEquals(List.of(team), firstResult.getSuitableTeams());
            assertEquals(List.of(team), secondResult.getSuitableTeams());
        }
    }

    @Test
    void reportsBackgroundTeamSearchFailuresThroughFuture() throws Exception {
        IncidentManager manager = new IncidentManager();
        RescueIncident pending = createIncident(manager, "I-TEAM-FAIL", false);
        TeamMatcher failingMatcher = new TeamMatcher() {
            @Override
            public List<RescueTeam> findSuitableTeams(
                    RescueIncident incident,
                    java.util.Collection<RescueTeam> teams
            ) {
                throw new IllegalStateException("Matching failed.");
            }
        };

        try (IncidentProcessor processor = new IncidentProcessor(
                manager,
                new PriorityCalculator(),
                failingMatcher,
                1
        )) {
            Future<IncidentProcessor.TeamSearchResult> future =
                    processor.searchSuitableTeams(List.of(pending), List.of())
                            .get(0);

            ExecutionException failure = assertThrows(
                    ExecutionException.class,
                    future::get
            );
            assertTrue(failure.getCause() instanceof IllegalStateException);
        }
    }

    private static IncidentProcessor.IncomingReport report(
            String animalId,
            String location,
            boolean immediateDanger
    ) {
        return new IncidentProcessor.IncomingReport(
                new Bird(
                        animalId,
                        "Hornbill",
                        2,
                        AnimalCondition.INJURED
                ),
                location,
                1,
                immediateDanger,
                "",
                "+94770000000"
        );
    }

    private static RescueIncident createIncident(
            IncidentManager manager,
            String incidentId,
            boolean immediateDanger
    ) {
        return manager.createIncident(
                incidentId,
                new Bird(
                        "A-" + incidentId,
                        "Hornbill",
                        2,
                        AnimalCondition.INJURED
                ),
                "Colombo",
                1,
                immediateDanger,
                "",
                "+94770000000",
                Priority.LOW
        );
    }

    private static void waitForOtherWorker(CountDownLatch workersStarted) {
        workersStarted.countDown();
        try {
            if (!workersStarted.await(3, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Tasks did not execute concurrently.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Background task was interrupted.", exception);
        }
    }
}
