package me.riftborn;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.plugin.java.JavaPlugin;

public class RiftbornPlugin extends JavaPlugin {
    private PlayerData data;
    private Abilities abilities;
    private Items items;
    private TearEvent tear;
    private RiftMenu menus;
    private RiftBind binds;
    private WeaponRituals weaponRituals;
    private final Map<UUID, BossBar> playerHudBars = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        data = new PlayerData(this);
        abilities = new Abilities(this);
        items = new Items(this);
        tear = new TearEvent(this);
        menus = new RiftMenu(this);
        binds = new RiftBind(this);
        weaponRituals = new WeaponRituals(this);

        items.registerRecipe();
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(menus, this);
        getServer().getPluginManager().registerEvents(binds, this);
        RiftCommand command = new RiftCommand(this);
        getCommand("rift").setExecutor(command);
        getCommand("rift").setTabCompleter(command);
        getCommand("riftadmin").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player player) menus.openAdmin(player);
            else sender.sendMessage("Players only.");
            return true;
        });
        getCommand("riftrecipes").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player player) menus.openRecipes(player);
            else sender.sendMessage("Players only.");
            return true;
        });
        getCommand("riftbind").setExecutor(binds);
        getCommand("riftbind").setTabCompleter(binds);
        Bukkit.getOnlinePlayers().forEach(data::init);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                abilities.passive(p);
                hud(p);
            }
            tear.tick();
        }, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (tear != null) tear.stop();
        if (weaponRituals != null) weaponRituals.stop();
    }

    private void hud(Player p) {
        Rift r = data.rift(p);
        long one = data.cooldownLeft(p, 1);
        long two = data.cooldownLeft(p, 2);
        long ult = data.cooldownLeft(p, 3);
        long mythicCd = data.cooldownLeft(p, 4);
        String mythic = data.mythic(p);
        int shards = data.shards(p);
        int max = Math.max(1, getConfig().getInt("max-shards"));
        BossBar bar = playerHudBars.computeIfAbsent(p.getUniqueId(), id -> {
            BossBar created = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
            created.addPlayer(p);
            return created;
        });
        bar.setVisible(true);
        bar.setProgress(Math.max(0.0, Math.min(1.0, (double) shards / max)));
        bar.setColor(switch (r) {
            case EMBER, BLOOD -> BarColor.RED;
            case TIDE, FROST -> BarColor.BLUE;
            case GALE, STORM -> BarColor.YELLOW;
            case STONE -> BarColor.WHITE;
            case VOID, SOUL -> BarColor.PURPLE;
            case NATURE -> BarColor.GREEN;
        });
        bar.setTitle("§5✦ RIFTBORN §8┃ §d" + r.title.toUpperCase()
                + (data.tier(p) >= 2 ? " II" : "") + " §8┃ §bSHARDS " + shards + "/" + max
                + " §8┃ §d" + (mythic.equals("NONE") ? "MYTHIC LOCKED" : mythic.replace('_', ' ')));
        p.sendActionBar(Component.text("✦ " + r.title.toUpperCase() + "  •  " + r.first + " " + ready(one)
                + "  •  " + r.second + " " + ready(two) + "  •  ULTIMATE " + ready(ult)
                + (mythic.equals("NONE") ? "" : "  •  MYTHIC " + ready(mythicCd)), NamedTextColor.LIGHT_PURPLE));
    }

    private String ready(long seconds) {
        return seconds == 0 ? "READY" : seconds + "s";
    }

    public void clearHud(Player p) {
        BossBar bar = playerHudBars.remove(p.getUniqueId());
        if (bar != null) {
            bar.removePlayer(p);
            bar.setVisible(false);
        }
    }

    public PlayerData data() { return data; }
    public Abilities abilities() { return abilities; }
    public Items items() { return items; }
    public TearEvent tear() { return tear; }
    public RiftMenu menus() { return menus; }
    public RiftBind binds() { return binds; }
    public WeaponRituals weaponRituals() { return weaponRituals; }
}
