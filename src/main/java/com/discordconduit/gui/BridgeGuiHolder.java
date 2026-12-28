package com.discordconduit.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Custom InventoryHolder identifying DiscordConduit GUI pages.
 */
public class BridgeGuiHolder implements InventoryHolder {

    public enum Page {
        MAIN,
        CHANNELS,
        FEATURES,
        ROLES,
        CONSOLE_FILTERS,
        TOOLS
    }

    private final Page page;
    private Inventory inventory;

    public BridgeGuiHolder(Page page) {
        this.page = page;
    }

    public Page getPage() {
        return page;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
