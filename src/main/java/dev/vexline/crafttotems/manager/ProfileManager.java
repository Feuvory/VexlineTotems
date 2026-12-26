package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.Database;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ProfileManager {
    private final CraftTotemsPlugin plugin;
    private final Database database;
    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private final Map<UUID, Long> loading = new ConcurrentHashMap<>();

    public ProfileManager(CraftTotemsPlugin plugin, Database database) {
        this.plugin = plugin;
        this.database = database;
    }

    public PlayerProfile get(UUID uuid) {
        return profiles.get(uuid);
    }

    public Map<UUID, PlayerProfile> all() {
        return profiles;
    }

    public void loadAsync(Player player) {
        UUID uuid = player.getUniqueId();
        if (profiles.containsKey(uuid)) return;
        Long started = loading.get(uuid);
        if (started != null && System.currentTimeMillis() - started < 15_000L) return;
        loading.put(uuid, System.currentTimeMillis());

        database.loadProfile(uuid, player.getName()).whenComplete((profile, throwable) -> {
            if (throwable != null) {
                loading.remove(uuid);
                plugin.getLogger().severe("Could not load profile for " + player.getName() + ": " + throwable.getMessage());
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                loading.remove(uuid);
                if (!player.isOnline()) return;
                PlayerProfile existing = profiles.putIfAbsent(uuid, profile);
                syncPlayerPdc(existing != null ? existing : profile);
            });
        });
    }

    public void syncPlayerPdc(PlayerProfile profile) {
        Player player = Bukkit.getPlayer(profile.getUuid());
        if (player == null || !player.isOnline()) return;
        var pdc = player.getPersistentDataContainer();
        if (profile.getType() != null) {
            pdc.set(plugin.keys().playerActiveType, PersistentDataType.STRING, profile.getType().name());
        } else {
            pdc.remove(plugin.keys().playerActiveType);
        }
        pdc.set(plugin.keys().playerInstanceId, PersistentDataType.STRING, profile.getInstanceId().toString());
    }

    public void save(PlayerProfile profile) {
        database.saveProfile(profile);
    }

    public void discoverBiome(UUID uuid, String biomeKey) {
        database.recordDiscoveredBiome(uuid, biomeKey);
    }

    public void unload(Player player) {
        PlayerProfile removed = profiles.remove(player.getUniqueId());
        if (removed != null) {
            database.saveProfile(removed);
        }
        loading.remove(player.getUniqueId());
    }

    public void saveAll() {
        profiles.values().forEach(database::saveProfile);
    }
}
