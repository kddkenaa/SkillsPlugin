package dev.skills;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.*;

/** Сколько опыта даёт каждое действие + списки для меню "XP источники". */
public final class XpTable {

    /** color - необязательный цвет (для зелий в меню). */
    public record Source(Material icon, String label, String xpText, Integer color) {
        public Source(Material icon, String label, String xpText) { this(icon, label, xpText, null); }
    }

    /** Множители опыта из config.yml (xp.multiplier.*). */
    private static final Map<SkillType, Double> MULT = new EnumMap<>(SkillType.class);

    public static void setMultiplier(SkillType t, double v) { MULT.put(t, v); }

    public static double multiplier(SkillType t) { return MULT.getOrDefault(t, 1.0); }

    private static String show(SkillType t, double xp) { return fmt(xp * multiplier(t)); }

    // ---------------- ШАХТЁР: блоки в том порядке, как на скриншотах ----------------
    private static final String[][] MINER_LIST = {
            // страница 1: камни, глина, лёд - много и быстро, поэтому мало опыта
            {"NETHERRACK", "0.5"}, {"ANDESITE", "1.5"}, {"DIORITE", "1.5"}, {"SANDSTONE", "1"},
            {"COBBLESTONE", "1"}, {"STONE", "1"}, {"GRANITE", "1.5"},
            {"ICE", "2"}, {"BLACKSTONE", "2"}, {"DEEPSLATE", "1.5"}, {"COBBLED_DEEPSLATE", "1.5"},
            {"LIGHT_GRAY_TERRACOTTA", "3"}, {"BROWN_TERRACOTTA", "3"}, {"TERRACOTTA", "3"},
            {"RED_TERRACOTTA", "3"}, {"TUFF", "1.5"}, {"WHITE_TERRACOTTA", "3"}, {"END_STONE", "4"},
            {"YELLOW_TERRACOTTA", "3"}, {"ORANGE_TERRACOTTA", "3"}, {"MAGMA_BLOCK", "6"},
            {"CALCITE", "3"}, {"PACKED_ICE", "4"}, {"SMOOTH_BASALT", "3"}, {"COAL_ORE", "8"},
            {"DEEPSLATE_COAL_ORE", "10"}, {"BLUE_ICE", "8"}, {"NETHER_QUARTZ_ORE", "8"},
            // страница 2: руды - чем реже, тем больше опыта
            {"IRON_ORE", "20"}, {"DEEPSLATE_IRON_ORE", "25"}, {"RAW_IRON_BLOCK", "40"}, {"COPPER_ORE", "8"},
            {"AMETHYST_BLOCK", "15"}, {"DEEPSLATE_COPPER_ORE", "10"}, {"REDSTONE_ORE", "25"},
            {"AMETHYST_CLUSTER", "10"}, {"DEEPSLATE_REDSTONE_ORE", "30"}, {"NETHER_GOLD_ORE", "15"},
            {"OBSIDIAN", "40"}, {"GOLD_ORE", "60"}, {"DEEPSLATE_GOLD_ORE", "70"}, {"LAPIS_ORE", "45"},
            {"DEEPSLATE_LAPIS_ORE", "55"}, {"DIAMOND_ORE", "200"}, {"DEEPSLATE_DIAMOND_ORE", "250"},
            {"EMERALD_ORE", "250"}, {"DEEPSLATE_EMERALD_ORE", "300"}, {"REINFORCED_DEEPSLATE", "400"},
            {"ANCIENT_DEBRIS", "600"}
    };

    private static final Map<Material, Double> MINER = new EnumMap<>(Material.class);
    private static final List<Material> MINER_ORDER = new ArrayList<>();

    static {
        for (String[] e : MINER_LIST) {
            Material m = Material.matchMaterial(e[0]);
            if (m == null) continue;
            double xp = Double.parseDouble(e[1]);
            MINER.put(m, xp);
            MINER_ORDER.add(m);
        }
    }

    public static double minerXp(Material m) {
        return MINER.getOrDefault(m, 0.0);
    }

    // ---------------- ФЕРМЕР ----------------

