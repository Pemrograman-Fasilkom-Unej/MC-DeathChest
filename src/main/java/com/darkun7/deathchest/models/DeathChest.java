package com.darkun7.deathchest.models;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

public class DeathChest {

    private final UUID id; // unique chest ID
    private final UUID ownerUUID; // player who died
    private final String ownerName;
    private final Location location;
    private final long createdAt; // System.currentTimeMillis()
    private final List<ItemStack> items;
    private UUID hologramId; // ArmorStand entity UUID for label
    private boolean removed = false;

    public DeathChest(UUID id, UUID ownerUUID, String ownerName,
            Location location, long createdAt, List<ItemStack> items) {
        this.id = id;
        this.ownerUUID = ownerUUID;
        this.ownerName = ownerName;
        this.location = location;
        this.createdAt = createdAt;
        this.items = items;
    }

    // ── Getters ────────────────────────────────────────────────────────────
    public UUID getId() {
        return id;
    }

    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public Location getLocation() {
        return location;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public List<ItemStack> getItems() {
        return items;
    }

    public UUID getHologramId() {
        return hologramId;
    }

    public boolean isRemoved() {
        return removed;
    }

    public void setHologramId(UUID hologramId) {
        this.hologramId = hologramId;
    }

    public void setRemoved(boolean removed) {
        this.removed = removed;
    }

    /** Seconds since this chest was created. */
    public long ageSeconds() {
        return (System.currentTimeMillis() - createdAt) / 1000L;
    }

    /**
     * Returns the emerald cost for the dead player to open the chest during the
     * paid window.
     * 0 = free, -1 = chest is expired
     */
    public int getCostForOwner(long freeSeconds, long paidSeconds, int costPerPeriod) {
        long age = ageSeconds();
        if (age < freeSeconds)
            return 0;
        if (age < paidSeconds) {
            long elapsed = age - freeSeconds;
            long periods = (elapsed / 600) + 1; // 1 per 10-minute block
            return (int) (periods * costPerPeriod);
        }
        return costPerPeriod; // during public window: flat cost
    }

    /** Returns the emerald cost for OTHER players (only after paidSeconds). */
    public int getCostForOther(long paidSeconds, int costPerPeriod) {
        return ageSeconds() >= paidSeconds ? costPerPeriod : -1; // -1 = not allowed yet
    }

    /** Formatted time remaining until expiry. */
    public String getTimeRemaining(long expirySeconds) {
        long remaining = expirySeconds - ageSeconds();
        if (remaining <= 0)
            return "EXPIRED";
        long hours = remaining / 3600;
        long mins = (remaining % 3600) / 60;
        long secs = remaining % 60;
        if (hours > 0)
            return hours + "h " + mins + "m";
        if (mins > 0)
            return mins + "m " + secs + "s";
        return secs + "s";
    }

    /** Returns a short status label for the hologram. */
    public String getStatusLine(long freeSeconds, long paidSeconds, long expirySeconds, int costPerPeriod) {
        long age = ageSeconds();
        if (age < freeSeconds) {
            long freeTill = freeSeconds - age;
            return "§aFree  §7(free for " + freeTill + "s)";
        } else if (age < paidSeconds) {
            int cost = getCostForOwner(freeSeconds, paidSeconds, costPerPeriod);
            return "§6" + cost + " §eEmeralds §7to open";
        } else {
            return "§c" + costPerPeriod + " §eEmeralds §7(public)";
        }
    }
}
