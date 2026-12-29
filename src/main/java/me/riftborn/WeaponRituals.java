package me.riftborn;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

/** A ten-minute world ritual that forges a weapon at the crafting location. */
public final class WeaponRituals {
    private static final long DURATION_MS = 10L * 60L * 1000L;
    private final RiftbornPlugin plugin;
    private final List<Ritual> rituals = new ArrayList<>();
    private BukkitTask task;

    private static final class Ritual {
        final Location location;
        final String weaponId;
        final long finishAt;
        final BossBar bar;
        Ritual(Location location, String weaponId) {
            this.location = location.clone().add(0.5, 0.2, 0.5);
            this.weaponId = weaponId;
            this.finishAt = System.currentTimeMillis() + DURATION_MS;
            this.bar = Bukkit.createBossBar("RIFT FORGING", BarColor.PURPLE, BarStyle.SEGMENTED_20);
            this.bar.setVisible(true);
        }
    }

    public WeaponRituals(RiftbornPlugin plugin) {
        this.plugin = plugin;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void start(Location location, String weaponId, String weaponName) {
        Ritual ritual = new Ritual(location, weaponId);
        rituals.add(ritual);
        for (org.bukkit.entity.Player p : location.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(location) <= 48 * 48) ritual.bar.addPlayer(p);
        }
        location.getWorld().playSound(location, Sound.BLOCK_BEACON_ACTIVATE, 2f, 0.5f);
        location.getWorld().spawnParticle(Particle.REVERSE_PORTAL, location.clone().add(0.5, 1, 0.5),
                180, 1.5, 1.2, 1.5, 0.08);
        Bukkit.broadcastMessage("§5§lRIFT RITUAL STARTED §d" + weaponName
                + " §7is being forged at §d" + coordinates(ritual.location)
                + " §7in §d" + ritual.location.getWorld().getName()
                + "§7. Everyone can travel there; the weapon drops in 10 minutes.");
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Ritual> it = rituals.iterator();
        while (it.hasNext()) {
            Ritual r = it.next();
            long left = Math.max(0, r.finishAt - now);
            double progress = 1.0 - (double) left / DURATION_MS;
            r.bar.setProgress(Math.max(0, Math.min(1, progress)));
            long seconds = (left + 999) / 1000;
            r.bar.setTitle("§5§lRIFT FORGING §d" + weaponName(r.weaponId) + " §7• " + (seconds / 60)
                    + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60));
            for (org.bukkit.entity.Player p : r.location.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(r.location) <= 48 * 48) r.bar.addPlayer(p);
                else r.bar.removePlayer(p);
            }
            r.location.getWorld().spawnParticle(Particle.REVERSE_PORTAL, r.location.clone().add(0, 1, 0),
                    18, 0.8, 0.8, 0.8, 0.025);
            if (seconds == 300 || seconds == 60 || seconds == 30 || seconds == 10 || seconds == 5
                    || seconds == 4 || seconds == 3 || seconds == 2 || seconds == 1) {
                Bukkit.broadcastMessage("§5§lRIFT RITUAL §d" + weaponName(r.weaponId)
                        + " §7emerges in §d" + seconds + "s §7at §d" + coordinates(r.location)
                        + " §7in §d" + r.location.getWorld().getName() + "§7.");
            }
            if (left <= 0) {
                ItemStack weapon = plugin.items().weapon(r.weaponId);
                Item drop = r.location.getWorld().dropItemNaturally(r.location, weapon);
                drop.setGlowing(true);
                drop.setPickupDelay(0);
                r.location.getWorld().strikeLightningEffect(r.location);
                r.location.getWorld().spawnParticle(Particle.END_ROD, r.location.clone().add(0, 1, 0),
                        220, 1.5, 1.5, 1.5, 0.12);
                r.location.getWorld().playSound(r.location, Sound.UI_TOAST_CHALLENGE_COMPLETE, 2f, 0.65f);
                Bukkit.broadcastMessage("§5§lRIFT RITUAL COMPLETE! §d" + weaponName(r.weaponId)
                        + " §7has dropped at §d" + coordinates(r.location)
                        + " §7in §d" + r.location.getWorld().getName() + "§7!");
                r.bar.removeAll();
                it.remove();
            }
        }
    }

    private String coordinates(Location location) {
        return "X: " + location.getBlockX() + " Y: " + location.getBlockY()
                + " Z: " + location.getBlockZ();
    }

    private String weaponName(String id) {
        return switch (id) {
            case "void_reaver" -> "Void Reaver";
            case "bloodfang" -> "Bloodfang";
            case "stormbreaker" -> "Stormbreaker";
            case "soul_harvester" -> "Soul Harvester";
            default -> "Unknown Weapon";
        };
    }

    public void stop() {
        if (task != null) task.cancel();
        for (Ritual ritual : rituals) ritual.bar.removeAll();
        rituals.clear();
    }
}
