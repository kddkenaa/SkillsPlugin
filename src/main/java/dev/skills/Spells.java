package dev.skills;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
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

    /** До какого времени у игрока активна «Жатва с посевом». */
    private static final Map<UUID, Long> REPLANT = new HashMap<>();
    private static final int REPLANT_SEC = 30;

    private Spells() {}

    public static boolean isReplantActive(Player p) {
        Long until = REPLANT.get(p.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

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
        if (sp == null) {
            p.sendMessage("§cУ навыка «" + t.getDisplayName() + "» нет активной способности.");
            return false;
        }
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
            case FARMER -> farmer(plugin, p);
            case ARCHER -> archer(plugin, p);
            case ALCHEMIST -> alchemist(p);
            case ENCHANTER -> false;
            case FISHER -> fisher(p);
        };
        if (!ok) return false;
        COOLDOWNS.computeIfAbsent(p.getUniqueId(), k -> new EnumMap<>(SkillType.class))
                .put(t, System.currentTimeMillis() + sp.cooldownSec() * 1000L);
        p.sendMessage("§6[Навыки] §fВы применили §d" + sp.name() + "§f!");
        return true;
    }

    private static final int BLAST_RADIUS = 6;

    /** Природные породы, которые сносит «Динамит» (руды, сундуки и прочее не трогаем). */
    private static boolean blastable(Material m) {
        return switch (m) {
            case STONE, COBBLESTONE, DEEPSLATE, COBBLED_DEEPSLATE, ANDESITE, DIORITE, GRANITE, TUFF,
                 CALCITE, SANDSTONE, NETHERRACK, BLACKSTONE, BASALT, SMOOTH_BASALT, END_STONE, MAGMA_BLOCK,
                 TERRACOTTA, WHITE_TERRACOTTA, ORANGE_TERRACOTTA, YELLOW_TERRACOTTA, BROWN_TERRACOTTA,
                 RED_TERRACOTTA, LIGHT_GRAY_TERRACOTTA, DIRT, GRAVEL -> true;
            default -> false;
        };
    }

    /** Взрыв без настоящего TNT: ломает только сверху от уровня ног, чтобы игрок не провалился. */
    private static boolean miner(Player p) {
        Block c = p.getLocation().getBlock();
        ItemStack tool = p.getInventory().getItemInMainHand();
        int r = BLAST_RADIUS, broken = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    Block b = c.getRelative(dx, dy, dz);
                    if (!blastable(b.getType()) || SkillListener.isPlaced(b)) continue;
                    // событие нужно, чтобы защита регионов могла запретить, и чтобы начислился опыт
                    BlockBreakEvent ev = new BlockBreakEvent(b, p);
                    if (!ev.callEvent()) continue;
                    if (ev.isDropItems()) b.breakNaturally(tool);
                    else b.setType(Material.AIR);
                    broken++;
                }
            }
        }
        if (broken == 0) {
            p.sendMessage("§7Рядом нечего взрывать.");
            return false;
        }
        p.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, p.getLocation().add(0, 2, 0), 4, 2, 1, 2, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.8f);
        return true;
    }

    /** Сброс перезарядок и активных эффектов (для /skills reset). */
    public static void reset(UUID id, SkillType t) {
        Map<SkillType, Long> m = COOLDOWNS.get(id);
        if (m != null) {
            if (t == null) m.clear();
            else m.remove(t);
        }
        if (t == null || t == SkillType.FARMER) REPLANT.remove(id);
    }

    private static boolean farmer(SkillsPlugin plugin, Player p) {
        REPLANT.put(p.getUniqueId(), System.currentTimeMillis() + REPLANT_SEC * 1000L);
        p.playSound(p.getLocation(), Sound.ITEM_BONE_MEAL_USE, 1f, 1f);
        p.sendMessage("§a❀ Держите мотыгу в руке: " + REPLANT_SEC + " секунд культуры сажаются сами.");
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) p.sendMessage("§7❀ «Жатва с посевом» закончилась.");
        }, REPLANT_SEC * 20L);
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

    private static boolean fisher(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 90 * 20, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 90 * 20, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 30 * 20, 0));
        p.playSound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1f, 1f);
        return true;
    }
}
