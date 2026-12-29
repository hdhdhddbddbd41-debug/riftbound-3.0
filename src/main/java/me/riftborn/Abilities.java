package me.riftborn;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public class Abilities {
    private final RiftbornPlugin plugin;

    public Abilities(RiftbornPlugin plugin) { this.plugin = plugin; }

    /** Slot 1 = Off Hand, slot 2 = Sneak + Off Hand, slot 3 = ultimate. */
    public void use(Player p, int slot) {
        PlayerData data = plugin.data();
        Rift rift = data.rift(p);
        int needed = slot == 1 ? 1 : slot == 2 ? 3 : plugin.getConfig().getInt("ultimate-shards");
        if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;
        if (data.shards(p) < needed) {
            p.sendActionBar(Component.text("You need " + needed + " shard(s) for that", NamedTextColor.RED));
            return;
        }
        long left = data.cooldownLeft(p, slot);
        if (left > 0) {
            p.sendActionBar(Component.text("Recharging: " + left + "s", NamedTextColor.RED));
            return;
        }

        boolean upgraded = data.tier(p) >= 2;
        double instability = data.instability(p);
        boolean over = instability >= plugin.getConfig().getDouble("instability.overcharge-at");
        double power = (over ? plugin.getConfig().getDouble("instability.overcharge-power") : 1.0)
                * plugin.getConfig().getDouble("ability-power", 2.0);
        if (upgraded) power *= plugin.getConfig().getDouble("tier-two.power");

        if (!(slot == 3 ? ultimate(p, rift, power) : cast(p, rift, slot, power))) return;

        int cooldown = slot == 1 ? rift.firstCooldown : slot == 2 ? rift.secondCooldown : rift.ultimateCooldown;
        if (upgraded) cooldown = (int) Math.ceil(cooldown * plugin.getConfig().getDouble("tier-two.cooldown"));
        data.setCooldown(p, slot, cooldown);
        String name = slot == 1 ? rift.first : slot == 2 ? rift.second : rift.ultimate;
        p.sendActionBar(Component.text((over ? "OVERCHARGED " : "") + name, rift.color));

        double gain = slot == 1 ? 20 : slot == 2 ? 35 : 50;
        if (upgraded) gain *= 0.75;
        instability += gain;
        if (instability >= 100) {
            // Collapse: the rift tears you apart and locks your abilities
            data.setInstability(p, 40);
            data.setCooldown(p, 1, (int) Math.max(30, data.cooldownLeft(p, 1)));
            data.setCooldown(p, 2, (int) Math.max(60, data.cooldownLeft(p, 2)));
            p.sendMessage(Component.text("Your rift collapsed!", NamedTextColor.DARK_RED));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.6f);
            p.damage(8);
            return;
        }
        data.setInstability(p, instability);
        if (over && ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("instability.backfire-chance")) {
            p.sendMessage(Component.text("Backfire!", NamedTextColor.RED));
            p.damage(4);
        }
    }

    private boolean ultimate(Player p, Rift rift, double power) {
        double range = 10 * Math.min(power, 1.6);
        List<LivingEntity> targets = near(p, range);
        if (targets.isEmpty()) return none(p);
        Location at = p.getLocation();
        for (LivingEntity t : targets) {
            double damage = switch (rift) {
                case EMBER -> 10;
                case STORM, SOUL, BLOOD -> 9;
                case STONE, VOID, FROST -> 8;
                case TIDE, GALE, NATURE -> 7;
            };
            if (rift == Rift.STORM) t.getWorld().strikeLightningEffect(t.getLocation());
            if (!hit(p, t, damage * power)) continue;
            switch (rift) {
                case EMBER -> t.setFireTicks(160);
                case TIDE -> {
                    Vector push = t.getLocation().toVector().subtract(at.toVector()).setY(0);
                    if (push.lengthSquared() > 0.01) t.setVelocity(push.normalize().multiply(1.8).setY(0.6));
                }
                case GALE -> add(t, PotionEffectType.LEVITATION, 50, 3);
                case STONE -> add(t, PotionEffectType.SLOWNESS, 120, 3);
                case VOID -> {
                    Vector pull = at.toVector().subtract(t.getLocation().toVector());
                    if (pull.lengthSquared() > 0.01) t.setVelocity(pull.normalize().multiply(1.4).setY(0.3));
                    add(t, PotionEffectType.DARKNESS, 160, 0);
                }
                case STORM -> add(t, PotionEffectType.WEAKNESS, 120, 0);
                case FROST -> {
                    t.setFreezeTicks(300);
                    add(t, PotionEffectType.SLOWNESS, 140, 4);
                }
                case BLOOD -> p.heal(3);
                case NATURE -> add(t, PotionEffectType.POISON, 160, 1);
                case SOUL -> add(t, PotionEffectType.WITHER, 140, 1);
            }
        }
        // Self buffs
        switch (rift) {
            case TIDE, NATURE -> add(p, PotionEffectType.REGENERATION, 200, 2);
            case STONE -> {
                add(p, PotionEffectType.RESISTANCE, 200, 2);
                add(p, PotionEffectType.STRENGTH, 200, 1);
            }
            case GALE -> add(p, PotionEffectType.SPEED, 200, 2);
            case BLOOD -> add(p, PotionEffectType.STRENGTH, 160, 1);
            default -> { }
        }
        Particle particle = switch (rift) {
            case EMBER -> Particle.FLAME;
            case TIDE -> Particle.SPLASH;
            case GALE -> Particle.CLOUD;
            case STONE -> Particle.CRIT;
            case VOID -> Particle.REVERSE_PORTAL;
            case STORM -> Particle.ELECTRIC_SPARK;
            case FROST -> Particle.SNOWFLAKE;
            case BLOOD -> Particle.DAMAGE_INDICATOR;
            case NATURE -> Particle.HAPPY_VILLAGER;
            case SOUL -> Particle.SOUL;
        };
        p.getWorld().spawnParticle(particle, at.clone().add(0, 1, 0), 400, 4, 1.5, 4, 0.1);
        p.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.2f);
        return true;
    }

    /** Returns false if nothing happened, so no cooldown is charged. */
    private boolean cast(Player p, Rift rift, int slot, double power) {
        World w = p.getWorld();
        Location at = p.getLocation();
        Vector look = at.getDirection();
        switch (rift) {
            case EMBER -> {
                if (slot == 1) {
                    p.setVelocity(look.multiply(1.4 * power).setY(0.35));
                    for (LivingEntity t : near(p, 3)) if (hit(p, t, 3 * power)) t.setFireTicks(60);
                    effect(p, Particle.FLAME, Sound.ENTITY_BLAZE_SHOOT);
                } else {
                    for (LivingEntity t : near(p, 6 * power)) if (hit(p, t, 6 * power)) t.setFireTicks(100);
                    w.spawnParticle(Particle.FLAME, at.clone().add(0, 1, 0), 300, 3, 0.5, 3, 0.1);
                    w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                }
            }
            case TIDE -> {
                if (slot == 1) {
                    List<LivingEntity> targets = near(p, 9 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) {
                        if (!hit(p, t, 2 * power)) continue;
                        Vector pull = at.toVector().subtract(t.getLocation().toVector()).normalize();
                        t.setVelocity(pull.multiply(1.1).setY(0.3));
                    }
                    effect(p, Particle.SPLASH, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED);
                } else {
                    add(p, PotionEffectType.REGENERATION, (int) (100 * power), 1);
                    add(p, PotionEffectType.ABSORPTION, (int) (200 * power), 1);
                    p.setFireTicks(0);
                    effect(p, Particle.HEART, Sound.BLOCK_BEACON_ACTIVATE);
                }
            }
            case GALE -> {
                if (slot == 1) {
                    p.setVelocity(new Vector(look.getX(), 1.2 * power, look.getZ()));
                    effect(p, Particle.CLOUD, Sound.ENTITY_BREEZE_SHOOT);
                } else {
                    List<LivingEntity> targets = near(p, 6);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets)
                        if (hit(p, t, 3 * power)) t.setVelocity(new Vector(0, 1.1 * power, 0));
                    effect(p, Particle.CLOUD, Sound.ENTITY_BREEZE_SHOOT);
                }
            }
            case STONE -> {
                if (slot == 1) {
                    add(p, PotionEffectType.RESISTANCE, (int) (100 * power), 1);
                    add(p, PotionEffectType.ABSORPTION, (int) (160 * power), 1);
                    effect(p, Particle.CRIT, Sound.BLOCK_ANVIL_LAND);
                } else {
                    List<LivingEntity> targets = near(p, 6 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) {
                        if (!hit(p, t, 5 * power)) continue;
                        t.setVelocity(new Vector(0, 0.6, 0));
                        add(t, PotionEffectType.SLOWNESS, (int) (80 * power), 2);
                    }
                    effect(p, Particle.EXPLOSION, Sound.ENTITY_GENERIC_EXPLODE);
                }
            }
            case VOID -> {
                if (slot == 1) {
                    return blink(p, 9 * power);
                } else {
                    List<LivingEntity> targets = near(p, 8 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) {
                        if (!hit(p, t, 3 * power)) continue;
                        add(t, PotionEffectType.DARKNESS, (int) (120 * power), 0);
                        add(t, PotionEffectType.GLOWING, (int) (120 * power), 0);
                    }
                    effect(p, Particle.REVERSE_PORTAL, Sound.ENTITY_WARDEN_HEARTBEAT);
                }
            }
            case STORM -> {
                if (slot == 1) {
                    add(p, PotionEffectType.SPEED, (int) (120 * power), 2);
                    add(p, PotionEffectType.STRENGTH, (int) (100 * power), 0);
                    effect(p, Particle.ELECTRIC_SPARK, Sound.ENTITY_LIGHTNING_BOLT_THUNDER);
                } else {
                    RayTraceResult ray = w.rayTraceEntities(p.getEyeLocation(), look, 25, 1.0, e -> !e.equals(p));
                    if (ray == null || !(ray.getHitEntity() instanceof LivingEntity t) || !p.hasLineOfSight(t))
                        return none(p);
                    w.strikeLightningEffect(t.getLocation());
                    hit(p, t, 8 * power);
                }
            }
            case FROST -> {
                if (slot == 1) {
                    LivingEntity t = aim(p, 25);
                    if (t == null) return none(p);
                    if (hit(p, t, 5 * power)) {
                        t.setFreezeTicks(200);
                        add(t, PotionEffectType.SLOWNESS, (int) (80 * power), 2);
                    }
                    effect(p, Particle.SNOWFLAKE, Sound.BLOCK_GLASS_BREAK);
                } else {
                    List<LivingEntity> targets = near(p, 6 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) {
                        if (!hit(p, t, 4 * power)) continue;
                        t.setFreezeTicks(240);
                        add(t, PotionEffectType.SLOWNESS, (int) (100 * power), 3);
                    }
                    effect(p, Particle.SNOWFLAKE, Sound.BLOCK_GLASS_BREAK);
                }
            }
            case BLOOD -> {
                if (slot == 1) {
                    p.setVelocity(look.multiply(1.2 * power).setY(0.35));
                    for (LivingEntity t : near(p, 3)) if (hit(p, t, 4 * power)) p.heal(2);
                    effect(p, Particle.DAMAGE_INDICATOR, Sound.ENTITY_WITHER_SHOOT);
                } else {
                    List<LivingEntity> targets = near(p, 6 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) if (hit(p, t, 4 * power)) p.heal(3 * power);
                    effect(p, Particle.DAMAGE_INDICATOR, Sound.ENTITY_WARDEN_HEARTBEAT);
                }
            }
            case NATURE -> {
                if (slot == 1) {
                    LivingEntity t = aim(p, 20);
                    if (t == null) return none(p);
                    if (hit(p, t, 3 * power)) {
                        add(t, PotionEffectType.SLOWNESS, (int) (80 * power), 5);
                        add(t, PotionEffectType.POISON, (int) (80 * power), 0);
                    }
                    effect(p, Particle.HAPPY_VILLAGER, Sound.BLOCK_AMETHYST_BLOCK_CHIME);
                } else {
                    add(p, PotionEffectType.REGENERATION, (int) (120 * power), 1);
                    add(p, PotionEffectType.SATURATION, (int) (20 * power), 0);
                    p.setFireTicks(0);
                    effect(p, Particle.HAPPY_VILLAGER, Sound.BLOCK_BEACON_ACTIVATE);
                }
            }
            case SOUL -> {
                if (slot == 1) {
                    LivingEntity t = aim(p, 25);
                    if (t == null) return none(p);
                    if (hit(p, t, 4 * power)) add(t, PotionEffectType.WITHER, (int) (100 * power), 1);
                    effect(p, Particle.SOUL, Sound.ENTITY_WITHER_SHOOT);
                } else {
                    List<LivingEntity> targets = near(p, 7 * power);
                    if (targets.isEmpty()) return none(p);
                    for (LivingEntity t : targets) {
                        if (!hit(p, t, 4 * power)) continue;
                        add(t, PotionEffectType.WEAKNESS, (int) (120 * power), 0);
                        add(t, PotionEffectType.NAUSEA, (int) (120 * power), 0);
                    }
                    effect(p, Particle.SOUL, Sound.ENTITY_EVOKER_CAST_SPELL);
                }
            }
        }
        return true;
    }

    private LivingEntity aim(Player p, double range) {
        RayTraceResult ray = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(),
                range, 1.0, e -> !e.equals(p) && e instanceof LivingEntity);
        if (ray == null || !(ray.getHitEntity() instanceof LivingEntity t) || !p.hasLineOfSight(t)) return null;
        return t;
    }

    private boolean blink(Player p, double range) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult wall = p.getWorld().rayTraceBlocks(eye, dir, range);
        double max = wall == null ? range : wall.getHitPosition().distance(eye.toVector()) - 0.6;
        for (double d = max; d >= 2; d -= 0.5) {
            Location to = p.getLocation().add(dir.clone().multiply(d));
            if (to.getBlock().isPassable() && to.clone().add(0, 1, 0).getBlock().isPassable()
                    && p.getWorld().getWorldBorder().isInside(to)) {
                effect(p, Particle.PORTAL, Sound.ENTITY_ENDERMAN_TELEPORT);
                p.teleport(to);
                p.setFallDistance(0);
                return true;
            }
        }
        return none(p);
    }

    private boolean none(Player p) {
        p.sendActionBar(Component.text("No target or no room", NamedTextColor.RED));
        return false;
    }

    private List<LivingEntity> near(Player p, double r) {
        return p.getNearbyEntities(r, r, r).stream()
                .filter(e -> e instanceof LivingEntity && p.hasLineOfSight(e))
                .map(e -> (LivingEntity) e)
                .toList();
    }

    /** Effects only apply if damage lands, so protected areas and PvP-off are respected. */
    private boolean hit(Player source, LivingEntity t, double damage) {
        double before = t.getHealth() + t.getAbsorptionAmount();
        t.damage(damage, source);
        return t.getHealth() + t.getAbsorptionAmount() < before;
    }

    private void add(LivingEntity e, PotionEffectType type, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(type, ticks, amp));
    }

    private void effect(Player p, Particle particle, Sound sound) {
        p.getWorld().spawnParticle(particle, p.getLocation().add(0, 1, 0), 60, 0.8, 0.8, 0.8, 0.05);
        p.getWorld().playSound(p.getLocation(), sound, 1f, 1f);
    }

    /** The two exclusive Mythic abilities. Neither is part of the normal Rift reroll pool. */
    public void useMythic(Player p) {
        String mythic = plugin.data().mythic(p);
        if (mythic.equals("NONE")) {
            p.sendMessage(Component.text("You have not unlocked a Mythic ability.", NamedTextColor.RED));
            return;
        }
        long left = plugin.data().cooldownLeft(p, 4);
        if (left > 0) {
            p.sendActionBar(Component.text("Mythic recharging: " + left + "s", NamedTextColor.RED));
            return;
        }
        List<LivingEntity> targets = near(p, 14);
        Location center = p.getLocation();
        if (mythic.equals("RIFT_GOD")) {
            add(p, PotionEffectType.STRENGTH, 240, 4);
            add(p, PotionEffectType.RESISTANCE, 240, 2);
            add(p, PotionEffectType.SPEED, 240, 3);
            add(p, PotionEffectType.REGENERATION, 240, 2);
            add(p, PotionEffectType.FIRE_RESISTANCE, 240, 0);
            for (LivingEntity target : near(p, 9)) {
                hit(p, target, 16);
                Vector away = target.getLocation().toVector().subtract(center.toVector());
                if (away.lengthSquared() > 0.01) target.setVelocity(away.normalize().multiply(1.8).setY(0.8));
            }
            p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, center.clone().add(0, 1, 0), 500, 4, 2, 4, 0.15);
            p.getWorld().playSound(center, Sound.ENTITY_WITHER_SPAWN, 1f, 1.2f);
            p.sendMessage(Component.text("RIFT GOD AWAKENED!", NamedTextColor.DARK_PURPLE));
        } else if (mythic.equals("VOID_APOCALYPSE")) {
            for (LivingEntity target : targets) {
                Vector pull = center.toVector().subtract(target.getLocation().toVector());
                if (pull.lengthSquared() > 0.01) target.setVelocity(pull.normalize().multiply(2.5).setY(0.9));
                add(target, PotionEffectType.DARKNESS, 100, 0);
                add(target, PotionEffectType.SLOWNESS, 100, 4);
            }
            p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, center.clone().add(0, 1, 0), 700, 7, 3, 7, 0.2);
            p.getWorld().playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 2f, 0.5f);
            for (LivingEntity target : near(p, 12)) hit(p, target, 28);
            p.sendMessage(Component.text("VOID APOCALYPSE!", NamedTextColor.DARK_PURPLE));
        } else {
            p.sendMessage(Component.text("Unknown Mythic ability. Ask an OP to assign one.", NamedTextColor.RED));
            return;
        }
        plugin.data().setCooldown(p, 4, 300);
    }

    /** Runs once a second. */
    public void passive(Player p) {
        if (p.isDead() || plugin.data().shards(p) < 1) return;
        boolean upgraded = plugin.data().tier(p) >= 2;
        int level = upgraded ? 1 : 0;
        if (upgraded) add(p, PotionEffectType.RESISTANCE, 40, 0);
        switch (plugin.data().rift(p)) {
            case EMBER -> add(p, PotionEffectType.FIRE_RESISTANCE, 40, 0);
            case TIDE -> {
                add(p, PotionEffectType.WATER_BREATHING, 40, 0);
                add(p, PotionEffectType.DOLPHINS_GRACE, 40, level);
            }
            case STONE -> { if (p.isSneaking()) add(p, PotionEffectType.RESISTANCE, 40, level); }
            case VOID -> { if (p.isSneaking()) add(p, PotionEffectType.INVISIBILITY, 30, 0); }
            case STORM -> add(p, PotionEffectType.SPEED, 40, level);
            case FROST -> p.setFreezeTicks(0);
            case NATURE -> {
                Material ground = p.getLocation().subtract(0, 0.2, 0).getBlock().getType();
                if (ground == Material.GRASS_BLOCK || ground == Material.MOSS_BLOCK)
                    add(p, PotionEffectType.REGENERATION, 60, level);
            }
            case SOUL -> add(p, PotionEffectType.NIGHT_VISION, 300, 0);
            case GALE, BLOOD -> { } // handled in the listener
        }
    }
}
