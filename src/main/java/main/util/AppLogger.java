package main.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

//Writes structured application events to logs/application.log.
public final class AppLogger {
    private static final Logger LOGGER = createLogger();

    private AppLogger() {
    }

    public static void info(String event, String details) {
        LOGGER.info(format(event, details));
    }

    public static void warning(String event, String details) {
        LOGGER.warning(format(event, details));
    }

    public static void error(String event, String details, Throwable cause) {
        String causeDetails = cause == null ? "" : " | Error: "
                + cause.getClass().getSimpleName() + ": " + cause.getMessage();
        LOGGER.severe(format(event, details + causeDetails));
    }

    private static String format(String event, String details) {
        return safe(event) + " | " + safe(details);
    }

    private static String safe(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\p{Cntrl}]", " ");
    }

    private static Logger createLogger() {
        Logger logger = Logger.getLogger("main.application");
        logger.setUseParentHandlers(false);
        try {
            Path logFile = Path.of("logs", "application.log");
            Files.createDirectories(logFile.getParent());
            FileHandler handler = new FileHandler(logFile.toString(), true);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    return Instant.ofEpochMilli(record.getMillis()) + " | "
                            + record.getLevel().getName() + " | "
                            + record.getMessage() + System.lineSeparator();
                }
            });
            logger.addHandler(handler);
        } catch (IOException exception) {
            System.err.println("Could not initialize application logging: "
                    + exception.getMessage());
        }
        return logger;
    }
}
