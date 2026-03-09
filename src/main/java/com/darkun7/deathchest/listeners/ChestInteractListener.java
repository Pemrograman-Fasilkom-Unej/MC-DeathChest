package com.darkun7.deathchest.listeners;

import com.darkun7.deathchest.DeathChestPlugin;
import com.darkun7.deathchest.gui.ChestSelectorGUI;
import com.darkun7.deathchest.managers.ChestManager;
import com.darkun7.deathchest.models.DeathChest;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.UUID;

public class ChestInteractListener implements Listener {

    private final DeathChestPlugin plugin;

    public ChestInteractListener(DeathChestPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChestClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK)
            return;
        if (event.getClickedBlock() == null)
            return;
        if (event.getClickedBlock().getType() != Material.CHEST)
            return;

        Player player = event.getPlayer();
        ChestManager cm = plugin.getChestManager();
        DeathChest dc = cm.getChestAtBlock(event.getClickedBlock().getLocation());

        if (dc == null)
            return; // normal chest, not a death chest
        event.setCancelled(true);

        if (dc.isRemoved()) {
            player.sendMessage(ChatColor.RED + "This chest no longer exists.");
            return;
        }

        boolean opened = cm.tryOpen(player, dc);

        // After successfully opening, if the chest inventory is now empty → remove
        // chest
        if (opened) {
            // Schedule a check after the player closes the inventory
            // (handled in InventoryCloseEvent below)
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.CHEST)
            return;
        if (!event.getBlock().hasMetadata("deathchest_id"))
            return;

        event.setCancelled(true);
        event.getPlayer()
                .sendMessage(ChatColor.RED + "You cannot break a death chest manually! Open it to retrieve items.");
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player))
            return;
        Player player = (Player) event.getPlayer();
        String title = event.getInventory().getViewers().isEmpty() ? ""
                : event.getView().title().toString();

        // Check if any death chest inventory is now empty
        ChestManager cm = plugin.getChestManager();
        for (DeathChest dc : cm.getAllChests().values()) {
            var inv = cm.getAllChests(); // just to check
            var chestInv = plugin.getChestManager().getInventoryFor(dc.getId());
            if (chestInv != null && chestInv.equals(event.getInventory())) {
                // If inventory is empty, remove the chest
                boolean empty = true;
                for (var item : chestInv.getContents()) {
                    if (item != null && item.getType() != org.bukkit.Material.AIR) {
                        empty = false;
                        break;
                    }
                }
                if (empty) {
                    cm.removeChest(dc.getId(), "emptied");
                    player.sendMessage(ChatColor.GRAY + "⚰ Death chest was emptied and removed.");
                }
                break;
            }
        }

        // Stop tracking if this player was tracking and the chest is done
        UUID tracked = cm.getTrackedChest(player.getUniqueId());
        if (tracked != null) {
            DeathChest dc = cm.getChestById(tracked);
            if (dc == null || dc.isRemoved()) {
                cm.stopTracking(player.getUniqueId());
            }
        }
    }

    // ── GUI CLICKS ──────────────────────────────────────────
    @EventHandler
    public void onGUIClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player))
            return;
        Player player = (Player) event.getWhoClicked();
        if (!ChestSelectorGUI.isChestSelectorTitle(event.getView().getOriginalTitle()))
            return;

        event.setCancelled(true);
        if (event.getCurrentItem() == null)
            return;
        if (event.getCurrentItem().getType() == Material.AIR)
            return;

        // Retrieve chest ID from item meta lore
        var meta = event.getCurrentItem().getItemMeta();
        if (meta == null || !meta.hasLore())
            return;
        String lore = meta.getLore().get(meta.getLore().size() - 1);
        if (!lore.startsWith("§8ID:"))
            return;

        String idStr = lore.replace("§8ID:", "").trim();
        try {
            UUID chestId = UUID.fromString(idStr);
            DeathChest dc = plugin.getChestManager().getChestById(chestId);
            if (dc == null) {
                player.sendMessage(ChatColor.RED + "That chest no longer exists.");
                player.closeInventory();
                return;
            }
            plugin.getChestManager().setTracking(player.getUniqueId(), chestId);
            player.sendMessage(ChatColor.GREEN + "Now tracking chest at X:"
                    + dc.getLocation().getBlockX()
                    + " Y:" + dc.getLocation().getBlockY()
                    + " Z:" + dc.getLocation().getBlockZ());
            player.closeInventory();
        } catch (IllegalArgumentException ignored) {
        }
    }
}
