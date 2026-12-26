package dev.vexline.crafttotems.util;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Inventories {
    private Inventories() {
    }

    public static Map<Material, Integer> materialMap(ConfigurationSection section) {
        Map<Material, Integer> result = new LinkedHashMap<>();
        if (section == null) return result;
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            int amount = section.getInt(key, 0);
            if (material != null && amount > 0) {
                result.merge(material, amount, Integer::sum);
            }
        }
        return result;
    }

    public static int countMaterial(Inventory inventory, Material material) {
        int total = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    public static void removeMaterial(Inventory inventory, Material material, int amount) {
        int remaining = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];
            if (stack == null || stack.getType() != material) continue;
            int take = Math.min(remaining, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            if (stack.getAmount() <= 0) {
                inventory.setItem(i, null);
            } else {
                inventory.setItem(i, stack);
            }
            remaining -= take;
        }
    }

    public static String formatRequirements(Map<Material, Integer> required, Inventory inventory) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<Material, Integer> entry : required.entrySet()) {
            int have = countMaterial(inventory, entry.getKey());
            if (have < entry.getValue()) {
                if (!builder.isEmpty()) builder.append(", ");
                builder.append(name(entry.getKey())).append(" ").append(have).append("/").append(entry.getValue());
            }
        }
        return builder.toString();
    }

    public static boolean hasAll(Inventory inventory, Map<Material, Integer> required) {
        for (Map.Entry<Material, Integer> entry : required.entrySet()) {
            if (countMaterial(inventory, entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    // Клиент сам переводит название на свой язык. Выводить только через MiniMessage (не unparsed).
    private static String name(Material material) {
        return "<lang:" + material.translationKey() + ">";
    }

    public static String formatCost(Map<Material, Integer> cost) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<Material, Integer> entry : cost.entrySet()) {
            if (!builder.isEmpty()) builder.append(", ");
            builder.append(name(entry.getKey())).append(" ×").append(entry.getValue());
        }
        return builder.toString();
    }
}
