# ⚰️ DeathChest Plugin

A Minecraft plugin for Paper 1.21+ that safely stores a player's inventory in a chest upon death, featuring particle tracking, holograms, and a timed access system.

## ✨ Features

- **Secure Inventory Storage**: On death, your items are placed into a locked chest instead of dropping on the ground.
- **Timed Access**: 
  - **Free Access**: The chest can be opened for free within the first configurable time window (default 10 minutes).
  - **Paid Access**: After the free window, players must pay Emeralds to unlock their chest.
- **Visual Tracking**: Follow particle trails directly to your Death Chest.
- **Holograms**: Floating text above the chest displays ownership and remaining expiration time.
- **Auto-Expiry**: Chests automatically expire after a set duration (default 24 hours).

## 🎮 Commands

- `/dc track`: Toggle the particle trail pointing to your latest Death Chest.
- `/dc list`: View a list of your active Death Chests and their locations.

## 🛡️ Permissions

- `deathchest.admin`: Bypasses all cost and time restrictions (default for OPs).

## 🔧 Configuration (`config.yml`)

Configure timings, costs, and visual effects to match your server's economy and difficulty.
- `free-access-seconds`
- `paid-access-seconds`
- `emerald-cost-per-period`
- `expiry-seconds`
- `particle-interval-ticks`
- `hologram-update-ticks`
