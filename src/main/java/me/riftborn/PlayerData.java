package me.riftborn;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** Everything is stored on the player itself, so it survives restarts and relogs. */
public class PlayerData {
    private final RiftbornPlugin plugin;

    public PlayerData(RiftbornPlugin plugin) { this.plugin = plugin; }

    private NamespacedKey key(String name) { return new NamespacedKey(plugin, name); }

    public void init(Player p) {
        PersistentDataContainer d = p.getPersistentDataContainer();
        if (d.has(key("rift"), PersistentDataType.STRING)) return;
        setRift(p, randomRift(null));
        setShards(p, plugin.getConfig().getInt("starting-shards"));
    }

    public Rift randomRift(Rift not) {
        Rift[] all = Rift.values();
        Rift r;
        do {
            r = all[ThreadLocalRandom.current().nextInt(all.length)];
        } while (r == not);
        return r;
    }

    public Rift rift(Player p) {
        String s = p.getPersistentDataContainer().get(key("rift"), PersistentDataType.STRING);
        return s == null ? Rift.EMBER : Rift.valueOf(s);
    }

    public void setRift(Player p, Rift r) {
        p.getPersistentDataContainer().set(key("rift"), PersistentDataType.STRING, r.name());
    }

    public int shards(Player p) {
        return p.getPersistentDataContainer().getOrDefault(key("shards"), PersistentDataType.INTEGER, 0);
    }

    public void setShards(Player p, int n) {
        int max = plugin.getConfig().getInt("max-shards");
        p.getPersistentDataContainer().set(key("shards"), PersistentDataType.INTEGER, Math.max(0, Math.min(max, n)));
    }

    public int tier(Player p) {
        return p.getPersistentDataContainer().getOrDefault(key("tier"), PersistentDataType.INTEGER, 1);
    }

    public void setTier(Player p, int tier) {
        p.getPersistentDataContainer().set(key("tier"), PersistentDataType.INTEGER, Math.max(1, Math.min(2, tier)));
    }

    public void resetCooldowns(Player p) {
        for (int slot = 1; slot <= 3; slot++) setCooldown(p, slot, 0);
        setInstability(p, 0);
    }

    public double instability(Player p) {
        PersistentDataContainer d = p.getPersistentDataContainer();
        double value = d.getOrDefault(key("instability"), PersistentDataType.DOUBLE, 0.0);
        long stamp = d.getOrDefault(key("stamp"), PersistentDataType.LONG, 0L);
        double decay = plugin.getConfig().getDouble("instability.decay-per-second");
        return Math.max(0, value - (System.currentTimeMillis() - stamp) / 1000.0 * decay);
    }

    public void setInstability(Player p, double v) {
        PersistentDataContainer d = p.getPersistentDataContainer();
        d.set(key("instability"), PersistentDataType.DOUBLE, v);
        d.set(key("stamp"), PersistentDataType.LONG, System.currentTimeMillis());
    }

    public long cooldownLeft(Player p, int slot) {
        long until = p.getPersistentDataContainer().getOrDefault(key("cd" + slot), PersistentDataType.LONG, 0L);
        return Math.max(0, (until - System.currentTimeMillis() + 999) / 1000);
    }

    public void setCooldown(Player p, int slot, int seconds) {
        p.getPersistentDataContainer().set(key("cd" + slot), PersistentDataType.LONG,
                System.currentTimeMillis() + seconds * 1000L);
    }

    public String mythic(Player p) {
        return p.getPersistentDataContainer().getOrDefault(key("mythic"), PersistentDataType.STRING, "NONE");
    }

    public void setMythic(Player p, String mythic) {
        if (mythic == null || mythic.equalsIgnoreCase("NONE")) {
            p.getPersistentDataContainer().remove(key("mythic"));
        } else {
            p.getPersistentDataContainer().set(key("mythic"), PersistentDataType.STRING, mythic.toUpperCase(java.util.Locale.ROOT));
        }
    }

    public boolean keysEnabled(Player p) {
        return !p.getPersistentDataContainer().has(key("keys_off"), PersistentDataType.BYTE);
    }

    public void toggleKeys(Player p) {
        PersistentDataContainer d = p.getPersistentDataContainer();
        if (keysEnabled(p)) d.set(key("keys_off"), PersistentDataType.BYTE, (byte) 1);
        else d.remove(key("keys_off"));
    }

    /** Stops friends farming each other for shards. */
    public boolean claimKill(Player killer, UUID victim) {
        NamespacedKey k = key("kill_" + victim);
        long now = System.currentTimeMillis();
        long last = killer.getPersistentDataContainer().getOrDefault(k, PersistentDataType.LONG, 0L);
        if (now - last < plugin.getConfig().getLong("same-victim-minutes") * 60_000L) return false;
        killer.getPersistentDataContainer().set(k, PersistentDataType.LONG, now);
        return true;
    }
}
