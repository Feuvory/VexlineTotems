package dev.vexline.crafttotems.util;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AntiAbuseTracker {
    private final CraftTotemsPlugin plugin;
    private final Map<String, Long> boneMealUntil = new ConcurrentHashMap<>();
    private final Map<String, Long> lastCropBreak = new ConcurrentHashMap<>();
    private final Map<UUID, long[]> harvestWindows = new ConcurrentHashMap<>();
    private final Map<String, Long> actionCooldowns = new ConcurrentHashMap<>();

    public AntiAbuseTracker(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void markBoneMealArea(Block center) {
        int radius = plugin.getConfig().getInt("anti-abuse.bone-meal-area-radius", 2);
        long expiry = System.currentTimeMillis() + plugin.getConfig().getLong("anti-abuse.bone-meal-window-seconds", 60) * 1000L;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Block block = center.getRelative(x, 0, z);
                boneMealUntil.put(locationKey(block.getLocation()), expiry);
            }
        }
    }

    public boolean isBoneMealed(Block block) {
        Long expiry = boneMealUntil.get(locationKey(block.getLocation()));
        if (expiry == null) return false;
        if (expiry < System.currentTimeMillis()) {
            boneMealUntil.remove(locationKey(block.getLocation()), expiry);
            return false;
        }
        return true;
    }

    public boolean allowCropHarvest(Player player, Block block) {
        long now = System.currentTimeMillis();
        String key = locationKey(block.getLocation());
        Long previousBreak = lastCropBreak.get(key);
        long minRepeat = plugin.getConfig().getLong("anti-abuse.min-harvest-repeat-millis", 3000);
        if (previousBreak != null && now - previousBreak < minRepeat) {
            return false;
        }
        if (isBoneMealed(block)) {
            return false;
        }

        long[] window = harvestWindows.computeIfAbsent(player.getUniqueId(), ignored -> new long[]{now, 0});
        synchronized (window) {
            if (now - window[0] >= 60_000L) {
                window[0] = now;
                window[1] = 0;
            }
            int max = plugin.getConfig().getInt("anti-abuse.max-harvest-events-per-minute", 80);
            if (window[1] >= max) return false;
            window[1]++;
        }
        lastCropBreak.put(key, now);
        return true;
    }

    public boolean allowAction(String key, long cooldownMillis) {
        long now = System.currentTimeMillis();
        String fullKey = "action:" + key;
        Long expiry = actionCooldowns.get(fullKey);
        if (expiry != null && expiry > now) return false;
        actionCooldowns.put(fullKey, now + cooldownMillis);
        return true;
    }

    public void cleanup() {
        long now = System.currentTimeMillis();
        boneMealUntil.entrySet().removeIf(entry -> entry.getValue() < now - 60_000L);
        lastCropBreak.entrySet().removeIf(entry -> entry.getValue() < now - 3_600_000L);
        actionCooldowns.entrySet().removeIf(entry -> entry.getValue() < now);
        harvestWindows.entrySet().removeIf(entry -> now - entry.getValue()[0] > 300_000L);
    }

    public static String locationKey(Location location) {
        World world = location.getWorld();
        return (world == null ? "unknown" : world.getName()) + ":" + location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }
}
