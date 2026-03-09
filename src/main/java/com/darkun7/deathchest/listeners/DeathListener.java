package com.darkun7.deathchest.listeners;

import com.darkun7.deathchest.DeathChestPlugin;
import com.darkun7.deathchest.models.DeathChest;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class DeathListener implements Listener {

    private final DeathChestPlugin plugin;

    public DeathListener(DeathChestPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();

        // Collect all drops that would normally be scattered
        List<ItemStack> items = new ArrayList<>(event.getDrops());
        if (items.isEmpty())
            return;

        // Suppress normal drops — we're storing them in the chest
        event.getDrops().clear();

        // Create the death chest
        DeathChest dc = plugin.getChestManager().createChest(player, items);

        // Inform the player (they see this message when they respawn)
        player.sendMessage(ChatColor.GOLD + "⚰ Your items are stored in a Death Chest at: "
                + ChatColor.WHITE
                + "X:" + dc.getLocation().getBlockX()
                + " Y:" + dc.getLocation().getBlockY()
                + " Z:" + dc.getLocation().getBlockZ());
        player.sendMessage(ChatColor.YELLOW + "Use " + ChatColor.WHITE + "/dc track"
                + ChatColor.YELLOW + " to navigate to it.");
    }
}
