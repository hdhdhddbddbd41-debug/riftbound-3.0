package me.riftborn;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** A timed capture point: hold it alone to win a shard. */
public class TearEvent {
    private final RiftbornPlugin plugin;
    private Location spot;
    private UUID holder;
    private int held, age, sinceLast;
    private final BossBar bar = BossBar.bossBar(Component.text("Rift Tear"), 0f,
            BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);

    public TearEvent(RiftbornPlugin plugin) { this.plugin = plugin; }

    public void tick() {
        if (spot == null) {
            if (!plugin.getConfig().getBoolean("tear.enabled") || Bukkit.getOnlinePlayers().size() < 2) return;
            if (++sinceLast >= plugin.getConfig().getInt("tear.every-minutes") * 60) start();
            return;
        }
        World w = spot.getWorld();
        w.spawnParticle(Particle.END_ROD, spot.clone().add(0, 15, 0), 150, 0.2, 8, 0.2, 0, null, true);
        w.spawnParticle(Particle.REVERSE_PORTAL, spot.clone().add(0, 1, 0), 80, 2, 1, 2, 0.02);

        List<Player> inside = w.getPlayers().stream()
                .filter(p -> !p.isDead() && p.getGameMode() == GameMode.SURVIVAL
                        && p.getLocation().distanceSquared(spot) <= 16)
                .toList();
        int need = plugin.getConfig().getInt("tear.capture-seconds");
        if (inside.size() == 1) {
            Player p = inside.get(0);
            if (!p.getUniqueId().equals(holder)) {
                holder = p.getUniqueId();
                held = 0;
            }
            held++;
        } else if (inside.isEmpty()) {
            holder = null;
            held = 0;
        } // two or more: contested, progress pauses

        bar.progress(Math.min(1f, (float) held / need));
        String status = inside.size() > 1 ? "CONTESTED" : inside.size() == 1
                ? "CAPTURING " + inside.get(0).getName() : "WAITING FOR PLAYER";
        bar.name(Component.text("RIFT TEAR  •  " + status + "  •  " + held + "/" + need + "s",
                inside.size() > 1 ? NamedTextColor.RED : NamedTextColor.LIGHT_PURPLE));
        Bukkit.getOnlinePlayers().forEach(p -> {
            p.showBossBar(bar);
            if (p.getWorld().equals(w) && p.getLocation().distanceSquared(spot) <= 24 * 24) {
                String hint = inside.size() > 1 ? "RIFT TEAR CONTESTED — clear the area"
                        : inside.size() == 1 && inside.get(0).equals(p)
                        ? "CAPTURING RIFT TEAR  " + held + "/" + need + "s"
                        : "RIFT TEAR — stand inside the rift to capture";
                p.sendActionBar(Component.text(hint, inside.size() > 1 ? NamedTextColor.RED : NamedTextColor.LIGHT_PURPLE));
            }
        });
        // A visible capture ring marks the actual control area, not just a decorative portal.
        for (int i = 0; i < 32; i++) {
            double angle = Math.PI * 2 * i / 32.0;
            Location ring = spot.clone().add(Math.cos(angle) * 4.0, 0.15, Math.sin(angle) * 4.0);
            w.spawnParticle(Particle.END_ROD, ring, 1, 0, 0, 0, 0);
        }

        if (held >= need && inside.size() == 1) {
            Player winner = inside.get(0);
            winner.getInventory().addItem(plugin.items().shard()).values()
                    .forEach(i -> winner.getWorld().dropItem(winner.getLocation(), i));
            // Every captured tear uses the same reward pool: a shard plus one rare crafted-item drop.
            org.bukkit.inventory.ItemStack reward = ThreadLocalRandom.current().nextDouble() < 0.7
                    ? plugin.items().core() : plugin.items().upgrader();
            winner.getWorld().dropItemNaturally(spot.clone().add(0, 1, 0), reward);
            String rewardName = plugin.items().idOf(reward).equals("core") ? "Rift Reroller" : "Rift Upgrader";
            winner.sendMessage(Component.text("The tear dropped a " + rewardName + "!", NamedTextColor.GOLD));
            Bukkit.broadcast(Component.text(winner.getName() + " sealed the Rift Tear!", NamedTextColor.LIGHT_PURPLE));
            stop();
        } else if (++age >= plugin.getConfig().getInt("tear.lasts-seconds")) {
            Bukkit.broadcast(Component.text("The Rift Tear faded away.", NamedTextColor.GRAY));
            stop();
        }
    }

    public boolean isOpen() { return spot != null; }

    /** Opens a tear at a random spot near world spawn. */
    public boolean start() {
        World w = Bukkit.getWorlds().get(0);
        int radius = Math.max(1, plugin.getConfig().getInt("tear.radius"));
        Location center = w.getSpawnLocation();
        int x = center.getBlockX() + ThreadLocalRandom.current().nextInt(-radius, radius + 1);
        int z = center.getBlockZ() + ThreadLocalRandom.current().nextInt(-radius, radius + 1);
        return start(new Location(w, x + 0.5, w.getHighestBlockYAt(x, z) + 1, z + 0.5));
    }

    public boolean start(Location at) {
        if (spot != null) return false;
        spot = at.clone();
        age = held = 0;
        holder = null;
        Bukkit.broadcast(Component.text("A Rift Tear opened at " + spot.getBlockX() + ", " + spot.getBlockZ()
                + " (" + spot.getWorld().getName() + ")!", NamedTextColor.LIGHT_PURPLE));
        Bukkit.getOnlinePlayers().forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1f));
        return true;
    }

    public void stop() {
        Bukkit.getOnlinePlayers().forEach(p -> p.hideBossBar(bar));
        spot = null;
        holder = null;
        held = age = sinceLast = 0;
    }
}
