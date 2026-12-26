package dev.vexline.crafttotems.totem;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class PassiveService {
    private final CraftTotemsPlugin plugin;

    public PassiveService(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    public void apply(Player player) {
        PlayerProfile profile = plugin.totems().equipped(player);
        TotemType type = profile == null ? null : profile.getType();

        double healthBonus = 0.0;
        if (type == TotemType.HARVEST) {
            healthBonus = profile.getTier() <= 2
                    ? plugin.getConfig().getDouble("passives.harvest.health-tier-1-2", 2.0)
                    : plugin.getConfig().getDouble("passives.harvest.health-tier-3-4", 4.0);
        }
        syncModifier(player, Attribute.MAX_HEALTH, plugin.keys().passiveHealth, healthBonus, AttributeModifier.Operation.ADD_NUMBER);

        double knockback = type == TotemType.FORGE
                ? plugin.getConfig().getDouble("passives.forge.knockback-resistance", 0.15) : 0.0;
        syncModifier(player, Attribute.KNOCKBACK_RESISTANCE, plugin.keys().passiveKnockback, knockback, AttributeModifier.Operation.ADD_NUMBER);

        double speed = type == TotemType.WIND
                ? plugin.getConfig().getDouble("passives.wind.speed-scalar", 0.15) : 0.0;
        syncModifier(player, Attribute.MOVEMENT_SPEED, plugin.keys().passiveSpeed, speed, AttributeModifier.Operation.ADD_SCALAR);

        if (type == TotemType.HARVEST) {
            int minFood = plugin.getConfig().getInt("passives.harvest.min-food-level", 18);
            AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
            double max = maxHealth == null ? 20.0 : maxHealth.getValue();
            if (player.getFoodLevel() >= minFood && player.getHealth() < max) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false, false));
            }
        } else if (type == TotemType.FORGE) {
            Set<String> coldDebuffs = effectKeys("passives.forge.cold-debuffs");
            warmEntity(player, coldDebuffs);
            double radius = plugin.getConfig().getDouble("passives.forge.ally-radius", 3.0);
            double radiusSquared = radius * radius;
            for (Player nearby : Bukkit.getOnlinePlayers()) {
                if (nearby.equals(player) || nearby.getWorld() != player.getWorld()) continue;
                if (nearby.getLocation().distanceSquared(player.getLocation()) <= radiusSquared) {
                    warmEntity(nearby, coldDebuffs);
                }
            }
        } else if (type == TotemType.WIND) {
            if (plugin.seasons().currentSeason(player) == Season.SUMMER && isExposedToSummerSun(player)) {
                for (String key : effectKeys("passives.wind.heat-debuffs")) {
                    PotionEffectType effectType = org.bukkit.Registry.POTION_EFFECT_TYPE.get(org.bukkit.NamespacedKey.minecraft(key));
                    if (effectType != null) player.removePotionEffect(effectType);
                }
                player.setFireTicks(0);
            }
        }
    }

    public void removeAll(Player player) {
        removeModifier(player, Attribute.MAX_HEALTH, plugin.keys().passiveHealth);
        removeModifier(player, Attribute.KNOCKBACK_RESISTANCE, plugin.keys().passiveKnockback);
        removeModifier(player, Attribute.MOVEMENT_SPEED, plugin.keys().passiveSpeed);
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null && player.getHealth() > maxHealth.getValue()) {
            player.setHealth(maxHealth.getValue());
        }
    }

    private void warmEntity(Player target, Set<String> coldDebuffs) {
        target.setFreezeTicks(0);
        for (PotionEffect effect : target.getActivePotionEffects()) {
            if (coldDebuffs.contains(effect.getType().getKey().getKey().toLowerCase(Locale.ROOT))) {
                target.removePotionEffect(effect.getType());
            }
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 40, 0, true, false, false));
    }

    private Set<String> effectKeys(String configPath) {
        Set<String> result = new HashSet<>();
        for (String value : plugin.getConfig().getStringList(configPath)) {
            result.add(value.toLowerCase(Locale.ROOT).trim());
        }
        return result;
    }

    private boolean isExposedToSummerSun(Player player) {
        World world = player.getWorld();
        long time = Math.floorMod(world.getTime(), 24_000L);
        if (time >= 12_300L || world.hasStorm()) return false;
        Location location = player.getLocation();
        return world.getHighestBlockYAt(location) <= location.getBlockY();
    }

    private void syncModifier(Player player, Attribute attribute, org.bukkit.NamespacedKey key, double amount,
                              AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier existing = instance.getModifier(key);
        if (amount == 0.0) {
            if (existing != null) instance.removeModifier(key);
            return;
        }
        if (existing == null || Math.abs(existing.getAmount() - amount) > 1.0E-6) {
            if (existing != null) instance.removeModifier(key);
            instance.addTransientModifier(new AttributeModifier(key, amount, operation, EquipmentSlotGroup.ANY));
        }
    }

    private void removeModifier(Player player, Attribute attribute, org.bukkit.NamespacedKey key) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) instance.removeModifier(key);
    }
}
