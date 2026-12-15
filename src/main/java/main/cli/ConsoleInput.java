package main.cli;

import main.model.AnimalCondition;
import main.model.IncidentStatus;
import main.util.AppLogger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Locale;

public class ConsoleInput {
    private final BufferedReader reader;
    private final PrintStream output;

    // Handles console input.
    public ConsoleInput(BufferedReader reader, PrintStream output) {
        if (reader == null || output == null) {
            // Handles illegal argument exception.
            throw new IllegalArgumentException(
                    "Console reader and output cannot be null."
            );
        }
        this.reader = reader;
        this.output = output;
    }

    public String readRequired(String prompt) {

        while (true) {
            String value = readLine(prompt);
            if (!value.trim().isEmpty()) {
                return value.trim();
            }
            AppLogger.warning("INVALID_INPUT", "A required value was blank.");
            output.println("Please enter a value.");
        }
    }

    public String readOptional(String prompt) {
        return readLine(prompt).trim();
    }

    // Reads or checks read positive integer.
    public int readPositiveInteger(String prompt) {
        return readIntegerAtLeast(prompt, 1, "greater than zero");
    }

    // Reads or checks read non negative integer.
    public int readNonNegativeInteger(String prompt) {
        return readIntegerAtLeast(prompt, 0, "zero or greater");
    }

    // Reads or checks read integer at least.
    private int readIntegerAtLeast(
            String prompt,
            int minimum,
            String requirement
    ) {

        while (true) {
            String value = readLine(prompt).trim();
            try {
                int parsed = Integer.parseInt(value);
                if (parsed >= minimum) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
            }
            AppLogger.warning("INVALID_INPUT",
                    "Expected a whole number " + requirement + ".");
            output.println("Enter a whole number " + requirement + ".");
        }
    }

    public int readMenuSelection() {
        String value = readLine("Select an option: ").trim();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            AppLogger.warning("INVALID_INPUT",
                    "Menu selection was not a whole number.");
            return -1;
        }
    }

    public String readAnimalType() {
        while (true) {
            String value = readRequired(
                    "Animal type (Bird, Reptile or Mammal): "
            ).toLowerCase(Locale.ROOT);
            if (value.equals("bird")
                    || value.equals("reptile")
                    || value.equals("mammal")) {
                return value;
            }
            AppLogger.warning("INVALID_INPUT", "Unsupported animal type.");
            output.println("Animal type must be Bird, Reptile or Mammal.");
        }
    }

    // Reads or checks read yes and no.
    public boolean readYesNo(String prompt) {
        while (true) {
            String value = readLine(prompt).trim();
            if (value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("y")) {
                return true;
            }
            if (value.equalsIgnoreCase("no") || value.equalsIgnoreCase("n")) {
                return false;
            }
            AppLogger.warning("INVALID_INPUT", "Expected Yes or No.");
            output.println("Enter Yes or No.");
        }
    }

    public AnimalCondition readAnimalCondition() {
        while (true) {
            try {
                return AnimalCondition.fromString(
                        readLine("Animal condition (Injured, Trapped, Displaced, Abandoned): ")
                );
            } catch (IllegalArgumentException exception) {
                AppLogger.warning("INVALID_INPUT",
                        "Unsupported animal condition.");
                output.println(exception.getMessage());
            }
        }
    }

    // Reads or checks read incident status.
    public IncidentStatus readIncidentStatus() {
        while (true) {
            try {
                return IncidentStatus.fromString(
                        readLine("New status (Assigned, In Progress, Completed, Rejected): ")
                );
            } catch (IllegalArgumentException exception) {
                AppLogger.warning("INVALID_INPUT",
                        "Unsupported incident status.");
                output.println(exception.getMessage());
            }
        }
    }

    // Reads or checks read line.
    private String readLine(String prompt) {
        output.print(prompt);
        output.flush();
        try {
            String value = reader.readLine();
            if (value == null) {
                throw new EndOfInputException();
            }
            return value;
        } catch (IOException exception) {
            throw new ConsoleReadException(
                    "Could not read console input.", exception
            );
        }
    }

    public static final class ConsoleReadException extends RuntimeException {
        // Handles console read exception.
        private ConsoleReadException(String message, IOException cause) {
            super(message, cause);
        }
    }

    public static final class EndOfInputException extends RuntimeException {
        // Handles end of input exception.
        private EndOfInputException() {
            super("Console input has ended.");
        }
    }
}
