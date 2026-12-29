package me.riftborn;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class RiftMenu implements Listener {
    private final RiftbornPlugin plugin;
    public RiftMenu(RiftbornPlugin plugin) { this.plugin = plugin; }

    private static final class Holder implements InventoryHolder {
        final String id;
        Inventory inv;
        Holder(String id) { this.id = id; }
        @Override public Inventory getInventory() { return inv; }
    }

    private ItemStack icon(Material mat, String name, NamedTextColor color, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        meta.lore(java.util.Arrays.stream(lore).map(s -> Component.text(s, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)).toList());
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
        return item;
    }

    private Inventory menu(String id, String title, int size) {
        Holder h = new Holder(id);
        h.inv = Bukkit.createInventory(h, size, Component.text(title, NamedTextColor.DARK_PURPLE));
        return h.inv;
    }

    private void frame(Inventory inv) {
        ItemStack pane = icon(Material.PURPLE_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_PURPLE);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9, col = i % 9;
            if (row == 0 || row == inv.getSize() / 9 - 1 || col == 0 || col == 8) inv.setItem(i, pane);
        }
    }

    public void openPlayer(Player p) {
        Inventory inv = menu("player", "✦ RIFTBORN  /  YOUR KIT", 45);
        frame(inv);
        Rift r = plugin.data().rift(p);
        inv.setItem(4, icon(Material.AMETHYST_SHARD, "✦ " + r.title.toUpperCase() + " RIFT ✦", r.color,
                "Your bound Rift", "Passive: " + r.passive));
        inv.setItem(10, icon(Material.ENDER_EYE, r.first.toUpperCase(), r.color,
                "Primary Rift ability", "Cooldown: " + r.firstCooldown + " seconds"));
        inv.setItem(12, icon(Material.END_CRYSTAL, r.second.toUpperCase(), r.color,
                "Secondary Rift ability", "Cooldown: " + r.secondCooldown + " seconds"));
        inv.setItem(14, icon(Material.NETHER_STAR, r.ultimate.toUpperCase(), r.color,
                "Rift ultimate", "Cooldown: " + r.ultimateCooldown + " seconds"));
        inv.setItem(16, icon(Material.NETHER_STAR, "MYTHIC RIFT", NamedTextColor.DARK_PURPLE,
                "Unlocked: " + plugin.data().mythic(p).replace('_', ' '), "Mythic powers are admin-granted only."));
        inv.setItem(18, icon(Material.NETHERITE_SWORD, "WEAPON ARCHIVE", NamedTextColor.GOLD,
                "Discover the four forged Riftborn weapons."));
        inv.setItem(20, icon(Material.KNOWLEDGE_BOOK, "FORGING RECIPES", NamedTextColor.AQUA,
                "View all Riftborn crafting recipes."));
        inv.setItem(22, icon(Material.ECHO_SHARD, "RIFT SHARDS", NamedTextColor.LIGHT_PURPLE,
                "Stored: " + plugin.data().shards(p), "Click to withdraw one shard."));
        inv.setItem(24, icon(Material.TRIPWIRE_HOOK, "COMMAND BINDS", NamedTextColor.YELLOW,
                "Configure supported action binds.", "Use /riftbind help."));
        inv.setItem(31, icon(Material.REDSTONE_TORCH, "ABILITY INPUTS: " +
                (plugin.data().keysEnabled(p) ? "ENABLED" : "DISABLED"), NamedTextColor.YELLOW,
                "Toggle Rift ability inputs."));
        inv.setItem(40, icon(Material.BARRIER, "CLOSE", NamedTextColor.RED, "Close this menu."));
        p.openInventory(inv);
    }

    public void openAdmin(Player p) {
        if (!p.hasPermission("riftborn.admin")) {
            p.sendMessage(Component.text("OP only.", NamedTextColor.RED)); return;
        }
        Inventory inv = menu("admin", "✦ RIFTBORN  /  FORGE CONTROL", 54);
        frame(inv);
        inv.setItem(4, icon(Material.NETHER_STAR, "ADMIN FORGE", NamedTextColor.LIGHT_PURPLE,
                "Grant weapons, crafted items and Mythic powers.", "Only operators can access this menu."));
        inv.setItem(10, adminWeapon("void_reaver", Material.NETHERITE_SWORD, "VOID REAVER",
                "Rift dash • void burst • aggressive engage"));
        inv.setItem(12, adminWeapon("bloodfang", Material.NETHERITE_SWORD, "BLOODFANG",
                "Blood lunge • lifesteal • chase pressure"));
        inv.setItem(14, adminWeapon("stormbreaker", Material.NETHERITE_AXE, "STORMBREAKER",
                "Lightning slam • launch • area control"));
        inv.setItem(16, adminWeapon("soul_harvester", Material.NETHERITE_HOE, "SOUL HARVESTER",
                "Soul reap • wither • sustain"));
        inv.setItem(28, icon(Material.NETHER_STAR, "RIFT UPGRADER", NamedTextColor.GOLD,
                "Give one custom Upgrader.", "Right-click to upgrade a normal Rift to Tier II."));
        inv.setItem(30, icon(Material.HEART_OF_THE_SEA, "RIFT REROLLER", NamedTextColor.AQUA,
                "Give one custom Reroller.", "Right-click to reroll a normal Rift.", "Never rolls a Mythic."));
        inv.setItem(32, icon(Material.END_CRYSTAL, "MYTHIC I  •  RIFT GOD", NamedTextColor.DARK_PURPLE,
                "Admin-only Mythic unlock.", "Click to grant RIFT GOD to yourself."));
        inv.setItem(34, icon(Material.DRAGON_EGG, "MYTHIC II  •  VOID APOCALYPSE", NamedTextColor.DARK_PURPLE,
                "Admin-only Mythic unlock.", "Click to grant VOID APOCALYPSE to yourself."));
        inv.setItem(38, icon(Material.END_PORTAL_FRAME, "OPEN RIFT TEAR", NamedTextColor.LIGHT_PURPLE,
                "Start the shared capture event here."));
        inv.setItem(40, icon(Material.BARRIER, "CLOSE RIFT TEAR", NamedTextColor.RED,
                "Stop the currently active tear."));
        inv.setItem(42, icon(Material.REPEATER, "RELOAD CONFIG", NamedTextColor.YELLOW,
                "Reload Riftborn configuration."));
        inv.setItem(49, icon(Material.BOOK, "PLAYER RECIPES", NamedTextColor.AQUA,
                "Open the full recipe guide."));
        p.openInventory(inv);
    }

    private ItemStack adminWeapon(String id, Material material, String title, String detail) {
        return icon(material, title, NamedTextColor.GOLD, detail, "Click to give yourself this weapon.",
                "Crafting it normally starts a 10-minute ritual.");
    }

    public void openRecipes(Player p) {
        Inventory inv = menu("recipes", "✦ RIFTBORN  /  FORGING CODEX", 54);
        frame(inv);
        inv.setItem(4, icon(Material.KNOWLEDGE_BOOK, "THE RIFT FORGE", NamedTextColor.LIGHT_PURPLE,
                "Six custom recipes. Four weapons require a 10-minute ritual.",
                "Crafting a weapon starts the ritual at your crafting location."));
        // Utility item recipes
        inv.setItem(10, icon(Material.HEART_OF_THE_SEA, "RIFT REROLLER", NamedTextColor.AQUA,
                "4 Echo Shards • 4 Netherite Ingots • 1 End Crystal",
                "Right-click to reroll a normal Rift. Mythics are excluded."));
        inv.setItem(12, ingredient(Material.ECHO_SHARD, "Echo Shard ×4"));
        inv.setItem(13, ingredient(Material.NETHERITE_INGOT, "Netherite Ingot ×4"));
        inv.setItem(14, ingredient(Material.END_CRYSTAL, "End Crystal ×1"));
        inv.setItem(19, icon(Material.NETHER_STAR, "RIFT UPGRADER", NamedTextColor.GOLD,
                "4 Netherite Blocks • 4 Echo Shards • 1 Nether Star",
                "Right-click to upgrade your normal Rift to Tier II."));
        inv.setItem(21, ingredient(Material.NETHERITE_BLOCK, "Netherite Block ×4"));
        inv.setItem(22, ingredient(Material.ECHO_SHARD, "Echo Shard ×4"));
        inv.setItem(23, ingredient(Material.NETHER_STAR, "Nether Star ×1"));
        // Weapon recipes
        inv.setItem(28, icon(Material.NETHERITE_SWORD, "VOID REAVER", NamedTextColor.DARK_PURPLE,
                "4 Ancient Debris • 2 Netherite Ingots • 1 Echo Shard",
                "1 End Crystal • 1 Respawn Anchor", "Crafting starts a 10-minute ritual."));
        inv.setItem(29, icon(Material.NETHERITE_SWORD, "BLOODFANG", NamedTextColor.DARK_RED,
                "2 Beacons • 2 Netherite Ingots • 2 Ancient Debris",
                "2 Hearts of the Sea • 1 Nether Star", "Crafting starts a 10-minute ritual."));
        inv.setItem(30, icon(Material.NETHERITE_AXE, "STORMBREAKER", NamedTextColor.YELLOW,
                "2 Lightning Rods • 1 Netherite Block • 2 End Crystals",
                "1 Echo Shard • 1 Ancient Debris", "Crafting starts a 10-minute ritual."));
        inv.setItem(31, icon(Material.NETHERITE_HOE, "SOUL HARVESTER", NamedTextColor.AQUA,
                "2 Wither Skeleton Skulls • 2 Ancient Debris",
                "2 Echo Shards • 1 Netherite Ingot • 1 Nether Star",
                "Crafting starts a 10-minute ritual."));
        inv.setItem(49, icon(Material.ARROW, "BACK", NamedTextColor.WHITE, "Return to your player menu."));
        p.openInventory(inv);
    }

    private ItemStack ingredient(Material material, String name) {
        return icon(material, name, NamedTextColor.WHITE, "Required crafting material.");
    }

    public void openWeapons(Player p) {
        Inventory inv = menu("weapons", "✦ RIFTBORN  /  WEAPON ARCHIVE", 27);
        frame(inv);
        inv.setItem(10, plugin.items().weapon("void_reaver"));
        inv.setItem(12, plugin.items().weapon("bloodfang"));
        inv.setItem(14, plugin.items().weapon("stormbreaker"));
        inv.setItem(16, plugin.items().weapon("soul_harvester"));
        inv.setItem(22, icon(Material.ARROW, "BACK", NamedTextColor.WHITE, "Return to player menu."));
        p.openInventory(inv);
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getInventory()) return;
        int slot = e.getRawSlot();
        switch (h.id) {
            case "player" -> {
                switch (slot) {
                    case 14 -> { p.closeInventory(); plugin.abilities().use(p, 3); }
                    case 16 -> { p.closeInventory(); plugin.abilities().useMythic(p); }
                    case 18 -> openWeapons(p);
                    case 20 -> openRecipes(p);
                    case 22 -> {
                        if (plugin.data().shards(p) > 0 && p.getInventory().firstEmpty() != -1) {
                            plugin.data().setShards(p, plugin.data().shards(p) - 1);
                            p.getInventory().addItem(plugin.items().shard());
                        } else p.sendMessage(Component.text("No shards available or inventory full.", NamedTextColor.RED));
                        p.closeInventory();
                    }
                    case 31 -> { plugin.data().toggleKeys(p); openPlayer(p); }
                    case 40 -> p.closeInventory();
                    default -> { }
                }
            }
            case "admin" -> {
                if (!p.hasPermission("riftborn.admin")) return;
                switch (slot) {
                    case 10 -> give(p, plugin.items().weapon("void_reaver"), "Void Reaver");
                    case 12 -> give(p, plugin.items().weapon("bloodfang"), "Bloodfang");
                    case 14 -> give(p, plugin.items().weapon("stormbreaker"), "Stormbreaker");
                    case 16 -> give(p, plugin.items().weapon("soul_harvester"), "Soul Harvester");
                    case 28 -> give(p, plugin.items().upgrader(), "Rift Upgrader");
                    case 30 -> give(p, plugin.items().core(), "Rift Reroller");
                    case 32 -> { plugin.data().setMythic(p, "RIFT_GOD"); p.sendMessage(Component.text("RIFT GOD unlocked.", NamedTextColor.DARK_PURPLE)); }
                    case 34 -> { plugin.data().setMythic(p, "VOID_APOCALYPSE"); p.sendMessage(Component.text("VOID APOCALYPSE unlocked.", NamedTextColor.DARK_PURPLE)); }
                    case 38 -> p.sendMessage(Component.text(plugin.tear().start(p.getLocation()) ? "Rift Tear opened." : "A tear is already open.", NamedTextColor.LIGHT_PURPLE));
                    case 40 -> { plugin.tear().stop(); p.sendMessage(Component.text("Rift Tear closed.", NamedTextColor.RED)); }
                    case 42 -> { plugin.reloadConfig(); p.sendMessage(Component.text("Riftborn config reloaded.", NamedTextColor.GREEN)); }
                    case 49 -> openRecipes(p);
                    default -> { }
                }
            }
            case "recipes" -> { if (slot == 49) openPlayer(p); }
            case "weapons" -> { if (slot == 22) openPlayer(p); }
            default -> { }
        }
    }

    private void give(Player p, ItemStack item, String name) {
        java.util.Map<Integer, ItemStack> leftovers = p.getInventory().addItem(item);
        leftovers.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
        p.sendMessage(Component.text(name + " granted.", NamedTextColor.GOLD));
        p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
    }
}
