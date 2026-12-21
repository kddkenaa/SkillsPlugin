package dev.skills;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Награда за каждый уровень навыка: предметы по тирам + уровни опыта. */
public final class Rewards {

    private record Tier(Material material, String ru, int base, int step) {}

    private static final Map<SkillType, List<Tier>> TIERS = new EnumMap<>(SkillType.class);

    static {
        TIERS.put(SkillType.MINER, List.of(
                new Tier(Material.COAL, "Уголь", 16, 4),
                new Tier(Material.IRON_INGOT, "Железный слиток", 8, 2),
                new Tier(Material.GOLD_INGOT, "Золотой слиток", 8, 2),
                new Tier(Material.LAPIS_LAZULI, "Лазурит", 16, 4),
                new Tier(Material.DIAMOND, "Алмаз", 2, 1),
                new Tier(Material.NETHERITE_SCRAP, "Незеритовый лом", 1, 1)));
        TIERS.put(SkillType.FARMER, List.of(
                new Tier(Material.BREAD, "Хлеб", 8, 2),
                new Tier(Material.GOLDEN_CARROT, "Золотая морковь", 4, 2),
                new Tier(Material.BONE_MEAL, "Костная мука", 16, 4),
                new Tier(Material.HAY_BLOCK, "Сноп сена", 2, 1),
                new Tier(Material.GOLDEN_APPLE, "Золотое яблоко", 1, 1),
                new Tier(Material.EMERALD, "Изумруд", 2, 1)));
        TIERS.put(SkillType.ARCHER, List.of(
                new Tier(Material.ARROW, "Стрела", 16, 8),
                new Tier(Material.SPECTRAL_ARROW, "Спектральная стрела", 8, 4),
                new Tier(Material.IRON_INGOT, "Железный слиток", 6, 2),
                new Tier(Material.GOLD_INGOT, "Золотой слиток", 6, 2),
                new Tier(Material.DIAMOND, "Алмаз", 2, 1),
                new Tier(Material.ENDER_PEARL, "Жемчуг Края", 2, 1)));
        TIERS.put(SkillType.ALCHEMIST, List.of(
                new Tier(Material.GLASS_BOTTLE, "Стеклянная бутылка", 8, 4),
                new Tier(Material.NETHER_WART, "Адский нарост", 6, 2),
                new Tier(Material.BLAZE_POWDER, "Огненный порошок", 4, 2),
                new Tier(Material.REDSTONE, "Красная пыль", 12, 4),
                new Tier(Material.GLOWSTONE_DUST, "Светокаменная пыль", 12, 4),
                new Tier(Material.GHAST_TEAR, "Слеза гаста", 1, 1)));
        TIERS.put(SkillType.ENCHANTER, List.of(
                new Tier(Material.LAPIS_LAZULI, "Лазурит", 8, 4),
                new Tier(Material.BOOK, "Книга", 4, 2),
                new Tier(Material.EXPERIENCE_BOTTLE, "Пузырёк опыта", 4, 2),
                new Tier(Material.LAPIS_BLOCK, "Блок лазурита", 2, 1),
                new Tier(Material.EMERALD, "Изумруд", 3, 1),
                new Tier(Material.DIAMOND, "Алмаз", 2, 1)));
        TIERS.put(SkillType.FISHER, List.of(
                new Tier(Material.COOKED_COD, "Жареная треска", 8, 4),
                new Tier(Material.STRING, "Нитка", 8, 4),
                new Tier(Material.INK_SAC, "Чернильный мешок", 6, 2),
                new Tier(Material.NAME_TAG, "Бирка", 1, 1),
                new Tier(Material.NAUTILUS_SHELL, "Раковина наутилуса", 1, 1),
                new Tier(Material.HEART_OF_THE_SEA, "Сердце моря", 1, 1)));
    }

    private Rewards() {}

    private static Tier tier(SkillType t, int level) {
        List<Tier> l = TIERS.get(t);
        return l.get(Math.min(l.size() - 1, (level - 1) / 4));
    }

    private static int amount(SkillType t, int level) {
        Tier ti = tier(t, level);
        return ti.base() + ti.step() * ((level - 1) % 4);
    }

    public static int expLevels(int level) {
        return level % 5 == 0 ? 5 : 1;
    }

    /** Строки для меню: "16x Уголь", "+1 ур. опыта". */
    public static List<String> describe(SkillType t, int level) {
        List<String> out = new ArrayList<>();
        out.add("§f" + amount(t, level) + "x " + tier(t, level).ru());
        out.add("§b+" + expLevels(level) + " ур. опыта");
        return out;
    }

    public static void give(Player p, SkillType t, int level) {
        Tier ti = tier(t, level);
        ItemStack stack = new ItemStack(ti.material(), amount(t, level));
        p.getInventory().addItem(stack).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        p.giveExpLevels(expLevels(level));
        p.sendMessage("§7  » Награда: §f" + amount(t, level) + "x " + ti.ru()
                + "§7, §b+" + expLevels(level) + " ур. опыта");
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1f);
    }
}