    /** Культуры, за которые опыт даётся только когда они выросли. */
    public static boolean isCrop(Material m) {
        return switch (m) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART, COCOA -> true;
            default -> false;
        };
    }

    /** Опыт за ломание блока (для ягод - см. harvestXp). */
    public static double farmerXp(Material m) {
        return switch (m) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, MELON, PUMPKIN -> 3;
            case NETHER_WART, COCOA -> 4;
            case SUGAR_CANE, CACTUS -> 1.5;
            case BAMBOO, KELP, KELP_PLANT -> 0.5;
            case SEA_PICKLE, BROWN_MUSHROOM, RED_MUSHROOM -> 3;
            default -> 0;
        };
    }

    /** Опыт за сбор ягод (ПКМ по кусту/лозе). */
    public static double harvestXp(Material m) {
        return switch (m) {
            case SWEET_BERRY_BUSH, CAVE_VINES, CAVE_VINES_PLANT -> 3;
            default -> 0;
        };
    }

    private static Source fsrc(Material icon, double xp) {
        return new Source(icon, null, show(SkillType.FARMER, xp));
    }

    private static List<Source> farmerSources() {
        List<Source> l = new ArrayList<>();
        l.add(fsrc(Material.SUGAR_CANE, farmerXp(Material.SUGAR_CANE)));
        l.add(fsrc(Material.SEA_PICKLE, farmerXp(Material.SEA_PICKLE)));
        l.add(fsrc(Material.KELP, farmerXp(Material.KELP)));
        l.add(fsrc(Material.WHEAT, farmerXp(Material.WHEAT)));
        l.add(fsrc(Material.SWEET_BERRIES, harvestXp(Material.SWEET_BERRY_BUSH)));
        l.add(fsrc(Material.POTATO, farmerXp(Material.POTATOES)));
        l.add(fsrc(Material.CARROT, farmerXp(Material.CARROTS)));
        l.add(fsrc(Material.BEETROOT, farmerXp(Material.BEETROOTS)));
        l.add(fsrc(Material.NETHER_WART, farmerXp(Material.NETHER_WART)));
        l.add(fsrc(Material.MELON, farmerXp(Material.MELON)));
        l.add(fsrc(Material.PUMPKIN, farmerXp(Material.PUMPKIN)));
        l.add(fsrc(Material.COCOA_BEANS, farmerXp(Material.COCOA)));
        l.add(fsrc(Material.BAMBOO, farmerXp(Material.BAMBOO)));
        l.add(fsrc(Material.GLOW_BERRIES, harvestXp(Material.CAVE_VINES)));
        l.add(fsrc(Material.CACTUS, farmerXp(Material.CACTUS)));
        l.add(fsrc(Material.BROWN_MUSHROOM, farmerXp(Material.BROWN_MUSHROOM)));
        l.add(fsrc(Material.RED_MUSHROOM, farmerXp(Material.RED_MUSHROOM)));
        return l;
    }

    // ---------------- ЛУЧНИК: опыт зависит от сложности моба ----------------
    private static final double PLAYER_HIT_XP = 3;
    /** Опыт за попадание = сложность моба * этот коэффициент. */
    private static final double HIT_FACTOR = 0.6;

    private static final Map<String, Double> MOB = Map.ofEntries(
            Map.entry("bat", 1.0), Map.entry("cod", 1.0), Map.entry("salmon", 1.0),
            Map.entry("pufferfish", 1.0), Map.entry("tropical_fish", 1.0), Map.entry("tadpole", 1.0),
            Map.entry("squid", 1.0), Map.entry("glow_squid", 1.0), Map.entry("parrot", 1.0),
            Map.entry("allay", 1.0),
            Map.entry("wolf", 3.0), Map.entry("fox", 3.0), Map.entry("panda", 3.0),
            Map.entry("goat", 3.0), Map.entry("llama", 3.0), Map.entry("trader_llama", 3.0),
            Map.entry("polar_bear", 4.0),
            Map.entry("silverfish", 3.0), Map.entry("endermite", 3.0), Map.entry("slime", 4.0),
            Map.entry("piglin", 5.0), Map.entry("magma_cube", 5.0), Map.entry("zombie", 5.0),
            Map.entry("skeleton", 5.0), Map.entry("spider", 5.0), Map.entry("cave_spider", 5.0),
            Map.entry("creeper", 6.0), Map.entry("husk", 6.0), Map.entry("stray", 6.0),
            Map.entry("drowned", 6.0), Map.entry("zombie_villager", 6.0), Map.entry("zombified_piglin", 6.0),
            Map.entry("bogged", 7.0), Map.entry("phantom", 8.0), Map.entry("vex", 8.0),
            Map.entry("pillager", 8.0), Map.entry("witch", 9.0), Map.entry("guardian", 10.0),
            Map.entry("enderman", 10.0), Map.entry("vindicator", 10.0), Map.entry("hoglin", 10.0),
            Map.entry("zoglin", 12.0), Map.entry("ghast", 12.0), Map.entry("blaze", 12.0),
            Map.entry("breeze", 14.0), Map.entry("shulker", 15.0), Map.entry("creaking", 15.0),
            Map.entry("piglin_brute", 16.0), Map.entry("wither_skeleton", 18.0),
            Map.entry("evoker", 20.0), Map.entry("iron_golem", 20.0), Map.entry("ravager", 25.0),
            Map.entry("elder_guardian", 40.0), Map.entry("warden", 120.0),
            Map.entry("wither", 200.0), Map.entry("ender_dragon", 300.0));

    public static double mobXp(EntityType t) {
        Double o = MOB.get(t.getKey().getKey());
        if (o != null) return o;
        Class<?> c = t.getEntityClass();
        if (c != null && Enemy.class.isAssignableFrom(c)) return 8;
        return 2;
    }

    /** Опыт за попадание: враждебные мобы x3, редкие враждебные (сложность 10+) x5. */
    private static double mobHitXp(EntityType t) {
        double difficulty = mobXp(t);
        double xp = difficulty * HIT_FACTOR;
        Class<?> c = t.getEntityClass();
        if (c != null && Enemy.class.isAssignableFrom(c)) xp *= difficulty >= 10 ? 5 : 3;
        return xp;
    }

    public static double hitXp(LivingEntity target) {
        if (target instanceof Player) return PLAYER_HIT_XP;
        return mobHitXp(target.getType());
    }

    private static List<Source> archerSources() {
        record Row(Material m, double xp) {}
        List<Row> rows = new ArrayList<>();
        for (Material m : Material.values()) {
            String n = m.name();
            if (n.startsWith("LEGACY_") || !n.endsWith("_SPAWN_EGG")) continue;
            String id = n.substring(0, n.length() - "_SPAWN_EGG".length()).toLowerCase(Locale.ROOT);
            EntityType et = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft(id));
            rows.add(new Row(m, et == null ? 2 * HIT_FACTOR : mobHitXp(et)));
        }
        rows.sort(Comparator.comparingDouble(Row::xp).thenComparing(r -> r.m().name()));
        List<Source> out = new ArrayList<>();
        for (Row r : rows) out.add(new Source(r.m(), null, show(SkillType.ARCHER, r.xp())));
        return out;
    }

    // ---------------- АЛХИМИК ----------------
    public static final String[] POTION_NAMES = {
            "Базовое зелье", "Зелье с эффектом", "Улучшенное зелье (II)",
            "Длительное зелье", "Взрывное зелье", "Туманное зелье"};
    public static final double[] POTION_XP = {1, 2, 3, 3, 4, 6};
    private static final int[] POTION_COLORS = {
            0x2E4FA0, 0x33EBFF, 0xE8A21E, 0x7FD13F, 0xC9C268, 0x7A3B3B};

    /** Категория сваренного зелья 0..5 (индекс в POTION_*). */
    public static int potionCategory(ItemStack it) {
        Material m = it.getType();
        if (m == Material.SPLASH_POTION) return 4;
        if (m == Material.LINGERING_POTION) return 5;
        ItemMeta meta = it.getItemMeta();
        if (meta instanceof PotionMeta pm) {
            PotionType bt = pm.getBasePotionType();
            if (bt != null) {
                String k = bt.getKey().getKey();
                if (k.equals("awkward") || k.equals("thick") || k.equals("mundane") || k.equals("water")) return 0;
                if (k.startsWith("strong_")) return 2;
                if (k.startsWith("long_")) return 3;
            }
        }
        return 1;
    }

    private static List<Source> alchemistSources() {
        List<Source> l = new ArrayList<>();
        for (int i = 0; i < POTION_NAMES.length; i++) {
            Material icon = i == 4 ? Material.SPLASH_POTION : i == 5 ? Material.LINGERING_POTION : Material.POTION;
            l.add(new Source(icon, "§f" + POTION_NAMES[i], show(SkillType.ALCHEMIST, POTION_XP[i]), POTION_COLORS[i]));
        }
        return l;
    }

    // ---------------- ЗАЧАРОВАТЕЛЬ ----------------
    /** Опыт за каждый уровень полученного зачарования. */
    public static final double ENCHANT_LEVEL_XP = 30;

    // ---------------- РЫБАК ----------------
    public static final double FISH_RARE = 2000;
    public static final double FISH_EPIC = 5000;
    /** Шанс (в %) редкого / эпического дропа на каждую пойманную добычу. */
    public static final double RARE_CHANCE = 1.0;
    public static final double EPIC_CHANCE = 0.25;

    public static double fishXp(Material m) {
        return switch (m) {
            case COD -> 10;
            case SALMON -> 12;
            case TROPICAL_FISH, PUFFERFISH -> 15;
            case STICK -> 5;
            case NAME_TAG -> 40;
            default -> 8;
        };
    }

    private static List<Source> fisherSources() {
        List<Source> l = new ArrayList<>();
        l.add(new Source(Material.COD, null, show(SkillType.FISHER, 10)));
        l.add(new Source(Material.STICK, null, show(SkillType.FISHER, 5)));
        l.add(new Source(Material.SALMON, null, show(SkillType.FISHER, 12)));
        l.add(new Source(Material.PUFFERFISH, null, show(SkillType.FISHER, 15)));
        l.add(new Source(Material.TROPICAL_FISH, null, show(SkillType.FISHER, 15)));
        l.add(new Source(Material.NAME_TAG, null, show(SkillType.FISHER, 40)));
        l.add(new Source(Material.ENCHANTED_BOOK, "§6Редкая находка: книга, ракеты, панцири, пузырьки",
                fmt(FISH_RARE) + " §8(редкий дроп)"));
        l.add(new Source(Material.ENCHANTED_BOOK, "§5Эпическая находка: Починка, тотем, трезубец, шаблон",
                fmt(FISH_EPIC) + " §8(эпический дроп)"));
        return l;
    }

    // ---------------- ЗАЧАРОВАТЕЛЬ: меню ----------------
    private static List<Source> enchanterSources() {
        String xp = show(SkillType.ENCHANTER, ENCHANT_LEVEL_XP) + "/Уровень полученного зачарования";
        return List.of(
                new Source(Material.DIAMOND_PICKAXE, "§fЗачаровать инструмент", xp),
                new Source(Material.DIAMOND_CHESTPLATE, "§fЗачаровать броню", xp),
                new Source(Material.DIAMOND_SWORD, "§fЗачаровать оружие", xp),
                new Source(Material.ENCHANTED_BOOK, "§fЗачаровать книгу", xp));
    }

    // ---------------- общие ----------------
    public static List<Source> sources(SkillType t) {
        return switch (t) {
            case MINER -> MINER_ORDER.stream()
                    .map(m -> new Source(m, null, show(SkillType.MINER, MINER.get(m)))).toList();
            case FARMER -> farmerSources();
            case ARCHER -> archerSources();
            case ALCHEMIST -> alchemistSources();
            case FISHER -> fisherSources();
            case ENCHANTER -> enchanterSources();
        };
    }

    public static String fmt(double d) {
        String s = String.format(Locale.US, "%.2f", d);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    private XpTable() {}
}
