package dev.vexline.crafttotems.hook;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

public final class WorldGuardHook {
    private final CraftTotemsPlugin plugin;
    private final AtomicBoolean warned = new AtomicBoolean(false);

    public WorldGuardHook(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isPvpAllowed(Player player) {
        Plugin worldGuard = Bukkit.getPluginManager().getPlugin("WorldGuard");
        if (worldGuard == null || !worldGuard.isEnabled()) {
            return player.getWorld().getPVP();
        }
        try {
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object instance = wgClass.getMethod("getInstance").invoke(null);
            Object platform = instance.getClass().getMethod("getPlatform").invoke(instance);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Object query = container.getClass().getMethod("createQuery").invoke(container);

            Class<?> adapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object adaptedLocation = adapterClass.getMethod("adapt", Location.class).invoke(null, player.getLocation());
            Object pvpFlag = Class.forName("com.sk89q.worldguard.protection.flags.Flags").getField("PVP").get(null);
            Object associable = resolveAssociable(player);

            for (Method method : query.getClass().getMethods()) {
                if (method.getName().equals("testState") && method.getParameterCount() == 3) {
                    trySetAccessible(method);
                    Object[] args = buildQueryArgs(method.getParameterTypes(), adaptedLocation, pvpFlag, associable);
                    Object result = method.invoke(query, args);
                    if (result instanceof Boolean allowed) return allowed;
                }
            }
            for (Method method : query.getClass().getMethods()) {
                if (method.getName().equals("queryState") && method.getParameterCount() == 3) {
                    trySetAccessible(method);
                    Object[] args = buildQueryArgs(method.getParameterTypes(), adaptedLocation, pvpFlag, associable);
                    Object result = method.invoke(query, args);
                    if (result != null) return result.toString().equals("ALLOW");
                    return true;
                }
            }
        } catch (Throwable throwable) {
            if (warned.compareAndSet(false, true)) {
                plugin.getLogger().warning("WorldGuard PvP query failed, using world PvP flag as fallback: " + throwable.getMessage());
            }
        }
        return player.getWorld().getPVP();
    }

    private Object resolveAssociable(Player player) {
        try {
            Class<?> pluginClass = Class.forName("com.sk89q.worldguard.bukkit.WorldGuardPlugin");
            Object wgPlugin = pluginClass.getMethod("getInstance").invoke(null);
            return pluginClass.getMethod("wrapPlayer", org.bukkit.entity.Player.class).invoke(wgPlugin, player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Object[] buildQueryArgs(Class<?>[] parameterTypes, Object adaptedLocation, Object pvpFlag, Object associable) {
        Object[] args = new Object[parameterTypes.length];
        for (int i = 0; i < parameterTypes.length; i++) {
            Class<?> type = parameterTypes[i];
            if (type.isInstance(adaptedLocation)) {
                args[i] = adaptedLocation;
            } else if (associable != null && type.isInstance(associable)) {
                args[i] = associable;
            } else if (type.isArray()) {
                Object array = Array.newInstance(type.getComponentType(), 1);
                Array.set(array, 0, pvpFlag);
                args[i] = array;
            } else {
                args[i] = null;
            }
        }
        return args;
    }

    private void trySetAccessible(Method method) {
        try {
            method.setAccessible(true);
        } catch (RuntimeException ignored) {
            // Public method invocation still works without setAccessible.
        }
    }
}
