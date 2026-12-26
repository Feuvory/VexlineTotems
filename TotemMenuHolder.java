package dev.vexline.crafttotems.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class TotemMenuHolder implements InventoryHolder {
    private Inventory inventory;
    private dev.vexline.crafttotems.totem.TotemType pending;

    public dev.vexline.crafttotems.totem.TotemType pending() {
        return pending;
    }

    public void setPending(dev.vexline.crafttotems.totem.TotemType pending) {
        this.pending = pending;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) throw new IllegalStateException("Menu inventory not initialized yet");
        return inventory;
    }
}
