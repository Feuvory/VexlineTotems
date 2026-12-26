package dev.vexline.crafttotems.totem;

import java.util.Locale;

public enum TotemType {
    HARVEST(Season.AUTUMN, 1001, "<green>Тотем Жатвы", "Жатва", "✿"),
    FORGE(Season.WINTER, 1002, "<gold>Тотем Горна", "Горн", "⚒"),
    CAULDRON(Season.SPRING, 1003, "<light_purple>Тотем Котла", "Котёл", "⚗"),
    WIND(Season.SUMMER, 1004, "<aqua>Тотем Ветра", "Ветер", "➶");

    private final Season peakSeason;
    private final int defaultModelData;
    private final String defaultDisplayName;
    private final String defaultShortName;
    private final String defaultGlyph;

    TotemType(Season peakSeason, int defaultModelData, String defaultDisplayName, String defaultShortName, String defaultGlyph) {
        this.peakSeason = peakSeason;
        this.defaultModelData = defaultModelData;
        this.defaultDisplayName = defaultDisplayName;
        this.defaultShortName = defaultShortName;
        this.defaultGlyph = defaultGlyph;
    }

    public Season getPeakSeason() {
        return peakSeason;
    }

    public int getDefaultModelData() {
        return defaultModelData;
    }

    public String getDefaultDisplayName() {
        return defaultDisplayName;
    }

    public String getDefaultShortName() {
        return defaultShortName;
    }

    public String getDefaultGlyph() {
        return defaultGlyph;
    }

    public static TotemType fromString(String value) {
        if (value == null) return null;
        String clean = value.trim().toUpperCase(Locale.ROOT);
        for (TotemType type : values()) {
            if (type.name().equals(clean) || type.getDefaultShortName().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        return null;
    }
}
