package dev.vexline.crafttotems.totem;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.database.PlayerProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TotemItemFactory {
    private final CraftTotemsPlugin plugin;
    private final NamespacedKey recipeKey;
    private boolean recipeRegistered;

    public TotemItemFactory(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
        this.recipeKey = new NamespacedKey(plugin, "rebirth_book");
    }

    public ItemStack createTotem(PlayerProfile profile) {
        return buildTotem(profile.getType(), profile.getUuid(), profile.getInstanceId(), profile.getTier(), profile.getXp(), profile.getName(), true);
    }

    public ItemStack previewTotem(TotemType type) {
        return buildTotem(type, null, null, 1, 0.0, null, false);
    }

    private ItemStack buildTotem(TotemType type, UUID owner, UUID instanceId, int tier, double xp, String ownerName, boolean realItem) {
        FileConfiguration config = plugin.getConfig();
        String path = "totems." + type.name();
        Material base = Material.matchMaterial(config.getString(path + ".base-material", "TOTEM_OF_UNDYING"));
        if (base == null || !base.isItem()) base = Material.TOTEM_OF_UNDYING;
        int modelData = config.getInt(path + ".custom-model-data", type.getDefaultModelData());

        ItemStack item = new ItemStack(base, 1);
        ItemMeta meta = item.getItemMeta();
        String displayName = config.getString(path + ".display-name", type.getDefaultDisplayName());
        meta.displayName(dev.vexline.crafttotems.util.Text.parse(displayName + " <dark_gray>[<white>" + roman(tier) + "</white></dark_gray>"));
        applyModelData(meta, modelData);

        List<Component> lore = new ArrayList<>();
        for (String line : config.getStringList(path + ".passive-lore")) {
            lore.add(dev.vexline.crafttotems.util.Text.parse(line));
        }
        lore.add(dev.vexline.crafttotems.util.Text.parse("<dark_gray>──────────────────"));
        lore.add(dev.vexline.crafttotems.util.Text.parse("<gray>Пик сезона: <white>" + type.getPeakSeason().getDisplayName()));
        lore.add(dev.vexline.crafttotems.util.Text.parse("<gray>Тир: <gold>" + tier + "<gray>  ·  XP: <white>" + (long) xp));
        lore.add(dev.vexline.crafttotems.util.Text.parse("<yellow>Ульта (Shift+F): " + ultimateName(type)));
        lore.add(dev.vexline.crafttotems.util.Text.parse("<gray>Носить в левой руке (OFF_HAND)"));
        if (ownerName != null) {
            lore.add(dev.vexline.crafttotems.util.Text.parse("<dark_gray>Владелец: <gray>" + ownerName));
        }
        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (realItem) {
            pdc.set(plugin.keys().totemMarker, PersistentDataType.BYTE, (byte) 1);
            pdc.set(plugin.keys().totemType, PersistentDataType.STRING, type.name());
            if (owner != null) pdc.set(plugin.keys().ownerUuid, PersistentDataType.STRING, owner.toString());
            if (instanceId != null) pdc.set(plugin.keys().instanceId, PersistentDataType.STRING, instanceId.toString());
        }
        item.setItemMeta(meta);
        return item;
    }

    public boolean isTotem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        Byte marker = item.getItemMeta().getPersistentDataContainer().get(plugin.keys().totemMarker, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    public TotemType getTotemType(ItemStack item) {
        if (!isTotem(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(plugin.keys().totemType, PersistentDataType.STRING);
        return TotemType.fromString(raw);
    }

    public UUID getOwnerUuid(ItemStack item) {
        if (!isTotem(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(plugin.keys().ownerUuid, PersistentDataType.STRING);
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public UUID getInstanceId(ItemStack item) {
        if (!isTotem(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(plugin.keys().instanceId, PersistentDataType.STRING);
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public ItemStack createRebirthBook(int amount) {
        Material material = materialFor("rebirth-book", Material.ENCHANTED_BOOK);
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(dev.vexline.crafttotems.util.Text.parse(plugin.messages().raw("rebirth-book-name")));
        meta.lore(plugin.messages().list("rebirth-book-lore").stream().map(dev.vexline.crafttotems.util.Text::parse).toList());
        applyModelData(meta, plugin.getConfig().getInt("special-items.rebirth-book.custom-model-data", 2001));
        meta.getPersistentDataContainer().set(plugin.keys().rebirthBook, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isRebirthBook(ItemStack item) {
        return hasFlag(item, plugin.keys().rebirthBook);
    }

    public ItemStack createSoulShard(int amount) {
        Material material = materialFor("soul-shard", Material.AMETHYST_SHARD);
        ItemStack item = new ItemStack(material, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(dev.vexline.crafttotems.util.Text.parse(plugin.messages().raw("soul-shard-name")));
        meta.lore(plugin.messages().list("soul-shard-lore").stream().map(dev.vexline.crafttotems.util.Text::parse).toList());
        applyModelData(meta, plugin.getConfig().getInt("special-items.soul-shard.custom-model-data", 2002));
        meta.getPersistentDataContainer().set(plugin.keys().soulShard, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isSoulShard(ItemStack item) {
        return hasFlag(item, plugin.keys().soulShard);
    }

    public ItemStack createEssence(long xp) {
        Material material = materialFor("experience-essence", Material.EMERALD);
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(dev.vexline.crafttotems.util.Text.parse(plugin.messages().raw("essence-name")));
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.messages().list("essence-lore")) {
            lore.add(dev.vexline.crafttotems.util.Text.parse(line.replace("<amount>", String.valueOf(xp))));
        }
        meta.lore(lore);
        applyModelData(meta, plugin.getConfig().getInt("special-items.experience-essence.custom-model-data", 2003));
        meta.getPersistentDataContainer().set(plugin.keys().essenceXp, PersistentDataType.LONG, xp);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isEssence(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(plugin.keys().essenceXp, PersistentDataType.LONG);
    }

    public long getEssenceXp(ItemStack item) {
        Long value = item.getItemMeta().getPersistentDataContainer().get(plugin.keys().essenceXp, PersistentDataType.LONG);
        return value == null ? 0L : value;
    }

    public int countSoulShards(org.bukkit.inventory.Inventory inventory) {
        int count = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (isSoulShard(stack)) count += stack.getAmount();
        }
        return count;
    }

    public void removeSoulShards(org.bukkit.inventory.Inventory inventory, int amount) {
        int remaining = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];
            if (!isSoulShard(stack)) continue;
            int take = Math.min(remaining, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            inventory.setItem(i, stack.getAmount() <= 0 ? null : stack);
            remaining -= take;
        }
    }

    public void removeOwnedTotems(org.bukkit.inventory.PlayerInventory inventory, UUID ownerUuid) {
        ItemStack[] contents = inventory.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (isTotem(stack)) {
                UUID owner = getOwnerUuid(stack);
                if (owner == null || owner.equals(ownerUuid)) {
                    inventory.setItem(i, null);
                }
            }
        }
    }

    public void registerRecipes() {
        unregisterRecipes();
        if (!plugin.getConfig().getBoolean("rebirth.recipe-enabled", true)) return;
        ShapelessRecipe recipe = new ShapelessRecipe(recipeKey, createRebirthBook(1));
        for (String name : plugin.getConfig().getStringList("rebirth.recipe-ingredients")) {
            Material material = Material.matchMaterial(name);
            if (material != null && material.isItem()) recipe.addIngredient(material);
        }
        Bukkit.addRecipe(recipe);
        recipeRegistered = true;
    }

    public void unregisterRecipes() {
        if (recipeRegistered) {
            Bukkit.removeRecipe(recipeKey);
            recipeRegistered = false;
        }
    }

    private boolean hasFlag(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) return false;
        Byte marker = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    private Material materialFor(String specialKey, Material fallback) {
        Material material = Material.matchMaterial(plugin.getConfig().getString("special-items." + specialKey + ".base-material", fallback.name()));
        return material != null && material.isItem() ? material : fallback;
    }

    private void applyModelData(ItemMeta meta, int modelData) {
        CustomModelDataComponent component = meta.getCustomModelDataComponent();
        component.setFloats(List.of((float) modelData));
        meta.setCustomModelDataComponent(component);
    }

    private String ultimateName(TotemType type) {
        return switch (type) {
            case HARVEST -> "Гнев Лозы";
            case FORGE -> "Удар Молота";
            case CAULDRON -> "Перегрузка";
            case WIND -> "Рывок Бури";
        };
    }

    private String roman(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> "IV";
        };
    }
}
