package dev.vexline.crafttotems.gui;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import dev.vexline.crafttotems.totem.TotemType;
import dev.vexline.crafttotems.util.Cosmetic;
import dev.vexline.crafttotems.util.Inventories;
import dev.vexline.crafttotems.util.Text;
import dev.vexline.crafttotems.util.UltKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TotemMenu {
    public static final Map<Integer, TotemType> SELECTION_SLOTS = Map.of(
            10, TotemType.HARVEST,
            12, TotemType.FORGE,
            14, TotemType.CAULDRON,
            16, TotemType.WIND
    );

    private final CraftTotemsPlugin plugin;

    public TotemMenu(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        PlayerProfile profile = plugin.totems().profile(player);
        if (profile == null) {
            plugin.profileManager().loadAsync(player);
            plugin.messages().send(player, "profile-loading");
            return;
        }

        boolean selection = !profile.hasChosenTotem();
        String titlePath = selection ? "gui.select-title" : "gui.progress-title";
        TotemMenuHolder holder = new TotemMenuHolder();
        Inventory inventory = Bukkit.createInventory(holder, 36, plugin.messages().component(titlePath));
        holder.setInventory(inventory);
        fill(inventory);

        if (selection) {
            for (Map.Entry<Integer, TotemType> entry : SELECTION_SLOTS.entrySet()) {
                inventory.setItem(entry.getKey(), selectionIcon(player, entry.getValue()));
            }
        } else {
            inventory.setItem(4, progressIcon(profile));
            inventory.setItem(13, simpleItem(Material.BLAZE_POWDER,
                    plugin.messages().component("gui.ult-title"), ultLore(player, profile.getType())));
            inventory.setItem(11, evolutionIcon(player, profile));
            inventory.setItem(15, recoveryIcon());
            inventory.setItem(31, rebirthInfoIcon(profile));
        }
        inventory.setItem(29, simpleItem(Material.LEVER, plugin.messages().component("gui.key-title"), List.of(
                plugin.messages().component("gui.key-current",
                        Placeholder.unparsed("key", UltKey.of(plugin, player).label())),
                plugin.messages().component("gui.key-change"))));
        if (!selection) {
            inventory.setItem(33, simpleItem(Material.FIREWORK_STAR, plugin.messages().component("gui.cosmetic-title"), List.of(
                    plugin.messages().component("gui.key-current",
                            Placeholder.unparsed("key", Cosmetic.of(plugin, player).label())),
                    plugin.messages().component("gui.cosmetic-lore"))));
        }
        inventory.setItem(22, simpleItem(Material.BARRIER, plugin.messages().component("gui.close"), List.of()));
        player.openInventory(inventory);
    }

    public void click(Player player, int slot) {
        if (slot == 22) {
            player.closeInventory();
            return;
        }
        PlayerProfile profile = plugin.totems().profile(player);
        if (profile == null) return;
        if (slot == 33 && profile.hasChosenTotem()) {
            Cosmetic.cycle(plugin, player);
            open(player);
            return;
        }
        if (slot == 29) {
            UltKey.cycle(plugin, player);
            open(player);
            return;
        }

        if (!profile.hasChosenTotem()) {
            TotemType selected = SELECTION_SLOTS.get(slot);
            if (selected != null && player.getOpenInventory().getTopInventory().getHolder() instanceof TotemMenuHolder holder) {
                if (holder.pending() != selected) {
                    holder.setPending(selected);
                    player.sendActionBar(plugin.messages().component("gui.confirm"));
                    player.playSound(player.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
                    return;
                }
                plugin.totems().selectTotem(player, selected);
                plugin.messages().send(player, "how-to-ult-key",
                        Placeholder.unparsed("key", UltKey.of(plugin, player).label()));
                open(player);
            }
            return;
        }

        switch (slot) {
            case 11 -> {
                plugin.totems().tryEvolve(player);
                open(player);
            }
            case 15 -> {
                plugin.totems().recoverTotem(player);
                open(player);
            }
            case 4 -> open(player);
            default -> {
            }
        }
    }

    private ItemStack selectionIcon(Player player, TotemType type) {
        ItemStack item = plugin.items().previewTotem(type);
        ItemMeta meta = item.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.empty());
        lore.add(plugin.messages().component("gui.peak-season", Placeholder.unparsed("season", type.getPeakSeason().getDisplayName())));
        lore.addAll(ultLore(player, type));
        lore.add(plugin.messages().component("gui.choose-lore"));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> ultLore(Player player, TotemType type) {
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.messages().list("gui.ult-" + type.name().toLowerCase(java.util.Locale.ROOT))) {
            lore.add(Text.parse(line));
        }
        lore.add(plugin.messages().component("gui.ult-activate",
                Placeholder.unparsed("key", UltKey.of(plugin, player).label())));
        return lore;
    }

    private ItemStack progressIcon(PlayerProfile profile) {
        ItemStack item = plugin.items().createTotem(profile);
        ItemMeta meta = item.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.empty());
        String next = plugin.totems().xpNext(profile) < 0L ? "MAX" : String.valueOf(plugin.totems().xpNext(profile));
        lore.add(plugin.messages().component("gui.xp-line",
                Placeholder.unparsed("xp", String.valueOf((long) profile.getXp())),
                Placeholder.unparsed("xp_next", next)));
        lore.add(plugin.messages().component("gui.tier-line", Placeholder.unparsed("tier", String.valueOf(profile.getTier()))));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack evolutionIcon(Player player, PlayerProfile profile) {
        Material material = profile.getTier() >= 4 ? Material.NETHER_STAR : Material.EMERALD_BLOCK;
        String statusPath = profile.getTier() >= 4 ? "gui.evolve-max"
                : plugin.totems().addTotemsForEvolutionGuiCheck(player, profile) == 1 ? "gui.evolve-ready" : "gui.evolve";
        List<Component> lore = new ArrayList<>();
        if (profile.getTier() < 4) {
            int nextTier = profile.getTier() + 1;
            ConfigurationSection section = plugin.getConfig().getConfigurationSection("evolution.tier-" + nextTier);
            if (section != null) {
                long xp = section.getLong("xp", 0L);
                lore.add(Text.parse("<gray>XP: <white>" + (long) profile.getXp() + "<gray> / <gold>" + xp));
                var required = Inventories.materialMap(section.getConfigurationSection("items." + profile.getType().name()));
                if (!required.isEmpty()) lore.add(Text.parse("<gray>Ресурсы: <white>" + Inventories.formatCost(required)));
                int shards = section.getInt("soul-shards", 0);
                if (shards > 0) lore.add(Text.parse("<light_purple>Осколки Души: " +
                        plugin.items().countSoulShards(player.getInventory()) + "<gray> / " + shards));
            }
        }
        lore.add(plugin.messages().component(statusPath));
        return simpleItem(material, plugin.messages().component("gui.evolve"), lore);
    }

    private ItemStack recoveryIcon() {
        List<Component> lore = new ArrayList<>();
        lore.add(plugin.messages().component("gui.recover-lore"));
        lore.add(Text.parse("<gray>Стоимость: <white>" + Inventories.formatCost(
                Inventories.materialMap(plugin.getConfig().getConfigurationSection("recovery.cost")))));
        return simpleItem(Material.CHEST, plugin.messages().component("gui.recover"), lore);
    }

    private ItemStack rebirthInfoIcon(PlayerProfile profile) {
        long cooldownMs = plugin.getConfig().getLong("rebirth.cooldown-days", 7L) * 86_400_000L;
        long remaining = profile.getLastRebirthAt() + cooldownMs - System.currentTimeMillis();
        String state = remaining <= 0L ? "<green>Доступна сейчас" : "<yellow>Кулдаун ещё " + (remaining / 86_400_000L) + " дн.";
        return simpleItem(Material.BOOK, plugin.messages().component("gui.rebirth-info"), List.of(
                Text.parse("<gray>Сбрасывает тотем до I тира и открывает новый выбор."),
                Text.parse("<gray>Кулдаун: <white>" + (cooldownMs / 86_400_000L) + " реальных дней."),
                Text.parse(state)
        ));
    }

    private void fill(Inventory inventory) {
        ItemStack filler = simpleItem(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of());
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private ItemStack simpleItem(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
