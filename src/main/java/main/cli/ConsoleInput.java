package main.cli;

import main.model.AnimalCondition;
import main.model.IncidentStatus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Locale;

public class ConsoleInput {
    private final BufferedReader reader;
    private final PrintStream output;

    public ConsoleInput(BufferedReader reader, PrintStream output) {
        if (reader == null || output == null) {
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
            output.println("Please enter a value.");
        }
    }

    public String readOptional(String prompt) {
        return readLine(prompt).trim();
    }

    public int readPositiveInteger(String prompt) {
        return readIntegerAtLeast(prompt, 1, "greater than zero");
    }

    public int readNonNegativeInteger(String prompt) {
        return readIntegerAtLeast(prompt, 0, "zero or greater");
    }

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
                // The user receives a validation message below.
            }
            output.println("Enter a whole number " + requirement + ".");
        }
    }

    public int readMenuSelection() {
        String value = readLine("Select an option: ").trim();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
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
            output.println("Animal type must be Bird, Reptile or Mammal.");
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String value = readLine(prompt).trim();
            if (value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("y")) {
                return true;
            }
            if (value.equalsIgnoreCase("no") || value.equalsIgnoreCase("n")) {
                return false;
            }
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
                output.println(exception.getMessage());
            }
        }
    }

    public IncidentStatus readIncidentStatus() {
        while (true) {
            try {
                return IncidentStatus.fromString(
                        readLine("New status (Assigned, In Progress, Completed, Rejected): ")
                );
            } catch (IllegalArgumentException exception) {
                output.println(exception.getMessage());
            }
        }
    }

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
        private ConsoleReadException(String message, IOException cause) {
            super(message, cause);
        }
    }

    public static final class EndOfInputException extends RuntimeException {
        private EndOfInputException() {
            super("Console input has ended.");
        }
    }
}
