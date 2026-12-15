package main.service;

import main.util.AppLogger;

import main.exception.InvalidTeamException;
import main.model.RescueTeam;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RescueTeamManager {
    private final Map<String, RescueTeam> teams = new LinkedHashMap<>();

    public RescueTeamManager() {
    }

    public RescueTeamManager(Collection<RescueTeam> initialTeams) {
        if (initialTeams == null) {
            throw new IllegalArgumentException("Initial teams cannot be null.");
        }
        for (RescueTeam team : initialTeams) {
            registerTeam(team);
        }
    }

    public synchronized RescueTeam registerTeam(RescueTeam team) {
        if (team == null || !team.validateTeam()) {
            AppLogger.warning("TEAM_VALIDATION_FAILED",
                    "Cannot register a null or invalid rescue team.");
            throw new InvalidTeamException(
                    "Cannot register a null or invalid rescue team."
            );
        }
        String teamId = team.getTeamId().trim();
        if (teams.containsKey(teamId)) {
            AppLogger.warning("TEAM_VALIDATION_FAILED",
                    "Duplicate team ID: " + teamId);
            throw new InvalidTeamException(
                    "A rescue team with ID '" + teamId + "' already exists."
            );
        }
        teams.put(teamId, team);
        AppLogger.info("TEAM_REGISTERED", "Team ID: " + teamId);
        return team;
    }

    public synchronized RescueTeam addRescueTeam(RescueTeam team) {
        return registerTeam(team);
    }

    public synchronized Optional<RescueTeam> findTeam(String teamId) {
        if (teamId == null || teamId.trim().isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(teams.get(teamId.trim()));
    }

    public synchronized List<RescueTeam> getAllTeams() {
        return Collections.unmodifiableList(new ArrayList<>(teams.values()));
    }
}
