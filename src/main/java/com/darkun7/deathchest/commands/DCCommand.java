package com.darkun7.deathchest.commands;

import com.darkun7.deathchest.DeathChestPlugin;
import com.darkun7.deathchest.gui.ChestSelectorGUI;
import com.darkun7.deathchest.models.DeathChest;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

public class DCCommand implements CommandExecutor, TabCompleter {

    private final DeathChestPlugin plugin;

    public DCCommand(DeathChestPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        Player player = (Player) sender;

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            player.sendMessage(ChatColor.GOLD + "=== Death Chest ===");
            player.sendMessage(ChatColor.YELLOW + "/dc track " + ChatColor.WHITE
                    + "- Open chest selector and start tracking.");
            player.sendMessage(ChatColor.YELLOW + "/dc stop  " + ChatColor.WHITE
                    + "- Stop tracking.");
            return true;
        }

        String sub = args[0].toLowerCase();

        if (sub.equals("track")) {
            List<DeathChest> myChests = plugin.getChestManager().getPlayerChests(player.getUniqueId());
            if (myChests.isEmpty()) {
                player.sendMessage(ChatColor.GRAY + "You have no active death chests.");
                return true;
            }
            if (myChests.size() == 1) {
                // Only one chest — start tracking immediately
                DeathChest dc = myChests.get(0);
                plugin.getChestManager().setTracking(player.getUniqueId(), dc.getId());
                player.sendMessage(ChatColor.GREEN + "Now tracking chest at X:"
                        + dc.getLocation().getBlockX()
                        + " Y:" + dc.getLocation().getBlockY()
                        + " Z:" + dc.getLocation().getBlockZ());
            } else {
                // Multiple chests — open GUI
                ChestSelectorGUI.open(player, myChests, plugin);
            }
            return true;
        }

        if (sub.equals("stop")) {
            plugin.getChestManager().stopTracking(player.getUniqueId());
            player.sendMessage(ChatColor.GRAY + "Stopped tracking.");
            return true;
        }

        // Admin: /dc list [player]
        if (sub.equals("list") && player.hasPermission("deathchest.admin")) {
            String targetName = args.length > 1 ? args[1] : player.getName();
            int count = 0;
            for (DeathChest dc : plugin.getChestManager().getAllChests().values()) {
                if (dc.getOwnerName().equalsIgnoreCase(targetName)) {
                    player.sendMessage(ChatColor.YELLOW + "- Chest at X:"
                            + dc.getLocation().getBlockX()
                            + " Y:" + dc.getLocation().getBlockY()
                            + " Z:" + dc.getLocation().getBlockZ()
                            + ChatColor.GRAY + " (" + dc.getTimeRemaining(
                                    plugin.getChestManager().getExpirySeconds())
                            + " left)");
                    count++;
                }
            }
            if (count == 0)
                player.sendMessage(ChatColor.GRAY + "No active chests for " + targetName);
            return true;
        }

        player.sendMessage(ChatColor.RED + "Unknown sub-command. Use /dc help.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("track", "stop", "help");
        }
        return List.of();
    }
}
