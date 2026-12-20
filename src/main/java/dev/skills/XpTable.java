package dev.skills;

import org.bukkit.Material;
import org.bukkit.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Сколько опыта даёт каждое действие + списки для меню "Источники опыта". */
public final class XpTable {

    public record Source(Material icon, String label, String xpText) {}

    public static final double ARCHER_BASE = 2;
    public static final double ALCHEMIST_PER_POTION = 8;
    public static final double ENCHANTER_PER_COST = 3;
    public static final double FISH = 10;
    public static final double FISH_OTHER = 20;

    private static List<Source> minerCache;

    private XpTable() {}

    public static double farmerXp(Material m) {
        return switch (m) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS -> 3;
            case NETHER_WART -> 4;
            case MELON, PUMPKIN -> 2;
            default -> 0;
        };
    }

    public static double minerXp(Material m) {
        if (!m.isBlock()) return 0;
        String n = m.name();
        if (n.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS) {
            if (m == Material.ANCIENT_DEBRIS) return 40;
            if (n.contains("DIAMOND") || n.contains("EMERALD")) return 12;
            if (n.contains("GOLD")) return n.contains("NETHER") ? 4 : 6;
            if (n.contains("LAPIS") || n.contains("IRON")) return 4;
            if (n.contains("REDSTONE") || n.contains("QUARTZ")) return 3;
            if (n.contains("COAL") || n.contains("COPPER")) return 2;
            return 4;
        }
        float h = m.getHardness();
        if (h <= 0) return 0;
        double xp = Math.round(h * 10.0) / 100.0;   // 10% от твёрдости
        return Math.min(6.0, Math.max(0.05, xp));
    }

    public static String fmt(double d) {
        String s = String.format(Locale.US, "%.2f", d);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    public static List<Source> sources(SkillType t) {
        List<Source> out = new ArrayList<>();
        switch (t) {
            case MINER -> {
                if (minerCache == null) minerCache = buildMiner();
                return minerCache;
            }
            case FARMER -> {
                out.add(new Source(Material.WHEAT, "Пшеница (выросшая)", "3"));
                out.add(new Source(Material.CARROT, "Морковь (выросшая)", "3"));
                out.add(new Source(Material.POTATO, "Картофель (выросший)", "3"));
                out.add(new Source(Material.BEETROOT, "Свёкла (выросшая)", "3"));
                out.add(new Source(Material.NETHER_WART, "Адский нарост (выросший)", "4"));
                out.add(new Source(Material.MELON, "Арбуз", "2"));
                out.add(new Source(Material.PUMPKIN, "Тыква", "2"));
            }
            case ARCHER -> out.add(new Source(Material.ARROW, "Попадание стрелой по цели",
                    "2 + урон (до +10)"));
            case ALCHEMIST -> out.add(new Source(Material.BREWING_STAND, "Каждое сваренное зелье",
                    fmt(ALCHEMIST_PER_POTION)));
            case ENCHANTER -> out.add(new Source(Material.ENCHANTING_TABLE, "Зачарование предмета",
                    "3 за каждый уровень стоимости + число чар"));
            case FISHER -> {
                out.add(new Source(Material.COD, "Рыба", fmt(FISH)));
                out.add(new Source(Material.SALMON, "Лосось", fmt(FISH)));
                out.add(new Source(Material.PUFFERFISH, "Иглобрюх", fmt(FISH)));
                out.add(new Source(Material.TROPICAL_FISH, "Тропическая рыба", fmt(FISH)));
                out.add(new Source(Material.NAME_TAG, "Сокровища и хлам", fmt(FISH_OTHER)));
            }
        }
        return out;
    }

    private static List<Source> buildMiner() {
        List<Material> mats = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.name().startsWith("LEGACY_")) continue;
            if (!m.isItem() || !m.isBlock() || m.isAir()) continue;
            if (!Tag.MINEABLE_PICKAXE.isTagged(m)) continue;
            if (minerXp(m) <= 0) continue;
            mats.add(m);
        }
        mats.sort(Comparator.<Material>comparingDouble(XpTable::minerXp).reversed()
                .thenComparing(Material::name));
        List<Source> out = new ArrayList<>();
        for (Material m : mats) out.add(new Source(m, null, fmt(minerXp(m))));
        return out;
    }
}
