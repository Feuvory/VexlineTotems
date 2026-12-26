package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemType;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class CombatAndUltListener implements Listener {
    private final CraftTotemsPlugin plugin;

    public CombatAndUltListener(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = false, priority = EventPriority.HIGH)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        ItemStack offhand = event.getOffHandItem();
        ItemStack mainhand = event.getMainHandItem();

        if (plugin.items().isTotem(offhand) && plugin.totems().isForeignOrOutdated(player, offhand)) {
            event.setCancelled(true);
            plugin.messages().send(player, "foreign-totem");
            return;
        }
        if (plugin.items().isTotem(mainhand) && plugin.totems().isForeignOrOutdated(player, mainhand)) {
            event.setCancelled(true);
            plugin.messages().send(player, "foreign-totem");
            return;
        }

        if (player.isSneaking() && plugin.totems().isActiveItem(player, plugin.totems().profile(player), offhand)) {
            event.setCancelled(true);
            plugin.ultimates().tryCast(player);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            Double multiplier = plugin.ultimates().consumeStormBuff(player);
            if (multiplier != null) event.setDamage(event.getDamage() * multiplier);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player player)) return;
        if (plugin.totems().isEquippedType(player, TotemType.WIND)) {
            event.setDamage(event.getDamage() * plugin.getConfig().getDouble("passives.wind.fall-damage-multiplier", 0.5));
        }
    }

    @EventHandler(ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null) return;
        Player player = event.getPlayer();

        if (plugin.items().isRebirthBook(item)) {
            event.setCancelled(true);
            if (plugin.totems().useRebirthBook(player)) {
                consumeOne(player, event.getHand(), item);
                plugin.menu().open(player);
            }
            return;
        }

        if (plugin.items().isEssence(item)) {
            event.setCancelled(true);
            PlayerProfile profile = plugin.totems().equipped(player);
            if (profile == null) {
                plugin.messages().send(player, plugin.totems().profile(player) != null
                        && plugin.totems().profile(player).hasChosenTotem() ? "equip-offhand" : "no-active-totem");
                return;
            }
            long xp = plugin.items().getEssenceXp(item);
            consumeOne(player, event.getHand(), item);
            profile.setXp(profile.getXp() + xp);
            plugin.profileManager().save(profile);
            plugin.messages().send(player, "essence-used", Placeholder.unparsed("xp", String.valueOf(xp)));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;

        if (plugin.bloodFrost().isActive()) {
            plugin.bloodFrost().handlePlayerKill(victim, killer);
            return;
        }

        PlayerProfile victimProfile = plugin.totems().profile(victim);
        if (victimProfile != null && victimProfile.hasChosenTotem() && victimProfile.getXp() > 0.0) {
            double percent = plugin.getConfig().getDouble("pvp.xp-loss-percent", 30.0) / 100.0;
            double lost = victimProfile.getXp() * percent;
            victimProfile.setXp(victimProfile.getXp() - lost);
            plugin.profileManager().save(victimProfile);
            plugin.messages().send(victim, "death-xp-loss",
                    Placeholder.unparsed("amount", String.valueOf((long) lost)));
        }

        ItemStack essence = plugin.items().createEssence(plugin.getConfig().getLong("pvp.essence-xp", 150L));
        var leftovers = killer.getInventory().addItem(essence);
        leftovers.values().forEach(drop -> killer.getWorld().dropItemNaturally(victim.getLocation(), drop));
        plugin.messages().send(killer, "kill-essence-given", Placeholder.unparsed("player", victim.getName()));
    }

    private void consumeOne(Player player, EquipmentSlot hand, ItemStack stack) {
        ItemStack next = stack.getAmount() <= 1 ? new ItemStack(Material.AIR) : copyWithoutOne(stack);
        if (hand == EquipmentSlot.OFF_HAND) {
            player.getInventory().setItemInOffHand(next.getType().isAir() ? null : next);
        } else {
            player.getInventory().setItemInMainHand(next.getType().isAir() ? null : next);
        }
    }

    private ItemStack copyWithoutOne(ItemStack stack) {
        ItemStack copy = stack.clone();
        copy.setAmount(stack.getAmount() - 1);
        return copy;
    }
}
