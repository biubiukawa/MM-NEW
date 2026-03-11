package com.minecraft.murdermystery.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

public abstract class BaseGUI {
    protected Inventory inventory;
    protected Player player;
    protected String title;
    protected int size;

    public BaseGUI(Player player, String title, int rows) {
        this.player = player;
        this.title = title;
        this.size = rows * 9;
        this.inventory = Bukkit.createInventory(null, size, title);
    }

    public abstract void setContents();

    public void open() {
        setContents();
        player.openInventory(inventory);
    }

    public abstract void handleClick(InventoryClickEvent event);

    protected ItemStack createItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(Arrays.asList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }
    
    protected ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    protected ItemStack createItem(Material material, int amount, String name, List<String> lore) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    protected ItemStack createGlassPane(int data, String name) {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name != null ? name : " ");
            pane.setItemMeta(meta);
        }
        return pane;
    }

    protected void fillBorder(ItemStack borderItem) {
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, borderItem);
            }
        }
    }

    protected void fillRow(int row, ItemStack item) {
        int start = row * 9;
        for (int i = start; i < start + 9; i++) {
            inventory.setItem(i, item);
        }
    }

    protected void setCenter(int row, ItemStack item) {
        inventory.setItem(row * 9 + 4, item);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public Player getPlayer() {
        return player;
    }
}
