package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import dev.vexline.crafttotems.util.AntiAbuseTracker;
import org.bukkit.Material;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;

public final class HarvestListener implements Listener {
    private final CraftTotemsPlugin plugin;
    private final AntiAbuseTracker antiAbuse;

    public HarvestListener(CraftTotemsPlugin plugin, AntiAbuseTracker antiAbuse) {
        this.plugin = plugin;
        this.antiAbuse = antiAbuse;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoneMealInteract(PlayerInteractEvent event) {
        if (event.getItem() == null || event.getItem().getType() != Material.BONE_MEAL || event.getClickedBlock() == null) return;
        antiAbuse.markBoneMealArea(event.getClickedBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        antiAbuse.markBoneMealArea(event.getBlock());
        event.getBlocks().forEach(state -> antiAbuse.markBoneMealArea(state.getBlock()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispenseBoneMeal(BlockDispenseEvent event) {
        if (event.getItem().getType() == Material.BONE_MEAL) {
            antiAbuse.markBoneMealArea(event.getBlock());
            antiAbuse.markBoneMealArea(event.getBlock().getRelative(0, 1, 0));
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCropBreak(BlockBreakEvent event) {
        if (!(event.getBlock().getBlockData() instanceof Ageable ageable)) return;
        if (ageable.getAge() != ageable.getMaximumAge()) return;
        Player player = event.getPlayer();
        if (!plugin.totems().isEquippedType(player, TotemType.HARVEST)) return;
        if (!antiAbuse.allowCropHarvest(player, event.getBlock())) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.harvest.crop", 15.0));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreed(EntityBreedEvent event) {
        if (!(event.getBreeder() instanceof Player player)) return;
        if (!plugin.totems().isEquippedType(player, TotemType.HARVEST)) return;
        long cooldown = Math.max(5000L, plugin.getConfig().getLong("anti-abuse.action-cooldown-millis", 400L) * 10L);
        if (!antiAbuse.allowAction("breed:" + event.getMother().getUniqueId(), cooldown)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.harvest.breed", 35.0));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onShear(PlayerShearEntityEvent event) {
        Player player = event.getPlayer();
        if (!plugin.totems().isEquippedType(player, TotemType.HARVEST)) return;
        long cooldown = Math.max(10_000L, plugin.getConfig().getLong("anti-abuse.action-cooldown-millis", 400L) * 25L);
        if (!antiAbuse.allowAction("shear:" + event.getEntity().getUniqueId(), cooldown)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.harvest.shear", 20.0));
    }
}
