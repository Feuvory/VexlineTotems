package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.Season;
import dev.vexline.crafttotems.util.Inventories;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Сезонное событие: кто набрал больше опыта тотема за отведённое время. Не переживает рестарт. */
public final class EventManager {
    private final CraftTotemsPlugin plugin;
    private final Map<UUID, Double> scores = new HashMap<>();
    private long endsAt;
    private long lastEnd = System.currentTimeMillis();
    private String name = "";

    public EventManager(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isActive() {
        return endsAt > 0L;
    }

    public void start(double minutes) {
        scores.clear();
        Player any = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        Season season = any != null ? plugin.seasons().currentSeason(any)
                : plugin.seasons().fallbackSeason(System.currentTimeMillis());
        name = plugin.getConfig().getString("events.names." + season.name(), "Сезонное состязание");
        endsAt = System.currentTimeMillis() + Math.round(minutes * 60_000.0);
        plugin.messages().broadcast("event.start", Placeholder.unparsed("name", name));
    }

    public void addScore(Player player, double amount) {
        if (isActive()) scores.merge(player.getUniqueId(), amount, Double::sum);
    }

    /** Вызывается раз в секунду. */
    public void tick() {
        long now = System.currentTimeMillis();
        if (isActive()) {
            if (now >= endsAt) finish();
            return;
        }
        long interval = Math.round(plugin.getConfig().getDouble("events.auto-interval-minutes", 180.0) * 60_000.0);
        if (interval > 0L && now - lastEnd >= interval
                && Bukkit.getOnlinePlayers().size() >= plugin.getConfig().getInt("events.min-players", 2)) {
            start(plugin.getConfig().getDouble("events.duration-minutes", 20.0));
        }
    }

    public void finish() {
        if (!isActive()) return;
        endsAt = 0L;
        lastEnd = System.currentTimeMillis();
        plugin.messages().broadcast("event.end", Placeholder.unparsed("name", name));
        List<Map.Entry<UUID, Double>> top = scores.entrySet().stream()
                .filter(entry -> Bukkit.getPlayer(entry.getKey()) != null)
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                .limit(3)
                .toList();
        int place = 1;
        for (Map.Entry<UUID, Double> entry : top) {
            Player winner = Bukkit.getPlayer(entry.getKey());
            plugin.messages().broadcast("event.winner",
                    Placeholder.unparsed("place", String.valueOf(place)),
                    Placeholder.unparsed("player", winner.getName()),
                    Placeholder.unparsed("score", String.valueOf(Math.round(entry.getValue()))));
            reward(winner, place);
            place++;
        }
        scores.clear();
    }

    public String status(Player player) {
        long left = Math.max(0L, (endsAt - System.currentTimeMillis()) / 1000L);
        return "<gold>🏆 " + name + " " + String.format(java.util.Locale.ROOT, "%02d:%02d", left / 60L, left % 60L)
                + " <white>" + Math.round(scores.getOrDefault(player.getUniqueId(), 0.0));
    }

    private void reward(Player player, int place) {
        var items = Inventories.materialMap(plugin.getConfig().getConfigurationSection("events.rewards." + place));
        items.forEach((material, amount) -> {
            int left = amount;
            while (left > 0) {
                int size = Math.min(left, material.getMaxStackSize());
                player.getInventory().addItem(new ItemStack(material, size)).values()
                        .forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
                left -= size;
            }
        });
    }
}
