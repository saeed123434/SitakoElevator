package com.sitakoelevator.command;

import com.sitakoelevator.SitakoElevatorPlugin;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Simple, super-friendly /elevator command with full tab-completion.
 */
public class ElevatorCommand implements CommandExecutor, TabCompleter {

    private final SitakoElevatorPlugin plugin;

    public ElevatorCommand(SitakoElevatorPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) {
                ElevatorFloor standing = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (standing != null && p.hasPermission("sitakoelevator.use")) {
                    plugin.getGuiManager().openFloorSelector(p, standing, 0);
                    return true;
                }
            }
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("gui")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Players only.");
                return true;
            }
            ElevatorFloor standing = plugin.getElevatorManager().getFloorUnder(p.getLocation());
            if (standing == null) {
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>Stand on an elevator pad to open the Floor Selector!</yellow>"));
                return true;
            }
            plugin.getGuiManager().openFloorSelector(p, standing, 0);
            return true;
        }

        if (!sender.hasPermission("sitakoelevator.admin")) {
            sender.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>You need permission <white>sitakoelevator.admin</white>.</red>"));
            return true;
        }

        if (sub.equals("reload")) {
            plugin.reloadPlugin();
            sender.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Reloaded config & "
                    + plugin.getElevatorManager().getAllFloors().size() + " elevator floor(s)!</#00FF5A>"));
            return true;
        }

        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }

        switch (sub) {
            case "wand" -> {
                p.getInventory().addItem(plugin.createAdminWand());
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Received the <gold><bold>Sitako Elevator Wand</bold></gold>! Right-click any block to create or edit a floor.</#00FF5A>"));
            }
            case "create" -> {
                Block block = p.getLocation().clone().subtract(0, 1, 0).getBlock();
                if (block.getType().isAir()) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on a solid block to turn it into an elevator floor!</red>"));
                    return true;
                }
                int nextNum = plugin.getElevatorManager().getShaftFloors(block.getWorld().getName(), block.getX(), block.getZ()).size() + 1;
                String name = args.length >= 2 ? joinArgs(args, 1) : ("Floor " + nextNum);
                String defDesc = plugin.getConfig().getString("defaults.description", "Click to ride smoothly to this floor!");
                String defIcon = plugin.getConfig().getString("defaults.icon", "EMERALD_BLOCK");

                ElevatorFloor created = plugin.getElevatorManager().addOrUpdateFloor(
                        block.getWorld().getName(), block.getX(), block.getY(), block.getZ(),
                        name, defDesc, defIcon);
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.35f);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Created elevator floor <white><bold>"
                        + TextUtil.escape(created.getName()) + "</bold></white> at (" + block.getX() + ", " + block.getY() + ", " + block.getZ() + ")!</#00FF5A>"));
                p.sendMessage(TextUtil.mm("<gray>Tip: Stand directly above/below on the same X, Z and run <green>/elevator create <name></green> to link floors automatically!</gray>"));
            }
            case "edit" -> {
                ElevatorFloor floor = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (floor == null) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on an elevator pad first (or right-click it with /elevator wand)!</red>"));
                    return true;
                }
                plugin.getGuiManager().openAdminEditor(p, floor);
            }
            case "setname" -> {
                if (args.length < 2) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>Usage: /elevator setname <floor name></yellow>"));
                    return true;
                }
                ElevatorFloor floor = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (floor == null) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on an elevator pad first!</red>"));
                    return true;
                }
                String name = joinArgs(args, 1);
                floor.setName(name);
                plugin.getElevatorManager().save();
                plugin.getElevatorManager().refreshHologram(floor);
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Floor name updated to <white>" + TextUtil.escape(name) + "</white>!</#00FF5A>"));
            }
            case "setdesc" -> {
                if (args.length < 2) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<yellow>Usage: /elevator setdesc <description> (use | for multiple lines)</yellow>"));
                    return true;
                }
                ElevatorFloor floor = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (floor == null) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on an elevator pad first!</red>"));
                    return true;
                }
                String desc = joinArgs(args, 1);
                floor.setDescription(desc);
                plugin.getElevatorManager().save();
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Floor description updated!</#00FF5A>"));
            }
            case "seticon" -> {
                ElevatorFloor floor = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (floor == null) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on an elevator pad first!</red>"));
                    return true;
                }
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType().isAir()) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Hold the icon item in your main hand!</red>"));
                    return true;
                }
                floor.setIconMaterial(hand.getType().name());
                plugin.getElevatorManager().save();
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<#00FF5A>Floor icon updated to <white>" + hand.getType().name() + "</white>!</#00FF5A>"));
            }
            case "remove" -> {
                ElevatorFloor floor = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (floor == null) {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Stand on an elevator pad first!</red>"));
                    return true;
                }
                plugin.getElevatorManager().removeFloor(floor.getWorldName(), floor.getX(), floor.getY(), floor.getZ());
                p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>Removed floor <white>" + TextUtil.escape(floor.getName()) + "</white>.</red>"));
            }
            case "list" -> {
                ElevatorFloor standing = plugin.getElevatorManager().getFloorUnder(p.getLocation());
                if (standing != null) {
                    List<ElevatorFloor> floors = plugin.getElevatorManager().getShaftFloors(standing);
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<gold>Floors in this shaft (" + floors.size() + "):</gold>"));
                    for (int i = 0; i < floors.size(); i++) {
                        ElevatorFloor f = floors.get(i);
                        p.sendMessage(TextUtil.mm("<gray>  " + (i + 1) + ". <white><bold>" + TextUtil.escape(f.getName())
                                + "</bold></white> <dark_gray>(Y=" + f.getY() + ")</dark_gray> — <gray>" + TextUtil.escape(f.getDescription()) + "</gray>"));
                    }
                } else {
                    p.sendMessage(TextUtil.mm(plugin.getPrefix() + "<gold>Total elevator floors: <white>"
                            + plugin.getElevatorManager().getAllFloors().size() + "</white> across <white>"
                            + plugin.getElevatorManager().getShaftCount() + "</white> shaft(s).</gold>"));
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.mm("<gradient:#00FF5A:#FFD700><bold>✦ SitakoElevator Commands ✦</bold></gradient>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator wand</green> <dark_gray>—</dark_gray> <gray>Get the 1-click Elevator Wand (easiest!)</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator create <name></green> <dark_gray>—</dark_gray> <gray>Turn the block under your feet into a floor</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator edit</green> <dark_gray>—</dark_gray> <gray>Open Admin GUI to edit name, description & icon</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator setname <name></green> <dark_gray>—</dark_gray> <gray>Rename the floor you stand on</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator setdesc <text></green> <dark_gray>—</dark_gray> <gray>Set description (use | for multiple lines)</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator seticon</green> <dark_gray>—</dark_gray> <gray>Set floor GUI icon to item in your hand</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator remove</green> <dark_gray>—</dark_gray> <gray>Remove the floor you stand on</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator list</green> <dark_gray>—</dark_gray> <gray>List all floors in this shaft</gray>"));
        sender.sendMessage(TextUtil.mm("<green>/elevator reload</green> <dark_gray>—</dark_gray> <gray>Reload config & elevators.yml</gray>"));
    }

    private static String joinArgs(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> subs = sender.hasPermission("sitakoelevator.admin")
                    ? List.of("wand", "create", "edit", "setname", "setdesc", "seticon", "remove", "list", "gui", "reload")
                    : List.of("gui");
            String pref = args[0].toLowerCase(Locale.ROOT);
            return subs.stream().filter(s -> s.startsWith(pref)).toList();
        }
        return List.of();
    }
}
