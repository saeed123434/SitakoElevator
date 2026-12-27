package com.sitakoelevator.gui;

import com.sitakoelevator.SitakoElevatorPlugin;
import com.sitakoelevator.model.ElevatorFloor;
import com.sitakoelevator.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds Sitako-styled Emerald & Gold GUIs for:
 * 1) Player Floor Selector GUI (newbie-friendly, shows custom names, multi-line descriptions, icons, & direction!)
 * 2) Admin Floor Editor GUI (rename, set description, pick icon, or delete floor)
 * 3) Admin Icon Picker GUI (28 curated icons + "Use Item in Hand")
 */
public class ElevatorGuiManager {

    private static final int[] FLOOR_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private static final Material[] CURATED_ICONS = {
            Material.EMERALD_BLOCK, Material.GOLD_BLOCK, Material.DIAMOND_BLOCK, Material.NETHERITE_BLOCK,
            Material.BEACON, Material.NETHER_STAR, Material.CHEST, Material.ENDER_CHEST,
            Material.DIAMOND_SWORD, Material.ENCHANTING_TABLE, Material.ANVIL, Material.CRAFTING_TABLE,
            Material.WHEAT, Material.DIAMOND_PICKAXE, Material.FISHING_ROD, Material.SPAWNER,
            Material.DRAGON_HEAD, Material.TOTEM_OF_UNDYING, Material.COMPASS, Material.SPYGLASS,
            Material.BOOKSHELF, Material.BREWING_STAND, Material.CAMPFIRE, Material.BELL,
            Material.LANTERN, Material.CHERRY_SAPLING, Material.EXPERIENCE_BOTTLE, Material.AMETHYST_CLUSTER
    };

    private final SitakoElevatorPlugin plugin;

    public ElevatorGuiManager(SitakoElevatorPlugin plugin) {
        this.plugin = plugin;
    }

