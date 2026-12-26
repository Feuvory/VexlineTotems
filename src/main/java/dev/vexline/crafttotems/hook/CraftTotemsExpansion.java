package dev.vexline.crafttotems.hook;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CraftTotemsExpansion extends PlaceholderExpansion {
    private final CraftTotemsPlugin plugin;

    public CraftTotemsExpansion(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "crafttotems";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Vexline";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) return "";
        PlayerProfile profile = plugin.totems().profile(player);
        String key = params.toLowerCase(java.util.Locale.ROOT);
        switch (key) {
            case "type":
                if (profile == null || !profile.hasChosenTotem()) return "Нет";
                return plugin.getConfig().getString("totems." + profile.getType().name() + ".short-name", profile.getType().getDefaultShortName());
            case "tier":
                return profile != null && profile.hasChosenTotem() ? String.valueOf(profile.getTier()) : "0";
            case "xp":
                return profile != null && profile.hasChosenTotem() ? String.valueOf((long) profile.getXp()) : "0";
            case "xp_next":
                long next = plugin.totems().xpNext(profile);
                return next < 0L ? "MAX" : String.valueOf(next);
            case "cooldown":
                return plugin.cooldowns().formatUltimateRemaining(player);
            case "resonance":
                if (profile == null || !profile.hasChosenTotem()) return "0%";
                boolean active = plugin.seasons().hasResonance(player, profile.getType());
                return active ? "+50% XP / +25% ульта" : "0%";
            case "glyph":
                if (profile == null || !profile.hasChosenTotem()) return "✧";
                return plugin.getConfig().getString("totems." + profile.getType().name() + ".glyph", profile.getType().getDefaultGlyph());
            default:
                return null;
        }
    }
}
