package main.cli;

import main.exception.FileOperationException;
import main.exception.DuplicateIncidentException;
import main.exception.InvalidCsvDataException;
import main.concurrent.IncidentProcessor;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Equipment;
import main.model.IncidentStatus;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.RescueTeamMember;
import main.model.Role;
import main.model.TeamStatus;
import main.service.IncidentManager;
import main.util.AppLogger;
import main.service.ReportGenerator;
import main.service.RescueTeamManager;
import main.service.IncidentValidator;
import main.service.OtpService;
import main.io.FileManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.time.LocalDate;
import java.io.IOException;
import java.nio.file.Files;

public class MainMenu implements Menu {
    private final ConsoleInput input;
    private final ConsoleOutput output;
    private final IncidentManager incidentManager;
    private final RescueTeamManager rescueTeamManager;
    private final IncidentProcessor incidentProcessor;
    private final ReportGenerator reportGenerator;
    private final FileManager fileManager;
    private final OtpService otpService;
    private boolean running;
    private boolean loggedOut;
    private Role activeRole;

    // Handles main menu.
    public MainMenu(
            ConsoleInput input,
            ConsoleOutput output,
            IncidentManager incidentManager,
            RescueTeamManager rescueTeamManager,
            IncidentProcessor incidentProcessor,
            ReportGenerator reportGenerator,
            FileManager fileManager
    ) {
        this(input, output, incidentManager, rescueTeamManager,
                incidentProcessor, reportGenerator, fileManager,
                new OtpService());
    }

    // Handles main menu.
    public MainMenu(
            ConsoleInput input,
            ConsoleOutput output,
            IncidentManager incidentManager,
            RescueTeamManager rescueTeamManager,
            IncidentProcessor incidentProcessor,
            ReportGenerator reportGenerator,
            FileManager fileManager,
            OtpService otpService
    ) {
        if (input == null || output == null || incidentManager == null
                || rescueTeamManager == null
                || incidentProcessor == null || reportGenerator == null
                || fileManager == null || otpService == null) {
            throw new IllegalArgumentException(
                    "Menu dependencies cannot be null."
            );
        }
        this.input = input;
        this.output = output;
        this.incidentManager = incidentManager;
        this.rescueTeamManager = rescueTeamManager;
        this.incidentProcessor = incidentProcessor;
        this.reportGenerator = reportGenerator;
        this.fileManager = fileManager;
        this.otpService = otpService;
    }

    @Override
    public void run() {
        activeRole = null;
        runLoop();
    }

    public void run(Role role) {
        if (role == null || role == Role.PUBLIC_MEMBER) {
            throw new IllegalArgumentException(
                    "A staff, coordinator, or team role is required.");
        }
        activeRole = role;
        runLoop();
    }

    // Handles run loop.
    private void runLoop() {
        running = true;
        loggedOut = false;
        while (running) {
            if (activeRole == null) {
                output.printMenu();
            } else {
                output.printMenu(activeRole);
            }
            try {
                int selection = input.readMenuSelection();
                if (activeRole == null) {
                    dispatch(selection);
                } else {
                    dispatchForRole(selection);
                }
            } catch (ConsoleInput.ConsoleReadException exception) {
              // Handles stop after input error.
                stopAfterInputError("Error: " + exception.getMessage());
            } catch (ConsoleInput.EndOfInputException exception) {
                stopAfterInputError("Input ended. Exiting.");
            } catch (IllegalArgumentException | IllegalStateException
                     | DuplicateIncidentException | InvalidCsvDataException
                     | FileOperationException exception) {
                reportMenuError(exception);
            } catch (RuntimeException exception) {
                AppLogger.error("APPLICATION_EXCEPTION",
                        "Unhandled menu operation failure", exception);
                reportMenuError(exception);
            }
        }
    }

    // Handles dispatch for role.
    private void dispatchForRole(int selection) {
        if (activeRole == Role.ORGANIZATION_STAFF) {
            switch (selection) {
                case 1: dispatch(1); break;
                case 2: dispatch(2); break;
                case 3: dispatch(3); break;
                case 4: assessIncidentPriority(); break;
                case 5: dispatch(9); break;
                case 6: dispatch(10); break;
                case 7: dispatch(11); break;
                case 8: logout(); break;
                case 9: exit(); break;
                default: invalidRoleSelection(9); break;
            }
        } else if (activeRole == Role.RESCUE_COORDINATOR) {
            switch (selection) {
                case 1: dispatch(1); break;
                case 2: dispatch(2); break;
                case 3: dispatch(3); break;
                case 4: dispatch(4); break;
                case 5: dispatch(5); break;
                case 6: dispatch(6); break;
                case 7: dispatch(7); break;
                case 8: dispatch(9); break;
                case 9: dispatch(10); break;
                case 10: dispatch(11); break;
                case 11: logout(); break;
                case 12: exit(); break;
                default: invalidRoleSelection(12); break;
            }
        } else {
            switch (selection) {
                case 1: viewAssignedIncidents(); break;
                case 2: viewIncidentDetails(); break;
                case 3: updateIncidentStatus(); break;
                case 4: logout(); break;
                case 5: exit(); break;
                default: invalidRoleSelection(5); break;
            }
        }
    }

