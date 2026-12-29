package me.riftborn;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class RiftCommand implements TabExecutor {
    private static final List<String> PLAYER = List.of("info", "list", "ult", "mythic", "weapons", "recipes", "withdraw", "keys", "help");
    private static final List<String> ADMIN = List.of("set", "shards", "tier", "reroll", "reset", "give", "tear", "reload");

    private final RiftbornPlugin plugin;

    public RiftCommand(RiftbornPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p) plugin.menus().openPlayer(p);
            else say(s, "Players only.");
            return true;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub)) {
            if (!s.hasPermission("riftborn.admin")) say(s, "No permission.");
            else admin(s, sub, a);
            return true;
        }
        if (sub.equals("list")) {
            for (Rift r : Rift.values())
                s.sendMessage(Component.text(r.title + ": " + r.first + " / " + r.second + " / " + r.ultimate
                        + " (" + r.passive + ")", r.color));
            return true;
        }
        if (sub.equals("help") || !PLAYER.contains(sub)) {
            say(s, "/rift opens the player menu. Other commands: info | list | ult | mythic | weapons | recipes | withdraw | keys");
            if (s.hasPermission("riftborn.admin")) {
                say(s, "/rift set|shards|tier <player> <value>, /rift reroll|reset <player>");
                say(s, "/rift give <player> <shard|core|upgrader> [amount]");
                say(s, "/rift tear [here|stop|<x> <z>], /rift reload");
            }
            return true;
        }
        if (!(s instanceof Player p)) {
            say(s, "Only players can use that.");
            return true;
        }
        PlayerData data = plugin.data();
        switch (sub) {
            case "ult" -> plugin.abilities().use(p, 3);
            case "mythic" -> plugin.abilities().useMythic(p);
            case "weapons" -> plugin.menus().openWeapons(p);
            case "recipes" -> plugin.menus().openRecipes(p);
            case "keys" -> {
                data.toggleKeys(p);
                say(p, "Ability key " + (data.keysEnabled(p) ? "ON" : "OFF (Off Hand activates abilities again)"));
            }
            case "withdraw" -> {
                if (data.shards(p) < 1) say(p, "You have no shards.");
                else if (p.getInventory().firstEmpty() == -1) say(p, "Your inventory is full.");
                else {
                    data.setShards(p, data.shards(p) - 1);
                    p.getInventory().addItem(plugin.items().shard());
                    say(p, "Withdrew a shard.");
                }
            }
            default -> {
                Rift r = data.rift(p);
                p.sendMessage(Component.text(r.title + " Rift | Tier " + data.tier(p)
                        + " | Shards: " + data.shards(p), r.color));
                say(p, "Off Hand: " + r.first + " (1 shard) | Sneak + Off Hand: " + r.second + " (3 shards)");
                say(p, "Ultimate: " + r.ultimate + " (" + plugin.getConfig().getInt("ultimate-shards")
                        + " shards) - land a critical melee hit while crouching, or use /rift ult");
                say(p, "Passive: " + r.passive);
            }
        }
        return true;
    }

    private void admin(CommandSender s, String sub, String[] a) {
        if (sub.equals("reload")) {
            plugin.reloadConfig();
            say(s, "Config reloaded.");
            return;
        }
        if (sub.equals("tear")) {
            tear(s, a);
            return;
        }
        Player t = a.length >= 2 ? Bukkit.getPlayerExact(a[1]) : null;
        boolean needsValue = !sub.equals("reroll") && !sub.equals("reset");
        if (t == null || (needsValue && a.length < 3)) {
            say(s, "Usage: /rift " + sub + " <online player>" + (needsValue ? " <value>" : ""));
            return;
        }
        PlayerData data = plugin.data();
        try {
            switch (sub) {
                case "set" -> data.setRift(t, Rift.valueOf(a[2].toUpperCase(Locale.ROOT)));
                case "shards" -> data.setShards(t, Integer.parseInt(a[2]));
                case "tier" -> data.setTier(t, Integer.parseInt(a[2]));
                case "reroll" -> data.setRift(t, data.randomRift(data.rift(t)));
                case "reset" -> data.resetCooldowns(t);
                case "give" -> {
                    ItemStack item = switch (a[2].toLowerCase(Locale.ROOT)) {
                        case "shard" -> plugin.items().shard();
                        case "core" -> plugin.items().core();
                        case "upgrader" -> plugin.items().upgrader();
                        default -> throw new IllegalArgumentException();
                    };
                    int amount = a.length >= 4 ? Integer.parseInt(a[3]) : 1;
                    item.setAmount(Math.max(1, Math.min(64, amount)));
                    t.getInventory().addItem(item).values()
                            .forEach(i -> t.getWorld().dropItem(t.getLocation(), i));
                }
                default -> { }
            }
            say(s, "Updated " + t.getName());
        } catch (IllegalArgumentException ex) {
            say(s, "Invalid value.");
        }
    }

    private void tear(CommandSender s, String[] a) {
        TearEvent tear = plugin.tear();
        if (a.length == 2 && a[1].equalsIgnoreCase("stop")) {
            say(s, tear.isOpen() ? "Tear closed." : "No tear is open.");
            tear.stop();
            return;
        }
        if (tear.isOpen()) {
            say(s, "One is already open. Use /rift tear stop first.");
            return;
        }
        if (a.length == 1) {
            tear.start();
        } else if (a.length == 2 && a[1].equalsIgnoreCase("here") && s instanceof Player p) {
            tear.start(p.getLocation());
        } else if (a.length == 3) {
            try {
                int x = Integer.parseInt(a[1]);
                int z = Integer.parseInt(a[2]);
                World w = s instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
                Location at = new Location(w, x + 0.5, w.getSpawnLocation().getBlockY(), z + 0.5);
                if (!w.getWorldBorder().isInside(at)) {
                    say(s, "That is outside the world border.");
                    return;
                }
                at.setY(w.getHighestBlockYAt(x, z) + 1);
                tear.start(at);
            } catch (NumberFormatException ex) {
                say(s, "Coordinates must be whole numbers.");
            }
        } else {
            say(s, "Usage: /rift tear [here|stop|<x> <z>]");
        }
    }

    private void say(CommandSender s, String msg) {
        s.sendMessage(Component.text(msg, NamedTextColor.GRAY));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        boolean admin = s.hasPermission("riftborn.admin");
        String sub = a[0].toLowerCase(Locale.ROOT);
        List<String> options;
        if (a.length == 1) {
            options = new java.util.ArrayList<>(PLAYER);
            if (admin) options.addAll(ADMIN);
        } else if (!admin || !ADMIN.contains(sub)) {
            options = List.of();
        } else if (sub.equals("tear")) {
            options = a.length == 2 ? List.of("here", "stop") : List.of();
        } else if (a.length == 2) {
            return sub.equals("reload") ? List.of() : null; // null = player names
        } else if (a.length == 3) {
            options = switch (sub) {
                case "set" -> Arrays.stream(Rift.values()).map(Enum::name).toList();
                case "give" -> List.of("shard", "core", "upgrader");
                case "tier" -> List.of("1", "2");
                default -> List.of();
            };
        } else {
            options = List.of();
        }
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
