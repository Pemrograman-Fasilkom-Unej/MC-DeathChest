package com.darkun7.deathchest.gui;

import com.darkun7.deathchest.DeathChestPlugin;
import com.darkun7.deathchest.models.DeathChest;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class ChestSelectorGUI {

    private static final String GUI_TITLE = ChatColor.DARK_RED + "⚰ Your Death Chests";

    public static boolean isChestSelectorTitle(String title) {
        return GUI_TITLE.equals(title);
    }

    public static void open(Player player, List<DeathChest> chests, DeathChestPlugin plugin) {
        int size = Math.max(9, ((chests.size() / 9) + 1) * 9);
        size = Math.min(size, 54);
        Inventory inv = Bukkit.createInventory(null, size, GUI_TITLE);

        long freeSeconds = plugin.getChestManager().getFreeSeconds();
        long paidSeconds = plugin.getChestManager().getPaidSeconds();
        long expirySeconds = plugin.getChestManager().getExpirySeconds();
        int costPerPeriod = plugin.getChestManager().getCostPerPeriod();

        for (int i = 0; i < chests.size() && i < 54; i++) {
            DeathChest dc = chests.get(i);
            inv.setItem(i, buildChestItem(dc, freeSeconds, paidSeconds, expirySeconds, costPerPeriod));
        }

        // Fill rest with glass
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta gm = glass.getItemMeta();
        gm.setDisplayName(" ");
        glass.setItemMeta(gm);
        for (int i = chests.size(); i < size; i++)
            inv.setItem(i, glass);

        player.openInventory(inv);
    }

    private static ItemStack buildChestItem(DeathChest dc,
            long freeSeconds, long paidSeconds,
            long expirySeconds, int costPerPeriod) {
        ItemStack item = new ItemStack(Material.CHEST);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.GOLD + "⚰ Death Chest");

        List<String> lore = new ArrayList<>();
        Location loc = dc.getLocation();
        lore.add(ChatColor.GRAY + "Location: " + ChatColor.WHITE
                + "X:" + loc.getBlockX() + " Y:" + loc.getBlockY() + " Z:" + loc.getBlockZ());
        lore.add(ChatColor.GRAY + "World: " + ChatColor.WHITE + loc.getWorld().getName());
        lore.add(ChatColor.GRAY + "Time remaining: " + ChatColor.AQUA
                + dc.getTimeRemaining(expirySeconds));
        lore.add(dc.getStatusLine(freeSeconds, paidSeconds, expirySeconds, costPerPeriod));
        lore.add("");
        lore.add(ChatColor.YELLOW + "Click to track this chest!");
        // Hidden ID on last line (used by click handler)
        lore.add(ChatColor.DARK_GRAY + "ID:" + dc.getId().toString());

        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