    // Handles logout.
    private void logout() {
        output.printMessage("Logged out.");
        loggedOut = true;
        running = false;
    }

    // Handles exit.
    private void exit() {
        output.printMessage("Goodbye.");
        running = false;
    }

    // Handles invalid role selection.
    private void invalidRoleSelection(int maximum) {
        AppLogger.warning("INVALID_INPUT", "Menu selection outside valid range.");
        output.printMessage("Invalid selection. Choose a number from 1 to "
                + maximum + ".");
    }

    public boolean wasLoggedOut() {
        return loggedOut;
    }

    // Handles run public reporter.
    public void runPublicReporter() {
        activeRole = null;
        running = true;
        while (running) {
            output.printPublicReporterMenu();
            try {
                int selection = input.readMenuSelection();
                if (selection == 1) {
                    reportNewIncident();
                } else if (selection == 2) {
                    output.printMessage("Goodbye.");
                    running = false;
                } else {
                    AppLogger.warning("INVALID_INPUT",
                            "Public menu selection outside valid range.");
                    output.printMessage("Invalid selection. Choose 1 or 2.");
                }
            } catch (ConsoleInput.ConsoleReadException exception) {
              // Handles stop after input error.
                stopAfterInputError("Error: " + exception.getMessage());
            } catch (ConsoleInput.EndOfInputException exception) {
                stopAfterInputError("Input ended. Exiting.");
            } catch (IllegalArgumentException | IllegalStateException
                     | DuplicateIncidentException | InvalidCsvDataException
                     | FileOperationException exception) {
                reportMenuError(exception);
            } catch (RuntimeException exception) {
                AppLogger.error("APPLICATION_EXCEPTION",
                        "Unhandled public menu operation failure", exception);
                reportMenuError(exception);
            }
        }
    }

    private void stopAfterInputError(String message) {
        output.printMessage(message);
        running = false;
    }

    //Handles and reports menu errors.
    private void reportMenuError(RuntimeException exception) {
        if (exception instanceof FileOperationException) {
            AppLogger.error("FILE_OPERATION_ERROR",
                    exception.getMessage(), exception);
        }
        if (exception instanceof IllegalArgumentException) {
            AppLogger.warning("INVALID_INPUT",
                    "An operation failed input validation.");
        }
        output.printMessage("Error: " + exception.getMessage());
    }

    // Handles dispatch.
    private void dispatch(int selection) {
        switch (selection) {
            case 1:
                reportNewIncident();
                break;
            case 2:
                viewAllIncidents();
                break;
            case 3:
                viewIncidentsByPriority();
                break;
            case 4:
                registerRescueTeam();
                break;
            case 5:
                viewRescueTeams();
                break;
            case 6:
                searchSuitableTeams();
                break;
            case 7:
                assignRescueTeam();
                break;
            case 8:
                updateIncidentStatus();
                break;
            case 9:
                generateRescueReport();
                break;
            case 10:
                viewPendingIncidents();
                break;
            case 11:
                viewIncidentDetails();
                break;
            case 12:
                output.printMessage("Logged out.");
                loggedOut = true;
                running = false;
                break;
            case 13:
                output.printMessage("Goodbye.");
                running = false;
                break;
            default:
                AppLogger.warning("INVALID_INPUT",
                        "Coordinator menu selection outside valid range.");
                output.printMessage("Invalid selection. Choose a number from 1 to 13.");
        }
    }

    // Handles report new incident.
    private void reportNewIncident() {
        Animal animal = readAnimal();
        String location = input.readRequired("Approximate location: ");
        int animalCount = input.readPositiveInteger("Number of animals: ");
        boolean immediateDanger =
                input.readYesNo("Is the animal in immediate danger? (Yes/No): ");
        String requirements =
                input.readOptional("Special requirements (optional): ");
        String contact = readReporterContact();
        if (contact == null) {
            return;
        }
        if (!verifyReporterOtp(contact)) {
            output.printMessage("Incident was not saved because phone verification failed.");
            return;
        }

        RescueIncident incident = null;
        try {
            incident = await(incidentProcessor.processReportAsync(
                    new IncidentProcessor.IncomingReport(
                            animal,
                            location,
                            animalCount,
                            immediateDanger,
                            requirements,
                            contact
                    )
            ));
            fileManager.saveIncident(incident);
            AppLogger.info("INCIDENT_CREATED",
                    "Incident ID: " + incident.getIncidentId());
        } catch (RuntimeException exception) {
            if (incident != null) {
                incidentManager.removeIncident(incident.getIncidentId());
            }
            AppLogger.error("INCIDENT_CREATION_FAILED",
                    "Incident: " + (incident == null ? "<not-created>"
                            : incident.getIncidentId()), exception);
            throw exception;
        }
        output.printMessage("Incident reported successfully.");
        output.printIncident(incident);
    }

