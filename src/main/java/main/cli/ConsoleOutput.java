package main.cli;

import main.model.RescueIncident;
import main.model.RescueTeam;
import main.model.Role;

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
        output.println("12. Logout");
        output.println("13. Exit");
    }

    public void printMenu(Role role) {
        output.println();
        output.println("========================================");
        output.println(" URBAN WILDLIFE RESCUE COORDINATION");
        output.println("========================================");
        switch (role) {
            case ORGANIZATION_STAFF:
                output.println("STAFF MENU");
                output.println("1. Report New Incident");
                output.println("2. View All Incidents");
                output.println("3. View Incident Priority");
                output.println("4. Update Incident Status");
                output.println("5. Generate Rescue Report");
                output.println("6. View Pending Incidents");
                output.println("7. View Incident Details");
                output.println("8. Logout");
                output.println("9. Exit");
                break;
            case RESCUE_COORDINATOR:
                output.println("COORDINATOR MENU");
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
                output.println("12. Logout");
                output.println("13. Exit");
                break;
            case RESCUE_TEAM_MEMBER:
                output.println("TEAM MENU");
                output.println("1. View Assigned Incidents");
                output.println("2. View Incident Details");
                output.println("3. Update Rescue Status");
                output.println("4. Logout");
                output.println("5. Exit");
                break;
            default:
                throw new IllegalArgumentException(
                        "A staff, coordinator, or team role is required.");
        }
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
