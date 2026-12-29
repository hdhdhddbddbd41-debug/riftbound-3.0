package me.riftborn;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.block.Crafter;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.Particle;
import org.bukkit.util.Vector;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

public class GameListener implements Listener {
    private final RiftbornPlugin plugin;
    private final Map<String, Long> weaponCooldowns = new HashMap<>();
    private final Map<UUID, Long> lastUltimateTrigger = new HashMap<>();

    public GameListener(RiftbornPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.data().init(p);
        plugin.items().discover(p);
        plugin.items().ensureRiftFocus(p);
        Rift r = plugin.data().rift(p);
        p.sendMessage(Component.text("Your Rift: " + r.title + ". Type /rift for help.", r.color));
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        plugin.clearHud(e.getPlayer());
    }

    /** Off Hand activates ability 1; Sneak + Off Hand activates ability 2.
     * A critical melee hit while sneaking activates the ultimate by default. */
    @EventHandler(ignoreCancelled = true)
    public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!plugin.items().isHoldingRiftFocus(p)) return;
        if (plugin.binds().trigger(p, "OFFHAND")) { e.setCancelled(true); return; }
        if (!plugin.data().keysEnabled(p)) return;
        e.setCancelled(true);
        int slot = p.isSneaking() ? 2 : 1;
        plugin.abilities().use(p, slot);
    }

    @EventHandler
    public void use(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        String id = plugin.items().idOf(item);
        Player p = e.getPlayer();
        if (id == null) {
            if (plugin.items().isHoldingRiftFocus(p) && plugin.binds().trigger(p, "RIGHT")) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        PlayerData data = plugin.data();
        if (id.equals("rift_focus")) {
            if (!plugin.items().isRiftFocus(item, p)) {
                p.sendMessage(Component.text("This Rift focus is bound to another player.", NamedTextColor.RED));
                return;
            }
            if (plugin.binds().trigger(p, "RIGHT")) return;
            int slot = p.isSneaking() ? 2 : 1;
            plugin.abilities().use(p, slot);
        } else if (id.startsWith("weapon_")) {
            useWeapon(p, id.substring("weapon_".length()));
        } else if (id.equals("shard")) {
            if (data.shards(p) >= plugin.getConfig().getInt("max-shards")) {
                p.sendMessage(Component.text("You're already at max shards.", NamedTextColor.RED));
                return;
            }
            item.subtract();
            data.setShards(p, data.shards(p) + 1);
            p.sendMessage(Component.text("Shards: " + data.shards(p), NamedTextColor.LIGHT_PURPLE));
        } else if (id.equals("upgrader")) {
            if (data.tier(p) >= 2) {
                p.sendMessage(Component.text("You're already Tier II.", NamedTextColor.RED));
                return;
            }
            item.subtract();
            data.setTier(p, 2);
            p.sendMessage(Component.text("Your Rift is now Tier II!", NamedTextColor.GOLD));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        } else if (id.equals("core")) {
            item.subtract();
            Rift next = data.randomRift(data.rift(p));
            data.setRift(p, next);
            plugin.items().refreshRiftFocus(p);
            p.sendMessage(Component.text("You are now " + next.title + "!", next.color));
        }
    }

    private void useWeapon(Player p, String weapon) {
        long now = System.currentTimeMillis();
        String cooldownKey = p.getUniqueId() + ":" + weapon;
        long until = weaponCooldowns.getOrDefault(cooldownKey, 0L);
        if (until > now) {
            p.sendActionBar(Component.text("Weapon recharging: " + ((until - now + 999) / 1000) + "s", NamedTextColor.RED));
            return;
        }
        weaponCooldowns.put(cooldownKey, now + 9000L);
        Vector look = p.getLocation().getDirection();
        switch (weapon) {
            case "void_reaver" -> {
                // A high-mobility engage: dash forward, then rupture nearby enemies.
                p.setVelocity(look.multiply(2.55).setY(0.5));
                for (LivingEntity target : nearby(p, 4.5, 3.5, 4.5)) {
                    target.damage(11, p);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 70, 0));
                    target.setVelocity(target.getLocation().toVector().subtract(p.getLocation().toVector())
                            .normalize().multiply(0.8).setY(0.35));
                }
                p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation(), 160, 1.3, 1, 1.3, 0.12);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.6f);
            }
            case "bloodfang" -> {
                // A short lunge with a burst of sustain and anti-heal pressure.
                p.setVelocity(look.multiply(1.9).setY(0.4));
                int hits = 0;
                for (LivingEntity target : nearby(p, 5, 3.5, 5)) {
                    target.damage(10, p);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 0));
                    p.heal(2.5);
                    hits++;
                }
                if (hits > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 80, 1));
                p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation(), 120, 1.2, 1, 1.2, 0.1);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.8f);
            }
            case "stormbreaker" -> {
                // A heavy slam that launches nearby opponents and chains visual lightning.
                p.getWorld().strikeLightningEffect(p.getLocation());
                for (LivingEntity target : nearby(p, 7, 4.5, 7)) {
                    target.damage(14, p);
                    target.setVelocity(new Vector(0, 1.55, 0));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1));
                    p.getWorld().strikeLightningEffect(target.getLocation());
                }
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation(), 180, 3.5, 1.5, 3.5, 0.2);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5f, 0.8f);
            }
            case "soul_harvester" -> {
                // A wide soul-reap pulse: damage, wither and heal per enemy hit.
                int hits = 0;
                for (LivingEntity target : nearby(p, 8, 5, 8)) {
                    target.damage(9, p);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 120, 1));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                    p.heal(1.5);
                    hits++;
                }
                if (hits >= 2) p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0));
                p.getWorld().spawnParticle(Particle.SOUL, p.getLocation(), 180, 3.5, 1.5, 3.5, 0.15);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1.5f, 0.65f);
            }
            default -> { return; }
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
    }

    private java.util.List<LivingEntity> nearby(Player p, double x, double y, double z) {
        return p.getNearbyEntities(x, y, z).stream()
                .filter(entity -> entity instanceof LivingEntity && entity != p)
                .map(entity -> (LivingEntity) entity).toList();
    }

    /** Default ultimate trigger: land a real airborne critical melee hit while crouching. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void crouchCriticalUltimate(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !p.isSneaking()
                || !plugin.items().isHoldingRiftFocus(p)) return;
        if (!(e.getEntity() instanceof LivingEntity) || e.getEntity() == p) return;
        // Minecraft critical-hit conditions, checked at the moment damage is dealt.
        boolean critical = p.getFallDistance() > 0.0F && !p.isOnGround()
                && !p.isSprinting() && !p.isInsideVehicle() && !p.isInWater()
                && !p.hasPotionEffect(PotionEffectType.BLINDNESS);
        if (!critical) return;
        long now = System.currentTimeMillis();
        long last = lastUltimateTrigger.getOrDefault(p.getUniqueId(), 0L);
        if (now - last < 1200L) return;
        lastUltimateTrigger.put(p.getUniqueId(), now);
        plugin.abilities().use(p, 3);
    }

    @EventHandler
    public void death(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        e.getDrops().removeIf(plugin.items()::isRiftFocus);
        PlayerData data = plugin.data();
        data.setInstability(victim, 0);
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || data.shards(victim) == 0) return;
        if (!data.claimKill(killer, victim.getUniqueId())) return;
        data.setShards(victim, data.shards(victim) - 1);
        if (data.shards(killer) >= plugin.getConfig().getInt("max-shards")) {
            e.getDrops().add(plugin.items().shard());
        } else {
            data.setShards(killer, data.shards(killer) + 1);
        }
        killer.sendMessage(Component.text("You stole a shard from " + victim.getName(), NamedTextColor.LIGHT_PURPLE));
        victim.sendMessage(Component.text("You lost a shard. Now: " + data.shards(victim), NamedTextColor.RED));
    }

    @EventHandler(ignoreCancelled = true)
    public void fall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p
                && plugin.data().rift(p) == Rift.GALE && plugin.data().shards(p) > 0) {
            e.setCancelled(true);
        }
    }

    /** Frost slows attackers, Blood heals on melee hits. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void combat(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        PlayerData data = plugin.data();
        if (e.getEntity() instanceof Player v && data.shards(v) > 0 && data.rift(v) == Rift.FROST
                && e.getDamager() instanceof LivingEntity attacker) {
            attacker.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, data.tier(v) - 1));
        }
        if (e.getDamager() instanceof Player a && !a.isDead() && data.shards(a) > 0 && data.rift(a) == Rift.BLOOD) {
            a.heal(data.tier(a));
        }
    }



    @EventHandler(ignoreCancelled = true)
    public void protectRiftFocusDrop(PlayerDropItemEvent e) {
        if (plugin.items().isRiftFocus(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Your Rift focus is bound to you.", NamedTextColor.LIGHT_PURPLE));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void protectRiftFocusMove(InventoryClickEvent e) {
        if (plugin.items().isRiftFocus(e.getCurrentItem()) || plugin.items().isRiftFocus(e.getCursor())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void protectRiftFocusDrag(InventoryDragEvent e) {
        if (plugin.items().isRiftFocus(e.getOldCursor())) e.setCancelled(true);
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> plugin.items().ensureRiftFocus(e.getPlayer()));
    }

    /** Crafting a Riftborn weapon consumes the recipe and starts its ten-minute ritual. */
    @EventHandler(ignoreCancelled = true)
    public void weaponCraft(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String id = plugin.items().idOf(e.getCurrentItem());
        if (id == null || !id.startsWith("weapon_")) return;
        e.setCancelled(true);
        ItemStack[] matrix = e.getInventory().getMatrix();
        for (int slot = 0; slot < matrix.length; slot++) {
            ItemStack ingredient = matrix[slot];
            if (ingredient != null && !ingredient.getType().isAir()) {
                ingredient.setAmount(ingredient.getAmount() - 1);
                if (ingredient.getAmount() <= 0) matrix[slot] = null;
            }
        }
        e.getInventory().setMatrix(matrix);
        String weaponId = id.substring("weapon_".length());
        String name = switch (weaponId) {
            case "void_reaver" -> "Void Reaver";
            case "bloodfang" -> "Bloodfang";
            case "stormbreaker" -> "Stormbreaker";
            case "soul_harvester" -> "Soul Harvester";
            default -> "Unknown Weapon";
        };
        plugin.weaponRituals().start(p.getLocation(), weaponId, name);
        p.sendMessage(Component.text("Your ingredients have awakened a Rift ritual. The weapon will drop here in 10 minutes.", NamedTextColor.LIGHT_PURPLE));
        p.closeInventory();
    }

    /** Stops custom items being used up by the Crafter block. */
    @EventHandler(ignoreCancelled = true)
    public void crafter(CrafterCraftEvent e) {
        if (!(e.getBlock().getState() instanceof Crafter c)) return;
        for (ItemStack i : c.getInventory().getContents()) {
            if (plugin.items().idOf(i) != null) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /** Stops custom items being used up in vanilla recipes. */
    @EventHandler
    public void craft(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix()) {
            if (plugin.items().idOf(i) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }
}
