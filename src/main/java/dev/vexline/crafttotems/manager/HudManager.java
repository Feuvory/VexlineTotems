package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HudManager {
    private final CraftTotemsPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final java.util.Set<UUID> cooling = new java.util.HashSet<>();

    public HudManager(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        boolean bossBarMode = plugin.getConfig().getString("hud.mode", "BOSSBAR").equalsIgnoreCase("BOSSBAR");
        boolean frost = plugin.bloodFrost().isActive();
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile profile = plugin.totems().profile(player);
            boolean chosen = profile != null && profile.hasChosenTotem();
            boolean event = plugin.events().isActive();
            if (!chosen && !frost && !event) {
                remove(player);
                continue;
            }

            String raw = "";
            float progress = 1.0f;
            BossBar.Color color = BossBar.Color.PURPLE;
            if (chosen) {
                String type = profile.getType().name();
                String glyph = plugin.getConfig().getString("totems." + type + ".glyph", profile.getType().getDefaultGlyph());
                String shortName = plugin.getConfig().getString("totems." + type + ".short-name", profile.getType().getDefaultShortName());
                long xpNext = plugin.totems().xpNext(profile);
                long left = plugin.cooldowns().getRemainingMillis(player);
                boolean equipped = plugin.totems().equipped(player) != null;

                String ult;
                if (!equipped) ult = "<red>возьмите в левую руку";
                else if (left > 0L) ult = "<gray>ульта " + (long) Math.ceil(left / 1000.0) + " с";
                else ult = "<green><bold>ульта: " + dev.vexline.crafttotems.util.UltKey.of(plugin, player).label();

                raw = glyph + " " + shortName + " <gray>" + profile.getTier() + " ур. "
                        + (xpNext < 0L ? "MAX" : (long) profile.getXp() + "/" + xpNext)
                        + (plugin.seasons().hasResonance(player, profile.getType()) ? " <yellow>★" : "")
                        + " <dark_gray>| " + ult;
                progress = progress(profile, xpNext);
                color = barColor(type);

                if (left > 0L) {
                    cooling.add(player.getUniqueId());
                } else if (cooling.remove(player.getUniqueId()) && equipped) {
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                    plugin.messages().send(player, "ult-ready");
                }
            }
            if (frost) {
                raw += (raw.isEmpty() ? "" : "<reset> <dark_gray>| ") + "<light_purple>❄ Стужа " + plugin.bloodFrost().timer();
                color = BossBar.Color.PURPLE;
            }
            if (event) {
                raw += (raw.isEmpty() ? "" : "<reset> <dark_gray>| ") + plugin.events().status(player);
            }
            Component title = Text.parse(raw);

            if (bossBarMode) {
                BossBar bar = bars.get(player.getUniqueId());
                if (bar == null) {
                    bar = BossBar.bossBar(title, progress, color, BossBar.Overlay.PROGRESS);
                    bars.put(player.getUniqueId(), bar);
                }
                bar.name(title);
                bar.color(color);
                bar.progress(progress);
                player.showBossBar(bar);
            } else {
                remove(player);
                player.sendActionBar(title);
            }
        }
    }

    public void remove(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
    }

    public void clearAll() {
        for (Map.Entry<UUID, BossBar> entry : bars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) player.hideBossBar(entry.getValue());
        }
        bars.clear();
    }

    private float progress(PlayerProfile profile, long xpNext) {
        if (profile.getTier() >= 4 || xpNext <= 0L) return 1.0f;
        return Math.max(0.0f, Math.min(1.0f, (float) (profile.getXp() / xpNext)));
    }

    private BossBar.Color barColor(String type) {
        String configured = plugin.getConfig().getString("totems." + type + ".bossbar-color", "GREEN").toUpperCase(java.util.Locale.ROOT);
        if (configured.equals("LIME")) return BossBar.Color.GREEN;
        try {
            return BossBar.Color.valueOf(configured);
        } catch (IllegalArgumentException exception) {
            return BossBar.Color.GREEN;
        }
    }
}
