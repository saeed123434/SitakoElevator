package com.sitakoelevator.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.Objects;

/**
 * Represents one elevator floor pad at a specific block coordinate (world, x, y, z).
 * Floors sharing the same (world, x, z) column automatically form a vertical elevator shaft!
 */
public class ElevatorFloor {

    private final String id;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;
    private String name;
    private String description;
    private String iconMaterial;

    public ElevatorFloor(String worldName, int x, int y, int z, String name, String description, String iconMaterial) {
        this.worldName = Objects.requireNonNull(worldName, "worldName");
        this.x = x;
        this.y = y;
        this.z = z;
        this.id = makeBlockKey(worldName, x, y, z);
        this.name = (name == null || name.isBlank()) ? ("Floor " + y) : name.trim();
        this.description = description == null ? "" : description.trim();
        this.iconMaterial = (iconMaterial == null || iconMaterial.isBlank()) ? "EMERALD_BLOCK" : iconMaterial.trim().toUpperCase();
    }

    public static String makeBlockKey(String world, int x, int y, int z) {
        return world + ":" + x + ":" + y + ":" + z;
    }

    public static String makeShaftKey(String world, int x, int z) {
        return world + ":" + x + ":" + z;
    }

    public String getId() {
        return id;
    }

    public String getShaftKey() {
        return makeShaftKey(worldName, x, z);
    }

    public String getWorldName() {
        return worldName;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.isBlank()) {
            this.name = name.trim();
        }
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public String getIconMaterial() {
        return iconMaterial;
    }

    public void setIconMaterial(String iconMaterial) {
        if (iconMaterial != null && !iconMaterial.isBlank()) {
            this.iconMaterial = iconMaterial.trim().toUpperCase();
        }
    }

    public Material resolveIconMaterial() {
        Material m = Material.matchMaterial(iconMaterial);
        if (m == null || !m.isItem() || m.isAir()) {
            return Material.EMERALD_BLOCK;
        }
        return m;
    }

    /**
     * Returns the exact standing location centered on top of this elevator pad.
     */
    public Location toStandingLocation(float yaw, float pitch) {
        World w = Bukkit.getWorld(worldName);
        if (w == null) return null;
        return new Location(w, x + 0.5, y + 1.0, z + 0.5, yaw, pitch);
    }

    public Location toBlockCenter() {
        World w = Bukkit.getWorld(worldName);
        if (w == null) return null;
        return new Location(w, x + 0.5, y + 1.0, z + 0.5);
    }
}
