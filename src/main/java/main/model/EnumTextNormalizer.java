package main.model;

import java.util.Locale;

final class EnumTextNormalizer {
    private EnumTextNormalizer() {
    }

    static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
    }
}
