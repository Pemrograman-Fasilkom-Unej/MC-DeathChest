package com.darkun7.deathchest.managers;

import com.darkun7.deathchest.DeathChestPlugin;
import com.darkun7.deathchest.models.DeathChest;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.*;

import org.bukkit.configuration.file.YamlConfiguration;

public class ChestManager {

    private final DeathChestPlugin plugin;
    // All active chests keyed by their UUID
    private final Map<UUID, DeathChest> chests = new HashMap<>();
    // Map: chest UUID → custom inventory (for when players open it)
    private final Map<UUID, org.bukkit.inventory.Inventory> chestInventories = new HashMap<>();
    // Players currently tracking a chest: playerUUID → chestUUID
    private final Map<UUID, UUID> tracking = new HashMap<>();

    private File chestFile;
    private YamlConfiguration chestData;

    private long freeSeconds, paidSeconds, expirySeconds;
    private int costPerPeriod;

    public ChestManager(DeathChestPlugin plugin) {
        this.plugin = plugin;
        loadConfig();
        loadChests();
    }

    private void loadConfig() {
        freeSeconds = plugin.getConfig().getLong("free-access-seconds", 600);
        paidSeconds = plugin.getConfig().getLong("paid-access-seconds", 1800);
        expirySeconds = plugin.getConfig().getLong("expiry-seconds", 86400);
        costPerPeriod = plugin.getConfig().getInt("emerald-cost-per-period", 8);

        chestFile = new File(plugin.getDataFolder(), "chests.yml");
        if (!chestFile.exists()) {
            chestFile.getParentFile().mkdirs();
            try {
                chestFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Could not create chests.yml!");
            }
        }
        chestData = YamlConfiguration.loadConfiguration(chestFile);
    }

    // ──────────────────────────────────────────────
    // CHEST CREATION
    // ──────────────────────────────────────────────

    public DeathChest createChest(Player player, List<ItemStack> items) {
        Location loc = player.getLocation().clone();
        // Ensure solid ground below
        loc.setY(loc.getBlockY());

        // Place chest block
        loc.getBlock().setType(Material.CHEST);

        // Build DeathChest model
        UUID chestId = UUID.randomUUID();
        DeathChest dc = new DeathChest(chestId, player.getUniqueId(),
                player.getName(), loc, System.currentTimeMillis(), items);

        // Build inventory (54 slots = double chest worth)
        org.bukkit.inventory.Inventory inv = Bukkit.createInventory(null, 54,
                ChatColor.DARK_RED + player.getName() + "'s Death Chest");
        for (int i = 0; i < items.size() && i < 54; i++) {
            if (items.get(i) != null)
                inv.setItem(i, items.get(i));
        }
        chestInventories.put(chestId, inv);

        // Mark block with metadata so we can identify it
        loc.getBlock().setMetadata("deathchest_id",
                new FixedMetadataValue(plugin, chestId.toString()));

        // Spawn hologram ArmorStand above chest
        spawnHologram(dc);

        chests.put(chestId, dc);
        saveChest(dc);
        return dc;
    }

    // ──────────────────────────────────────────────
    // HOLOGRAM
    // ──────────────────────────────────────────────

