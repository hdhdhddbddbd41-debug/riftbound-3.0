package me.riftborn;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.persistence.PersistentDataType;

public class RiftBind implements TabExecutor, Listener {
    private final RiftbornPlugin plugin;
    private final List<String> triggers = List.of("OFFHAND", "RIGHT", "SHIFT");
    public RiftBind(RiftbornPlugin plugin) { this.plugin = plugin; }

    private String normalize(String trigger) {
        return trigger.equalsIgnoreCase("OFFHAND") ? "offhand"
                : trigger.toLowerCase(Locale.ROOT);
    }
    private NamespacedKey key(String trigger) { return new NamespacedKey(plugin, "bind_" + normalize(trigger)); }

    public boolean trigger(Player p, String trigger) {
        String command = p.getPersistentDataContainer().get(key(trigger), PersistentDataType.STRING);
        if (command == null || command.isBlank()) return false;
        plugin.getServer().dispatchCommand(p, command);
        return true;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            p.sendMessage("§5Riftborn Key Binds");
            p.sendMessage("§d/riftbind set <OFFHAND|RIGHT|SHIFT> <command>");
            p.sendMessage("§d/riftbind clear <OFFHAND|RIGHT|SHIFT>");
            p.sendMessage("§d/riftbind list");
            p.sendMessage("§7OFFHAND=swap to off hand, RIGHT=right-click, SHIFT=sneak.");
            p.sendMessage("§7Server plugins cannot bind arbitrary keyboard keys; these are supported game actions.");
            return true;
        }
        if (args[0].equalsIgnoreCase("list")) {
            for (String t : triggers) {
                String value = p.getPersistentDataContainer().get(key(t), PersistentDataType.STRING);
                p.sendMessage("§d" + (t.equals("OFFHAND") ? "OFF HAND" : t) + " §7→ " + (value == null ? "§8not set" : "§f/" + value));
            }
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("clear")) {
            String t = args[1].toUpperCase(Locale.ROOT);
            if (!triggers.contains(t)) { p.sendMessage("§cUnknown trigger."); return true; }
            p.getPersistentDataContainer().remove(key(t));
            p.sendMessage("§aCleared " + t + " bind.");
            return true;
        }
        if (args.length >= 3 && args[0].equalsIgnoreCase("set")) {
            String t = args[1].toUpperCase(Locale.ROOT);
            if (!triggers.contains(t)) { p.sendMessage("§cUse OFFHAND, RIGHT or SHIFT."); return true; }
            String cmd = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).replaceFirst("^/", "");
            p.getPersistentDataContainer().set(key(t), PersistentDataType.STRING, cmd);
            p.sendMessage("§aBound " + (t.equals("OFFHAND") ? "OFF HAND" : t) + " to /" + cmd);
            return true;
        }
        p.sendMessage("§cUse /riftbind help");
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length == 1) return List.of("set", "clear", "list", "help");
        if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("clear"))) return triggers;
        return List.of();
    }

    @EventHandler(ignoreCancelled = true)
    public void drop(PlayerDropItemEvent e) {
        // Q is deliberately not a bind: the Rift focus is permanently soulbound.
    }

    @EventHandler(ignoreCancelled = true)
    public void sneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && plugin.items().isHoldingRiftFocus(e.getPlayer())) trigger(e.getPlayer(), "SHIFT");
    }
}
