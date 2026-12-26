package dev.vexline.crafttotems.util;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** Способ активации ульты; игрок может выбрать свой в меню. */
public enum UltKey {
    SHIFT_RIGHT_CLICK("Shift + ПКМ"),
    DOUBLE_SNEAK("2× Shift"),
    SHIFT_F("Shift + F");

    private final String label;

    UltKey(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static UltKey of(CraftTotemsPlugin plugin, Player player) {
        String saved = player.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
        UltKey fallback = parse(plugin.getConfig().getString("ultimates.activation"), SHIFT_RIGHT_CLICK);
        return parse(saved, fallback);
    }

    public static void cycle(CraftTotemsPlugin plugin, Player player) {
        UltKey next = values()[(of(plugin, player).ordinal() + 1) % values().length];
        player.getPersistentDataContainer().set(key(plugin), PersistentDataType.STRING, next.name());
    }

    private static NamespacedKey key(CraftTotemsPlugin plugin) {
        return new NamespacedKey(plugin, "ult_key");
    }

    private static UltKey parse(String value, UltKey fallback) {
        for (UltKey option : values()) {
            if (option.name().equalsIgnoreCase(value)) return option;
        }
        return fallback;
    }
}
