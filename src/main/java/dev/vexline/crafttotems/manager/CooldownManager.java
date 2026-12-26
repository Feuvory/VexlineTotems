package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CooldownManager {
    private final CraftTotemsPlugin plugin;
    private final Map<UUID, Long> ultimateExpiry = new ConcurrentHashMap<>();

    public CooldownManager(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public long getRemainingMillis(UUID uuid) {
        Long expiry = ultimateExpiry.get(uuid);
        if (expiry == null) return 0L;
        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0L) {
            ultimateExpiry.remove(uuid, expiry);
            return 0L;
        }
        return remaining;
    }

    public long getRemainingMillis(Player player) {
        return getRemainingMillis(player.getUniqueId());
    }

    public String formatUltimateRemaining(Player player) {
        long millis = getRemainingMillis(player);
        if (millis <= 0L) return "0";
        return formatSeconds(millis / 1000.0);
    }

    public String formatSeconds(double seconds) {
        if (seconds <= 0.0) return "0";
        String formatted = String.format(Locale.ROOT, "%.1f", seconds);
        return formatted.endsWith(".0") ? formatted.substring(0, formatted.length() - 2) : formatted;
    }

    public void setUltimateCooldown(Player player, TotemType type, boolean resonant) {
        double base = plugin.getConfig().getDouble("ultimates.cooldown-seconds." + type.name(), 30.0);
        if (resonant) {
            base *= plugin.getConfig().getDouble("resonance.cooldown-multiplier", 0.8);
        }
        ultimateExpiry.put(player.getUniqueId(), System.currentTimeMillis() + Math.round(base * 1000.0));
    }

    public void reduce(Player player, double seconds) {
        ultimateExpiry.computeIfPresent(player.getUniqueId(), (id, expiry) -> expiry - Math.round(seconds * 1000.0));
    }

    public void cleanup() {
        long now = System.currentTimeMillis();
        ultimateExpiry.entrySet().removeIf(entry -> entry.getValue() <= now);
    }
}
