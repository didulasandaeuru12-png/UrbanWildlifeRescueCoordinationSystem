package main.user;

import main.model.Role;


public final class User {
    private final String username;
    private final Role role;

    public User(String username, Role role) {
        if (username == null || username.trim().isEmpty() || role == null) {
            throw new IllegalArgumentException(
                    "Username and role are required."
            );
        }
        this.username = username.trim();
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public Role getRole() {
        return role;
    }
}
