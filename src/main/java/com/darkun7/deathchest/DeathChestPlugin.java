package com.darkun7.deathchest;

import com.darkun7.deathchest.commands.DCCommand;
import com.darkun7.deathchest.listeners.ChestInteractListener;
import com.darkun7.deathchest.listeners.DeathListener;
import com.darkun7.deathchest.managers.ChestManager;
import org.bukkit.plugin.java.JavaPlugin;

public class DeathChestPlugin extends JavaPlugin {

    private static DeathChestPlugin instance;
    private ChestManager chestManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        chestManager = new ChestManager(this);

        getServer().getPluginManager().registerEvents(new DeathListener(this), this);
        getServer().getPluginManager().registerEvents(new ChestInteractListener(this), this);

        DCCommand dcCmd = new DCCommand(this);
        getCommand("dc").setExecutor(dcCmd);
        getCommand("dc").setTabCompleter(dcCmd);

        chestManager.startTasks();

        getLogger().info("DeathChest plugin enabled!");
    }

    @Override
    public void onDisable() {
        if (chestManager != null) {
            chestManager.saveAll();
            chestManager.removeAllHolograms();
        }
        getLogger().info("DeathChest plugin disabled!");
    }

    public static DeathChestPlugin getInstance() {
        return instance;
    }

    public ChestManager getChestManager() {
        return chestManager;
    }
}
