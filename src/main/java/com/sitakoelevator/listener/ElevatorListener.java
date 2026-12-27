package com.sitakoelevator.listener;

import com.sitakoelevator.SitakoElevatorPlugin;
import com.sitakoelevator.gui.ElevatorGuiManager;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles all newbie-friendly elevator interactions:
 * - Jump (Space) = Smooth ride UP
 * - Sneak (Shift) = Smooth ride DOWN
 * - Right-Click Pad = Open Floor Selector GUI
 * - Admin Wand = 1-click create/edit/remove floors
 * - GUI clicks & safe Paper AsyncChatEvent prompts for Floor Name / Description editing
 */
public class ElevatorListener implements Listener {

    private final SitakoElevatorPlugin plugin;
    private final Map<UUID, ChatEditPrompt> pendingChatEdits = new ConcurrentHashMap<>();

    public ElevatorListener(SitakoElevatorPlugin plugin) {
        this.plugin = plugin;
    }

    // -------------------------------------------------------------------------
    // Jump (UP) & Sneak (DOWN)
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent e) {
        if (!plugin.getConfig().getBoolean("defaults.allow-jump-sneak", true)) return;
        if (e.getTo() == null) return;
        double dy = e.getTo().getY() - e.getFrom().getY();
        if (dy < 0.14 || dy > 0.65) return; // Detect deliberate jump impulse cleanly

        Player p = e.getPlayer();
        if (p.isFlying() || !p.hasPermission("sitakoelevator.use")) return;
        if (plugin.getRideManager().isRiding(p.getUniqueId()) || plugin.getRideManager().isOnCooldown(p.getUniqueId())) return;

        ElevatorFloor current = plugin.getElevatorManager().getFloorUnder(e.getFrom());
        if (current == null) return;

        ElevatorFloor nextUp = plugin.getElevatorManager().getNextFloorUp(current);
        if (nextUp == null) {
            p.sendActionBar(TextUtil.mm("<gold>✦ You are already on the top floor! <gray>(Right-Click for Floor Menu)</gray>"));
            return;
        }
        plugin.getRideManager().startRide(p, current, nextUp);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        if (!plugin.getConfig().getBoolean("defaults.allow-jump-sneak", true)) return;

        Player p = e.getPlayer();
        if (p.isFlying() || !p.hasPermission("sitakoelevator.use")) return;
        if (plugin.getRideManager().isRiding(p.getUniqueId()) || plugin.getRideManager().isOnCooldown(p.getUniqueId())) return;

        ElevatorFloor current = plugin.getElevatorManager().getFloorUnder(p.getLocation());
        if (current == null) return;

        ElevatorFloor nextDown = plugin.getElevatorManager().getNextFloorDown(current);
        if (nextDown == null) {
            p.sendActionBar(TextUtil.mm("<gold>✦ You are already on the bottom floor! <gray>(Right-Click for Floor Menu)</gray>"));
            return;
        }
        plugin.getRideManager().startRide(p, current, nextDown);
    }

    // -------------------------------------------------------------------------
    // Right-Click Pad (Floor Selector GUI) & Admin Wand
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action action = e.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) return;

        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();

        // 1. Admin Elevator Wand
        if (plugin.isAdminWand(hand) && action == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
            e.setCancelled(true);
            if (!p.hasPermission("sitakoelevator.admin")) {
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>You need sitakoelevator.admin to use the Elevator Wand.</red>"));
                return;
            }
            Block b = e.getClickedBlock();
            ElevatorFloor existing = plugin.getElevatorManager().getFloorAt(b);

            if (p.isSneaking()) {
                if (existing != null) {
                    plugin.getElevatorManager().removeFloor(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
                    p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.6f, 1.2f);
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Removed elevator floor <white>"
                            + TextUtil.escape(existing.getName()) + "</white>.</red>"));
                } else {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>That block is not an elevator floor.</yellow>"));
                }
                return;
            }

            if (existing != null) {
                plugin.getGuiManager().openAdminEditor(p, existing);
            } else {
                int nextNum = plugin.getElevatorManager().getShaftFloors(b.getWorld().getName(), b.getX(), b.getZ()).size() + 1;
                String defDesc = plugin.getConfig().getString("defaults.description", "Click to ride smoothly to this floor!");
                String defIcon = plugin.getConfig().getString("defaults.icon", "EMERALD_BLOCK");
                ElevatorFloor created = plugin.getElevatorManager().addOrUpdateFloor(
                        b.getWorld().getName(), b.getX(), b.getY(), b.getZ(),
                        "Floor " + nextNum, defDesc, defIcon);
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Created <white>" + TextUtil.escape(created.getName())
                        + "</white> at Y=" + b.getY() + "! Opening editor...</#00FF5A>"));
                plugin.getGuiManager().openAdminEditor(p, created);
            }
            return;
        }

        // 2. Player right-clicking an elevator pad (or right-clicking air while standing on one with empty hand)
        if (!plugin.getConfig().getBoolean("defaults.right-click-opens-gui", true)) return;
        if (!p.hasPermission("sitakoelevator.use")) return;
        if (plugin.getRideManager().isRiding(p.getUniqueId())) return;

        ElevatorFloor pad = null;
        if (action == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
            pad = plugin.getElevatorManager().getFloorAt(e.getClickedBlock());
        }
        if (pad == null) {
            // Also open if player is standing on an elevator pad and right-clicks with empty hand!
            if (hand.getType().isAir()) {
                pad = plugin.getElevatorManager().getFloorUnder(p.getLocation());
            }
        }
        if (pad != null) {
            e.setCancelled(true);
            plugin.getGuiManager().openFloorSelector(p, pad, 0);
        }
    }

    // -------------------------------------------------------------------------
    // GUI Clicks (Floor Selector, Admin Editor, Icon Picker)
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        InventoryHolder topHolder = e.getView().getTopInventory().getHolder();
        if (!(topHolder instanceof ElevatorGuiManager.SelectorHolder)
                && !(topHolder instanceof ElevatorGuiManager.EditorHolder)
                && !(topHolder instanceof ElevatorGuiManager.IconPickerHolder)) {
            return;
        }
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;

        int slot = e.getRawSlot();

        if (topHolder instanceof ElevatorGuiManager.SelectorHolder h) {
            if (h.slotToFloor.containsKey(slot)) {
                ElevatorFloor target = h.slotToFloor.get(slot);
                p.closeInventory();
                plugin.getRideManager().startRide(p, h.currentFloor, target);
                return;
            }
            if (slot == h.upSlot && h.nextUpFloor != null) {
                p.closeInventory();
                plugin.getRideManager().startRide(p, h.currentFloor, h.nextUpFloor);
                return;
            }
            if (slot == h.downSlot && h.nextDownFloor != null) {
                p.closeInventory();
                plugin.getRideManager().startRide(p, h.currentFloor, h.nextDownFloor);
                return;
            }
            if (slot == h.prevPageSlot) {
                plugin.getGuiManager().openFloorSelector(p, h.currentFloor, h.page - 1);
                return;
            }
            if (slot == h.nextPageSlot) {
                plugin.getGuiManager().openFloorSelector(p, h.currentFloor, h.page + 1);
                return;
            }
            if (slot == h.adminEditSlot && p.hasPermission("sitakoelevator.admin")) {
                plugin.getGuiManager().openAdminEditor(p, h.currentFloor);
            }
            return;
        }

        if (topHolder instanceof ElevatorGuiManager.EditorHolder h) {
            if (!p.hasPermission("sitakoelevator.admin")) {
                p.closeInventory();
                return;
            }
            if (slot == 10) {
                // Rename via chat prompt
                pendingChatEdits.put(p.getUniqueId(), new ChatEditPrompt(h.floor, ChatEditType.NAME));
                p.closeInventory();
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Type the new <bold>Floor Name</bold> in chat (or type <red>cancel</red>):</#00FF5A>"));
            } else if (slot == 12) {
                // Description via chat prompt
                pendingChatEdits.put(p.getUniqueId(), new ChatEditPrompt(h.floor, ChatEditType.DESCRIPTION));
                p.closeInventory();
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#FFD700>Type the new <bold>Floor Description</bold> in chat (use <white>|</white> for new lines, or type <red>cancel</red>):</#FFD700>"));
            } else if (slot == 14) {
                plugin.getGuiManager().openIconPicker(p, h.floor);
            } else if (slot == 16) {
                plugin.getElevatorManager().removeFloor(h.floor.getWorldName(), h.floor.getX(), h.floor.getY(), h.floor.getZ());
                p.closeInventory();
                p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.7f, 1.15f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Deleted floor <white>" + TextUtil.escape(h.floor.getName()) + "</white>.</red>"));
            } else if (slot == 22) {
                plugin.getGuiManager().openFloorSelector(p, h.floor, 0);
            }
            return;
        }

        if (topHolder instanceof ElevatorGuiManager.IconPickerHolder h) {
            if (!p.hasPermission("sitakoelevator.admin")) {
                p.closeInventory();
                return;
            }
            if (h.slotToMaterial.containsKey(slot)) {
                Material mat = h.slotToMaterial.get(slot);
                h.floor.setIconMaterial(mat.name());
                plugin.getElevatorManager().save();
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.35f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Updated floor icon to <white>" + mat.name() + "</white>!</#00FF5A>"));
                plugin.getGuiManager().openAdminEditor(p, h.floor);
            } else if (slot == 48) {
                ItemStack inHand = p.getInventory().getItemInMainHand();
                if (inHand.getType().isAir() || plugin.isAdminWand(inHand)) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Hold any block or item in your main hand first!</red>"));
                    return;
                }
                h.floor.setIconMaterial(inHand.getType().name());
                plugin.getElevatorManager().save();
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.35f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Set floor icon to <white>" + inHand.getType().name() + "</white>!</#00FF5A>"));
                plugin.getGuiManager().openAdminEditor(p, h.floor);
            } else if (slot == 50) {
                plugin.getGuiManager().openAdminEditor(p, h.floor);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Safe Paper AsyncChatEvent for Admin Floor Name / Description Prompts
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAsyncChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        ChatEditPrompt prompt = pendingChatEdits.remove(p.getUniqueId());
        if (prompt == null) return;

        e.setCancelled(true);
        String text = TextUtil.plain(e.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (text.equalsIgnoreCase("cancel") || text.isEmpty()) {
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>Edit cancelled.</yellow>"));
                plugin.getGuiManager().openAdminEditor(p, prompt.floor);
                return;
            }
            if (prompt.type == ChatEditType.NAME) {
                prompt.floor.setName(text);
                plugin.getElevatorManager().save();
                plugin.getElevatorManager().refreshHologram(prompt.floor);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Renamed floor to <white>" + TextUtil.escape(text) + "</white>!</#00FF5A>"));
            } else {
                prompt.floor.setDescription(text);
                plugin.getElevatorManager().save();
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Updated floor description!</#00FF5A>"));
            }
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
            plugin.getGuiManager().openAdminEditor(p, prompt.floor);
        });
    }

    // -------------------------------------------------------------------------
    // Block Protection & Ride Safety Cleanup
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        ElevatorFloor floor = plugin.getElevatorManager().getFloorAt(e.getBlock());
        if (floor == null) return;
        Player p = e.getPlayer();
        if (!p.hasPermission("sitakoelevator.admin")) {
            e.setCancelled(true);
            p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>You cannot break a server elevator pad!</red>"));
            return;
        }
        plugin.getElevatorManager().removeFloor(floor.getWorldName(), floor.getX(), floor.getY(), floor.getZ());
        p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>Removed elevator floor <white>"
                + TextUtil.escape(floor.getName()) + "</white>.</yellow>"));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageDuringRide(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && plugin.getRideManager().isRiding(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pendingChatEdits.remove(e.getPlayer().getUniqueId());
        plugin.getRideManager().finishRide(e.getPlayer().getUniqueId(), false);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        pendingChatEdits.remove(e.getEntity().getUniqueId());
        plugin.getRideManager().finishRide(e.getEntity().getUniqueId(), false);
    }

    private enum ChatEditType { NAME, DESCRIPTION }
    private record ChatEditPrompt(ElevatorFloor floor, ChatEditType type) {}
}
