package com.sitakoelevator;

import com.sitakoelevator.animation.ElevatorRideManager;
import com.sitakoelevator.command.ElevatorCommand;
import com.sitakoelevator.gui.ElevatorGuiManager;
import com.sitakoelevator.listener.ElevatorListener;
import com.sitakoelevator.manager.ElevatorManager;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.List;

/**
 * SitakoElevator — Smooth animated multi-floor elevator system for Paper 1.20.1.
 */
public class SitakoElevatorPlugin extends JavaPlugin {

    private NamespacedKey wandKey;
    private ElevatorManager elevatorManager;
    private ElevatorRideManager rideManager;
    private ElevatorGuiManager guiManager;
    private ElevatorListener listener;
    private BukkitTask ambientTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.wandKey = new NamespacedKey(this, "elevator_wand");

        this.elevatorManager = new ElevatorManager(this, new File(getDataFolder(), "elevators.yml"));
        this.elevatorManager.load();

        this.rideManager = new ElevatorRideManager(this);
        this.guiManager = new ElevatorGuiManager(this);
        this.listener = new ElevatorListener(this);

        getServer().getPluginManager().registerEvents(listener, this);

        ElevatorCommand cmd = new ElevatorCommand(this);
        PluginCommand pc = getCommand("elevator");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }

        startAmbientHintTask();
        getLogger().info("SitakoElevator enabled! Loaded " + elevatorManager.getAllFloors().size()
                + " floor(s) across " + elevatorManager.getShaftCount() + " shaft(s).");
    }

    @Override
    public void onDisable() {
        if (ambientTask != null) {
            ambientTask.cancel();
            ambientTask = null;
        }
        if (rideManager != null) {
            rideManager.cancelAllRides();
        }
        if (elevatorManager != null) {
            elevatorManager.clearHolograms();
            elevatorManager.save();
        }
    }

    public void reloadPlugin() {
        reloadConfig();
        elevatorManager.load();
    }

    public String getPrefix() {
        return getConfig().getString("prefix",
                "<gradient:#00FF5A:#FFD700><bold>✦ SitakoElevator</bold></gradient> <dark_gray>»</dark_gray> ");
    }

    public NamespacedKey getWandKey() {
        return wandKey;
    }

    public ElevatorManager getElevatorManager() {
        return elevatorManager;
    }

    public ElevatorRideManager getRideManager() {
        return rideManager;
    }

    public ElevatorGuiManager getGuiManager() {
        return guiManager;
    }

    public ElevatorListener getListener() {
        return listener;
    }

    public ItemStack createAdminWand() {
        ItemStack wand = ElevatorGuiManager.makeItem(
                Material.BLAZE_ROD,
                "<gradient:#00FF5A:#FFD700><bold>✦ Sitako Elevator Wand ✦</bold></gradient>",
                List.of(
                        "<gray>The easiest way to build elevators!</gray>",
                        "",
                        "<#00FF5A>• Right-Click Block:</#00FF5A> <white>Create floor / Open Editor</white>",
                        "<#FFD700>• Shift + Right-Click:</#FFD700> <white>Remove floor</white>",
                        "<dark_gray>Stack pads on the same X, Z column to auto-link!</dark_gray>"
                ),
                true
        );
        ItemMeta meta = wand.getItemMeta();
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
        wand.setItemMeta(meta);
        return wand;
    }

    public boolean isAdminWand(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE);
    }

    private void startAmbientHintTask() {
        final double[] phase = {0.0};
        ambientTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            phase[0] += 0.45;
            boolean ringParticles = getConfig().getBoolean("hints.pad-ring-particles", true);
            boolean actionBar = getConfig().getBoolean("hints.actionbar-enabled", true);
            String abFormat = getConfig().getString("hints.actionbar-format",
                    "<gradient:#00FF5A:#FFD700><bold>✦ {floor_name}</bold></gradient> <dark_gray>|</dark_gray> <green>Space ↑</green> <dark_gray>·</dark_gray> <gold>Shift ↓</gold> <dark_gray>·</dark_gray> <aqua>Right-Click: Floors</aqua>");

            Particle.DustOptions emerald = new Particle.DustOptions(Color.fromRGB(0, 255, 90), 0.9f);
            Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 215, 0), 0.9f);

            for (Player p : Bukkit.getOnlinePlayers()) {
                if (rideManager.isRiding(p.getUniqueId())) continue;
                ElevatorFloor standing = elevatorManager.getFloorUnder(p.getLocation());
                if (standing != null) {
                    if (actionBar) {
                        int num = elevatorManager.getFloorNumber(standing);
                        String msg = abFormat
                                .replace("{floor_name}", TextUtil.escape(standing.getName()))
                                .replace("{floor_num}", String.valueOf(num));
                        p.sendActionBar(TextUtil.mm(msg));
                    }
                    if (ringParticles) {
                        World w = p.getWorld();
                        double cx = standing.getX() + 0.5;
                        double cy = standing.getY() + 1.06;
                        double cz = standing.getZ() + 0.5;
                        for (int i = 0; i < 4; i++) {
                            double a = phase[0] + (Math.PI * 0.5 * i);
                            w.spawnParticle(Particle.REDSTONE,
                                    cx + Math.cos(a) * 0.52, cy, cz + Math.sin(a) * 0.52,
                                    1, 0, 0, 0, 0, i % 2 == 0 ? emerald : gold);
                        }
                    }
                }
            }
        }, 20L, 10L);
    }
}
