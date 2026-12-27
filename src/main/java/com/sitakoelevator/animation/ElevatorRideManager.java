package com.sitakoelevator.animation;

import com.sitakoelevator.SitakoElevatorPlugin;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs silky-smooth tick-by-tick vertical glide animations going UP and DOWN,
 * complete with 3D emerald/gold particle helices, musical ascending/descending chimes,
 * live progress ActionBar, and 100% safe state restoration (never leaks fly or fall damage!).
 */
public class ElevatorRideManager {

    private final SitakoElevatorPlugin plugin;
    private final Map<UUID, ActiveRide> activeRides = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public ElevatorRideManager(SitakoElevatorPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isRiding(UUID uuid) {
        return activeRides.containsKey(uuid);
    }

    public boolean isOnCooldown(UUID uuid) {
        long cdMs = plugin.getConfig().getLong("animation.cooldown-ms", 700L);
        Long last = cooldowns.get(uuid);
        return last != null && (System.currentTimeMillis() - last) < cdMs;
    }

    /**
     * Smooth ease-in-out cubic curve (0.0 -> 1.0) so the elevator accelerates gently and slows cleanly at the floor!
     */
    public static double easeInOutCubic(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        return clamped < 0.5
                ? 4.0 * clamped * clamped * clamped
                : 1.0 - Math.pow(-2.0 * clamped + 2.0, 3.0) / 2.0;
    }

    public static int computeRideTicks(double distanceBlocks, double blocksPerTick, int minTicks, int maxTicks) {
        double safeSpeed = Math.max(0.15, blocksPerTick);
        int raw = (int) Math.round(Math.abs(distanceBlocks) / safeSpeed);
        return Math.max(minTicks, Math.min(maxTicks, raw));
    }

    public boolean startRide(Player player, ElevatorFloor from, ElevatorFloor target) {
        UUID uuid = player.getUniqueId();
        if (isRiding(uuid) || isOnCooldown(uuid)) {
            return false;
        }
        if (from.getId().equals(target.getId())) {
            player.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>You are already on this floor!</yellow>"));
            return false;
        }

        World world = player.getWorld();
        if (!world.getName().equals(target.getWorldName())) {
            return false;
        }

        double startY = player.getLocation().getY();
        double endY = target.getY() + 1.02;
        double centerX = target.getX() + 0.5;
        double centerZ = target.getZ() + 0.5;
        boolean goingUp = endY > startY;

        double speed = plugin.getConfig().getDouble("animation.blocks-per-tick", 0.75);
        int minTicks = plugin.getConfig().getInt("animation.min-ticks", 12);
        int maxTicks = plugin.getConfig().getInt("animation.max-ticks", 45);
        int totalTicks = computeRideTicks(endY - startY, speed, minTicks, maxTicks);

        boolean particlesEnabled = plugin.getConfig().getBoolean("animation.particles", true);
        boolean soundsEnabled = plugin.getConfig().getBoolean("animation.sounds", true);
        boolean showTitle = plugin.getConfig().getBoolean("animation.arrival-title", true);

        int fromNum = plugin.getElevatorManager().getFloorNumber(from);
        int targetNum = plugin.getElevatorManager().getFloorNumber(target);

        boolean prevAllowFlight = player.getAllowFlight();
        boolean prevFlying = player.isFlying();
        boolean prevGravity = player.hasGravity();

        // Smooth zero-gravity / no-fall-damage state while gliding through floors
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setGravity(false);
        player.setFallDistance(0f);
        player.setVelocity(new Vector(0, 0, 0));

        if (soundsEnabled) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.55f, goingUp ? 1.35f : 0.85f);
        }

        ActiveRide ride = new ActiveRide(player, prevAllowFlight, prevFlying, prevGravity, target);
        activeRides.put(uuid, ride);
        cooldowns.put(uuid, System.currentTimeMillis());

