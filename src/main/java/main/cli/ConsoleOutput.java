package main.cli;

import main.model.RescueIncident;
import main.model.RescueTeam;

import java.io.PrintStream;

public class ConsoleOutput {
    private final PrintStream output;

    public ConsoleOutput(PrintStream output) {
        if (output == null) {
            throw new IllegalArgumentException("Console output cannot be null.");
        }
        this.output = output;
    }

    public void printMenu() {
        output.println();
        output.println("========================================");
        output.println(" URBAN WILDLIFE RESCUE COORDINATION");
        output.println("========================================");
        output.println("1. Report New Incident");
        output.println("2. View All Incidents");
        output.println("3. View Incident Priority");
        output.println("4. Register Rescue Team");
        output.println("5. View Rescue Teams");
        output.println("6. Search Suitable Teams");
        output.println("7. Assign Rescue Team");
        output.println("8. Update Incident Status");
        output.println("9. Generate Rescue Report");
        output.println("10. View Pending Incidents");
        output.println("11. View Incident Details");
        output.println("12. Exit");
        output.println("13. Logout");
    }

    public void printPublicReporterMenu() {
        output.println();
        output.println("PUBLIC REPORTER");
        output.println("1. Report New Incident");
        output.println("2. Exit");
    }

    public void printIncident(RescueIncident incident) {
        output.println(incident.getIncidentSummary());
    }

    public void printTeam(RescueTeam team) {
        output.println(team);
        output.println("  Animal categories: "
                + String.join(", ", team.getSupportedAnimalCategories()));
        output.println("  Rescue skills: "
                + String.join(", ", team.getRescueSkills()));
        output.println("  Equipment: "
                + (team.getAvailableEquipment().isEmpty()
                ? "None"
                : team.getAvailableEquipment()));
    }

    public void printMessage(String message) {
        output.println(message);
    }
}
