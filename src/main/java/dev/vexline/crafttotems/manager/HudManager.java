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

    public HudManager(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        boolean bossBarMode = plugin.getConfig().getString("hud.mode", "BOSSBAR").equalsIgnoreCase("BOSSBAR");
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile profile = plugin.totems().profile(player);
            if (profile == null || !profile.hasChosenTotem()) {
                remove(player);
                continue;
            }

            String type = profile.getType().name();
            String glyph = plugin.getConfig().getString("totems." + type + ".glyph", profile.getType().getDefaultGlyph());
            String shortName = plugin.getConfig().getString("totems." + type + ".short-name", profile.getType().getDefaultShortName());
            long xpNext = plugin.totems().xpNext(profile);
            String xpNextText = xpNext < 0L ? "MAX" : String.valueOf(xpNext);
            String resonance = plugin.seasons().hasResonance(player, profile.getType()) ? "<green>АКТИВЕН</green>" : "<gray>—</gray>";
            String cooldown = plugin.cooldowns().formatUltimateRemaining(player);

            String raw = plugin.getConfig().getString("hud.format",
                            "<glyph> <type> | XP <xp>/<xp_next>")
                    .replace("<glyph>", glyph)
                    .replace("<type>", shortName)
                    .replace("<tier>", String.valueOf(profile.getTier()))
                    .replace("<xp>", String.valueOf((long) profile.getXp()))
                    .replace("<xp_next>", xpNextText)
                    .replace("<resonance>", resonance)
                    .replace("<cooldown>", cooldown);
            Component title = Text.parse(raw);

            if (bossBarMode) {
                BossBar bar = bars.computeIfAbsent(player.getUniqueId(), ignored ->
                        BossBar.bossBar(title, 1.0f, barColor(type), BossBar.Overlay.PROGRESS));
                bar.name(title);
                bar.color(barColor(type));
                bar.progress(progress(profile, xpNext));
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
