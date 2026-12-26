package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.hook.PapiBridge;
import dev.vexline.crafttotems.totem.Season;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SeasonManager {
    private final CraftTotemsPlugin plugin;
    private final Map<UUID, Season> current = new ConcurrentHashMap<>();

    public SeasonManager(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Season next = resolve(player);
            Season old = current.put(player.getUniqueId(), next);
            if (plugin.bloodFrost() != null) {
                plugin.bloodFrost().seasonToken();
                if (old == Season.WINTER && next != Season.WINTER) {
                    plugin.bloodFrost().onWinterEnded();
                }
            }
        }
    }

    public void remove(UUID uuid) {
        current.remove(uuid);
    }

    public Season currentSeason(Player player) {
        return current.computeIfAbsent(player.getUniqueId(), ignored -> resolve(player));
    }

    public Season resolve(Player player) {
        if (isSeasonsPlusPlaceholderAvailable()) {
            try {
                String raw = PapiBridge.readCurrentSeason(player);
                if (raw != null && !raw.contains("%seasons_current%")) {
                    var parsed = Season.parse(raw);
                    if (parsed.isPresent()) return parsed.get();
                }
            } catch (Throwable ignored) {
                // PlaceholderAPI/SeasonsPlus bridge is optional; fallback timer below is authoritative.
            }
        }
        return fallbackSeason(System.currentTimeMillis());
    }

    private boolean isSeasonsPlusPlaceholderAvailable() {
        if (!plugin.isPlaceholderApiEnabled()) return false;
        Plugin seasonsPlus = Bukkit.getPluginManager().getPlugin("SeasonsPlus");
        return seasonsPlus != null && seasonsPlus.isEnabled();
    }

    public Season fallbackSeason(long epochMillis) {
        List<Season> order = getOrder();
        long durationMs = getDurationMillis();
        long cycle = Math.floorDiv(epochMillis - getAnchor(), durationMs);
        int index = (int) Math.floorMod(cycle, order.size());
        return order.get(index);
    }

    public String currentSeasonToken() {
        long durationMs = getDurationMillis();
        long cycle = Math.floorDiv(System.currentTimeMillis() - getAnchor(), durationMs);
        return fallbackSeason(System.currentTimeMillis()).name() + "-" + cycle;
    }

    private long getDurationMillis() {
        return Math.max(60L, plugin.getConfig().getLong("seasons.fallback.duration-seconds", 604800L)) * 1000L;
    }

    private long getAnchor() {
        return plugin.getConfig().getLong("seasons.fallback.anchor-epoch-ms", 0L);
    }

    private List<Season> getOrder() {
        List<Season> result = new ArrayList<>();
        for (String name : plugin.getConfig().getStringList("seasons.fallback.order")) {
            Season.parse(name).ifPresent(result::add);
        }
        if (result.size() != 4) {
            return List.of(Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER);
        }
        return result;
    }

    public boolean hasResonance(Player player, dev.vexline.crafttotems.totem.TotemType type) {
        return currentSeason(player) == type.getPeakSeason();
    }
}
