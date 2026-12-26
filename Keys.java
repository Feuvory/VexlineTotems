package dev.vexline.crafttotems.util;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class Keys {
    public final NamespacedKey totemMarker;
    public final NamespacedKey totemType;
    public final NamespacedKey ownerUuid;
    public final NamespacedKey instanceId;
    public final NamespacedKey rebirthBook;
    public final NamespacedKey soulShard;
    public final NamespacedKey essenceXp;
    public final NamespacedKey playerActiveType;
    public final NamespacedKey playerInstanceId;
    public final NamespacedKey passiveHealth;
    public final NamespacedKey passiveKnockback;
    public final NamespacedKey passiveSpeed;

    public Keys(JavaPlugin plugin) {
        this.totemMarker = new NamespacedKey(plugin, "totem_marker");
        this.totemType = new NamespacedKey(plugin, "totem_type");
        this.ownerUuid = new NamespacedKey(plugin, "owner_uuid");
        this.instanceId = new NamespacedKey(plugin, "instance_id");
        this.rebirthBook = new NamespacedKey(plugin, "rebirth_book");
        this.soulShard = new NamespacedKey(plugin, "soul_shard");
        this.essenceXp = new NamespacedKey(plugin, "experience_essence_xp");
        this.playerActiveType = new NamespacedKey(plugin, "active_totem_type");
        this.playerInstanceId = new NamespacedKey(plugin, "active_totem_instance");
        this.passiveHealth = new NamespacedKey(plugin, "passive_max_health");
        this.passiveKnockback = new NamespacedKey(plugin, "passive_knockback_resistance");
        this.passiveSpeed = new NamespacedKey(plugin, "passive_movement_speed");
    }
}