    // Reads or checks read reporter contact.
    private String readReporterContact() {
        IncidentValidator validator = new IncidentValidator();
        for (int attempt = 1; attempt <= 3; attempt++) {
            String contact = input.readRequired(
                    "Reporter contact number (e.g., 0774562310): "
            );
            try {
                return validator.validateReporterContact(contact);
            } catch (IllegalArgumentException exception) {
                output.printMessage(exception.getMessage());
                if (attempt < 3) {
                    output.printMessage((3 - attempt) + " attempt(s) remaining.");
                }
            }
        }
        output.printMessage("Too many invalid phone number attempts. Closing system.");
        running = false;
        return null;
    }

    // verify reporter otp.
    private boolean verifyReporterOtp(String contact) {
        String code = otpService.generateCode();
        output.printMessage("Demo OTP for " + contact + ": " + code);
        for (int attempt = 1; attempt <= 3; attempt++) {
            String entered = input.readRequired("Enter OTP: ");
            if (otpService.matches(code, entered)) {
                output.printMessage("Phone number verified.");
                return true;
            }
            int remaining = 3 - attempt;
            if (remaining > 0) {
                output.printMessage("Incorrect OTP. " + remaining
                        + " attempt(s) remaining.");
            }
        }
        return false;
    }

    // read animal.
    private Animal readAnimal() {
        String animalType = input.readAnimalType();
        String animalId = "AN-" + java.util.UUID.randomUUID()
                .toString().substring(0, 8).toUpperCase();
        String species = input.readRequired("Species: ");
        int age = input.readNonNegativeInteger("Approximate age in years: ");
        AnimalCondition condition = input.readAnimalCondition();

        return Animal.addAnimalType(animalType, animalId, species, age, condition);
    }

    //view all incidents.
    private void viewAllIncidents() {
        displayIncidents(
                incidentManager.getAllIncidents(),
                "There are no incidents to display."
        );
    }

