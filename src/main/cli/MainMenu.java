package main.cli;

import main.exception.FileOperationException;
import main.exception.DuplicateIncidentException;
import main.exception.InvalidCsvDataException;
import main.concurrent.IncidentProcessor;
import main.model.Animal;
import main.model.AnimalCondition;
import main.model.Bird;
import main.model.Equipment;
import main.model.IncidentStatus;
import main.model.Mammal;
import main.model.Priority;
import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.Reptile;
import main.service.IncidentManager;
import main.service.ReportGenerator;
import main.service.RescueTeamManager;
import main.io.FileManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

public class MainMenu implements Menu {
    private final ConsoleInput input;
    private final ConsoleOutput output;
    private final IncidentManager incidentManager;
    private final RescueTeamManager rescueTeamManager;
    private final IncidentProcessor incidentProcessor;
    private final ReportGenerator reportGenerator;
    private final FileManager fileManager;
    private boolean running;

    public MainMenu(
            ConsoleInput input,
            ConsoleOutput output,
            IncidentManager incidentManager,
            RescueTeamManager rescueTeamManager,
            IncidentProcessor incidentProcessor,
            ReportGenerator reportGenerator,
            FileManager fileManager
    ) {
        if (input == null || output == null || incidentManager == null
                || rescueTeamManager == null
                || incidentProcessor == null || reportGenerator == null
                || fileManager == null) {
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
    }

    @Override
    public void run() {
        running = true;
        while (running) {
            output.printMenu();
            try {
                dispatch(input.readMenuSelection());
            } catch (ConsoleInput.EndOfInputException exception) {
                output.printMessage("Input ended. Exiting.");
                running = false;
            } catch (IllegalArgumentException | IllegalStateException
                     | DuplicateIncidentException | InvalidCsvDataException
                     | FileOperationException exception) {
                output.printMessage("Error: " + exception.getMessage());
            }
        }
    }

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
                output.printMessage("Goodbye.");
                running = false;
                break;
            default:
                output.printMessage("Invalid selection. Choose a number from 1 to 11.");
        }
    }

    private void reportNewIncident() {
        Animal animal = readAnimal();
        String location = input.readRequired("Approximate location: ");
        int animalCount = input.readPositiveInteger("Number of animals: ");
        boolean immediateDanger =
                input.readYesNo("Is the animal in immediate danger? (Yes/No): ");
        String requirements =
                input.readOptional("Special requirements (optional): ");
        String contact = input.readRequired("Reporter contact number: ");

        RescueIncident incident = await(incidentProcessor.processReportAsync(
                new IncidentProcessor.IncomingReport(
                        animal,
                        location,
                        animalCount,
                        immediateDanger,
                        requirements,
                        contact
                )
        ));
        try {
            fileManager.saveIncident(incident);
        } catch (IllegalArgumentException | IllegalStateException
                 | DuplicateIncidentException | InvalidCsvDataException
                 | FileOperationException exception) {
            incidentManager.removeIncident(incident.getIncidentId());
            throw exception;
        }
        output.printMessage("Incident reported successfully.");
        output.printIncident(incident);
    }

    private Animal readAnimal() {
        String animalType = input.readRequired(
                "Animal type (Bird, Reptile or Mammal): "
        );
        String animalId = "AN-" + java.util.UUID.randomUUID()
                .toString().substring(0, 8).toUpperCase();
        String species = input.readRequired("Species: ");
        int age = input.readNonNegativeInteger("Approximate age in years: ");
        AnimalCondition condition = input.readAnimalCondition();

        switch (animalType.trim().toLowerCase()) {
            case "bird":
                return new Bird(animalId, species, age, condition);
            case "reptile":
                return new Reptile(animalId, species, age, condition);
            case "mammal":
                return new Mammal(animalId, species, age, condition);
            default:
                throw new IllegalArgumentException(
                        "Animal type must be Bird, Reptile or Mammal."
                );
        }
    }

    private void viewAllIncidents() {
        List<RescueIncident> incidents = incidentManager.getAllIncidents();
        if (incidents.isEmpty()) {
            output.printMessage("There are no incidents to display.");
            return;
        }
        for (RescueIncident incident : incidents) {
            output.printIncident(incident);
            output.printMessage("----------------------------------------");
        }
    }

    private void viewIncidentsByPriority() {
        List<RescueIncident> incidents =
                incidentManager.getIncidentsByPriority();
        if (incidents.isEmpty()) {
            output.printMessage("There are no incidents to display.");
            return;
        }
        for (RescueIncident incident : incidents) {
            output.printMessage(incident.getPriority() + " | "
                    + incident.getIncidentId() + " | "
                    + incident.getLocation());
        }
    }

    private void registerRescueTeam() {
        String teamId = input.readRequired("Team ID: ");
        String teamName = input.readRequired("Team name: ");
        int capacity = input.readPositiveInteger(
                "Maximum simultaneous incidents: "
        );
        RescueTeam team = new RescueTeam(teamId, teamName, capacity);

        for (String category : splitCommaSeparated(
                input.readRequired("Supported animal categories (comma separated): ")
        )) {
            team.addSupportedAnimalCategory(category);
        }
        for (String skill : splitCommaSeparated(
                input.readOptional("Rescue skills (comma separated, optional): ")
        )) {
            team.addRescueSkill(skill);
        }
        addEquipment(team);

        if (rescueTeamManager.findTeam(teamId).isPresent()) {
            throw new IllegalArgumentException(
                    "A rescue team with ID '" + teamId + "' already exists."
            );
        }
        fileManager.saveTeam(team);
        rescueTeamManager.registerTeam(team);
        output.printMessage("Rescue team registered successfully.");
        output.printTeam(team);
    }

    private void addEquipment(RescueTeam team) {
        String entries = input.readOptional(
                "Equipment as name:usage entries separated by semicolons "
                        + "(optional): "
        );
        if (entries.isEmpty()) {
            return;
        }

        int equipmentNumber = 1;
        for (String entry : entries.split(";", -1)) {
            String[] fields = entry.trim().split(":", 2);
            if (fields.length != 2 || fields[0].trim().isEmpty()
                    || fields[1].trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "Equipment must use the format name:usage."
                );
            }
            team.addEquipment(new Equipment(
                    team.getTeamId() + "-E" + equipmentNumber++,
                    fields[0].trim(),
                    fields[1].trim()
            ));
        }
    }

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

    private void searchSuitableTeams() {
        List<RescueIncident> pendingIncidents = getPendingIncidents();
        if (pendingIncidents.isEmpty()) {
            output.printMessage("There are no pending incidents to search.");
            return;
        }
        String incidentId = input.readRequired("Incident ID: ");
        RescueIncident incident = incidentManager.getIncident(incidentId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT
                || incident.getAssignedTeam() != null) {
            throw new IllegalStateException(
                    "Only unassigned pending incidents can be searched."
            );
        }

        IncidentProcessor.TeamSearchResult result = await(
                incidentProcessor.searchSuitableTeams(
                        List.of(incident),
                        rescueTeamManager.getAllTeams()
                ).get(0)
        );
        List<RescueTeam> matches = result.getSuitableTeams();
        if (matches.isEmpty()) {
            output.printMessage("No suitable rescue teams found.");
            return;
        }
        output.printMessage("Suitable rescue teams for " + incidentId + ":");
        for (RescueTeam team : matches) {
            output.printTeam(team);
        }
    }

    private void assignRescueTeam() {
        String incidentId = input.readRequired("Incident ID: ");
        String teamId = input.readRequired("Team ID to assign: ");
        RescueTeam team = rescueTeamManager.findTeam(teamId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No rescue team found with ID '" + teamId + "'."
                ));
        RescueIncident assigned = incidentManager.assignTeam(incidentId, team);
        fileManager.saveTeamAssignment(assigned);
        fileManager.updateTeam(team);
        output.printMessage("Team " + teamId + " assigned to incident "
                + incidentId + ".");
    }

    private void updateIncidentStatus() {
        String incidentId = input.readRequired("Incident ID: ");
        IncidentStatus status = input.readIncidentStatus();
        RescueIncident updated =
                incidentManager.updateIncidentStatus(incidentId, status);
        fileManager.saveIncidentStatus(updated);
        if (updated.getAssignedTeam() != null
                && (status == IncidentStatus.COMPLETED
                || status == IncidentStatus.REJECTED)) {
            fileManager.updateTeam(updated.getAssignedTeam());
        }
        output.printMessage("Incident status updated to " + status + ".");
    }

    private void generateRescueReport() {
        output.printMessage("Choose report: 1. Completed  2. Pending"
                + "  3. Assigned/In Progress  4. Priority Summary");
        int reportSelection;
        do {
            reportSelection = input.readMenuSelection();
            if (reportSelection < 1 || reportSelection > 4) {
                output.printMessage("Choose a report from 1 to 4.");
            }
        } while (reportSelection < 1 || reportSelection > 4);

        java.nio.file.Path reportPath;
        switch (reportSelection) {
            case 1:
                reportPath = reportGenerator.generateCompletedIncidentsReport();
                break;
            case 2:
                reportPath = reportGenerator.generatePendingIncidentsReport();
                break;
            case 3:
                reportPath = reportGenerator.generateAssignedIncidentsReport();
                break;
            case 4:
                reportPath = reportGenerator.generatePrioritySummaryReport();
                break;
            default:
                throw new IllegalStateException("Unsupported report selection.");
        }
        output.printMessage("Report saved to: " + reportPath.toAbsolutePath());
    }

    private void viewPendingIncidents() {
        List<RescueIncident> pendingIncidents = getPendingIncidents();
        if (pendingIncidents.isEmpty()) {
            output.printMessage("There are no pending incidents.");
            return;
        }
        for (RescueIncident incident : pendingIncidents) {
            output.printIncident(incident);
            output.printMessage("----------------------------------------");
        }
    }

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
