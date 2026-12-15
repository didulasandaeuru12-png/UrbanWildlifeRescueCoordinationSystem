package main.io;

import main.exception.DuplicateIncidentException;
import main.exception.FileOperationException;
import main.exception.InvalidCsvDataException;
import main.exception.InvalidTeamException;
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
import main.service.IncidentManager;
import main.service.IncidentValidator;
import main.service.ReportGenerator;
import main.util.AppLogger;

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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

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
            "assignedTeamId",
            "reportedDate",
            "rejectionReason",
            "reservedEquipmentIds"
    );
    private static final List<String> PRE_RESERVATION_INCIDENT_HEADERS =
            List.of("incidentId", "animalId", "animalType", "species",
                    "animalAge", "animalCondition", "location", "animalCount",
                    "immediateDanger", "specialRequirements", "reporterContact",
                    "priority", "status", "assignedTeamId", "reportedDate",
                    "rejectionReason");
    private static final List<String> LEGACY_INCIDENT_HEADERS =
            List.of("incidentId", "animalId", "animalType", "species",
                    "animalAge", "animalCondition", "location", "animalCount",
                    "immediateDanger", "specialRequirements", "reporterContact",
                    "priority", "status", "assignedTeamId");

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
    private static final ConcurrentMap<Path, ReentrantLock> FILE_LOCKS =
            new ConcurrentHashMap<>();

    private final Path dataDirectory;
    private final Map<String, RescueTeam> loadedTeams = new LinkedHashMap<>();
    private final IncidentValidator incidentValidator = new IncidentValidator();
    private String documentId = "";
    private String documentName = "";
    private LocalDate generatedDate;

    public FileManager() {
        this(Path.of("data"));
    }

    public FileManager(Path dataDirectory) {
        if (dataDirectory == null) {
            throw new IllegalArgumentException("Data directory cannot be null.");
        }
        this.dataDirectory = dataDirectory;
    }

    //load incidents.
    public List<RescueIncident> loadIncidents() {
        return loadIncidents(dataDirectory.resolve("incidents.csv"));
    }

    //load existing incident from csv.
    public List<RescueIncident> loadExistingIncidentFromCSV() {
        return loadIncidents();
    }

    //load incidents.
    public synchronized List<RescueIncident> loadIncidents(Path csvPath) {
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            try {
                return loadIncidentsLocked(normalizedPath);
            } catch (RuntimeException exception) {
                AppLogger.error("CSV_FILE_LOAD_FAILED",
                        "File: " + normalizedPath, exception);
                throw exception;
            }
        } finally {
            lock.unlock();
        }
    }

    //load incidents locked.
    private List<RescueIncident> loadIncidentsLocked(Path csvPath) {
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
                if (fields.size() > 14 && !fields.get(14).isBlank()) {
                    try {
                        incident.setReportedDate(LocalDate.parse(fields.get(14)));
                    } catch (DateTimeParseException exception) {
                        throw invalidRecord("field 'reportedDate' must use YYYY-MM-DD",
                                lineNumber, exception);
                    }
                }
                if (fields.size() > 15) {
                    incident.setRejectionReason(fields.get(15));
                }
                if (fields.size() > 16 && !fields.get(16).isBlank()) {
                    if (assignedTeam == null) {
                        throw invalidRecord(
                                "reserved equipment requires an assigned team",
                                lineNumber);
                    }
                    List<String> reservedIds = new ArrayList<>();
                    for (String equipmentId : fields.get(16).split(";", -1)) {
                        String requiredId = required(
                                equipmentId, "reserved equipment ID", lineNumber);
                        boolean belongsToTeam = assignedTeam.getAvailableEquipment()
                                .stream().anyMatch(item -> item.getEquipmentId()
                                        .equals(requiredId));
                        if (!belongsToTeam) {
                            throw invalidRecord(
                                    "reserved equipment ID '" + requiredId
                                            + "' is not registered with assigned team",
                                    lineNumber);
                        }
                        reservedIds.add(requiredId);
                    }
                    incident.setReservedEquipmentIds(reservedIds);
                }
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
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + exception.getMessage());
                throw exception;
            } catch (RuntimeException exception) {
                InvalidCsvDataException invalid = invalidRecord(
                        exception.getMessage(), lineNumber, exception);
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + invalid.getMessage());
                throw invalid;
            }

            if (incidents.putIfAbsent(incident.getIncidentId(), incident) != null) {
                DuplicateIncidentException duplicate = new DuplicateIncidentException(
                        "Duplicate incident ID '" + incident.getIncidentId()
                                + "' in " + csvPath + " at line "
                                + lineNumber + "."
                );
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + duplicate.getMessage());
                throw duplicate;
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(incidents.values()));
    }

    //save incident.
    public void saveIncident(RescueIncident incident) {
        saveIncident(dataDirectory.resolve("incidents.csv"), incident);
    }

    //save new incident.
    public void saveNewIncident(RescueIncident incident) {
        saveIncident(incident);
    }

    //save incident.
    public synchronized void saveIncident(
            Path csvPath,
            RescueIncident incident
    ) {
        validateIncidentForSaving(incident);
        cacheAssignedTeam(incident);
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            List<RescueIncident> existing = readIncidentsForWriting(normalizedPath);
            for (RescueIncident savedIncident : existing) {
                if (savedIncident.getIncidentId().equals(incident.getIncidentId())) {
                    throw new DuplicateIncidentException(
                            "Incident '" + incident.getIncidentId()
                                    + "' is already saved in " + normalizedPath + "."
                    );
                }
            }
            existing.add(incident);
            writeIncidentsAtomically(normalizedPath, existing);
        } finally {
            lock.unlock();
        }
    }

    // Updates incident.
    public void updateIncident(RescueIncident incident) {
        updateIncident(dataDirectory.resolve("incidents.csv"), incident);
    }

    // Updates incident.
    public synchronized void updateIncident(
            Path csvPath,
            RescueIncident incident
    ) {
        validateIncidentForSaving(incident);
        cacheAssignedTeam(incident);
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            List<RescueIncident> existing = readIncidentsForWriting(normalizedPath);
            int matchIndex = -1;
            for (int index = 0; index < existing.size(); index++) {
                if (existing.get(index).getIncidentId()
                        .equals(incident.getIncidentId())) {
                    if (matchIndex >= 0) {
                        throw new DuplicateIncidentException(
                                "Duplicate incident ID '" + incident.getIncidentId()
                                        + "' already exists in " + normalizedPath + "."
                        );
                    }
                    matchIndex = index;
                }
            }
            if (matchIndex < 0) {
                throw new InvalidCsvDataException(
                        "Cannot update incident '" + incident.getIncidentId()
                                + "' because it is not present in " + normalizedPath + "."
                );
            }
            existing.set(matchIndex, incident);
            writeIncidentsAtomically(normalizedPath, existing);
        } finally {
            lock.unlock();
        }
    }

    //save team assignment.
    public void saveTeamAssignment(RescueIncident incident) {
        saveTeamAssignment(dataDirectory.resolve("incidents.csv"), incident);
    }

    //save team assignment.
    public void saveTeamAssignment(
            Path csvPath,
            RescueIncident incident
    ) {
        if (incident == null || incident.getAssignedTeam() == null) {
            throw new IllegalArgumentException(
                    "A rescue team must be assigned before saving the assignment."
            );
        }
        if (incident.getStatus() != IncidentStatus.ASSIGNED
                && incident.getStatus() != IncidentStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "Team assignments can only be saved for assigned or in-progress incidents."
            );
        }
        updateIncident(csvPath, incident);
    }

    //save incident status.
    public void saveIncidentStatus(RescueIncident incident) {
        saveIncidentStatus(dataDirectory.resolve("incidents.csv"), incident);
    }

    //save incident status.
    public void saveIncidentStatus(Path csvPath, RescueIncident incident) {
        updateIncident(csvPath, incident);
    }

    //load teams.
    public List<RescueTeam> loadTeams() {
        return loadTeams(dataDirectory.resolve("teams.csv"));
    }

    //load rescue team info from csv.
    public List<RescueTeam> loadRescueTeamInfoFromCSV() {
        return loadTeams();
    }

    //load teams.
    public synchronized List<RescueTeam> loadTeams(Path csvPath) {
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            try {
                return loadTeamsLocked(normalizedPath);
            } catch (RuntimeException exception) {
                AppLogger.error("CSV_FILE_LOAD_FAILED",
                        "File: " + normalizedPath, exception);
                throw exception;
            }
        } finally {
            lock.unlock();
        }
    }

    //load teams locked.
    private List<RescueTeam> loadTeamsLocked(Path csvPath) {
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
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + exception.getMessage());
                throw exception;
            } catch (RuntimeException exception) {
                InvalidCsvDataException invalid = invalidRecord(
                        exception.getMessage(), lineNumber, exception);
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + invalid.getMessage());
                throw invalid;
            }

            if (teams.putIfAbsent(team.getTeamId(), team) != null) {
                InvalidCsvDataException invalid = new InvalidCsvDataException(
                        "Duplicate team ID '" + team.getTeamId()
                                + "' in " + csvPath + " at line "
                                + lineNumber + "."
                );
                AppLogger.warning("CSV_INVALID_DATA",
                        "File: " + csvPath + " | " + invalid.getMessage());
                throw invalid;
            }
        }

        loadedTeams.clear();
        loadedTeams.putAll(teams);
        return Collections.unmodifiableList(new ArrayList<>(teams.values()));
    }

    //save team.
    public void saveTeam(RescueTeam team) {
        saveTeam(dataDirectory.resolve("teams.csv"), team);
    }

    //save team.
    public synchronized void saveTeam(Path csvPath, RescueTeam team) {
        validateTeamForSaving(team);
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            List<RescueTeam> existing = readTeamsForWriting(normalizedPath);
            for (RescueTeam savedTeam : existing) {
                if (savedTeam.getTeamId().equals(team.getTeamId())) {
                    throw new InvalidTeamException(
                            "Team '" + team.getTeamId()
                                    + "' is already saved in " + normalizedPath + "."
                    );
                }
            }
            existing.add(team);
            writeTeamsAtomically(normalizedPath, existing);
            loadedTeams.put(team.getTeamId(), team);
        } finally {
            lock.unlock();
        }
    }

    // Updates team.
    public void updateTeam(RescueTeam team) {
        updateTeam(dataDirectory.resolve("teams.csv"), team);
    }

    //generate completed incident report.
    public Path generateCompletedIncidentReport() {
        Path report = createReportGenerator().generateCompletedIncidentReport();
        rememberReport(report);
        return report;
    }

    //generate pending incident report.
    public Path generatePendingIncidentReport() {
        Path report = createReportGenerator().generatePendingIncidentReport();
        rememberReport(report);
        return report;
    }

    //view report.
    public List<String> viewReport(Path reportPath) {
        Path safePath = validateReportPath(reportPath);
        try {
            return Files.readAllLines(safePath, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not read report file " + safePath + ".", exception);
        }
    }

    //delete report.
    public boolean deleteReport(Path reportPath) {
        Path safePath = validateReportPath(reportPath);
        try {
            return Files.deleteIfExists(safePath);
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not delete report file " + safePath + ".", exception);
        }
    }

    // Returns get document id.
    public synchronized String getDocumentId() {
        return documentId;
    }

    // Returns get document name.
    public synchronized String getDocumentName() {
        return documentName;
    }

    // Returns get generated date.
    public synchronized LocalDate getGeneratedDate() {
        return generatedDate;
    }

    //create report generator.
    private ReportGenerator createReportGenerator() {
        Path teamsFile = dataDirectory.resolve("teams.csv");
        if (Files.exists(teamsFile)) {
            loadTeams(teamsFile);
        }
        IncidentManager manager = new IncidentManager();
        Path incidentsFile = dataDirectory.resolve("incidents.csv");
        if (Files.exists(incidentsFile)) {
            for (RescueIncident incident : loadIncidents(incidentsFile)) {
                manager.addIncident(incident);
            }
        }
        return new ReportGenerator(manager, dataDirectory.resolve("reports"));
    }

    //remember report.
    private synchronized void rememberReport(Path reportPath) {
        documentId = UUID.randomUUID().toString();
        documentName = reportPath.getFileName().toString();
        generatedDate = LocalDate.now();
    }

    //validate report path.
    private Path validateReportPath(Path reportPath) {
        if (reportPath == null) {
            throw new IllegalArgumentException("Report path cannot be null.");
        }
        Path reportsDirectory = dataDirectory.resolve("reports")
                .toAbsolutePath().normalize();
        Path normalizedPath = reportPath.toAbsolutePath().normalize();
        if (!normalizedPath.startsWith(reportsDirectory)) {
            throw new IllegalArgumentException(
                    "Report operations are limited to the reports directory.");
        }
        return normalizedPath;
    }

    // Updates team.
    public synchronized void updateTeam(Path csvPath, RescueTeam team) {
        validateTeamForSaving(team);
        Path normalizedPath = normalizePath(csvPath);
        ReentrantLock lock = lockFor(normalizedPath);
        lock.lock();
        try {
            List<RescueTeam> existing = readTeamsForWriting(normalizedPath);
            int matchIndex = -1;
            for (int index = 0; index < existing.size(); index++) {
                if (existing.get(index).getTeamId().equals(team.getTeamId())) {
                    if (matchIndex >= 0) {
                        throw new InvalidCsvDataException(
                                "Duplicate team ID '" + team.getTeamId()
                                        + "' already exists in " + normalizedPath + "."
                        );
                    }
                    matchIndex = index;
                }
            }
            if (matchIndex < 0) {
                throw new InvalidTeamException(
                        "Cannot update team '" + team.getTeamId()
                                + "' because it is not present in " + normalizedPath + "."
                );
            }
            existing.set(matchIndex, team);
            writeTeamsAtomically(normalizedPath, existing);
            loadedTeams.put(team.getTeamId(), team);
            AppLogger.info("TEAM_UPDATED", "Team ID: " + team.getTeamId());
        } finally {
            lock.unlock();
        }
    }

    //read csv.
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
                if (fields.stream().allMatch(String::isBlank)) {
                    throw new InvalidCsvDataException(
                            "Empty CSV record in " + csvPath + " at line "
                                    + lineNumber + "."
                    );
                }
                if (rows.isEmpty()) {
                    validateHeaders(fields, expectedHeaders, csvPath, dataType);
                } else if (fields.size() != rows.get(0).size()) {
                    throw new InvalidCsvDataException(
                            "Expected " + rows.get(0).size() + " columns for "
                                    + dataType + " data in " + csvPath + " at line "
                                    + lineNumber + " but found " + fields.size() + "."
                    );
                }
                rows.add(fields);
            }
        } catch (InvalidCsvDataException exception) {
            AppLogger.warning("CSV_INVALID_DATA",
                    "File: " + csvPath + " | " + exception.getMessage());
            throw exception;
        } catch (NoSuchFileException exception) {
            throw new FileOperationException(
                    "CSV file not found: " + csvPath, exception);
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not read CSV file: " + csvPath, exception);
        }

        if (rows.isEmpty()) {
            InvalidCsvDataException invalid = new InvalidCsvDataException(
                    "CSV file is empty and has no header: " + csvPath
            );
            AppLogger.warning("CSV_INVALID_DATA",
                    "File: " + csvPath + " | " + invalid.getMessage());
            throw invalid;
        }
        AppLogger.info("CSV_FILE_LOADED", "File: " + csvPath);
        return rows;
    }

    //validate headers.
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
        boolean validHeaders = normalizedHeaders.equals(expectedHeaders)
                || ("incident".equals(dataType)
                && normalizedHeaders.equals(PRE_RESERVATION_INCIDENT_HEADERS))
                || ("incident".equals(dataType)
                && normalizedHeaders.equals(LEGACY_INCIDENT_HEADERS));
        if (!validHeaders) {
            throw new InvalidCsvDataException(
                    "Invalid " + dataType + " CSV headers in " + csvPath
                            + ". Expected: " + String.join(",", expectedHeaders)
                            + ". Found: " + String.join(",", normalizedHeaders) + "."
            );
        }
    }

    //parse csv line.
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

    //create animal.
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

        switch (animalType.trim().toLowerCase(Locale.ROOT)) {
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

    //parse equipment.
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

    //parse members.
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

    // Updates add delimited values.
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

    //split entries.
    private static List<String> splitEntries(String value) {
        if (value == null || value.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.asList(value.split(";", -1));
    }

    // Handles parse integer.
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

    //parse boolean.
    private static boolean parseBoolean(
            String value,
            String field,
            int lineNumber
    ) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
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

    //required.
    private static String required(String value, String field, int lineNumber) {
        if (value == null || value.trim().isEmpty()) {
            throw invalidRecord("required field '" + field + "' is empty", lineNumber);
        }
        return value.trim();
    }

    //parse value.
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

    //invalid record.
    private static InvalidCsvDataException invalidRecord(
            String message,
            int lineNumber
    ) {
        return new InvalidCsvDataException(
                "Invalid CSV record at line " + lineNumber + ": " + message + "."
        );
    }

    //invalid record.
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

    //read incidents for writing.
    private List<RescueIncident> readIncidentsForWriting(Path csvPath) {
        return readRecordsForWriting(csvPath, this::loadIncidents);
    }

    // read teams for writing.
    private List<RescueTeam> readTeamsForWriting(Path csvPath) {
        return readRecordsForWriting(csvPath, this::loadTeams);
    }

    //read records for writing.
    private <T> List<T> readRecordsForWriting(
            Path csvPath,
            Function<Path, List<T>> loader
    ) {
        try {
            if (!Files.exists(csvPath) || Files.size(csvPath) == 0) {
                return new ArrayList<>();
            }
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not inspect CSV file: " + csvPath, exception);
        }
        return new ArrayList<>(loader.apply(csvPath));
    }

    //validate team for saving.
    private static void validateTeamForSaving(RescueTeam team) {
        if (team == null || !team.validateTeam()) {
            AppLogger.warning("TEAM_VALIDATION_FAILED",
                    "Cannot save a null or invalid rescue team.");
            throw new InvalidTeamException(
                    "Cannot save a null or invalid rescue team."
            );
        }
    }

    //validate incident for saving.
    private void validateIncidentForSaving(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null.");
        }
        synchronized (incident) {
            Animal animal = incident.getAnimal();
            synchronized (animal) {
                if (!incident.validateIncident()) {
                    throw new InvalidCsvDataException(
                            "Cannot save an incomplete or invalid incident."
                    );
                }
                incidentValidator.validateReport(
                        animal,
                        incident.getLocation(),
                        incident.getAnimalCount(),
                        incident.hasImmediateDanger(),
                        incident.getSpecialRequirements(),
                        incident.getReporterContact(),
                        incident.getPriority()
                );
            }
        }
    }

    //cache assigned team.
    private void cacheAssignedTeam(RescueIncident incident) {
        synchronized (incident) {
            if (incident.getAssignedTeam() != null) {
                loadedTeams.put(
                        incident.getAssignedTeam().getTeamId(),
                        incident.getAssignedTeam()
                );
            }
        }
    }

    //write incidents atomically.
    private void writeIncidentsAtomically(
            Path csvPath,
            List<RescueIncident> incidents
    ) {
        writeRecordsAtomically(
                csvPath, INCIDENT_HEADERS, incidents, FileManager::serializeIncident);
    }

    //write teams atomically.
    private void writeTeamsAtomically(
            Path csvPath,
            List<RescueTeam> teams
    ) {
        writeRecordsAtomically(
                csvPath, TEAM_HEADERS, teams, FileManager::serializeTeam);
    }

    //write records atomically.
    private <T> void writeRecordsAtomically(
            Path csvPath,
            List<String> headers,
            List<T> records,
            Function<T, String> serializer
    ) {
        Path parent = csvPath.getParent();
        Path temporaryFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            temporaryFile = Files.createTempFile(
                    parent,
                    csvPath.getFileName().toString(),
                    ".tmp"
            );

            List<String> lines = new ArrayList<>();
            lines.add(String.join(",", headers));
            for (T record : records) {
                lines.add(serializer.apply(record));
            }
            Files.write(temporaryFile, lines, StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporaryFile,
                        csvPath,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporaryFile,
                        csvPath,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }
            AppLogger.info("CSV_FILE_SAVED", "File: " + csvPath);
        } catch (IOException exception) {
            AppLogger.error("CSV_FILE_SAVE_FAILED", "File: " + csvPath,
                    exception);
            throw new FileOperationException(
                    "Could not write CSV file: " + csvPath, exception);
        } catch (RuntimeException exception) {
            AppLogger.error("CSV_FILE_SAVE_FAILED", "File: " + csvPath,
                    exception);
            throw exception;
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                }
            }
        }
    }

    //serialize team.
    private static String serializeTeam(RescueTeam team) {
        synchronized (team) {
            List<String> equipment = new ArrayList<>();
            for (Equipment item : team.getAvailableEquipment()) {
                synchronized (item) {
                    equipment.add(String.join("|",
                            csvListValue(item.getEquipmentId()),
                            csvListValue(item.getName()),
                            csvListValue(item.getUsage()),
                            Integer.toString(item.getQuantity())
                    ));
                }
            }
            List<String> members = new ArrayList<>();
            for (RescueTeamMember member : team.getTeamMembers()) {
                synchronized (member) {
                    members.add(String.join("|",
                            csvListValue(member.getMemberId()),
                            csvListValue(member.getName()),
                            csvListValue(member.getPosition()),
                            csvListValue(member.getPhoneNumber())
                    ));
                }
            }
            List<String> fields = Arrays.asList(
                    team.getTeamId(),
                    team.getTeamName(),
                    String.join(";", safeDelimitedValues(
                            team.getSupportedAnimalCategories())),
                    String.join(";", safeDelimitedValues(team.getRescueSkills())),
                    String.join(";", equipment),
                    Integer.toString(team.getMaximumSimultaneousIncidents()),
                    Integer.toString(team.getCurrentWorkload()),
                    team.getTeamStatus().name(),
                    String.join(";", members)
            );

            return serializeCsvFields(fields);
        }
    }

    //safe delimited values.
    private static List<String> safeDelimitedValues(
            java.util.Collection<String> values
    ) {
        List<String> safeValues = new ArrayList<>(values.size());
        for (String value : values) {
            safeValues.add(csvListValue(value));
        }
        return safeValues;
    }

    //csv list value.
    private static String csvListValue(String value) {
        if (value.contains(";") || value.contains("|")
                || value.contains("\n") || value.contains("\r")) {
            throw new IllegalArgumentException(
                    "Team CSV values cannot contain semicolons, pipes or line breaks."
            );
        }
        return value;
    }

    //serialize incident.
    private static String serializeIncident(RescueIncident incident) {
        synchronized (incident) {
            Animal animal = incident.getAnimal();
            synchronized (animal) {
                List<String> fields = Arrays.asList(
                        incident.getIncidentId(),
                        animal.getAnimalId(),
                        animal.getAnimalType(),
                        animal.getSpecies(),
                        Integer.toString(animal.getAge()),
                        incident.getAnimalCondition().name(),
                        incident.getLocation(),
                        Integer.toString(incident.getAnimalCount()),
                        Boolean.toString(incident.hasImmediateDanger()),
                        incident.getSpecialRequirements(),
                        incident.getReporterContact(),
                        incident.getPriority().name(),
                        incident.getStatus().name(),
                        incident.getAssignedTeam() == null
                                ? ""
                                : incident.getAssignedTeam().getTeamId(),
                        incident.getReportedDate().toString(),
                        incident.getRejectionReason(),
                        String.join(";", incident.getReservedEquipmentIds())
                );

                return serializeCsvFields(fields);
            }
        }
    }

    //serialize csv fields.
    private static String serializeCsvFields(List<String> fields) {
        List<String> escapedFields = new ArrayList<>(fields.size());
        for (String field : fields) {
            escapedFields.add(escapeCsvValue(field));
        }
        return String.join(",", escapedFields);
    }

    //escape csv value.
    private static String escapeCsvValue(String value) {
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException(
                    "CSV fields cannot contain line breaks."
            );
        }
        if (value.contains(",") || value.contains("\"")
                || !value.equals(value.trim())) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    //normalize path.
    private static Path normalizePath(Path csvPath) {
        if (csvPath == null) {
            throw new IllegalArgumentException("CSV path cannot be null.");
        }
        return csvPath.toAbsolutePath().normalize();
    }

    //lock for.
    private static ReentrantLock lockFor(Path csvPath) {
        return FILE_LOCKS.computeIfAbsent(csvPath, ignored -> new ReentrantLock());
    }

    @FunctionalInterface
    private interface ValueParser<T> {
        T parse();
    }
}