    private void spawnHologram(DeathChest dc) {
        Location holoLoc = dc.getLocation().clone().add(0.5, 2.5, 0.5);
        dc.getLocation().getWorld().spawn(holoLoc, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setCustomNameVisible(true);
            stand.setSmall(true);
            stand.setMarker(true);
            updateHologramName(stand, dc);
            stand.setMetadata("deathchest_holo",
                    new FixedMetadataValue(plugin, dc.getId().toString()));
            dc.setHologramId(stand.getUniqueId());
        });
    }

    private void updateHologramName(ArmorStand stand, DeathChest dc) {
        String name = ChatColor.GOLD + "" + ChatColor.BOLD + dc.getOwnerName() + "'s Chest"
                + ChatColor.RESET + "\n"
                + ChatColor.YELLOW + "⏳ " + dc.getTimeRemaining(expirySeconds) + "\n"
                + dc.getStatusLine(freeSeconds, paidSeconds, expirySeconds, costPerPeriod);
        stand.setCustomName(name);
    }

    public void updateHolograms() {
        for (DeathChest dc : chests.values()) {
            if (dc.getHologramId() == null)
                continue;
            Entity e = findEntity(dc.getHologramId(), dc.getLocation().getWorld());
            if (e instanceof ArmorStand) {
                updateHologramName((ArmorStand) e, dc);
            }
        }
    }

    // ──────────────────────────────────────────────
    // ACCESS & OPENING
    // ──────────────────────────────────────────────

    /**
     * Attempt to open a death chest for a player.
     * 
     * @return true if opened successfully, false if denied.
     */
    public boolean tryOpen(Player player, DeathChest dc) {
        boolean isOwner = player.getUniqueId().equals(dc.getOwnerUUID());
        boolean isAdmin = player.hasPermission("deathchest.admin");
        long age = dc.ageSeconds();

        if (isAdmin) {
            openChestInventory(player, dc);
            return true;
        }

        if (!isOwner && age < paidSeconds) {
            player.sendMessage(ChatColor.RED + "This chest is locked for "
                    + formatTime(paidSeconds - age) + " more.");
            return false;
        }

        int cost;
        if (isOwner) {
            cost = dc.getCostForOwner(freeSeconds, paidSeconds, costPerPeriod);
        } else {
            cost = dc.getCostForOther(paidSeconds, costPerPeriod);
        }

        if (cost < 0) {
            player.sendMessage(ChatColor.RED + "You cannot open this chest yet.");
            return false;
        }

        if (cost > 0) {
            if (!hasEmeralds(player, cost)) {
                player.sendMessage(ChatColor.RED + "You need " + cost
                        + " emerald(s) to open this chest.");
                return false;
            }
            removeEmeralds(player, cost);
            player.sendMessage(ChatColor.YELLOW + String.valueOf(cost) + " emerald(s) deducted.");
        }

        openChestInventory(player, dc);
        return true;
    }

    private void openChestInventory(Player player, DeathChest dc) {
        org.bukkit.inventory.Inventory inv = chestInventories.get(dc.getId());
        if (inv != null) {
            player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1f, 1f);
            player.openInventory(inv);
        }
    }

    // ──────────────────────────────────────────────
    // TRACKING & PARTICLES
    // ──────────────────────────────────────────────

    public void setTracking(UUID playerUUID, UUID chestId) {
        tracking.put(playerUUID, chestId);
    }

    public void stopTracking(UUID playerUUID) {
        tracking.remove(playerUUID);
    }

    public UUID getTrackedChest(UUID playerUUID) {
        return tracking.get(playerUUID);
    }

    private void sendParticles() {
        for (Map.Entry<UUID, UUID> entry : new HashMap<>(tracking).entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null)
                continue;
            DeathChest dc = chests.get(entry.getValue());
            if (dc == null || dc.isRemoved()) {
                tracking.remove(entry.getKey());
                continue;
            }

            Location from = p.getLocation().add(0, 1.5, 0);
            Location to = dc.getLocation().clone().add(0.5, 1, 0.5);

            // Direction vector, normalized
            org.bukkit.util.Vector dir = to.toVector().subtract(from.toVector()).normalize();
            double dist = from.distance(to);

            // Spawn trail of particles in front of player (3 points up to 5 blocks ahead)
            int steps = (int) Math.min(dist, 5);
            for (int i = 1; i <= steps; i++) {
                Location particle = from.clone().add(dir.clone().multiply(i));
                p.spawnParticle(Particle.END_ROD, particle, 1, 0, 0, 0, 0);
            }

            // Action-bar with coordinates + distance
            Location cl = dc.getLocation();
            String bar = "§b⚰ §fX:" + cl.getBlockX() + " Y:" + cl.getBlockY() + " Z:" + cl.getBlockZ()
                    + " §7(" + (int) dist + "m away)";
            p.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                    .legacySection().deserialize(bar));
        }
    }

    // ──────────────────────────────────────────────
    // PERIODIC TASKS
    // ──────────────────────────────────────────────

    public void startTasks() {
        int particleTicks = plugin.getConfig().getInt("particle-interval-ticks", 20);
        int hologramTicks = plugin.getConfig().getInt("hologram-update-ticks", 100);

        // Particle task
        new BukkitRunnable() {
            @Override
            public void run() {
                sendParticles();
            }
        }.runTaskTimer(plugin, 20L, particleTicks);

        // Hologram update
        new BukkitRunnable() {
            @Override
            public void run() {
                updateHolograms();
            }
        }.runTaskTimer(plugin, 40L, hologramTicks);

        // Expiry check every 60 seconds
        new BukkitRunnable() {
            @Override
            public void run() {
                checkExpiry();
            }
        }.runTaskTimer(plugin, 200L, 20L * 60);
    }

    private void checkExpiry() {
        List<UUID> toRemove = new ArrayList<>();
        for (DeathChest dc : chests.values()) {
            if (dc.ageSeconds() >= expirySeconds) {
                toRemove.add(dc.getId());
            }
        }
        for (UUID id : toRemove) {
            removeChest(id, "expired");
        }
    }

    // ──────────────────────────────────────────────
    // CHEST REMOVAL
    // ──────────────────────────────────────────────

    public void removeChest(UUID chestId, String reason) {
        DeathChest dc = chests.remove(chestId);
        if (dc == null)
            return;
        dc.setRemoved(true);
        chestInventories.remove(chestId);

        removeChestData(chestId);

        // Remove chest block
        Location loc = dc.getLocation();
        if (loc.getBlock().getType() == Material.CHEST) {
            loc.getBlock().removeMetadata("deathchest_id", plugin);
            loc.getBlock().setType(Material.AIR);
        }

        // Remove hologram
        if (dc.getHologramId() != null) {
            Entity e = findEntity(dc.getHologramId(), loc.getWorld());
            if (e != null)
                e.remove();
        }

        // Stop any players tracking this chest
        tracking.entrySet().removeIf(en -> en.getValue().equals(chestId));

        // Notify owner if online
        Player owner = Bukkit.getPlayer(dc.getOwnerUUID());
        if (owner != null && !"admin".equals(reason)) {
            if ("expired".equals(reason)) {
                owner.sendMessage(ChatColor.RED + "⚰ Your death chest has expired and been removed.");
            } else {
                owner.sendMessage(ChatColor.GREEN + "⚰ Your death chest was opened and cleared.");
            }
        }
    }

    public void removeAllHolograms() {
        for (DeathChest dc : chests.values()) {
            if (dc.getHologramId() == null)
                continue;
            Entity e = findEntity(dc.getHologramId(), dc.getLocation().getWorld());
            if (e != null)
                e.remove();
        }
    }

    // ──────────────────────────────────────────────
    // QUERIES
    // ──────────────────────────────────────────────

    public DeathChest getChestById(UUID id) {
        return chests.get(id);
    }

    public Map<UUID, DeathChest> getAllChests() {
        return chests;
    }

    public DeathChest getChestAtBlock(Location loc) {
        if (!loc.getBlock().hasMetadata("deathchest_id"))
            return null;
        String idStr = loc.getBlock().getMetadata("deathchest_id").get(0).asString();
        return chests.get(UUID.fromString(idStr));
    }

    public org.bukkit.inventory.Inventory getInventoryFor(UUID chestId) {
        return chestInventories.get(chestId);
    }

    public List<DeathChest> getPlayerChests(UUID playerUUID) {
        List<DeathChest> result = new ArrayList<>();
        for (DeathChest dc : chests.values()) {
            if (dc.getOwnerUUID().equals(playerUUID))
                result.add(dc);
        }
        return result;
    }

    // ──────────────────────────────────────────────
    // SAVE / LOAD (Persistent via chests.yml)
    // ──────────────────────────────────────────────

    public void loadChests() {
        if (chestData == null)
            return;

        for (String key : chestData.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                UUID ownerUUID = UUID.fromString(chestData.getString(key + ".ownerUUID"));
                String ownerName = chestData.getString(key + ".ownerName");
                Location loc = chestData.getLocation(key + ".location");
                long createdAt = chestData.getLong(key + ".createdAt");

                @SuppressWarnings("unchecked")
                List<ItemStack> items = (List<ItemStack>) chestData.getList(key + ".items", new ArrayList<>());

                DeathChest dc = new DeathChest(id, ownerUUID, ownerName, loc, createdAt, items);

                // Reconstruct inventory
                org.bukkit.inventory.Inventory inv = Bukkit.createInventory(null, 54,
                        ChatColor.DARK_RED + ownerName + "'s Death Chest");
                for (int i = 0; i < items.size() && i < 54; i++) {
                    if (items.get(i) != null)
                        inv.setItem(i, items.get(i));
                }

                // Ensure block metadata is present
                if (loc.getBlock().getType() == Material.CHEST) {
                    loc.getBlock().setMetadata("deathchest_id", new FixedMetadataValue(plugin, id.toString()));
                }

                chests.put(id, dc);
                chestInventories.put(id, inv);

                spawnHologram(dc);

            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load chest " + key + ": " + e.getMessage());
            }
        }
        plugin.getLogger().info("Loaded " + chests.size() + " active death chests.");
    }

    public void saveChest(DeathChest dc) {
        String key = dc.getId().toString();
        chestData.set(key + ".ownerUUID", dc.getOwnerUUID().toString());
        chestData.set(key + ".ownerName", dc.getOwnerName());
        chestData.set(key + ".location", dc.getLocation());
        chestData.set(key + ".createdAt", dc.getCreatedAt());
        chestData.set(key + ".items", dc.getItems());

        try {
            chestData.save(chestFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save chest " + key + " to chests.yml!");
        }
    }

    public void removeChestData(UUID chestId) {
        chestData.set(chestId.toString(), null);
        try {
            chestData.save(chestFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not remove chest " + chestId + " from chests.yml!");
        }
    }

    public void saveAll() {
        for (DeathChest dc : chests.values()) {
            saveChest(dc);
        }
    }

    // ──────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────

    private boolean hasEmeralds(Player p, int count) {
        int found = 0;
        for (ItemStack i : p.getInventory().getContents()) {
            if (i != null && i.getType() == Material.EMERALD) {
                found += i.getAmount();
                if (found >= count)
                    return true;
            }
        }
        return false;
    }

    private void removeEmeralds(Player p, int count) {
        int remaining = count;
        for (ItemStack i : p.getInventory().getContents()) {
            if (i != null && i.getType() == Material.EMERALD) {
                if (i.getAmount() <= remaining) {
                    remaining -= i.getAmount();
                    i.setAmount(0);
                } else {
                    i.setAmount(i.getAmount() - remaining);
                    remaining = 0;
                }
                if (remaining == 0)
                    break;
            }
        }
    }

    private Entity findEntity(UUID uuid, World world) {
        if (world == null)
            return null;
        for (Entity e : world.getEntities()) {
            if (e.getUniqueId().equals(uuid))
                return e;
        }
        return null;
    }

    private String formatTime(long seconds) {
        long h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        if (h > 0)
            return h + "h " + m + "m";
        if (m > 0)
            return m + "m " + s + "s";
        return s + "s";
    }

    // Expose config values for listeners / GUI
    public long getFreeSeconds() {
        return freeSeconds;
    }

    public long getPaidSeconds() {
        return paidSeconds;
    }

    public long getExpirySeconds() {
        return expirySeconds;
    }

    public int getCostPerPeriod() {
        return costPerPeriod;
    }
}
