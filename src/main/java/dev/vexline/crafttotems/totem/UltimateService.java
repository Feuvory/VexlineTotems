package dev.vexline.crafttotems.totem;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class UltimateService {
    private record StormBuff(long until, double baseMultiplier, boolean resonant) {
    }

    private final CraftTotemsPlugin plugin;
    private final Map<UUID, StormBuff> stormBuffs = new HashMap<>();

    public UltimateService(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void tryCast(Player player) {
        PlayerProfile profile = plugin.totems().profile(player);
        if (profile == null || !profile.hasChosenTotem()) {
            plugin.messages().send(player, "no-active-totem");
            return;
        }
        PlayerProfile equipped = plugin.totems().equipped(player);
        if (equipped == null) {
            plugin.messages().send(player, "equip-offhand");
            return;
        }

        long remaining = plugin.cooldowns().getRemainingMillis(player);
        if (remaining > 0L) {
            plugin.messages().send(player, "ult-cooldown",
                    Placeholder.unparsed("seconds", plugin.cooldowns().formatSeconds(remaining / 1000.0)));
            return;
        }

        TotemType type = equipped.getType();
        if (type != TotemType.CAULDRON && !plugin.worldGuard().isPvpAllowed(player)) {
            plugin.messages().send(player, "ult-pvp-disabled");
            return;
        }

        boolean resonant = plugin.seasons().hasResonance(player, type);
        double powerMultiplier = resonant
                ? plugin.getConfig().getDouble("resonance.ult-power-multiplier", 1.25) : 1.0;

        switch (type) {
            case HARVEST -> castHarvest(player, powerMultiplier);
            case FORGE -> castForge(player, powerMultiplier);
            case CAULDRON -> castCauldron(player);
            case WIND -> castWind(player, powerMultiplier, resonant);
        }
        plugin.cooldowns().setUltimateCooldown(player, type, resonant);
        dev.vexline.crafttotems.util.Cosmetic.burst(plugin, player);
        plugin.messages().send(player, switch (type) {
            case HARVEST -> "ult-harvest";
            case FORGE -> "ult-forge";
            case CAULDRON -> "ult-cauldron";
            case WIND -> "ult-wind";
        });
    }

    private void castHarvest(Player player, double powerMultiplier) {
        double radius = plugin.getConfig().getDouble("ultimates.harvest.radius", 5.0);
        int duration = plugin.getConfig().getInt("ultimates.harvest.duration-seconds", 3) * 20;
        int slownessAmp = plugin.getConfig().getInt("ultimates.harvest.slowness-amplifier", 3);
        int poisonAmp = plugin.getConfig().getInt("ultimates.harvest.poison-amplifier", 1);
        double healPerEnemy = plugin.getConfig().getDouble("ultimates.harvest.heal-per-enemy", 3.0);

        int hit = 0;
        for (LivingEntity enemy : enemiesNear(player, radius)) {
            enemy.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, duration, slownessAmp, false, true, true));
            enemy.addPotionEffect(new PotionEffect(PotionEffectType.POISON, duration, poisonAmp, false, true, true));
            hit++;
        }

        AttributeHealth.heal(player, healPerEnemy * hit * powerMultiplier);
        player.getWorld().spawnParticle(Particle.CHERRY_LEAVES, player.getLocation().add(0, 1, 0), 80,
                radius * 0.45, 1.2, radius * 0.45, 0.05);
        player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 25,
                radius * 0.4, 1.0, radius * 0.4, 0.02);
        sound(player.getLocation(), "BLOCK_AZALEA_LEAVES_BREAK", "BLOCK_GRASS_BREAK");
    }

    private void castForge(Player player, double powerMultiplier) {
        double radius = plugin.getConfig().getDouble("ultimates.forge.radius", 4.0);
        double knockup = plugin.getConfig().getDouble("ultimates.forge.knockup-y", 0.6);
        int fireTicks = plugin.getConfig().getInt("ultimates.forge.fire-seconds", 4) * 20;
        int shieldTicks = plugin.getConfig().getInt("ultimates.forge.shield-cooldown-ticks", 100);
        double damage = plugin.getConfig().getDouble("ultimates.forge.damage", 4.0) * powerMultiplier;

        for (LivingEntity enemy : enemiesNear(player, radius)) {
            Vector velocity = enemy.getVelocity().clone();
            velocity.setY(Math.max(0.0, velocity.getY()) + knockup);
            enemy.setVelocity(velocity);
            enemy.damage(damage, player);
            enemy.setFireTicks(Math.max(enemy.getFireTicks(), fireTicks));
            if (enemy instanceof Player victim) {
                victim.setCooldown(Material.SHIELD, shieldTicks);
            }
        }
        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 0.5, 0), 70,
                radius * 0.4, 0.7, radius * 0.4, 0.04);
        player.getWorld().spawnParticle(Particle.LAVA, player.getLocation().add(0, 0.4, 0), 20,
                radius * 0.35, 0.4, radius * 0.35, 0.02);
        sound(player.getLocation(), "ENTITY_IRON_GOLEM_ATTACK", "ENTITY_GENERIC_EXPLODE");
    }

    private void castCauldron(Player player) {
        double radius = plugin.getConfig().getDouble("ultimates.cauldron.radius", 4.0);
        int durationTicks = plugin.getConfig().getInt("ultimates.cauldron.duration-seconds", 8) * 20;
        int hungerTicks = plugin.getConfig().getInt("ultimates.cauldron.hunger-seconds", 5) * 20;
        boolean includeNearby = plugin.getConfig().getBoolean("ultimates.cauldron.include-nearby-players", true);

        List<Player> recipients = new ArrayList<>();
        recipients.add(player);
        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (!(entity instanceof Player other) || other.equals(player) || other.isDead()) continue;
            if (other.getLocation().distanceSquared(player.getLocation()) > radius * radius) continue;
            if (includeNearby || isTeammate(player, other)) recipients.add(other);
        }

        for (Player target : recipients) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, durationTicks, 0, false, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, durationTicks, 1, false, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, durationTicks, 0, false, true, true));
        }
        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 1, 0), 45,
                1.8, 0.8, 1.8, 0.04);
        sound(player.getLocation(), "BLOCK_BREWING_STAND_BREW", "ENTITY_PLAYER_LEVELUP");

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, hungerTicks, 1, false, true, true));
            }
        }, durationTicks);
    }

    private void castWind(Player player, double powerMultiplier, boolean resonant) {
        double dashDistance = plugin.getConfig().getDouble("ultimates.wind.dash-distance", 8.0);
        double blindRadius = plugin.getConfig().getDouble("ultimates.wind.blind-radius", 2.2);
        int blindTicks = plugin.getConfig().getInt("ultimates.wind.blindness-seconds", 2) * 20;

        List<LivingEntity> nearbyEnemies = enemiesNear(player, dashDistance + blindRadius);
        Location start = player.getLocation().clone();
        Vector direction = start.getDirection().clone();
        direction.setY(0.0);
        if (direction.lengthSquared() < 1.0E-4) direction = new Vector(0, 0, 1);
        direction.normalize();

        Location best = start.clone();
        List<Location> trail = new ArrayList<>();
        for (double distance = 0.5; distance <= dashDistance + 1.0E-6; distance += 0.5) {
            Location candidate = start.clone().add(direction.clone().multiply(distance));
            if (!isSafeDashLocation(candidate)) break;
            best = candidate;
            trail.add(candidate.clone());
        }

        Location segmentEnd = best.clone();
        for (LivingEntity enemy : nearbyEnemies) {
            if (distanceToSegment(enemy.getLocation(), start, segmentEnd) <= blindRadius) {
                enemy.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blindTicks, 0, false, true, true));
            }
        }

        for (Location point : trail) {
            point.getWorld().spawnParticle(Particle.CLOUD, point.add(0, 0.8, 0), 10, 0.35, 0.4, 0.35, 0.01);
        }
        best.setYaw(start.getYaw());
        best.setPitch(start.getPitch());
        player.teleport(best);
        sound(best, "ENTITY_WIND_CHARGE_WIND_BURST", "ENTITY_PLAYER_ATTACK_SWEEP");

        int buffSeconds = plugin.getConfig().getInt("ultimates.wind.buff-seconds", 4);
        double baseDamage = plugin.getConfig().getDouble("ultimates.wind.damage-multiplier", 1.35);
        stormBuffs.put(player.getUniqueId(), new StormBuff(
                System.currentTimeMillis() + buffSeconds * 1000L, baseDamage, resonant));
    }

    public Double consumeStormBuff(Player player) {
        StormBuff buff = stormBuffs.remove(player.getUniqueId());
        if (buff == null || buff.until() < System.currentTimeMillis()) return null;
        double resonanceMultiplier = buff.resonant()
                ? plugin.getConfig().getDouble("resonance.ult-power-multiplier", 1.25) : 1.0;
        return buff.baseMultiplier() * resonanceMultiplier;
    }

    public void cleanupBuffs() {
        long now = System.currentTimeMillis();
        stormBuffs.entrySet().removeIf(entry -> entry.getValue().until() < now);
    }

    public double fallDamageMultiplier(Player player) {
        return plugin.getConfig().getDouble("passives.wind.fall-damage-multiplier", 0.5);
    }

    private List<LivingEntity> enemiesNear(Player source, double radius) {
        List<LivingEntity> result = new ArrayList<>();
        double radiusSquared = radius * radius;
        Collection<Entity> nearby = source.getNearbyEntities(radius, radius, radius);
        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living) || living.isDead() || living.equals(source)) continue;
            if (entity instanceof ArmorStand) continue;
            if (living.getLocation().distanceSquared(source.getLocation()) > radiusSquared) continue;
            if (living instanceof Player otherPlayer) {
                if (otherPlayer.getGameMode() == org.bukkit.GameMode.SPECTATOR
                        || otherPlayer.getGameMode() == org.bukkit.GameMode.CREATIVE
                        || isTeammate(source, otherPlayer)) continue;
            } else if (!(living instanceof Monster)) {
                continue;
            }
            result.add(living);
        }
        return result;
    }

    private boolean isTeammate(Player first, Player second) {
        Team firstTeam = plugin.getServer().getScoreboardManager().getMainScoreboard().getEntryTeam(first.getName());
        Team secondTeam = plugin.getServer().getScoreboardManager().getMainScoreboard().getEntryTeam(second.getName());
        return firstTeam != null && firstTeam.equals(secondTeam);
    }

    private boolean isSafeDashLocation(Location location) {
        if (location.getWorld() == null) return false;
        Block feet = location.getBlock();
        Block head = location.clone().add(0.0, 1.0, 0.0).getBlock();
        Block below = location.clone().subtract(0.0, 1.0, 0.0).getBlock();
        if (feet.isSolid() || head.isSolid()) return false;
        if (isHazard(feet) || isHazard(below)) return false;
        return below.isSolid() && location.getBlockY() > location.getWorld().getMinHeight() + 1;
    }

    private boolean isHazard(Block block) {
        Material type = block.getType();
        return type == Material.LAVA || type == Material.FIRE || type == Material.SOUL_FIRE || type == Material.MAGMA_BLOCK;
    }

    private double distanceToSegment(Location point, Location start, Location end) {
        if (!point.getWorld().equals(start.getWorld())) return Double.MAX_VALUE;
        Vector a = start.toVector();
        Vector ab = end.toVector().subtract(a);
        double lengthSquared = ab.lengthSquared();
        double t = lengthSquared == 0.0 ? 0.0 : point.toVector().subtract(a).dot(ab) / lengthSquared;
        t = Math.max(0.0, Math.min(1.0, t));
        Vector closest = a.add(ab.multiply(t));
        return point.toVector().distance(closest);
    }

    private void sound(Location location, String preferred, String fallback) {
        Sound sound;
        try {
            sound = Sound.valueOf(preferred);
        } catch (IllegalArgumentException exception) {
            sound = Sound.valueOf(fallback);
        }
        location.getWorld().playSound(location, sound, 1.0f, 1.0f);
    }

    private static final class AttributeHealth {
        static void heal(Player player, double amount) {
            if (amount <= 0.0) return;
            var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            double max = attribute == null ? 20.0 : attribute.getValue();
            player.setHealth(Math.min(max, player.getHealth() + amount));
        }
    }
}