    // view assigned incidents.
    private void viewAssignedIncidents() {
        List<RescueIncident> assignedIncidents = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (incident.getAssignedTeam() != null
                    && canAccessIncident(incident)) {
                assignedIncidents.add(incident);
            }
        }
        displayIncidents(assignedIncidents, "There are no assigned incidents.");
    }

    //display incidents.
    private void displayIncidents(
            List<RescueIncident> incidents,
            String emptyMessage
    ) {
        if (incidents.isEmpty()) {
            output.printMessage(emptyMessage);
            return;
        }
        for (RescueIncident incident : incidents) {
            output.printIncident(incident);
            output.printMessage("----------------------------------------");
        }
    }

    //view incident details.
    private void viewIncidentDetails() {
        List<RescueIncident> incidents = visibleIncidents();
        if (incidents.isEmpty()) {
            output.printMessage("There are no incidents to display.");
            return;
        }
        output.printMessage("Available incidents:");
        for (RescueIncident available : incidents) {
            output.printMessage(available.getIncidentId() + " | "
                    + available.getAnimal().getAnimalType() + " - "
                    + available.getAnimal().getSpecies() + " | "
                    + available.getLocation() + " | "
                    + available.getStatus());
        }
        RescueIncident incident = null;
        while (incident == null) {
            String incidentId = input.readRequired("Incident ID to view: ");
            for (RescueIncident available : incidents) {
                if (available.getIncidentId().equalsIgnoreCase(incidentId)) {
                    incident = available;
                    break;
                }
            }
            if (incident == null) {
                output.printMessage("Incident ID not found. Choose an ID from the list.");
            }
        }
        output.printMessage("Incident details:");
        output.printIncident(incident);
        AppLogger.info("INCIDENT_VIEWED", "Incident ID: "
                + incident.getIncidentId());
        if (incident.getAssignedTeam() != null) {
            output.printMessage("Assigned team:");
            output.printTeam(incident.getAssignedTeam());
        }
    }

    //view incidents by priority.
    private void viewIncidentsByPriority() {
        List<RescueIncident> unresolved = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (incident.getStatus() != IncidentStatus.COMPLETED
                    && incident.getStatus() != IncidentStatus.REJECTED) {
                unresolved.add(incident);
            }
        }
        for (Future<RescueIncident> future :
                incidentProcessor.calculatePriorities(unresolved)) {
            await(future);
        }
        if (unresolved.isEmpty()) {
            output.printMessage("There are no unresolved incidents to display.");
            return;
        }
        output.printMessage("Filter unresolved incidents: 1. Critical  2. High");
        int filter;
        do {
            filter = input.readMenuSelection();
            if (filter < 1 || filter > 2) {
                output.printMessage("Choose Critical (1) or High (2).");
            }
        } while (filter < 1 || filter > 2);
        Priority selected = filter == 1 ? Priority.CRITICAL : Priority.HIGH;
        List<RescueIncident> incidents = incidentManager.getIncidentsByPriority();
        boolean found = false;
        for (RescueIncident incident : incidents) {
            if (incident.getStatus() == IncidentStatus.COMPLETED
                    || incident.getStatus() == IncidentStatus.REJECTED) {
                continue;
            }
            if (selected != null && incident.getPriority() != selected) {
                continue;
            }
            found = true;
            output.printMessage(incident.getPriority() + " | "
                    + incident.getIncidentId() + " | "
                    + incident.getLocation());
        }
        if (!found) {
            output.printMessage("No incidents match the selected priority.");
        }
    }

    //assess incident priority.
    private void assessIncidentPriority() {
        List<RescueIncident> incidents = incidentManager.getAllIncidents();
        if (incidents.isEmpty()) {
            output.printMessage("There are no incidents to assess.");
            return;
        }
        output.printMessage("Incidents available for priority assessment:");
        displayIncidents(incidents, "There are no incidents to assess.");
        String incidentId = input.readRequired("Incident ID to assess: ");
        RescueIncident incident = incidentManager.getIncident(incidentId);
        Priority previousPriority = incident.getPriority();
        await(incidentProcessor.calculatePriorities(List.of(incident)).get(0));
        Priority suggestedPriority = incident.getPriority();
        output.printMessage("System calculated priority: " + suggestedPriority);
        output.printMessage("1. Confirm suggested priority");
        output.printMessage("2. Change priority manually");
        output.printMessage("3. Cancel assessment");
        int choice;
        do {
            choice = input.readMenuSelection();
            if (choice < 1 || choice > 3) {
                output.printMessage("Choose 1, 2, or 3.");
            }
        } while (choice < 1 || choice > 3);
        if (choice == 3) {
            incident.setPriority(previousPriority);
            output.printMessage("Priority assessment cancelled.");
            return;
        }
        Priority assessedPriority = choice == 1
                ? suggestedPriority
                : readPriority();
        if (!input.readYesNo("Save priority " + assessedPriority
                + " for incident " + incidentId + "? (Yes/No): ")) {
            incident.setPriority(previousPriority);
            output.printMessage("Priority assessment cancelled.");
            return;
        }
        incident.setPriority(assessedPriority);
        try {
            fileManager.updateIncident(incident);
        } catch (RuntimeException exception) {
            incident.setPriority(previousPriority);
            throw exception;
        }
        output.printMessage("Priority saved as " + assessedPriority + ".");
    }

    // read priority.
    private Priority readPriority() {
        while (true) {
            try {
                return Priority.fromString(input.readRequired(
                        "New priority (Critical, High, Medium, Low): "));
            } catch (IllegalArgumentException exception) {
                output.printMessage(exception.getMessage());
            }
        }
    }

    //register rescue team.
    private void registerRescueTeam() {
        while (true) {
            RescueTeam team = readRescueTeamDetails();
            if (!team.validateTeam()) {
                AppLogger.warning("TEAM_VALIDATION_FAILED",
                        "Invalid team details submitted for registration.");
                output.printMessage(
                        "Team details are invalid. Please enter the registration details again."
                );
                continue;
            }
            if (rescueTeamManager.findTeam(team.getTeamId()).isPresent()) {
                output.printMessage(
                        "A rescue team with ID '" + team.getTeamId()
                                + "' already exists. Registration was not saved."
                );
                return;
            }
            fileManager.saveTeam(team);
            rescueTeamManager.registerTeam(team);
            output.printMessage("Rescue team registered successfully.");
            output.printTeam(team);
            return;
        }
    }

    //read rescue team details.
    private RescueTeam readRescueTeamDetails() {
        TeamRegistrationDraft draft = new TeamRegistrationDraft();
        draft.teamId = readRescueTeamId();
        draft.teamName = input.readRequired("Team name: ");
        draft.capacity = input.readOptional(
                "Maximum simultaneous incidents: "
        );
        draft.categories = input.readOptional(
                "Supported animal categories (comma separated): "
        );
        draft.skills = splitCommaSeparated(
                input.readOptional("Rescue skills (comma separated, optional): ")
        );
        draft.members = readTeamMembers();
        validateAndCorrectTeamFields(draft);

        RescueTeam team = new RescueTeam(
                draft.teamId,
                draft.teamName,
                Integer.parseInt(draft.capacity)
        );
        for (String category : normalizeAnimalCategories(draft.categories)) {
            team.addSupportedAnimalCategory(category);
        }
        for (String skill : draft.skills) {
            team.addRescueSkill(skill);
        }
        for (RescueTeamMember member : draft.members) {
            if (team.addTeamMember(member)) {
                output.printMessage("Team member added.");
            } else {
                output.printMessage(
                        "That member ID is already in this team."
                );
            }
        }
        addEquipment(team);
        return team;
    }

    //validate and correct team fields.
    private void validateAndCorrectTeamFields(TeamRegistrationDraft draft) {
        while (true) {
            List<String> errors = new ArrayList<>();
            if (!isPositiveInteger(draft.capacity)) {
                errors.add(
                        "Maximum simultaneous incidents must be a positive integer, "
                                + "for example 3."
                );
            }
            if (!hasOnlySupportedAnimalCategories(draft.categories)) {
                errors.add(
                        "Supported categories must be Bird, Mammal, or Reptile "
                                + "(one or more, comma separated)."
                );
            }
            if (errors.isEmpty()) {
                return;
            }

            output.printMessage("Validation errors:");
            for (String error : errors) {
                output.printMessage("- " + error);
            }
            output.printMessage("Choose which detail to correct:");
            output.printMessage("1. Maximum simultaneous incidents");
            output.printMessage("2. Supported animal categories");
            int choice = readChoice(1, 2, "Choose option 1 or 2.");
            if (choice == 1) {
                draft.capacity = input.readOptional(
                        "Maximum simultaneous incidents: "
                );
            } else {
                draft.categories = input.readOptional(
                        "Supported animal categories (Bird, Mammal, Reptile; "
                                + "comma separated): "
                );
            }
        }
    }

    // Returns is positive integer.
    private static boolean isPositiveInteger(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        try {
            return Integer.parseInt(value) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    // Returns has only supported animal categories.
    private static boolean hasOnlySupportedAnimalCategories(String value) {
        List<String> categories = splitCommaSeparated(value);
        if (categories.isEmpty()) {
            return false;
        }
        for (String category : categories) {
            if (normalizeAnimalCategory(category) == null) {
                return false;
            }
        }
        return true;
    }

    //normalize animal categories.
    private static List<String> normalizeAnimalCategories(String value) {
        List<String> normalized = new ArrayList<>();
        for (String category : splitCommaSeparated(value)) {
            String canonical = normalizeAnimalCategory(category);
            if (canonical != null && !normalized.contains(canonical)) {
                normalized.add(canonical);
            }
        }
        return normalized;
    }

    //normalize animal category.
    private static String normalizeAnimalCategory(String value) {
        if (value.equalsIgnoreCase("Bird")) {
            return "Bird";
        }
        if (value.equalsIgnoreCase("Mammal")) {
            return "Mammal";
        }
        if (value.equalsIgnoreCase("Reptile")) {
            return "Reptile";
        }
        return null;
    }

    //read rescue team id.
    private String readRescueTeamId() {
        while (true) {
            String teamId = input.readRequired(
                    "Team ID (e.g., TEAM-0000): "
            );
            if (teamId.matches("TEAM-[0-9]{4}")) {
                return teamId;
            }
            output.printMessage(
                    "Team ID must be TEAM- followed by exactly four digits."
            );
        }
    }

    // read team members.
    private List<RescueTeamMember> readTeamMembers() {
        List<RescueTeamMember> members = new ArrayList<>();
        while (input.readYesNo("Add a team member? (Yes/No): ")) {
            while (true) {
                try {
                    RescueTeamMember member = new RescueTeamMember(
                            input.readRequired("Member ID: "),
                            input.readRequired("Member name: "),
                            input.readRequired("Member position: "),
                            readTeamMemberPhoneNumber()
                    );
                    members.add(member);
                    break;
                } catch (IllegalArgumentException exception) {
                    output.printMessage(exception.getMessage());
                    output.printMessage(
                            "Please enter the team member details again."
                    );
                }
            }
        }
        return members;
    }

    // read team member phone number.
    private String readTeamMemberPhoneNumber() {
        while (true) {
            String phoneNumber = input.readRequired("Member phone number: ");
            if (phoneNumber.matches("0[0-9]{9}")) {
                return phoneNumber;
            }
            output.printMessage(
                    "Enter a 10-digit phone number starting with 0 "
                            + "(for example, 0773157058)."
            );
        }
    }

    // Updates add equipment.
    private void addEquipment(RescueTeam team) {
        while (true) {
            String entries = input.readOptional(
                    "Equipment as name:usage entries separated by semicolons "
                            + "(optional): "
            );
            if (entries.isEmpty()) {
                return;
            }

            List<Equipment> equipment = new ArrayList<>();
            try {
                int equipmentNumber = 1;
                for (String entry : entries.split(";", -1)) {
                    String[] fields = entry.trim().split(":", 2);
                    if (fields.length != 2 || fields[0].trim().isEmpty()
                            || fields[1].trim().isEmpty()) {
                        throw new IllegalArgumentException(
                                "Equipment must use the format name:usage."
                        );
                    }
                    equipment.add(new Equipment(
                            team.getTeamId() + "-E" + equipmentNumber++,
                            fields[0].trim(),
                            fields[1].trim()
                    ));
                }
            } catch (IllegalArgumentException exception) {
                output.printMessage(exception.getMessage());
                continue;
            }

            for (Equipment item : equipment) {
                team.addEquipment(item);
            }
            return;
        }
    }

    // view rescue teams.
    private void viewRescueTeams() {
        List<RescueTeam> teams = rescueTeamManager.getAllTeams();
        if (teams.isEmpty()) {
            output.printMessage("There are no rescue teams registered.");
            return;
        }
        for (RescueTeam team : teams) {
            output.printTeam(team);
            output.printMessage("----------------------------------------");
        }
    }

    // search suitable teams.
    private void searchSuitableTeams() {
        String category = input.readRequired("Animal category to search (Bird, Mammal, Reptile): ");
        String requiredSkill = input.readOptional("Required rescue skill (optional): ");
        String requiredEquipment = input.readOptional("Required equipment (optional): ");
        List<RescueTeam> matchingTeams = new ArrayList<>();
        for (RescueTeam team : rescueTeamManager.getAllTeams()) {
            if (team.isAvailable()
                    && team.supportsAnimalCategory(category)
                    && (requiredSkill.isEmpty()
                    || hasRescueSkill(team, requiredSkill))
                    && (requiredEquipment.isEmpty()
                    || team.hasEquipment(requiredEquipment))) {
                matchingTeams.add(team);
            }
        }
        if (matchingTeams.isEmpty()) {
            output.printMessage("No available teams match those search criteria.");
            return;
        }
        output.printMessage("Matching available rescue teams:");
        for (RescueTeam team : matchingTeams) {
            output.printTeam(team);
            output.printMessage("----------------------------------------");
        }
    }

    // Returns has rescue skill.
    private static boolean hasRescueSkill(RescueTeam team, String skill) {
        for (String availableSkill : team.getRescueSkills()) {
            if (availableSkill.equalsIgnoreCase(skill.trim())) {
                return true;
            }
        }
        return false;
    }

    // Updates assign rescue team.
    private void assignRescueTeam() {
        List<RescueIncident> pendingIncidents = getPendingIncidents();
        pendingIncidents.sort((first, second) -> Integer.compare(
                first.getPriority().ordinal(), second.getPriority().ordinal()));
        if (pendingIncidents.isEmpty()) {
            output.printMessage("There are no pending incidents to assign.");
            return;
        }
        output.printMessage("Pending incidents in priority order:");
        for (RescueIncident pending : pendingIncidents) {
            output.printMessage(pending.getPriority() + " | "
                    + pending.getIncidentId() + " | " + pending.getLocation());
        }
        String incidentId = input.readRequired("Incident ID to assign: ");
        RescueIncident incident = incidentManager.getIncident(incidentId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                || incident.getAssignedTeam() != null) {
            throw new IllegalStateException(
                    "Only unassigned pending incidents can be assigned.");
        }
        List<RescueTeam> matches = await(incidentProcessor.searchSuitableTeams(
                List.of(incident), rescueTeamManager.getAllTeams()).get(0))
                .getSuitableTeams();
        String animalCategory = incident.getAnimal().getAnimalType();
        List<RescueTeam> categoryTeams = new ArrayList<>();
        for (RescueTeam candidate : rescueTeamManager.getAllTeams()) {
            if (candidate.supportsAnimalCategory(animalCategory)) {
                categoryTeams.add(candidate);
            }
        }
        output.printMessage(
                "Registered teams supporting " + animalCategory + ":"
        );
        for (RescueTeam candidate : categoryTeams) {
            output.printTeam(candidate);
            output.printMessage(matches.contains(candidate)
                    ? "  Suitable for this incident."
                    : "  Not suitable for this incident (requirements or availability)."
            );
        }
        if (matches.isEmpty()) {
            output.printMessage("No suitable team is available. The incident "
                    + "remains Pending Assignment.");
            return;
        }
        output.printMessage(
                "Only teams marked suitable can be assigned to this incident."
        );
        output.printMessage("Enter CANCEL to stop without assigning a team.");
        RescueTeam team = null;
        while (team == null) {
            String teamId = input.readRequired("Team ID to assign: ");
            if (teamId.equalsIgnoreCase("CANCEL")) {
                output.printMessage("Team assignment cancelled.");
                return;
            }
            for (RescueTeam match : matches) {
                if (match.getTeamId().equalsIgnoreCase(teamId)) {
                    team = match;
                    break;
                }
            }
            if (team == null) {
                boolean supportsCategory = false;
                for (RescueTeam candidate : categoryTeams) {
                    if (candidate.getTeamId().equalsIgnoreCase(teamId)) {
                        supportsCategory = true;
                        break;
                    }
                }
                output.printMessage(supportsCategory
                        ? "That team supports " + animalCategory
                                + " but does not meet this incident's requirements "
                                + "or availability. Try a suitable team or enter CANCEL."
                        : "That team does not support " + animalCategory
                                + ". Try a listed suitable team or enter CANCEL."
                );
            }
        }
        if (!input.readYesNo("Assign team " + team.getTeamId() + " to incident "
                + incidentId + "? (Yes/No): ")) {
            output.printMessage("Team assignment cancelled.");
            return;
        }
        RescueIncident assigned = incidentManager.assignTeam(incidentId, team);
        try {
            fileManager.saveTeamAssignment(assigned);
            fileManager.updateTeam(team);
        } catch (RuntimeException persistenceFailure) {
            try {
                RescueIncident restored =
                        incidentManager.unassignTeam(incidentId);
                try {
                    fileManager.updateIncident(restored);
                } catch (RuntimeException rollbackFailure) {
                    persistenceFailure.addSuppressed(rollbackFailure);
                }
            } catch (RuntimeException rollbackFailure) {
                persistenceFailure.addSuppressed(rollbackFailure);
            }
            throw persistenceFailure;
        }
        output.printMessage("Team " + team.getTeamId() + " assigned to incident "
                + incidentId + ".");
    }

    // Updates incident status.
    private void updateIncidentStatus() {
        List<RescueIncident> assignedIncidents = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (incident.getAssignedTeam() != null
                    && canAccessIncident(incident)
                    && incident.getStatus() != IncidentStatus.COMPLETED
                    && incident.getStatus() != IncidentStatus.REJECTED) {
                assignedIncidents.add(incident);
            }
        }
        if (assignedIncidents.isEmpty()) {
            output.printMessage("There are no assigned tasks to update.");
            return;
        }
        output.printMessage("Assigned rescue tasks:");
        for (RescueIncident assigned : assignedIncidents) {
            output.printIncident(assigned);
        }
        RescueIncident incident = null;
        while (incident == null) {
            String incidentId = input.readRequired("Incident ID to update: ");
            for (RescueIncident assigned : assignedIncidents) {
                if (assigned.getIncidentId().equalsIgnoreCase(incidentId)) {
                    incident = assigned;
                    break;
                }
            }
            if (incident == null) {
                output.printMessage(
                        "That ID is not in the assigned task list. Please try again.");
            }
        }
        String incidentId = incident.getIncidentId();
        IncidentStatus status = readNextIncidentStatus(incident.getStatus());
        IncidentStatus previousStatus = incident.getStatus();
        RescueTeam assignedTeam = incident.getAssignedTeam();
        List<String> previousEquipmentReservations =
                incident.getReservedEquipmentIds();
        String previousRejectionReason = incident.getRejectionReason();
        if (!input.readYesNo("Confirm changing status to " + status + "? (Yes/No): ")) {
            output.printMessage("Status update cancelled.");
            return;
        }
        String rejectionReason = "";
        if (status == IncidentStatus.REJECTED) {
            rejectionReason = input.readRequired("Reason for rejecting the task: ");
        }
        int previousTeamWorkload = assignedTeam == null
                ? 0
                : assignedTeam.getCurrentWorkload();
        TeamStatus previousTeamStatus = assignedTeam == null
                ? null
                : assignedTeam.getTeamStatus();
        RescueIncident updated =
                incidentManager.updateIncidentStatus(incidentId, status);
        if (status == IncidentStatus.REJECTED) {
            updated.setRejectionReason(rejectionReason);
        }
        try {
            fileManager.saveIncidentStatus(updated);
            if (updated.getAssignedTeam() != null
                && (status == IncidentStatus.COMPLETED
                        || status == IncidentStatus.REJECTED)) {
                fileManager.updateTeam(updated.getAssignedTeam());
            }
        } catch (RuntimeException persistenceFailure) {
            try {
                incidentManager.restoreIncidentStatus(
                        incidentId,
                        previousStatus,
                        assignedTeam,
                        previousTeamWorkload,
                        previousTeamStatus,
                        previousEquipmentReservations
                );
                incident.setRejectionReason(previousRejectionReason);
                try {
                    fileManager.updateIncident(incident);
                } catch (RuntimeException rollbackFailure) {
                    persistenceFailure.addSuppressed(rollbackFailure);
                }
            } catch (RuntimeException rollbackFailure) {
                persistenceFailure.addSuppressed(rollbackFailure);
            }
            throw persistenceFailure;
        }
        output.printMessage("Incident status updated to " + status + ".");
    }

    //read next incident status.
    private IncidentStatus readNextIncidentStatus(IncidentStatus currentStatus) {
        if (currentStatus == IncidentStatus.ASSIGNED) {
            output.printMessage("Choose the new status:");
            output.printMessage("1. In Progress");
            output.printMessage("2. Completed");
            output.printMessage("3. Rejected");
            int choice = readChoice(1, 3, "Choose a status from 1 to 3.");
            if (choice == 1) {
                return IncidentStatus.IN_PROGRESS;
            }
            return choice == 2 ? IncidentStatus.COMPLETED
                    : IncidentStatus.REJECTED;
        }
        if (currentStatus == IncidentStatus.IN_PROGRESS) {
            output.printMessage("Choose the new status:");
            output.printMessage("1. Completed");
            output.printMessage("2. Rejected");
            return readChoice(1, 2, "Choose 1 or 2.") == 1
                    ? IncidentStatus.COMPLETED
                    : IncidentStatus.REJECTED;
        }
        throw new IllegalStateException(
                "This assigned task has no valid status updates.");
    }

    // generate rescue report types.
    private void generateRescueReport() {
        output.printMessage("Choose report type:");
        output.printMessage("1. Daily rescue summary");
        output.printMessage("2. Completed incidents");
        output.printMessage("3. Pending incidents");
        output.printMessage("4. Assigned / in-progress incidents");
        output.printMessage("5. Incident priority summary");
        int type = readChoice(1, 5, "Choose a report type from 1 to 5.");
        boolean dailySummary = type == 1;
        LocalDate reportDate = readReportDate(dailySummary);
        String dateLabel = reportDate == null ? "all dates" : reportDate.toString();
        output.printMessage("Generating report for " + dateLabel + ".");
        java.nio.file.Path reportPath;
        switch (type) {
            case 1:
                reportPath = reportGenerator.generateDailySummaryReport(reportDate);
                break;
            case 2:
                reportPath = reportGenerator.generateCompletedIncidentsReport(reportDate);
                break;
            case 3:
                reportPath = reportGenerator.generatePendingIncidentsReport(reportDate);
                break;
            case 4:
                reportPath = reportGenerator.generateAssignedIncidentsReport(reportDate);
                break;
            case 5:
                reportPath = reportGenerator.generatePrioritySummaryReport(reportDate);
                break;
            default:
                throw new IllegalStateException("Unexpected report type.");
        }
        output.printMessage("Report saved to: " + reportPath.toAbsolutePath());
        output.printMessage("--- Report contents ---");
        try {
            for (String line : Files.readAllLines(reportPath)) {
                output.printMessage(line);
            }
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Report was saved but could not be displayed: " + reportPath,
                    exception
            );
        }
    }

    //read report date.
    private LocalDate readReportDate(boolean dailySummary) {
        output.printMessage("Choose date filter:");
        output.printMessage("1. Today");
        if (dailySummary) {
            output.printMessage("2. Enter a date (YYYY-MM-DD)");
            int choice = readChoice(1, 2, "Choose 1 or 2.");
            return choice == 1 ? LocalDate.now() : readSpecificDate();
        }
        output.printMessage("2. All dates");
        output.printMessage("3. Enter a date (YYYY-MM-DD)");
        int choice = readChoice(1, 3, "Choose 1, 2, or 3.");
        if (choice == 1) {
            return LocalDate.now();
        }
        return choice == 2 ? null : readSpecificDate();
    }

    //read specific date.
    private LocalDate readSpecificDate() {
        while (true) {
            String value = input.readRequired("Report date (YYYY-MM-DD): ");
            try {
                return LocalDate.parse(value);
            } catch (java.time.format.DateTimeParseException exception) {
                output.printMessage("Enter a valid date in YYYY-MM-DD format.");
            }
        }
    }

    //read choice.
    private int readChoice(int minimum, int maximum, String errorMessage) {
        while (true) {
            int choice = input.readMenuSelection();
            if (choice >= minimum && choice <= maximum) {
                return choice;
            }
            output.printMessage(errorMessage);
        }
    }

    //view pending incidents.
    private void viewPendingIncidents() {
        displayIncidents(
                getPendingIncidents(),
                "There are no pending incidents."
        );
    }

    // Returns get pending incidents.
    private List<RescueIncident> getPendingIncidents() {
        List<RescueIncident> pending = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT
                    && incident.getAssignedTeam() == null) {
                pending.add(incident);
            }
        }
        return pending;
    }

    private List<RescueIncident> visibleIncidents() {
        List<RescueIncident> visible = new ArrayList<>();
        for (RescueIncident incident : incidentManager.getAllIncidents()) {
            if (canAccessIncident(incident)) {
                visible.add(incident);
            }
        }
        return visible;
    }

    private boolean canAccessIncident(RescueIncident incident) {
        if (activeRole != Role.RESCUE_TEAM_MEMBER) {
            return true;
        }
        RescueTeam assignedTeam = incident.getAssignedTeam();
        return assignedTeam != null
                && incident.getStatus() != IncidentStatus.COMPLETED
                && incident.getStatus() != IncidentStatus.REJECTED;
    }

    //split comma separated.
    private static List<String> splitCommaSeparated(String value) {
        if (value == null || value.trim().isEmpty()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        Arrays.stream(value.split(",", -1))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .forEach(values::add);
        return values;
    }

    private static final class TeamRegistrationDraft {
        private String teamId;
        private String teamName;
        private String capacity;
        private String categories;
        private List<String> skills = List.of();
        private List<RescueTeamMember> members = List.of();
    }

    private static <T> T await(Future<T> future) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "The incident task was interrupted.", exception
            );
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalStateException(
                    "The incident task failed.", cause
            );
        }
    }
}
