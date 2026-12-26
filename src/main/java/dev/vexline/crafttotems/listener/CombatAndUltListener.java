package dev.vexline.crafttotems.listener;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemType;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import dev.vexline.crafttotems.util.UltKey;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CombatAndUltListener implements Listener {
    private final CraftTotemsPlugin plugin;

    private final Map<UUID, Long> lastSneak = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();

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

        if (player.isSneaking() && UltKey.of(plugin, player) == UltKey.SHIFT_F && plugin.totems().isActiveItem(player, plugin.totems().profile(player), mainhand)) {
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

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking() || player.isFlying() || UltKey.of(plugin, player) != UltKey.DOUBLE_SNEAK
                || plugin.totems().equipped(player) == null) return;
        long now = System.currentTimeMillis();
        Long previous = lastSneak.put(player.getUniqueId(), now);
        if (previous != null && now - previous <= 400L) {
            lastSneak.remove(player.getUniqueId());
            plugin.ultimates().tryCast(player);
        }
    }

    // Событие приходит для обеих рук, поэтому повторы в течение 250 мс пропускаются.
    @EventHandler(ignoreCancelled = false)
    public void onUltClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        if (!player.isSneaking() || UltKey.of(plugin, player) != UltKey.SHIFT_RIGHT_CLICK
                || plugin.totems().equipped(player) == null) return;
        // Только пустая рука или оружие/инструмент: стройка и еда не должны тратить ульту.
        Material held = player.getInventory().getItemInMainHand().getType();
        String name = held.name();
        if (!held.isAir() && !name.endsWith("_SWORD") && !name.endsWith("_AXE")
                && !name.endsWith("_PICKAXE") && held != Material.MACE) return;
        long now = System.currentTimeMillis();
        Long previous = lastClick.get(player.getUniqueId());
        if (previous != null && now - previous < 250L) return;
        lastClick.put(player.getUniqueId(), now);
        plugin.ultimates().tryCast(player);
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

    // Ремесленный тотем не должен срабатывать (и сгорать) как обычный тотем бессмертия.
    @EventHandler(ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getHand() == null) return;
        if (plugin.items().isTotem(player.getInventory().getItem(event.getHand()))) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKillRefund(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.equals(event.getEntity()) || plugin.totems().equipped(killer) == null) return;
        if (!(event.getEntity() instanceof Monster) && !(event.getEntity() instanceof Player)) return;
        plugin.cooldowns().reduce(killer, plugin.getConfig().getDouble("ultimates.kill-refund-seconds", 3.0));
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
