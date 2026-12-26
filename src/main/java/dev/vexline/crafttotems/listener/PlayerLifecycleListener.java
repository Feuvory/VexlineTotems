package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerLifecycleListener implements Listener {
    private final CraftTotemsPlugin plugin;

    public PlayerLifecycleListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.profileManager().loadAsync(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.passives().removeAll(event.getPlayer());
        plugin.hud().remove(event.getPlayer());
        plugin.profileManager().unload(event.getPlayer());
        plugin.seasons().remove(event.getPlayer().getUniqueId());
    }
}
