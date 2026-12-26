package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.Locale;
import java.util.Set;

public final class ForgeListener implements Listener {
    private static final Set<Material> SMELTED_RESULTS = Set.of(
            Material.IRON_INGOT, Material.GOLD_INGOT, Material.COPPER_INGOT, Material.NETHERITE_SCRAP
    );

    private final CraftTotemsPlugin plugin;

    public ForgeListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onExtract(FurnaceExtractEvent event) {
        Player player = event.getPlayer();
        if (!plugin.totems().isEquippedType(player, TotemType.FORGE) || !SMELTED_RESULTS.contains(event.getItemType())) return;
        String locationKey = "furnace:" + event.getBlock().getWorld().getName() + ":"
                + event.getBlock().getX() + ":" + event.getBlock().getY() + ":" + event.getBlock().getZ();
        if (!plugin.antiAbuse().allowAction(locationKey, 250L)) return;
        int items = Math.min(event.getItemAmount(), plugin.getConfig().getInt("xp.forge.extract-max-items", 16));
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.forge.extract-per-item", 6.0) * items);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack result = event.getCurrentItem();
        if (result == null || result.getType().isAir()) return;

        if (plugin.totems().isEquippedType(player, TotemType.FORGE) && isForgeGear(result.getType())) {
            if (plugin.antiAbuse().allowAction("forge-craft:" + player.getUniqueId(), 250L)) {
                plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.forge.craft", 12.0));
            }
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onAnvil(InventoryClickEvent event) {
        if (!(event.getView() instanceof org.bukkit.inventory.view.AnvilView view)) return;
        if (!(event.getWhoClicked() instanceof Player player) || event.getRawSlot() != 2) return;
        if (!plugin.totems().isEquippedType(player, TotemType.FORGE)) return;
        AnvilInventory anvil = view.getTopInventory();
        ItemStack original = anvil.getFirstItem();
        ItemStack result = anvil.getResult();
        if (original == null || result == null || result.getType().isAir()) return;

        int damageBefore = original.getItemMeta() instanceof Damageable d ? d.getDamage() : 0;
        int damageAfter = result.getItemMeta() instanceof Damageable d ? d.getDamage() : 0;
        boolean repaired = damageAfter < damageBefore || view.getRepairCost() > 0;
        if (!repaired) return;
        if (!plugin.antiAbuse().allowAction("anvil:" + player.getUniqueId(), 3000L)) return;
        plugin.totems().addXp(player, plugin.getConfig().getDouble("xp.forge.repair", 35.0));
    }

    private boolean isForgeGear(Material material) {
        String name = material.name().toLowerCase(Locale.ROOT);
        return material.isItem() && (name.endsWith("_sword") || name.endsWith("_axe") || name.endsWith("_pickaxe")
                || name.endsWith("_shovel") || name.endsWith("_hoe") || name.endsWith("_helmet")
                || name.endsWith("_chestplate") || name.endsWith("_leggings") || name.endsWith("_boots")
                || name.endsWith("_armor") || name.equals("bow") || name.equals("crossbow")
                || name.equals("trident") || name.equals("shield") || name.equals("mace"));
    }
}
