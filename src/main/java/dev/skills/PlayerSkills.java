package dev.skills;

import java.util.EnumMap;
import java.util.Map;

public class PlayerSkills {
    private final Map<SkillType, Integer> level = new EnumMap<>(SkillType.class);
    private final Map<SkillType, Double> xp = new EnumMap<>(SkillType.class);

    public int getLevel(SkillType t) { return level.getOrDefault(t, 0); }
    public double getXp(SkillType t) { return xp.getOrDefault(t, 0.0); }
    public void setLevel(SkillType t, int v) { level.put(t, v); }
    public void setXp(SkillType t, double v) { xp.put(t, v); }
}