        BukkitTask task = new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    finishRide(uuid, false);
                    cancel();
                    return;
                }

                tick++;
                double progress = (double) tick / (double) totalTicks;
                double eased = easeInOutCubic(progress);
                double currentY = startY + (endY - startY) * eased;

                // Keep player's current yaw & pitch so they can look around freely during the ride!
                Location cur = player.getLocation();
                Location next = new Location(world, centerX, currentY, centerZ, cur.getYaw(), cur.getPitch());
                player.setFallDistance(0f);
                player.setVelocity(new Vector(0, 0, 0));
                player.teleport(next);

                // Live animated ActionBar progress bar
                player.sendActionBar(TextUtil.mm(buildProgressBar(goingUp, fromNum, targetNum, target.getName(), progress)));

                // 3D double-helix emerald & gold particle animation
                if (particlesEnabled) {
                    spawnRideHelix(world, centerX, currentY, centerZ, tick, goingUp);
                }

                // Musical ascending / descending chime notes every 3 ticks
                if (soundsEnabled && tick % 3 == 0 && tick < totalTicks) {
                    float pitch = goingUp
                            ? (float) (0.75 + progress * 1.15)
                            : (float) (1.85 - progress * 1.10);
                    player.playSound(next, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, Math.max(0.5f, Math.min(2.0f, pitch)));
                }

                if (tick >= totalTicks) {
                    // Snap cleanly onto the target floor pad
                    Location landing = new Location(world, centerX, target.getY() + 1.0, centerZ, cur.getYaw(), cur.getPitch());
                    player.teleport(landing);
                    finishRide(uuid, true);

                    if (particlesEnabled) {
                        spawnArrivalBurst(world, centerX, target.getY() + 1.15, centerZ);
                    }
                    if (soundsEnabled) {
                        player.playSound(landing, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.35f);
                        player.playSound(landing, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.25f);
                    }
                    if (showTitle) {
                        String arrow = goingUp ? "<green>▲</green>" : "<gold>▼</gold>";
                        String sub = target.getDescription().isEmpty()
                                ? "<gray>Floor " + targetNum + "</gray>"
                                : "<gray>" + TextUtil.escape(target.getDescription().split("\\|")[0].trim()) + "</gray>";
                        player.showTitle(Title.title(
                                TextUtil.mm(arrow + " <gradient:#00FF5A:#FFD700><bold>" + TextUtil.escape(target.getName()) + "</bold></gradient> " + arrow),
                                TextUtil.mm(sub),
                                Title.Times.times(Duration.ofMillis(120), Duration.ofMillis(1100), Duration.ofMillis(300))
                        ));
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);

        ride.setTask(task);
        return true;
    }

    public void finishRide(UUID uuid, boolean landedSafely) {
        ActiveRide ride = activeRides.remove(uuid);
        if (ride == null) return;
        if (ride.task != null && !ride.task.isCancelled()) {
            ride.task.cancel();
        }
        Player p = ride.player;
        if (p != null && p.isOnline()) {
            p.setGravity(ride.prevGravity);
            p.setFlying(ride.prevFlying && ride.prevAllowFlight);
            p.setAllowFlight(ride.prevAllowFlight);
            p.setFallDistance(0f);
            p.setVelocity(new Vector(0, 0, 0));
            if (!landedSafely) {
                Location safe = ride.target.toStandingLocation(p.getLocation().getYaw(), p.getLocation().getPitch());
                if (safe != null) p.teleport(safe);
            }
        }
        cooldowns.put(uuid, System.currentTimeMillis());
    }

    public void cancelAllRides() {
        for (UUID uuid : activeRides.keySet().toArray(new UUID[0])) {
            finishRide(uuid, false);
        }
    }

    private static String buildProgressBar(boolean goingUp, int fromNum, int targetNum, String targetName, double progress) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, progress)) * 10);
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            bar.append(i < filled ? "<#00FF5A>█" : "<dark_gray>░");
        }
        String dir = goingUp ? "<#00FF5A><bold>▲ UP</bold></#00FF5A>" : "<#FFD700><bold>▼ DOWN</bold></#FFD700>";
        return dir + " <gray>Floor " + fromNum + " → " + targetNum + "</gray> <dark_gray>[</dark_gray>" + bar
                + "<dark_gray>]</dark_gray> <white>" + TextUtil.escape(targetName) + "</white>";
    }

    private static void spawnRideHelix(World world, double cx, double y, double cz, int tick, boolean goingUp) {
        double angle = tick * 0.55;
        double radius = 0.72;
        Particle.DustOptions emerald = new Particle.DustOptions(Color.fromRGB(0, 255, 90), 1.15f);
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 215, 0), 1.15f);

        double x1 = cx + Math.cos(angle) * radius;
        double z1 = cz + Math.sin(angle) * radius;
        double x2 = cx + Math.cos(angle + Math.PI) * radius;
        double z2 = cz + Math.sin(angle + Math.PI) * radius;

        world.spawnParticle(Particle.REDSTONE, x1, y + 0.4, z1, 1, 0, 0, 0, 0, emerald);
        world.spawnParticle(Particle.REDSTONE, x2, y + 0.4, z2, 1, 0, 0, 0, 0, gold);
        world.spawnParticle(goingUp ? Particle.END_ROD : Particle.ENCHANTMENT_TABLE,
                cx, y + 0.15, cz, 2, 0.25, 0.1, 0.25, 0.02);
    }

    private static void spawnArrivalBurst(World world, double cx, double y, double cz) {
        Particle.DustOptions emerald = new Particle.DustOptions(Color.fromRGB(0, 255, 90), 1.25f);
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 215, 0), 1.25f);
        for (int i = 0; i < 16; i++) {
            double a = (Math.PI * 2.0 * i) / 16.0;
            double x = cx + Math.cos(a) * 0.85;
            double z = cz + Math.sin(a) * 0.85;
            world.spawnParticle(Particle.REDSTONE, x, y, z, 1, 0, 0, 0, 0, i % 2 == 0 ? emerald : gold);
        }
        world.spawnParticle(Particle.TOTEM, cx, y + 0.3, cz, 8, 0.35, 0.25, 0.35, 0.05);
    }

    private static final class ActiveRide {
        final Player player;
        final boolean prevAllowFlight;
        final boolean prevFlying;
        final boolean prevGravity;
        final ElevatorFloor target;
        BukkitTask task;

        ActiveRide(Player player, boolean prevAllowFlight, boolean prevFlying, boolean prevGravity, ElevatorFloor target) {
            this.player = player;
            this.prevAllowFlight = prevAllowFlight;
            this.prevFlying = prevFlying;
            this.prevGravity = prevGravity;
            this.target = target;
        }

        void setTask(BukkitTask task) {
            this.task = task;
        }
    }
}
