package main.service;

import main.exception.FileOperationException;
import main.exception.InvalidCsvDataException;
import main.model.Role;
import main.user.User;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class AuthService {
    private static final String HEADER =
            "username,passwordSalt,passwordHash,role";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH_BITS = 256;

    private final Path usersFile;

    public AuthService(Path usersFile) {
        if (usersFile == null) {
            throw new IllegalArgumentException("Users file cannot be null.");
        }
        this.usersFile = usersFile;
    }


    public Optional<User> authenticate(String username, String password) {
        if (username == null || username.trim().isEmpty()
                || password == null || password.isEmpty()) {
            return Optional.empty();
        }

        List<String> lines;
        try {
            lines = Files.readAllLines(usersFile, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new FileOperationException(
                    "Could not read user accounts from " + usersFile + ".",
                    exception
            );
        }
        String storedHeader = lines.isEmpty()
                ? ""
                : stripBom(lines.get(0)).trim();
        if (!HEADER.equals(storedHeader)) {
            throw new InvalidCsvDataException(
                    "User CSV must start with: " + HEADER
            );
        }

        String requestedName = username.trim();
        Set<String> seenNames = new HashSet<>();
        User match = null;
        boolean passwordMatches = false;
        for (int index = 1; index < lines.size(); index++) {
            String line = lines.get(index).trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] fields = line.split(",", -1);
            int lineNumber = index + 1;
            if (fields.length != 4 || fields[0].isBlank()) {
                throw invalidLine(lineNumber,
                        "expected four fields and a non-empty username");
            }
            String storedName = fields[0].trim();
            String normalizedName = storedName.toLowerCase(Locale.ROOT);
            if (!seenNames.add(normalizedName)) {
                throw invalidLine(lineNumber, "duplicate username '" + storedName + "'");
            }

            byte[] salt;
            byte[] expectedHash;
            Role role;
            try {
                salt = Base64.getDecoder().decode(fields[1]);
                expectedHash = Base64.getDecoder().decode(fields[2]);
                role = Role.fromString(fields[3]);
                if (salt.length < 16 || expectedHash.length != KEY_LENGTH_BITS / 8) {
                    throw new IllegalArgumentException("invalid password hash or salt length");
                }
            } catch (IllegalArgumentException exception) {
                throw invalidLine(lineNumber, "invalid account data: "
                        + exception.getMessage());
            }

            if (storedName.equalsIgnoreCase(requestedName)) {
                byte[] actualHash = hashPassword(password.toCharArray(), salt);
                passwordMatches = MessageDigest.isEqual(expectedHash, actualHash);
                match = new User(storedName, role);
            }
        }
        return match != null && passwordMatches
                ? Optional.of(match)
                : Optional.empty();
    }

    private static byte[] hashPassword(char[] password, byte[] salt) {
        PBEKeySpec specification = new PBEKeySpec(
                password, salt, ITERATIONS, KEY_LENGTH_BITS
        );
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(specification).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Password hashing is unavailable.", exception
            );
        } finally {
            specification.clearPassword();
            java.util.Arrays.fill(password, '\0');
        }
    }

    private static InvalidCsvDataException invalidLine(
            int lineNumber,
            String message
    ) {
        return new InvalidCsvDataException(
                "Invalid user CSV record at line " + lineNumber + ": "
                        + message + "."
        );
    }

    private static String stripBom(String value) {
        return value.startsWith("\uFEFF") ? value.substring(1) : value;
    }
}
