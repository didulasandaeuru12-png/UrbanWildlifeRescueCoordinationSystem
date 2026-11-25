package test;

import main.concurrent.IncidentProcessor;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Priority;
import main.model.RescueIncident;
import main.service.IncidentManager;
import main.service.PriorityCalculator;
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
}
