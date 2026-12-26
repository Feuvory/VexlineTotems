package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.event.player.PlayerFishEvent;

public final class WindListener implements Listener {
    private final CraftTotemsPlugin plugin;
    private int elytraCounter;

    public WindListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTrade(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof MerchantInventory)) return;
        if (!(event.getWhoClicked() instanceof Player player) || event.getRawSlot() != 2) return;
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir()) return;
        if (!plugin.totems().isEquippedType(player, TotemType.WIND)) return;
        if (!plugin.antiAbuse().allowAction("trade:" + player.getUniqueId(), 400L)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.wind.trade", 12.0));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        if (!plugin.totems().isEquippedType(event.getPlayer(), TotemType.WIND)) return;
        plugin.totems().addXp(event.getPlayer(), plugin.getConfig().getDouble("xp.wind.fish", 15.0));
    }

    public void tickExploration() {
        int interval = Math.max(1, plugin.getConfig().getInt("xp.wind.elytra-interval-seconds", 5));
        elytraCounter++;
        boolean elytraTick = elytraCounter >= interval;
        if (elytraTick) elytraCounter = 0;

        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile profile = plugin.totems().equipped(player);
            if (profile == null || profile.getType() != TotemType.WIND) continue;
            String biomeKey = player.getLocation().getBlock().getBiome().getKey().asString();
            if (profile.getDiscoveredBiomes().add(biomeKey)) {
                plugin.profileManager().discoverBiome(player.getUniqueId(), biomeKey);
                plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.wind.biome", 120.0));
            }
            if (elytraTick && player.isGliding()) {
                plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.wind.elytra", 10.0));
            }
        }
    }
}
