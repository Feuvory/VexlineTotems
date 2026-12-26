package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import dev.vexline.crafttotems.util.AntiAbuseTracker;
import dev.vexline.crafttotems.util.Effects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

public final class CauldronListener implements Listener {
    private static final Set<Material> COMPLEX_FOODS = Set.of(
            Material.GOLDEN_CARROT, Material.RABBIT_STEW, Material.MUSHROOM_STEW, Material.BEETROOT_SOUP,
            Material.SUSPICIOUS_STEW, Material.PUMPKIN_PIE, Material.GOLDEN_APPLE, Material.ENCHANTED_GOLDEN_APPLE
    );
    private static final Set<Material> COOKED_RESULTS = Set.of(
            Material.CAKE, Material.RABBIT_STEW, Material.MUSHROOM_STEW, Material.BEETROOT_SOUP,
            Material.GOLDEN_CARROT, Material.SUSPICIOUS_STEW, Material.PUMPKIN_PIE
    );

    private final CraftTotemsPlugin plugin;

    public CauldronListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.totems().isEquippedType(player, TotemType.CAULDRON)) return;

        if (COMPLEX_FOODS.contains(event.getItem().getType())) {
            plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.cauldron.consume", 18.0));
        }

        if (!plugin.antiAbuse().allowAction("consume-boost:" + player.getUniqueId(), 500L)) return;
        double durationMultiplier = plugin.getConfig().getDouble("passives.cauldron.duration-multiplier", 1.4);
        int maxAmplifier = plugin.getConfig().getInt("passives.cauldron.max-amplifier", 4);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                Effects.boostPositive(player, durationMultiplier, maxAmplifier);
            }
        }, 2L);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCakeInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        if (event.getClickedBlock().getType() != Material.CAKE) return;
        Player player = event.getPlayer();
        if (!plugin.totems().isEquippedType(player, TotemType.CAULDRON)) return;
        if (!plugin.antiAbuse().allowAction("cake:" + AntiAbuseTracker.locationKey(event.getClickedBlock().getLocation()), 2500L)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.cauldron.cake", 12.0));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack result = event.getCurrentItem();
        if (result == null || !COOKED_RESULTS.contains(result.getType())) return;
        if (!plugin.totems().isEquippedType(player, TotemType.CAULDRON)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.cauldron.craft", 20.0));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBrew(BrewEvent event) {
        Player nearest = null;
        double bestSquared = 10.0 * 10.0;
        for (Player player : event.getBlock().getWorld().getPlayers()) {
            if (!plugin.totems().isEquippedType(player, TotemType.CAULDRON)) continue;
            double distanceSquared = player.getLocation().distanceSquared(event.getBlock().getLocation());
            if (distanceSquared < bestSquared) {
                bestSquared = distanceSquared;
                nearest = player;
            }
        }
        if (nearest != null && plugin.antiAbuse().allowAction("brew:" + AntiAbuseTracker.locationKey(event.getBlock().getLocation()), 1500L)) {
            plugin.totems().addXp(nearest, plugin.getConfig().getDouble("xp.cauldron.brew", 30.0));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onSplashPotion(PotionSplashEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player thrower)) return;
        if (!plugin.totems().isEquippedType(thrower, TotemType.CAULDRON)) return;
        var affected = event.getAffectedEntities().stream()
                .filter(LivingEntity.class::isInstance)
                .map(entity -> (LivingEntity) entity)
                .toList();
        if (affected.isEmpty()) return;
        double durationMultiplier = plugin.getConfig().getDouble("passives.cauldron.duration-multiplier", 1.4);
        int maxAmplifier = plugin.getConfig().getInt("passives.cauldron.max-amplifier", 4);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (LivingEntity entity : affected) {
                if (entity.isValid() && !entity.isDead()) Effects.boostPositive(entity, durationMultiplier, maxAmplifier);
            }
        }, 3L);
    }
}
