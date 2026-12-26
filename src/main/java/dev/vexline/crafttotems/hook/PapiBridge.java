package dev.vexline.crafttotems.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

public final class PapiBridge {
    private PapiBridge() {
    }

    public static String readCurrentSeason(Player player) {
        return PlaceholderAPI.setPlaceholders(player, "%seasons_current%");
    }
}
