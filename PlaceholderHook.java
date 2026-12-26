package dev.vexline.crafttotems.hook;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.Bukkit;

public final class PlaceholderHook {
    private final CraftTotemsPlugin plugin;
    private CraftTotemsExpansion expansion;

    public PlaceholderHook(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null
                || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        if (expansion == null) {
            expansion = new CraftTotemsExpansion(plugin);
        }
        if (!expansion.isRegistered()) {
            expansion.register();
        }
    }

    public void unregister() {
        if (expansion != null && expansion.isRegistered()) {
            expansion.unregister();
        }
    }

    public boolean isRegistered() {
        return expansion != null && expansion.isRegistered();
    }
}
