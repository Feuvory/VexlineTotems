package dev.vexline.crafttotems.totem;

import java.util.Locale;
import java.util.Optional;

public enum Season {
    SPRING("Весна"),
    SUMMER("Лето"),
    AUTUMN("Осень"),
    WINTER("Зима");

    private final String displayName;

    Season(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<Season> parse(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String clean = input.toLowerCase(Locale.ROOT)
                .replaceAll("§[0-9a-fk-orxA-FK-ORX]", "")
                .replaceAll("&#[0-9a-fA-F]{6}", "")
                .replaceAll("&[0-9a-fk-orA-FK-OR]", "")
                .replaceAll("<[^>]+>", "")
                .replaceAll("[0-9]", "")
                .trim();

        if (clean.contains("spring") || clean.contains("весн")) return Optional.of(SPRING);
        if (clean.contains("summer") || clean.contains("лето") || clean.contains("летн")) return Optional.of(SUMMER);
        if (clean.contains("autumn") || clean.contains("fall") || clean.contains("осен") || clean.contains("осін")) return Optional.of(AUTUMN);
        if (clean.contains("winter") || clean.contains("зим")) return Optional.of(WINTER);

        for (Season season : values()) {
            if (season.name().toLowerCase(Locale.ROOT).equals(clean)) {
                return Optional.of(season);
            }
        }
        return Optional.empty();
    }
}
