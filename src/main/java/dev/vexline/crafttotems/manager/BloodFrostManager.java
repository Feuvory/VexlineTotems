package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.Database;
import dev.vexline.crafttotems.totem.TotemItemFactory;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class BloodFrostManager {
    private static final String META_ACTIVE = "bloodfrost.active";
    private static final String META_ENDS_AT = "bloodfrost.ends_at";
    private static final String META_LAST_AUTO = "bloodfrost.last_auto_token";
    private static final String META_TOKEN_SEASON = "bloodfrost.token_season";
    private static final String META_TOKEN_SERIAL = "bloodfrost.token_serial";

    private final CraftTotemsPlugin plugin;
    private final Database database;
    private final TotemItemFactory items;
    private final Set<String> droppedKeys = ConcurrentHashMap.newKeySet();

    private volatile boolean active;
    private volatile long endsAt;
    private long startedAt;
    private long totalDurationMs;
    private BossBar bossBar;
    private BukkitTask task;
    private volatile boolean autoTriggerPending;
    private volatile String tokenSeason;
    private volatile long tokenSerial = 1L;

    public BloodFrostManager(CraftTotemsPlugin plugin, Database database, TotemItemFactory items) {
        this.plugin = plugin;
        this.database = database;
        this.items = items;
    }

    public void loadStateAsync() {
        CompletableFuture<Set<String>> keys = database.loadBloodFrostDropKeys();
        CompletableFuture<String> activeMeta = database.getMeta(META_ACTIVE);
        CompletableFuture<String> endMeta = database.getMeta(META_ENDS_AT);
        CompletableFuture<String> tokenSeasonMeta = database.getMeta(META_TOKEN_SEASON);
        CompletableFuture<String> tokenSerialMeta = database.getMeta(META_TOKEN_SERIAL);

        CompletableFuture.allOf(keys, activeMeta, endMeta, tokenSeasonMeta, tokenSerialMeta).whenComplete((ignored, throwable) -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    tokenSeason = tokenSeasonMeta.get();
                    if (tokenSerialMeta.get() != null) tokenSerial = Math.max(1L, Long.parseLong(tokenSerialMeta.get()));
                } catch (Exception ignoredMeta) {
                }
                try {
                    droppedKeys.addAll(keys.get());
                } catch (Exception exception) {
                    plugin.getLogger().warning("Could not restore Blood Frost drop history: " + exception.getMessage());
                }
                try {
                    long savedEnd = endMeta.get() == null ? 0L : Long.parseLong(endMeta.get());
                    if ("true".equals(activeMeta.get()) && savedEnd > System.currentTimeMillis()) {
                        long duration = savedEnd - System.currentTimeMillis();
                        start(duration / 60_000.0, false, savedEnd);
                    }
                } catch (Exception exception) {
                    plugin.getLogger().warning("Could not restore Blood Frost state: " + exception.getMessage());
                }
            });
        });
    }

    public boolean isActive() {
        return active && endsAt > System.currentTimeMillis();
    }

    public void startDefault() {
        double minutes = plugin.getConfig().getDouble("bloodfrost.duration-minutes", 60.0);
        start(minutes, true, 0L);
    }

    public void startMinutes(double minutes) {
        start(minutes, true, 0L);
    }

    private void start(double minutes, boolean announce, long explicitEnd) {
        cancelTask();
        long durationMs = Math.max(1L, Math.round(minutes * 60_000.0));
        this.startedAt = System.currentTimeMillis();
        this.totalDurationMs = durationMs;
        this.endsAt = explicitEnd > System.currentTimeMillis() ? explicitEnd : startedAt + durationMs;
        this.active = true;

        database.setMeta(META_ACTIVE, "true");
        database.setMeta(META_ENDS_AT, String.valueOf(endsAt));
        ensureBossBar();

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showBossBar(bossBar);
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickBossBar, 0L, 20L);
        if (announce) plugin.messages().broadcast("bloodfrost.start");
    }

    public void stop(boolean announce) {
        boolean wasActive = active;
        active = false;
        endsAt = 0L;
        cancelTask();
        if (bossBar != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.hideBossBar(bossBar);
            }
        }
        database.setMeta(META_ACTIVE, "false");
        database.setMeta(META_ENDS_AT, "0");
        if (announce && wasActive) plugin.messages().broadcast("bloodfrost.stop");
    }

    public void shutdown() {
        cancelTask();
        if (bossBar != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.hideBossBar(bossBar);
            }
        }
    }

    public void handlePlayerKill(Player victim, Player killer) {
        if (!isActive()) return;
        String seasonKey = seasonToken();
        String dedupeKey = seasonKey + "|" + victim.getUniqueId();

        boolean firstThisSeason;
        synchronized (droppedKeys) {
            firstThisSeason = droppedKeys.add(dedupeKey);
        }
        if (firstThisSeason) {
            database.recordBloodFrostDrop(seasonKey, victim.getUniqueId());
            victim.getWorld().dropItemNaturally(victim.getLocation(), items.createSoulShard(1));
            plugin.messages().send(killer, "bloodfrost.shard-dropped",
                    Placeholder.unparsed("victim", victim.getName()));
        } else {
            plugin.messages().send(killer, "bloodfrost.shard-limit");
        }
    }

    public void onWinterEnded() {
        if (!plugin.getConfig().getBoolean("bloodfrost.auto-start.enabled", true) || autoTriggerPending) return;
        autoTriggerPending = true;
        String token = seasonToken();
        database.getMeta(META_LAST_AUTO).whenComplete((lastToken, throwable) -> {
            if (!plugin.isEnabled()) {
                autoTriggerPending = false;
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    if (!token.equals(lastToken) && !isActive()) {
                        database.setMeta(META_LAST_AUTO, token);
                        double minutes = plugin.getConfig().getDouble("bloodfrost.auto-start.duration-minutes", 45.0);
                        start(minutes, true, 0L);
                    }
                } finally {
                    autoTriggerPending = false;
                }
            });
        });
    }

    public synchronized String seasonToken() {
        dev.vexline.crafttotems.totem.Season current;
        java.util.List<Player> online = new java.util.ArrayList<>(Bukkit.getOnlinePlayers());
        if (!online.isEmpty()) {
            current = plugin.seasons().currentSeason(online.get(0));
        } else {
            current = plugin.seasons().fallbackSeason(System.currentTimeMillis());
        }
        if (tokenSeason == null) {
            tokenSeason = current.name();
            database.setMeta(META_TOKEN_SEASON, tokenSeason);
            database.setMeta(META_TOKEN_SERIAL, String.valueOf(tokenSerial));
        } else if (!tokenSeason.equals(current.name())) {
            tokenSeason = current.name();
            tokenSerial++;
            database.setMeta(META_TOKEN_SEASON, tokenSeason);
            database.setMeta(META_TOKEN_SERIAL, String.valueOf(tokenSerial));
        }
        return tokenSeason + "-" + tokenSerial;
    }

    private void tickBossBar() {
        long now = System.currentTimeMillis();
        if (!active || now >= endsAt) {
            stop(true);
            return;
        }
        ensureBossBar();
        long remainingSeconds = Math.max(1L, (endsAt - now) / 1000L);
        long minutes = remainingSeconds / 60L;
        long seconds = remainingSeconds % 60L;
        String timer = String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds);
        bossBar.name(dev.vexline.crafttotems.util.Text.parse(
                "<dark_purple><bold>Кровавая Стужа <gray>· <white>" + timer));
        float progress = (float) ((double) (endsAt - now) / Math.max(1L, totalDurationMs));
        bossBar.progress(Math.max(0.0f, Math.min(1.0f, progress)));

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showBossBar(bossBar);
        }
    }

    private void ensureBossBar() {
        if (bossBar == null) {
            BossBar.Color color = BossBar.Color.PURPLE;
            try {
                color = BossBar.Color.valueOf(plugin.getConfig().getString("bloodfrost.bossbar-color", "PURPLE")
                        .toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
            bossBar = BossBar.bossBar(
                    dev.vexline.crafttotems.util.Text.parse("<dark_purple>Кровавая Стужа"),
                    1.0f, color, BossBar.Overlay.PROGRESS);
        }
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
