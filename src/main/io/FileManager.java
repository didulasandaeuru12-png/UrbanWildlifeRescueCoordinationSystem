package main.io;

import main.exception.DuplicateIncidentException;
import main.exception.FileOperationException;
import main.exception.InvalidCsvDataException;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Equipment;
import main.model.IncidentStatus;
import main.model.Mammal;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.RescueTeamMember;
import main.model.Reptile;
import main.model.TeamStatus;
import main.service.IncidentValidator;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FileManager {
    private static final List<String> INCIDENT_HEADERS = List.of(
            "incidentId",
            "animalId",
            "animalType",
            "species",
            "animalAge",
            "animalCondition",
            "location",
            "animalCount",
            "immediateDanger",
            "specialRequirements",
            "reporterContact",
            "priority",
            "status",
            "assignedTeamId"
    );

    private static final List<String> TEAM_HEADERS = List.of(
            "teamId",
            "teamName",
            "supportedAnimalCategories",
            "rescueSkills",
            "equipment",
            "maxSimultaneousIncidents",
            "currentWorkload",
            "status",
            "members"
    );

    private final Path dataDirectory;
    private final Map<String, RescueTeam> loadedTeams = new LinkedHashMap<>();
    private final IncidentValidator incidentValidator = new IncidentValidator();

    public FileManager() {
        this(Path.of("data"));
    }

    public FileManager(Path dataDirectory) {
        if (dataDirectory == null) {
            throw new IllegalArgumentException("Data directory cannot be null.");
        }
        this.dataDirectory = dataDirectory;
    }

    public List<RescueIncident> loadIncidents() {
        return loadIncidents(dataDirectory.resolve("incidents.csv"));
    }

    public synchronized List<RescueIncident> loadIncidents(Path csvPath) {
        List<List<String>> rows = readCsv(csvPath, INCIDENT_HEADERS, "incident");
        Map<String, RescueIncident> incidents = new LinkedHashMap<>();

        for (int rowIndex = 1; rowIndex < rows.size(); rowIndex++) {
            int lineNumber = rowIndex + 1;
            List<String> fields = rows.get(rowIndex);
            RescueIncident incident;
            try {
                Animal animal = createAnimal(fields, lineNumber);
                String teamId = fields.get(13).trim();
                RescueTeam assignedTeam = null;
                if (!teamId.isEmpty()) {
                    assignedTeam = loadedTeams.get(teamId);
                    if (assignedTeam == null) {
                        throw invalidRecord(
                                "assignedTeamId references an unknown team '"
                                        + teamId + "'",
                                lineNumber
                        );
                    }
                }

                IncidentStatus status = parseValue(
                        () -> IncidentStatus.fromString(fields.get(12)),
                        "status",
                        lineNumber
                );
                incident = new RescueIncident(
                        required(fields.get(0), "incidentId", lineNumber),
                        animal,
                        fields.get(6),
                        parseInteger(fields.get(7), "animalCount", lineNumber),
                        parseBoolean(fields.get(8), "immediateDanger", lineNumber),
                        fields.get(9),
                        fields.get(10),
                        parseValue(
                                () -> Priority.fromString(fields.get(11)),
                                "priority",
                                lineNumber
                        ),
                        status,
                        assignedTeam
                );
                incidentValidator.validateReport(
                        incident.getAnimal(),
                        incident.getLocation(),
                        incident.getAnimalCount(),
                        incident.hasImmediateDanger(),
                        incident.getSpecialRequirements(),
                        incident.getReporterContact(),
                        incident.getPriority()
                );
                if (!incident.validateIncident()) {
                    throw invalidRecord("incident contains invalid data", lineNumber);
                }
            } catch (InvalidCsvDataException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                throw invalidRecord(exception.getMessage(), lineNumber, exception);
            }

            if (incidents.putIfAbsent(incident.getIncidentId(), incident) != null) {
                throw new DuplicateIncidentException(
                        "Duplicate incident ID '" + incident.getIncidentId()
                                + "' in " + csvPath + " at line " + lineNumber + "."
                );
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(incidents.values()));
    }

    public List<RescueTeam> loadTeams() {
        return loadTeams(dataDirectory.resolve("teams.csv"));
    }

    public synchronized List<RescueTeam> loadTeams(Path csvPath) {
        List<List<String>> rows = readCsv(csvPath, TEAM_HEADERS, "team");
        Map<String, RescueTeam> teams = new LinkedHashMap<>();

        for (int rowIndex = 1; rowIndex < rows.size(); rowIndex++) {
            int lineNumber = rowIndex + 1;
            List<String> fields = rows.get(rowIndex);
            RescueTeam team;
            try {
                int capacity = parseInteger(
                        fields.get(5), "maxSimultaneousIncidents", lineNumber);
                int workload = parseInteger(
                        fields.get(6), "currentWorkload", lineNumber);
                TeamStatus status = parseValue(
                        () -> TeamStatus.fromString(fields.get(7)),
                        "status",
                        lineNumber
                );
                team = new RescueTeam(
                        required(fields.get(0), "teamId", lineNumber),
                        required(fields.get(1), "teamName", lineNumber),
                        status,
                        capacity
                );
                team.setCurrentWorkload(workload);
                team.setTeamStatus(status);
                addDelimitedValues(
                        fields.get(2),
                        team::addSupportedAnimalCategory,
                        "supportedAnimalCategories",
                        lineNumber
                );
                addDelimitedValues(
                        fields.get(3),
                        team::addRescueSkill,
                        "rescueSkills",
                        lineNumber
                );
                parseEquipment(fields.get(4), team, lineNumber);
                parseMembers(fields.get(8), team, lineNumber);
                if (!team.validateTeam()) {
                    throw invalidRecord("team contains invalid data", lineNumber);
                }
            } catch (InvalidCsvDataException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                throw invalidRecord(exception.getMessage(), lineNumber, exception);
            }

            if (teams.putIfAbsent(team.getTeamId(), team) != null) {
                throw new InvalidCsvDataException(
                        "Duplicate team ID '" + team.getTeamId()
                                + "' in " + csvPath + " at line " + lineNumber + "."
                );
            }
        }

        loadedTeams.clear();
        loadedTeams.putAll(teams);
        return Collections.unmodifiableList(new ArrayList<>(teams.values()));
    }

    private List<List<String>> readCsv(
            Path csvPath,
            List<String> expectedHeaders,
            String dataType
    ) {
        if (csvPath == null) {
            throw new IllegalArgumentException("CSV path cannot be null.");
        }

        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader =
                     Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                if (line.trim().isEmpty()) {
                    continue;
                }
                List<String> fields = parseCsvLine(line, csvPath, lineNumber);
                if (rows.isEmpty()) {
                    validateHeaders(fields, expectedHeaders, csvPath, dataType);
                } else if (fields.size() != expectedHeaders.size()) {
                    throw new InvalidCsvDataException(
                            "Expected " + expectedHeaders.size() + " columns for "
                                    + dataType + " data in " + csvPath + " at line "
                                    + lineNumber + " but found " + fields.size() + "."
                    );
                }
                rows.add(fields);
            }
        } catch (NoSuchFileException exception) {
            throw new FileOperationException(
                    "CSV file not found: " + csvPath, exception);
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not read CSV file: " + csvPath, exception);
        }

        if (rows.isEmpty()) {
            throw new InvalidCsvDataException(
                    "CSV file is empty and has no header: " + csvPath
            );
        }
        return rows;
    }

    private static void validateHeaders(
            List<String> actualHeaders,
            List<String> expectedHeaders,
            Path csvPath,
            String dataType
    ) {
        List<String> normalizedHeaders = new ArrayList<>();
        for (String header : actualHeaders) {
            normalizedHeaders.add(header.trim());
        }
        if (!normalizedHeaders.equals(expectedHeaders)) {
            throw new InvalidCsvDataException(
                    "Invalid " + dataType + " CSV headers in " + csvPath
                            + ". Expected: " + String.join(",", expectedHeaders)
                            + ". Found: " + String.join(",", normalizedHeaders) + "."
            );
        }
    }

    private static List<String> parseCsvLine(
            String line,
            Path csvPath,
            int lineNumber
    ) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean quoteClosed = false;

        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);
            if (inQuotes) {
                if (character == '"') {
                    if (index + 1 < line.length() && line.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        inQuotes = false;
                        quoteClosed = true;
                    }
                } else {
                    field.append(character);
                }
            } else if (character == ',') {
                fields.add(field.toString());
                field.setLength(0);
                quoteClosed = false;
            } else if (character == '"' && field.length() == 0 && !quoteClosed) {
                inQuotes = true;
            } else if (quoteClosed && !Character.isWhitespace(character)) {
                throw new InvalidCsvDataException(
                        "Unexpected character after quoted value in " + csvPath
                                + " at line " + lineNumber + "."
                );
            } else {
                field.append(character);
            }
        }

        if (inQuotes) {
            throw new InvalidCsvDataException(
                    "Unclosed quoted value in " + csvPath + " at line "
                            + lineNumber + "."
            );
        }
        fields.add(field.toString());
        return fields;
    }

    private Animal createAnimal(List<String> fields, int lineNumber) {
        String animalId = required(fields.get(1), "animalId", lineNumber);
        String animalType = required(fields.get(2), "animalType", lineNumber);
        String species = required(fields.get(3), "species", lineNumber);
        int age = parseInteger(fields.get(4), "animalAge", lineNumber);
        AnimalCondition condition = parseValue(
                () -> AnimalCondition.fromString(fields.get(5)),
                "animalCondition",
                lineNumber
        );

        switch (animalType.trim().toLowerCase()) {
            case "bird":
                return new Bird(animalId, species, age, condition);
            case "reptile":
                return new Reptile(animalId, species, age, condition);
            case "mammal":
                return new Mammal(animalId, species, age, condition);
            default:
                throw invalidRecord(
                        "unsupported animalType '" + animalType
                                + "'; expected Bird, Reptile or Mammal",
                        lineNumber
                );
        }
    }

    private void parseEquipment(
            String value,
            RescueTeam team,
            int lineNumber
    ) {
        for (String item : splitEntries(value)) {
            String[] parts = item.split("\\|", -1);
            if (parts.length != 4) {
                throw invalidRecord(
                        "equipment entries must use id|name|usage|quantity",
                        lineNumber
                );
            }
            Equipment equipment = new Equipment(
                    required(parts[0], "equipment ID", lineNumber),
                    required(parts[1], "equipment name", lineNumber),
                    required(parts[2], "equipment usage", lineNumber),
                    parseInteger(parts[3], "equipment quantity", lineNumber)
            );
            if (!team.addEquipment(equipment)) {
                throw invalidRecord(
                        "duplicate equipment ID '" + equipment.getEquipmentId() + "'",
                        lineNumber
                );
            }
        }
    }

    private void parseMembers(String value, RescueTeam team, int lineNumber) {
        for (String item : splitEntries(value)) {
            String[] parts = item.split("\\|", -1);
            if (parts.length != 4) {
                throw invalidRecord(
                        "member entries must use id|name|position|phone",
                        lineNumber
                );
            }
            RescueTeamMember member = new RescueTeamMember(
                    required(parts[0], "member ID", lineNumber),
                    required(parts[1], "member name", lineNumber),
                    required(parts[2], "member position", lineNumber),
                    required(parts[3], "member phone", lineNumber)
            );
            if (!team.addTeamMember(member)) {
                throw invalidRecord(
                        "duplicate member ID '" + member.getMemberId() + "'",
                        lineNumber
                );
            }
        }
    }

    private static void addDelimitedValues(
            String value,
            java.util.function.Function<String, Boolean> add,
            String fieldName,
            int lineNumber
    ) {
        for (String entry : splitEntries(value)) {
            if (!add.apply(required(entry, fieldName, lineNumber))) {
                throw invalidRecord(
                        "duplicate value '" + entry.trim() + "' in " + fieldName,
                        lineNumber
                );
            }
        }
    }

    private static List<String> splitEntries(String value) {
        if (value == null || value.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.asList(value.split(";", -1));
    }

    private static int parseInteger(String value, String field, int lineNumber) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw invalidRecord(
                    "field '" + field + "' must be a whole number",
                    lineNumber,
                    exception
            );
        }
    }

    private static boolean parseBoolean(
            String value,
            String field,
            int lineNumber
    ) {
        String normalized = value.trim().toLowerCase();
        if ("true".equals(normalized)) {
            return true;
        }
        if ("false".equals(normalized)) {
            return false;
        }
        throw invalidRecord(
                "field '" + field + "' must be true or false",
                lineNumber
        );
    }

    private static String required(String value, String field, int lineNumber) {
        if (value == null || value.trim().isEmpty()) {
            throw invalidRecord("required field '" + field + "' is empty", lineNumber);
        }
        return value.trim();
    }

    private static <T> T parseValue(
            ValueParser<T> parser,
            String field,
            int lineNumber
    ) {
        try {
            return parser.parse();
        } catch (RuntimeException exception) {
            throw invalidRecord(
                    "invalid value for '" + field + "': " + exception.getMessage(),
                    lineNumber,
                    exception
            );
        }
    }

    private static InvalidCsvDataException invalidRecord(
            String message,
            int lineNumber
    ) {
        return new InvalidCsvDataException(
                "Invalid CSV record at line " + lineNumber + ": " + message + "."
        );
    }

    private static InvalidCsvDataException invalidRecord(
            String message,
            int lineNumber,
            Throwable cause
    ) {
        return new InvalidCsvDataException(
                "Invalid CSV record at line " + lineNumber + ": " + message + ".",
                cause
        );
    }

    @FunctionalInterface
    private interface ValueParser<T> {
        T parse();
    }
}
