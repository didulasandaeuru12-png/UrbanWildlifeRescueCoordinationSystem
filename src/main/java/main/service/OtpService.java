package main.service;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.function.Supplier;

/** Generates and verifies the console demo OTP used during incident reporting. */
public class OtpService {
    private static final int CODE_LENGTH = 6;
    private static final int CODE_RANGE = 1_000_000;
    private final Supplier<String> codeGenerator;

    public OtpService() {
        SecureRandom random = new SecureRandom();
        this.codeGenerator = () -> String.format(Locale.ROOT,
                "%0" + CODE_LENGTH + "d", random.nextInt(CODE_RANGE));
    }

    public OtpService(Supplier<String> codeGenerator) {
        if (codeGenerator == null) {
            throw new IllegalArgumentException("OTP code generator cannot be null.");
        }
        this.codeGenerator = codeGenerator;
    }

    public String generateCode() {
        String code = codeGenerator.get();
        if (code == null || !code.matches("[0-9]{6}")) {
            throw new IllegalStateException("OTP generator must return six digits.");
        }
        return code;
    }

    public boolean matches(String expectedCode, String enteredCode) {
        return expectedCode != null && enteredCode != null
                && expectedCode.equals(enteredCode.trim());
    }
}
