package dev.vexline.crafttotems.util;

import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Set;

public final class Effects {
    private static final Set<String> POSITIVE_KEYS = Set.of(
            "speed", "haste", "strength", "jump_boost", "regeneration", "resistance",
            "fire_resistance", "water_breathing", "invisibility", "night_vision", "health_boost",
            "absorption", "saturation", "luck", "conduit_power", "dolphins_grace",
            "hero_of_the_village", "slow_falling", "wind_charged", "weaving", "oozing"
    );

    private Effects() {
    }

    public static void boostPositive(LivingEntity entity, double durationMultiplier, int maxAmplifier) {
        if (entity == null || entity.isDead()) return;
        for (PotionEffect effect : new ArrayList<>(entity.getActivePotionEffects())) {
            String key = effect.getType().getKey().getKey().toLowerCase(java.util.Locale.ROOT);
            if (!POSITIVE_KEYS.contains(key)) continue;
            int duration = Math.max(1, (int) Math.round(effect.getDuration() * durationMultiplier));
            int amplifier = Math.min(maxAmplifier, effect.getAmplifier() + 1);
            entity.addPotionEffect(new PotionEffect(
                    effect.getType(), duration, amplifier, effect.isAmbient(), effect.hasParticles(), effect.hasIcon()
            ));
        }
    }
}
