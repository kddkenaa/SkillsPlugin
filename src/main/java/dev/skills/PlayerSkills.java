package dev.skills;

import java.util.EnumMap;
import java.util.Map;

public class PlayerSkills {
    private final Map<SkillType, Integer> level = new EnumMap<>(SkillType.class);
    private final Map<SkillType, Double> xp = new EnumMap<>(SkillType.class);

    /** Уловов подряд без особой находки (для гаранта). */
    private int fishDry;

    public int getFishDry() { return fishDry; }
    public void setFishDry(int v) { fishDry = v; }

    public int getLevel(SkillType t) { return level.getOrDefault(t, 0); }
    public double getXp(SkillType t) { return xp.getOrDefault(t, 0.0); }
    public void setLevel(SkillType t, int v) { level.put(t, v); }
    public void setXp(SkillType t, double v) { xp.put(t, v); }
}
