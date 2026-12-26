package dev.vexline.crafttotems.util;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

/** Аура и эффект ульты. Открываются уровнем тотема, на баланс не влияют. */
public enum Cosmetic {
    NONE("Без эффекта", 1, null),
    NATURE("Изумрудные искры", 1, Particle.HAPPY_VILLAGER),
    MELODY("Мелодия", 2, Particle.NOTE),
    STARS("Звёздная пыль", 2, Particle.END_ROD),
    SOUL("Пламя душ", 3, Particle.SOUL_FIRE_FLAME),
    AWAKENED("Пробуждённый", 4, Particle.TOTEM_OF_UNDYING);

    private final String label;
    private final int tier;
    private final Particle particle;

    Cosmetic(String label, int tier, Particle particle) {
        this.label = label;
        this.tier = tier;
        this.particle = particle;
    }

    public String label() {
        return label;
    }

    public static Cosmetic of(CraftTotemsPlugin plugin, Player player) {
        String saved = player.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
        PlayerProfile profile = plugin.totems().profile(player);
        for (Cosmetic option : values()) {
            if (option.name().equals(saved) && profile != null && option.tier <= profile.getTier()) return option;
        }
        return NONE;
    }

    /** Переключает на следующий открытый эффект. */
    public static void cycle(CraftTotemsPlugin plugin, Player player) {
        PlayerProfile profile = plugin.totems().profile(player);
        if (profile == null) return;
        int index = of(plugin, player).ordinal();
        Cosmetic next;
        do {
            index = (index + 1) % values().length;
            next = values()[index];
        } while (next.tier > profile.getTier());
        player.getPersistentDataContainer().set(key(plugin), PersistentDataType.STRING, next.name());
    }

    public static void aura(CraftTotemsPlugin plugin, Player player) {
        Cosmetic current = of(plugin, player);
        if (current.particle == null || hidden(player) || plugin.totems().equipped(player) == null) return;
        double angle = (System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2.0;
        player.getWorld().spawnParticle(current.particle,
                player.getLocation().add(Math.cos(angle) * 0.7, 1.0, Math.sin(angle) * 0.7), 1, 0, 0, 0, 0);
    }

    public static void burst(CraftTotemsPlugin plugin, Player player) {
        Cosmetic current = of(plugin, player);
        if (current.particle == null || hidden(player)) return;
        player.getWorld().spawnParticle(current.particle, player.getLocation().add(0, 1, 0), 60, 1.2, 0.9, 1.2, 0.08);
    }

    // Аура не должна выдавать невидимок, наблюдателей и крадущихся.
    private static boolean hidden(Player player) {
        return player.isDead() || player.isSneaking() || player.getGameMode() == GameMode.SPECTATOR
                || player.hasPotionEffect(PotionEffectType.INVISIBILITY) || player.hasMetadata("vanished");
    }

    private static NamespacedKey key(CraftTotemsPlugin plugin) {
        return new NamespacedKey(plugin, "cosmetic");
    }
}
