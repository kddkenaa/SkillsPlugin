package dev.skills;

import java.util.Locale;

/**
 * Способность навыка. Открывается на уровне firstLevel, улучшается каждые step уровней
 * (всего maxLevel ступеней). Значение: base + (ступень-1) * perLevel.
 * В текстах {v} заменяется на значение.
 */
public record Ability(String name, int firstLevel, int step, int maxLevel,
                      double base, double perLevel, String shortFmt, String longFmt) {

    /** Ступень способности при данном уровне навыка (0 = закрыта). */
    public int levelFor(int skillLevel) {
        if (skillLevel < firstLevel) return 0;
        return Math.min(maxLevel, 1 + (skillLevel - firstLevel) / step);
    }

    /** На каком уровне навыка открывается ступень k. */
    public int unlockAt(int abilityLevel) {
        return firstLevel + (abilityLevel - 1) * step;
    }

    public double value(int abilityLevel) {
        return base + (abilityLevel - 1) * perLevel;
    }

    public String shortText(String v) { return shortFmt.replace("{v}", v); }

    public String longText(String v) { return longFmt.replace("{v}", v); }

    public static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.format(Locale.US, "%.1f", d);
    }
}
