package dev.vexline.crafttotems.manager;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemItemFactory;
import dev.vexline.crafttotems.totem.TotemType;
import dev.vexline.crafttotems.util.Inventories;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;

public final class TotemManager {
    private final CraftTotemsPlugin plugin;
    private final ProfileManager profiles;
    private final TotemItemFactory items;

    public TotemManager(CraftTotemsPlugin plugin, ProfileManager profiles, TotemItemFactory items) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.items = items;
    }

    public PlayerProfile profile(Player player) {
        return profiles.get(player.getUniqueId());
    }

    public PlayerProfile equipped(Player player) {
        PlayerProfile profile = profile(player);
        if (profile == null || !profile.hasChosenTotem()) return null;
        ItemStack offhand = player.getInventory().getItemInOffHand();
        return isActiveItem(player, profile, offhand) ? profile : null;
    }

    public boolean isEquippedType(Player player, TotemType type) {
        PlayerProfile profile = equipped(player);
        return profile != null && profile.getType() == type;
    }

    public boolean isActiveItem(Player player, PlayerProfile profile, ItemStack item) {
        if (item == null || !items.isTotem(item) || profile == null) return false;
        UUID owner = items.getOwnerUuid(item);
        UUID instance = items.getInstanceId(item);
        return player.getUniqueId().equals(owner)
                && profile.getType() == items.getTotemType(item)
                && profile.getInstanceId().equals(instance);
    }

    public boolean isForeignOrOutdated(Player player, ItemStack item) {
        if (item == null || !items.isTotem(item)) return false;
        PlayerProfile profile = profile(player);
        if (profile == null) {
            UUID owner = items.getOwnerUuid(item);
            return owner == null || !owner.equals(player.getUniqueId());
        }
        return !isActiveItem(player, profile, item);
    }

    public void selectTotem(Player player, TotemType type) {
        PlayerProfile profile = profile(player);
        if (profile == null) {
            plugin.messages().send(player, "profile-loading");
            profiles.loadAsync(player);
            return;
        }
        if (profile.hasChosenTotem()) {
            plugin.messages().send(player, "already-has-totem");
            return;
        }
        applyNewChoice(player, profile, type, 1, 0.0);
        plugin.messages().send(player, "totem-selected", Placeholder.component("name",
                dev.vexline.crafttotems.util.Text.parse(plugin.getConfig().getString("totems." + type.name() + ".display-name", type.getDefaultDisplayName()))));
    }

    public boolean adminGive(Player player, TotemType type) {
        PlayerProfile profile = profile(player);
        if (profile == null) {
            plugin.messages().send(player, "profile-loading");
            profiles.loadAsync(player);
            return false;
        }
        applyNewChoice(player, profile, type, 1, 0.0);
        plugin.messages().send(player, "give-success",
                Placeholder.unparsed("type", type.name()),
                Placeholder.unparsed("player", player.getName()));
        return true;
    }

    private void applyNewChoice(Player player, PlayerProfile profile, TotemType type, int tier, double xp) {
        profile.setType(type);
        profile.setTier(tier);
        profile.setXp(xp);
        profile.setAwaitingChoice(false);
        profile.setInstanceId(UUID.randomUUID());
        profiles.syncPlayerPdc(profile);
        profiles.save(profile);
        deliverTotem(player);
    }

    public void deliverTotem(Player player) {
        PlayerProfile profile = profile(player);
        if (profile == null || !profile.hasChosenTotem()) return;
        var inventory = player.getInventory();
        items.removeOwnedTotems(inventory, player.getUniqueId());
        if (items.isTotem(inventory.getItemInOffHand())) {
            inventory.setItemInOffHand(null);
        }

        ItemStack item = items.createTotem(profile);
        if (inventory.getItemInOffHand().getType().isAir()) {
            inventory.setItemInOffHand(item);
        } else {
            Map<Integer, ItemStack> leftover = inventory.addItem(item);
            leftover.values().forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
            plugin.messages().send(player, "equip-offhand");
        }
    }

    public void addXp(Player player, double baseAmount) {
        PlayerProfile profile = equipped(player);
        if (profile == null || baseAmount <= 0.0) return;
        double amount = baseAmount;
        if (plugin.seasons().hasResonance(player, profile.getType())) {
            amount *= plugin.getConfig().getDouble("resonance.xp-multiplier", 1.5);
        }
        profile.setXp(profile.getXp() + amount);
        plugin.events().addScore(player, amount);
        profiles.save(profile);
    }

    public long xpNext(PlayerProfile profile) {
        if (profile == null || !profile.hasChosenTotem() || profile.getTier() >= 4) return -1L;
        return plugin.getConfig().getLong("evolution.tier-" + (profile.getTier() + 1) + ".xp", 1000L * profile.getTier());
    }

    public void tryEvolve(Player player) {
        PlayerProfile profile = profile(player);
        if (profile == null || !profile.hasChosenTotem()) {
            plugin.messages().send(player, "no-active-totem");
            return;
        }
        int nextTier = profile.getTier() + 1;
        if (nextTier > 4) {
            plugin.messages().send(player, "evolve-max");
            return;
        }

        ConfigurationSection section = plugin.getConfig().getConfigurationSection("evolution.tier-" + nextTier);
        long xpCost = section == null ? 0L : section.getLong("xp", 0L);
        Map<Material, Integer> required = section == null ? Map.of() :
                Inventories.materialMap(section.getConfigurationSection("items." + profile.getType().name()));
        int shardsNeeded = section == null ? 0 : section.getInt("soul-shards", 0);
        int shardsHave = items.countSoulShards(player.getInventory());

        if (profile.getXp() < xpCost) {
            plugin.messages().send(player, "evolve-missing-xp",
                    Placeholder.unparsed("need", String.valueOf(xpCost)),
                    Placeholder.unparsed("have", String.valueOf((long) profile.getXp())));
            return;
        }
        if (!Inventories.hasAll(player.getInventory(), required)) {
            String missing = Inventories.formatRequirements(required, player.getInventory());
            plugin.messages().send(player, "evolve-missing-items", Placeholder.parsed("items", missing));
            return;
        }
        if (shardsHave < shardsNeeded) {
            plugin.messages().send(player, "evolve-missing-shards",
                    Placeholder.unparsed("need", String.valueOf(shardsNeeded)),
                    Placeholder.unparsed("have", String.valueOf(shardsHave)));
            return;
        }

        required.forEach((material, amount) -> Inventories.removeMaterial(player.getInventory(), material, amount));
        items.removeSoulShards(player.getInventory(), shardsNeeded);
        profile.setXp(profile.getXp() - xpCost);
        profile.setTier(nextTier);
        profiles.save(profile);
        deliverTotem(player);
        plugin.messages().send(player, "evolve-success", Placeholder.unparsed("tier", String.valueOf(nextTier)));
    }

    public void recoverTotem(Player player) {
        PlayerProfile profile = profile(player);
        if (profile == null || !profile.hasChosenTotem()) {
            plugin.messages().send(player, "no-active-totem");
            return;
        }
        Map<Material, Integer> cost = Inventories.materialMap(plugin.getConfig().getConfigurationSection("recovery.cost"));
        if (!Inventories.hasAll(player.getInventory(), cost)) {
            plugin.messages().send(player, "recover-missing-cost",
                    Placeholder.parsed("items", Inventories.formatRequirements(cost, player.getInventory())));
            return;
        }
        cost.forEach((material, amount) -> Inventories.removeMaterial(player.getInventory(), material, amount));
        profile.setInstanceId(UUID.randomUUID());
        profiles.syncPlayerPdc(profile);
        profiles.save(profile);
        deliverTotem(player);
        plugin.messages().send(player, "recover-success");
    }

    public boolean useRebirthBook(Player player) {
        PlayerProfile profile = profile(player);
        if (profile == null) {
            plugin.messages().send(player, "profile-loading");
            return false;
        }
        if (!profile.hasChosenTotem()) {
            plugin.messages().send(player, "rebirth-requires-active");
            return false;
        }
        long cooldownMs = plugin.getConfig().getLong("rebirth.cooldown-days", 7L) * 86_400_000L;
        long remainingMs = profile.getLastRebirthAt() + cooldownMs - System.currentTimeMillis();
        if (remainingMs > 0L) {
            long days = remainingMs / 86_400_000L;
            long hours = (remainingMs % 86_400_000L) / 3_600_000L;
            plugin.messages().send(player, "rebirth-cooldown",
                    Placeholder.unparsed("time", days + " дн. " + hours + " ч."));
            return false;
        }

        profile.setType(null);
        profile.setTier(1);
        profile.setXp(0.0);
        profile.setAwaitingChoice(true);
        profile.setInstanceId(UUID.randomUUID());
        profile.setLastRebirthAt(System.currentTimeMillis());
        items.removeOwnedTotems(player.getInventory(), player.getUniqueId());
        if (items.isTotem(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(null);
        }
        profiles.syncPlayerPdc(profile);
        profiles.save(profile);
        return true;
    }

    public int addTotemsForEvolutionGuiCheck(Player player, PlayerProfile profile) {
        if (profile == null || !profile.hasChosenTotem() || profile.getTier() >= 4) return 0;
        int next = profile.getTier() + 1;
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("evolution.tier-" + next);
        if (section == null) return 0;
        long xpCost = section.getLong("xp", 0L);
        Map<Material, Integer> itemsRequired = Inventories.materialMap(
                section.getConfigurationSection("items." + profile.getType().name()));
        int shards = section.getInt("soul-shards", 0);
        boolean ready = profile.getXp() >= xpCost
                && Inventories.hasAll(player.getInventory(), itemsRequired)
                && items.countSoulShards(player.getInventory()) >= shards;
        return ready ? 1 : 0;
    }
}