    public void openFloorSelector(Player player, ElevatorFloor currentFloor, int page) {
        List<ElevatorFloor> allFloors = plugin.getElevatorManager().getShaftFloors(currentFloor);
        if (allFloors.isEmpty()) {
            player.sendMessage(TextUtil.mm(plugin.getPrefix() + "<red>No elevator floors found in this shaft.</red>"));
            return;
        }

        // Order top-to-bottom visually (highest floor at top, ground floor at bottom — like a real elevator!)
        List<ElevatorFloor> displayOrder = new ArrayList<>(allFloors);
        java.util.Collections.reverse(displayOrder);

        int perPage = FLOOR_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil((double) displayOrder.size() / perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        // Adaptive rows: 4 rows (36) if <= 7 floors, 5 rows (45) if <= 14, 6 rows (54) otherwise
        int rows = displayOrder.size() <= 7 ? 4 : (displayOrder.size() <= 14 ? 5 : 6);
        int size = rows * 9;

        SelectorHolder holder = new SelectorHolder(currentFloor, safePage, totalPages);
        Component title = TextUtil.mm("<gradient:#00FF5A:#FFD700><bold>✦ Sitako Elevator</bold></gradient> <dark_gray>»</dark_gray> <white>Select Floor</white>");
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);

        fillEmeraldGoldFrame(inv, rows);

        int currentNum = plugin.getElevatorManager().getFloorNumber(currentFloor);
        int start = safePage * perPage;
        int end = Math.min(displayOrder.size(), start + perPage);

        for (int i = start; i < end; i++) {
            ElevatorFloor floor = displayOrder.get(i);
            int slot = FLOOR_SLOTS[i - start];
            int floorNum = plugin.getElevatorManager().getFloorNumber(floor);
            boolean isCurrent = floor.getId().equals(currentFloor.getId());
            int diff = floorNum - currentNum;

            List<String> lore = new ArrayList<>();
            lore.add("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</dark_gray>");
            if (!floor.getDescription().isEmpty()) {
                for (String line : floor.getDescription().split("\\|")) {
                    lore.add("<gray>" + TextUtil.escape(line.trim()) + "</gray>");
                }
                lore.add("");
            }
            if (isCurrent) {
                lore.add("<#00FF5A><bold>★ YOU ARE HERE ★</bold></#00FF5A>");
                lore.add("<dark_gray>Floor " + floorNum + " of " + allFloors.size() + " (Y: " + floor.getY() + ")</dark_gray>");
            } else if (diff > 0) {
                lore.add("<#00FF5A>▲ " + diff + (diff == 1 ? " floor up" : " floors up") + "</#00FF5A>");
                lore.add("<yellow>» Click to ride UP smoothly!</yellow>");
            } else {
                int abs = Math.abs(diff);
                lore.add("<#FFD700>▼ " + abs + (abs == 1 ? " floor down" : " floors down") + "</#FFD700>");
                lore.add("<yellow>» Click to ride DOWN smoothly!</yellow>");
            }

            String displayTitle = (isCurrent
                    ? "<#00FF5A><bold>★ Floor " + floorNum + ": "
                    : "<gradient:#00FF5A:#FFD700><bold>✦ Floor " + floorNum + ": ")
                    + TextUtil.escape(floor.getName()) + "</bold>" + (isCurrent ? "</#00FF5A>" : "</gradient>");

            ItemStack item = makeItem(floor.resolveIconMaterial(), displayTitle, lore, isCurrent);
            inv.setItem(slot, item);
            holder.slotToFloor.put(slot, floor);
        }

        // Bottom control bar
        int bottomRow = (rows - 1) * 9;
        ElevatorFloor nextUp = plugin.getElevatorManager().getNextFloorUp(currentFloor);
        ElevatorFloor nextDown = plugin.getElevatorManager().getNextFloorDown(currentFloor);

        if (nextUp != null) {
            int upSlot = bottomRow + 3;
            inv.setItem(upSlot, makeItem(Material.LIME_DYE,
                    "<#00FF5A><bold>▲ Go Up One Floor</bold></#00FF5A>",
                    List.of("<gray>Next: <white>" + TextUtil.escape(nextUp.getName()) + "</white></gray>",
                            "<dark_gray>Tip: You can also press SPACE!</dark_gray>"), false));
            holder.upSlot = upSlot;
            holder.nextUpFloor = nextUp;
        }

        inv.setItem(bottomRow + 4, makeItem(Material.COMPASS,
                "<#FFD700><bold>✦ Floor " + currentNum + " / " + allFloors.size() + " ✦</bold></#FFD700>",
                List.of(
                        "<white>" + TextUtil.escape(currentFloor.getName()) + "</white>",
                        "",
                        "<green>• Space</green> <gray>= Go Up</gray>",
                        "<gold>• Shift</gold> <gray>= Go Down</gray>",
                        "<aqua>• Click Floor</aqua> <gray>= Direct Ride</gray>"
                ), true));

        if (nextDown != null) {
            int downSlot = bottomRow + 5;
            inv.setItem(downSlot, makeItem(Material.ORANGE_DYE,
                    "<#FFD700><bold>▼ Go Down One Floor</bold></#FFD700>",
                    List.of("<gray>Next: <white>" + TextUtil.escape(nextDown.getName()) + "</white></gray>",
                            "<dark_gray>Tip: You can also press SHIFT!</dark_gray>"), false));
            holder.downSlot = downSlot;
            holder.nextDownFloor = nextDown;
        }

        if (totalPages > 1) {
            if (safePage > 0) {
                holder.prevPageSlot = bottomRow + 1;
                inv.setItem(holder.prevPageSlot, makeItem(Material.ARROW, "<yellow>◀ Previous Page</yellow>", List.of(), false));
            }
            if (safePage < totalPages - 1) {
                holder.nextPageSlot = bottomRow + 7;
                inv.setItem(holder.nextPageSlot, makeItem(Material.ARROW, "<yellow>Next Page ▶</yellow>", List.of(), false));
            }
        }

        if (player.hasPermission("sitakoelevator.admin")) {
            holder.adminEditSlot = bottomRow + 8;
            inv.setItem(holder.adminEditSlot, makeItem(Material.WRITABLE_BOOK,
                    "<#FFD700><bold>⚙ Edit This Floor (Admin)</bold></#FFD700>",
                    List.of("<gray>Change name, description, icon, or delete.</gray>"), false));
        }

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.25f);
        player.openInventory(inv);
    }

    public void openAdminEditor(Player player, ElevatorFloor floor) {
        EditorHolder holder = new EditorHolder(floor);
        Component title = TextUtil.mm("<gradient:#FFD700:#00FF5A><bold>⚙ Edit Floor:</bold></gradient> <white>" + TextUtil.escape(floor.getName()) + "</white>");
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inv);

        fillEmeraldGoldFrame(inv, 3);

        inv.setItem(10, makeItem(Material.NAME_TAG,
                "<#00FF5A><bold>✏ Rename Floor</bold></#00FF5A>",
                List.of("<gray>Current: <white>" + TextUtil.escape(floor.getName()) + "</white></gray>",
                        "", "<yellow>Click & type the new name in chat!</yellow>"), false));

        inv.setItem(12, makeItem(Material.BOOK,
                "<#FFD700><bold>📝 Set Description</bold></#FFD700>",
                List.of("<gray>Current: <white>" + TextUtil.escape(floor.getDescription()) + "</white></gray>",
                        "<dark_gray>Use | for multiple lines</dark_gray>",
                        "", "<yellow>Click & type description in chat!</yellow>"), false));

        inv.setItem(14, makeItem(floor.resolveIconMaterial(),
                "<aqua><bold>🎨 Change Floor Icon</bold></aqua>",
                List.of("<gray>Current: <white>" + floor.getIconMaterial() + "</white></gray>",
                        "", "<yellow>Click to open Icon Picker!</yellow>"), true));

        inv.setItem(16, makeItem(Material.BARRIER,
                "<red><bold>✖ Delete This Floor</bold></red>",
                List.of("<gray>Removes this elevator pad from the shaft.</gray>",
                        "<red>Click to delete immediately.</red>"), false));

        inv.setItem(22, makeItem(Material.ARROW,
                "<gray>◀ Back to Floor Selector</gray>", List.of(), false));

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
        player.openInventory(inv);
    }

    public void openIconPicker(Player player, ElevatorFloor floor) {
        IconPickerHolder holder = new IconPickerHolder(floor);
        Component title = TextUtil.mm("<gradient:#00FF5A:#FFD700><bold>🎨 Pick Floor Icon</bold></gradient>");
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        fillEmeraldGoldFrame(inv, 6);

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
        for (int i = 0; i < Math.min(CURATED_ICONS.length, slots.length); i++) {
            Material mat = CURATED_ICONS[i];
            boolean selected = mat.name().equalsIgnoreCase(floor.getIconMaterial());
            inv.setItem(slots[i], makeItem(mat,
                    (selected ? "<#00FF5A><bold>★ " : "<white>") + mat.name() + (selected ? "</bold></#00FF5A>" : "</white>"),
                    List.of(selected ? "<green>Currently selected</green>" : "<yellow>Click to set as icon</yellow>"),
                    selected));
            holder.slotToMaterial.put(slots[i], mat);
        }

        inv.setItem(48, makeItem(Material.ITEM_FRAME,
                "<#FFD700><bold>✋ Use Item in My Hand</bold></#FFD700>",
                List.of("<gray>Sets this floor's icon to whatever</gray>", "<gray>item you are holding right now!</gray>"), false));

        inv.setItem(50, makeItem(Material.ARROW, "<gray>◀ Back to Floor Editor</gray>", List.of(), false));

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.25f);
        player.openInventory(inv);
    }

    private static void fillEmeraldGoldFrame(Inventory inv, int rows) {
        int size = rows * 9;
        ItemStack dark = makeFiller(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack green = makeFiller(Material.LIME_STAINED_GLASS_PANE);
        ItemStack gold = makeFiller(Material.YELLOW_STAINED_GLASS_PANE);

        for (int i = 0; i < size; i++) {
            int r = i / 9;
            int c = i % 9;
            if (r == 0 || r == rows - 1 || c == 0 || c == 8) {
                boolean isCorner = (r == 0 || r == rows - 1) && (c == 0 || c == 8);
                boolean isAccent = (r == 0 || r == rows - 1) && (c == 1 || c == 7);
                inv.setItem(i, isCorner ? gold : (isAccent ? green : dark));
            }
        }
    }

    private static ItemStack makeFiller(Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(" "));
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack makeItem(Material mat, String nameMm, List<String> loreMm, boolean glow) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.mm(nameMm));
        if (loreMm != null && !loreMm.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreMm.size());
            for (String line : loreMm) {
                lore.add(line.isEmpty() ? Component.empty() : TextUtil.mm(line));
            }
            meta.lore(lore);
        }
        if (glow) {
            meta.addEnchant(Enchantment.LUCK, 1, true);
        }
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_POTION_EFFECTS);
        item.setItemMeta(meta);
        return item;
    }

    // -------------------------------------------------------------------------
    // Typed InventoryHolders (100% Immune to Title Spoofing!)
    // -------------------------------------------------------------------------

    public static final class SelectorHolder implements InventoryHolder {
        private Inventory inventory;
        public final ElevatorFloor currentFloor;
        public final int page;
        public final int totalPages;
        public final Map<Integer, ElevatorFloor> slotToFloor = new HashMap<>();
        public int upSlot = -1;
        public int downSlot = -1;
        public int prevPageSlot = -1;
        public int nextPageSlot = -1;
        public int adminEditSlot = -1;
        public ElevatorFloor nextUpFloor;
        public ElevatorFloor nextDownFloor;

        public SelectorHolder(ElevatorFloor currentFloor, int page, int totalPages) {
            this.currentFloor = currentFloor;
            this.page = page;
            this.totalPages = totalPages;
        }

        public void setInventory(Inventory inv) { this.inventory = inv; }
        @Override public Inventory getInventory() { return inventory; }
    }

    public static final class EditorHolder implements InventoryHolder {
        private Inventory inventory;
        public final ElevatorFloor floor;

        public EditorHolder(ElevatorFloor floor) { this.floor = floor; }
        public void setInventory(Inventory inv) { this.inventory = inv; }
        @Override public Inventory getInventory() { return inventory; }
    }

    public static final class IconPickerHolder implements InventoryHolder {
        private Inventory inventory;
        public final ElevatorFloor floor;
        public final Map<Integer, Material> slotToMaterial = new HashMap<>();

        public IconPickerHolder(ElevatorFloor floor) { this.floor = floor; }
        public void setInventory(Inventory inv) { this.inventory = inv; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
