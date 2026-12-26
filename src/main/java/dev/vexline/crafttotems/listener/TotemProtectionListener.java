package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TotemProtectionListener implements Listener {
    private final CraftTotemsPlugin plugin;
    private final Map<UUID, Long> warningThrottle = new ConcurrentHashMap<>();

    public TotemProtectionListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack cursor = event.getCursor();

        boolean cursorToOffhand = isOffhandSlot(event) && plugin.items().isTotem(cursor)
                && plugin.totems().isForeignOrOutdated(player, cursor);
        boolean hotbarSwapIn = event.getAction() == InventoryAction.HOTBAR_SWAP && isOffhandSlot(event)
                && event.getHotbarButton() >= 0
                && plugin.items().isTotem(player.getInventory().getItem(event.getHotbarButton()))
                && plugin.totems().isForeignOrOutdated(player, player.getInventory().getItem(event.getHotbarButton()));

        if (cursorToOffhand || hotbarSwapIn) {
            event.setCancelled(true);
            warn(player);
        }
    }

    @EventHandler(ignoreCancelled = false)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!plugin.items().isTotem(event.getOldCursor())) return;
        int topSize = event.getView().getTopInventory().getSize();
        boolean touchesOffhand = event.getRawSlots().stream()
                .anyMatch(slot -> slot >= topSize && slot - topSize == 40);
        if (touchesOffhand && plugin.totems().isForeignOrOutdated(player, event.getOldCursor())) {
            event.setCancelled(true);
            warn(player);
        }
    }

    @EventHandler(ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK
                && event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item != null && plugin.items().isTotem(item) && plugin.totems().isForeignOrOutdated(player, item)) {
            event.setCancelled(true);
            warn(player);
        }
    }

    public void auditOffhands() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            ItemStack offhand = player.getInventory().getItemInOffHand();
            if (offhand != null && plugin.items().isTotem(offhand) && plugin.totems().isForeignOrOutdated(player, offhand)) {
                player.getInventory().setItemInOffHand(null);
                var leftovers = player.getInventory().addItem(offhand);
                leftovers.values().forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
                warn(player);
            }
        }
    }

    private boolean isOffhandSlot(InventoryClickEvent event) {
        return event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getWhoClicked().getInventory())
                && event.getSlot() == 40;
    }

    private void warn(Player player) {
        long now = System.currentTimeMillis();
        Long last = warningThrottle.get(player.getUniqueId());
        if (last != null && now - last < 2000L) return;
        warningThrottle.put(player.getUniqueId(), now);
        plugin.messages().send(player, "foreign-totem");
    }
}
