package com.sitakoelevator.manager;

import com.sitakoelevator.SitakoElevatorPlugin;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Manages all elevator pads, vertical shaft auto-linking, YAML persistence,
 * and optional floating TextDisplay floor labels.
 */
public class ElevatorManager {

    private final SitakoElevatorPlugin plugin;
    private final File storageFile;

    // blockKey -> ElevatorFloor
    private final Map<String, ElevatorFloor> floorsByBlock = new ConcurrentHashMap<>();
    // shaftKey -> sorted ascending-Y list of floors
    private final Map<String, List<ElevatorFloor>> shafts = new ConcurrentHashMap<>();
    // blockKey -> spawned TextDisplay UUID
    private final Map<String, UUID> hologramEntities = new ConcurrentHashMap<>();

    public ElevatorManager(SitakoElevatorPlugin plugin, File storageFile) {
        this.plugin = plugin;
        this.storageFile = storageFile;
    }

    public void load() {
        clearHolograms();
        floorsByBlock.clear();
        shafts.clear();

        if (!storageFile.exists()) {
            return;
        }
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(storageFile);
        ConfigurationSection sec = yml.getConfigurationSection("floors");
        if (sec == null) return;

        for (String key : sec.getKeys(false)) {
            ConfigurationSection f = sec.getConfigurationSection(key);
            if (f == null) continue;
            String world = f.getString("world");
            if (world == null || world.isBlank()) continue;
            int x = f.getInt("x");
            int y = f.getInt("y");
            int z = f.getInt("z");
            String name = f.getString("name", "Floor " + y);
            String desc = f.getString("description", "");
            String icon = f.getString("icon", "EMERALD_BLOCK");
            ElevatorFloor floor = new ElevatorFloor(world, x, y, z, name, desc, icon);
            registerInMemory(floor);
        }
        if (plugin != null) {
            spawnAllHolograms();
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        int idx = 0;
        for (ElevatorFloor f : floorsByBlock.values()) {
            String path = "floors.f" + (++idx);
            yml.set(path + ".world", f.getWorldName());
            yml.set(path + ".x", f.getX());
            yml.set(path + ".y", f.getY());
            yml.set(path + ".z", f.getZ());
            yml.set(path + ".name", f.getName());
            yml.set(path + ".description", f.getDescription());
            yml.set(path + ".icon", f.getIconMaterial());
        }
        try {
            if (storageFile.getParentFile() != null) {
                storageFile.getParentFile().mkdirs();
            }
            yml.save(storageFile);
        } catch (IOException e) {
            if (plugin != null) {
                plugin.getLogger().log(Level.SEVERE, "Failed saving elevators.yml", e);
            }
        }
    }

    public ElevatorFloor addOrUpdateFloor(String world, int x, int y, int z, String name, String description, String iconMaterial) {
        ElevatorFloor floor = new ElevatorFloor(world, x, y, z, name, description, iconMaterial);
        registerInMemory(floor);
        save();
        if (plugin != null) {
            refreshHologram(floor);
        }
        return floor;
    }

    public boolean removeFloor(String world, int x, int y, int z) {
        String key = ElevatorFloor.makeBlockKey(world, x, y, z);
        ElevatorFloor removed = floorsByBlock.remove(key);
        if (removed == null) return false;

        List<ElevatorFloor> shaft = shafts.get(removed.getShaftKey());
        if (shaft != null) {
            shaft.removeIf(f -> f.getId().equals(key));
            if (shaft.isEmpty()) {
                shafts.remove(removed.getShaftKey());
            }
        }
        removeHologram(key);
        save();
        if (plugin != null && shaft != null) {
            for (ElevatorFloor remaining : shaft) {
                refreshHologram(remaining);
            }
        }
        return true;
    }

    public ElevatorFloor getFloorAt(Block block) {
        if (block == null || block.getWorld() == null) return null;
        return getFloorAt(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public ElevatorFloor getFloorAt(String world, int x, int y, int z) {
        return floorsByBlock.get(ElevatorFloor.makeBlockKey(world, x, y, z));
    }

    /**
     * Checks the block directly under a player's feet (y - 1) OR the block they are inside (slab/carpet at y).
     */
    public ElevatorFloor getFloorUnder(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        String w = loc.getWorld().getName();
        int bx = loc.getBlockX();
        int by = loc.getBlockY();
        int bz = loc.getBlockZ();
        ElevatorFloor below = getFloorAt(w, bx, by - 1, bz);
        if (below != null) return below;
        return getFloorAt(w, bx, by, bz);
    }

    public List<ElevatorFloor> getShaftFloors(ElevatorFloor floor) {
        if (floor == null) return List.of();
        return getShaftFloors(floor.getWorldName(), floor.getX(), floor.getZ());
    }

    public List<ElevatorFloor> getShaftFloors(String world, int x, int z) {
        List<ElevatorFloor> list = shafts.get(ElevatorFloor.makeShaftKey(world, x, z));
        return list == null ? List.of() : List.copyOf(list);
    }

    /**
     * Returns the 1-based floor number (1 = lowest floor in shaft).
     */
    public int getFloorNumber(ElevatorFloor floor) {
        List<ElevatorFloor> list = getShaftFloors(floor);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(floor.getId())) {
                return i + 1;
            }
        }
        return 1;
    }

    public ElevatorFloor getNextFloorUp(ElevatorFloor current) {
        List<ElevatorFloor> list = getShaftFloors(current);
        for (ElevatorFloor f : list) {
            if (f.getY() > current.getY()) return f;
        }
        return null;
    }

    public ElevatorFloor getNextFloorDown(ElevatorFloor current) {
        List<ElevatorFloor> list = getShaftFloors(current);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).getY() < current.getY()) return list.get(i);
        }
        return null;
    }

    public Collection<ElevatorFloor> getAllFloors() {
        return List.copyOf(floorsByBlock.values());
    }

    public int getShaftCount() {
        return shafts.size();
    }

    private void registerInMemory(ElevatorFloor floor) {
        floorsByBlock.put(floor.getId(), floor);
        List<ElevatorFloor> list = shafts.computeIfAbsent(floor.getShaftKey(), k -> new ArrayList<>());
        list.removeIf(f -> f.getId().equals(floor.getId()));
        list.add(floor);
        list.sort(Comparator.comparingInt(ElevatorFloor::getY));
    }

    // -------------------------------------------------------------------------
    // Floating 3D TextDisplay Labels (Paper 1.20.1 Native, Zero ArmorStand Lag)
    // -------------------------------------------------------------------------

    public void spawnAllHolograms() {
        clearHolograms();
        if (plugin == null || !plugin.getConfig().getBoolean("hints.holograms-enabled", true)) {
            return;
        }
        for (ElevatorFloor f : floorsByBlock.values()) {
            refreshHologram(f);
        }
    }

    public void refreshHologram(ElevatorFloor floor) {
        if (plugin == null) return;
        removeHologram(floor.getId());
        if (!plugin.getConfig().getBoolean("hints.holograms-enabled", true)) {
            return;
        }
        World w = Bukkit.getWorld(floor.getWorldName());
        if (w == null) return;

        double height = plugin.getConfig().getDouble("hints.hologram-height", 2.35);
        Location loc = new Location(w, floor.getX() + 0.5, floor.getY() + height, floor.getZ() + 0.5);
        if (!loc.getChunk().isLoaded()) return;

        int num = getFloorNumber(floor);
        int total = getShaftFloors(floor).size();
        String label = "<gradient:#00FF5A:#FFD700><bold>✦ Floor " + num + "/" + total + ": "
                + TextUtil.escape(floor.getName()) + " ✦</bold></gradient>"
                + "\n<gray>Right-Click: <aqua>Menu</aqua> <dark_gray>|</dark_gray> <green>Space ↑</green> <dark_gray>|</dark_gray> <gold>Shift ↓</gold></gray>";

        TextDisplay td = (TextDisplay) w.spawnEntity(loc, EntityType.TEXT_DISPLAY);
        td.text(TextUtil.mm(label));
        td.setBillboard(Display.Billboard.CENTER);
        td.setBackgroundColor(Color.fromARGB(135, 8, 14, 22));
        td.setShadowed(true);
        td.setPersistent(false);
        td.setViewRange(0.45f);
        td.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(),
                new Vector3f(0.88f, 0.88f, 0.88f),
                new AxisAngle4f()
        ));
        hologramEntities.put(floor.getId(), td.getUniqueId());
    }

    public void removeHologram(String blockKey) {
        UUID uuid = hologramEntities.remove(blockKey);
        if (uuid != null && Bukkit.getServer() != null) {
            Entity e = Bukkit.getEntity(uuid);
            if (e != null && !e.isDead()) {
                e.remove();
            }
        }
    }

    public void clearHolograms() {
        if (Bukkit.getServer() == null) {
            hologramEntities.clear();
            return;
        }
        for (UUID uuid : new ArrayList<>(hologramEntities.values())) {
            Entity e = Bukkit.getEntity(uuid);
            if (e != null && !e.isDead()) {
                e.remove();
            }
        }
        hologramEntities.clear();
    }

    public Map<String, List<ElevatorFloor>> getAllShaftsSnapshot() {
        Map<String, List<ElevatorFloor>> copy = new LinkedHashMap<>();
        shafts.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        return copy;
    }
}
