package dev.skills;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Применение спеллов и перезарядки. */
public final class Spells {

    private static final Map<UUID, Map<SkillType, Long>> COOLDOWNS = new HashMap<>();

    private Spells() {}

    /** Какой навык соответствует предмету в руке (null - никакой). */
    public static SkillType skillForItem(ItemStack it) {
        if (it == null) return null;
        Material m = it.getType();
        String n = m.name();
        if (n.endsWith("_PICKAXE")) return SkillType.MINER;
        if (n.endsWith("_HOE")) return SkillType.FARMER;
        if (m == Material.BOW || m == Material.CROSSBOW) return SkillType.ARCHER;
        if (m == Material.POTION || m == Material.SPLASH_POTION || m == Material.LINGERING_POTION
                || m == Material.GLASS_BOTTLE || m == Material.BLAZE_POWDER) return SkillType.ALCHEMIST;
        if (m == Material.ENCHANTED_BOOK || m == Material.BOOK || m == Material.LAPIS_LAZULI
                || m == Material.ENCHANTING_TABLE) return SkillType.ENCHANTER;
        if (m == Material.FISHING_ROD) return SkillType.FISHER;
        return null;
    }

    public static long remainingSec(Player p, SkillType t) {
        Map<SkillType, Long> m = COOLDOWNS.get(p.getUniqueId());
        if (m == null) return 0;
        Long until = m.get(t);
        if (until == null) return 0;
        return Math.max(0, (until - System.currentTimeMillis() + 999) / 1000);
    }

    public static boolean cast(SkillsPlugin plugin, Player p, SkillType t) {
        Spell sp = t.getSpell();
        int lvl = plugin.get(p.getUniqueId()).getLevel(t);
        if (lvl < sp.unlockLevel()) {
            p.sendMessage("§cСпелл «" + sp.name() + "» откроется на уровне навыка §f"
                    + Menus.roman(sp.unlockLevel()) + "§c.");
            return false;
        }
        long left = remainingSec(p, t);
        if (left > 0) {
            p.sendMessage("§cСпелл «" + sp.name() + "» перезаряжается: §f" + left + " с");
            return false;
        }
        boolean ok = switch (t) {
            case MINER -> miner(p);
            case FARMER -> farmer(p);
            case ARCHER -> archer(plugin, p);
            case ALCHEMIST -> alchemist(p);
            case ENCHANTER -> enchanter(p);
            case FISHER -> fisher(p);
        };
        if (!ok) return false;
        COOLDOWNS.computeIfAbsent(p.getUniqueId(), k -> new EnumMap<>(SkillType.class))
                .put(t, System.currentTimeMillis() + sp.cooldownSec() * 1000L);
        p.sendMessage("§6[Навыки] §fВы применили §d" + sp.name() + "§f!");
        return true;
    }

    private static boolean miner(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 20 * 20, 2));
        p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 20 * 20, 0));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f);
        return true;
    }

    private static boolean farmer(Player p) {
        int r = 6, grown = 0;
        Block c = p.getLocation().getBlock();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    Block b = c.getRelative(dx, dy, dz);
                    if (!XpTable.isCrop(b.getType())) continue;
                    if (b.getBlockData() instanceof Ageable a && a.getAge() < a.getMaximumAge()) {
                        a.setAge(Math.min(a.getMaximumAge(), a.getAge() + 3));
                        b.setBlockData(a);
                        b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,
                                b.getLocation().add(0.5, 0.5, 0.5), 4, 0.3, 0.3, 0.3, 0);
                        grown++;
                    }
                }
            }
        }
        if (grown == 0) {
            p.sendMessage("§7Рядом нет растущих культур.");
            return false;
        }
        p.playSound(p.getLocation(), Sound.ITEM_BONE_MEAL_USE, 1f, 1f);
        return true;
    }

    private static boolean archer(SkillsPlugin plugin, Player p) {
        new BukkitRunnable() {
            int n = 0;

            @Override
            public void run() {
                if (!p.isOnline() || n >= 10) {
                    cancel();
                    return;
                }
                Vector d = p.getEyeLocation().getDirection().clone();
                d.add(new Vector((Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.2,
                        (Math.random() - 0.5) * 0.3)).normalize().multiply(2.8);
                Arrow a = p.launchProjectile(Arrow.class, d);
                a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                a.setCritical(true);
                p.playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8f, 1.2f);
                n++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    private static boolean alchemist(Player p) {
        PotionEffectType[] bad = {PotionEffectType.POISON, PotionEffectType.WITHER,
                PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.BLINDNESS,
                PotionEffectType.NAUSEA, PotionEffectType.HUNGER, PotionEffectType.MINING_FATIGUE};
        for (PotionEffectType t : bad) p.removePotionEffect(t);
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 10 * 20, 2));
        p.setAbsorptionAmount(Math.min(20.0, p.getAbsorptionAmount() + 8.0));
        p.playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 1.2f);
        p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.1);
        return true;
    }

    private static boolean enchanter(Player p) {
        Location loc = p.getLocation();
        for (Entity en : p.getNearbyEntities(6, 3, 6)) {
            if (en instanceof LivingEntity le && !(le instanceof Player) && le instanceof Enemy) {
                le.damage(8.0, p);
                Vector push = le.getLocation().toVector().subtract(loc.toVector());
                if (push.lengthSquared() > 0.0001) {
                    push.normalize().multiply(1.2).setY(0.4);
                    le.setVelocity(push);
                }
            }
        }
        p.getWorld().spawnParticle(Particle.ENCHANT, loc.add(0, 1, 0), 120, 3, 1, 3, 0.5);
        p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f);
        return true;
    }

    private static boolean fisher(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 90 * 20, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 90 * 20, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 30 * 20, 0));
        p.playSound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1f, 1f);
        return true;
    }
}
