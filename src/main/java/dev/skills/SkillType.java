package dev.skills;

import org.bukkit.Material;

public enum SkillType {
    FARMER("Фермер", Material.DIAMOND_HOE, 20, "§a", 1.0, 50.0, "Шанс двойного урожая"),
    MINER("Шахтёр", Material.IRON_PICKAXE, 21, "§b", 0.8, 40.0, "Шанс двойной добычи руды"),
    ARCHER("Лучник", Material.BOW, 22, "§c", 1.5, 75.0, "Доп. урон от стрел"),
    ALCHEMIST("Алхимик", Material.POTION, 23, "§d", 0.6, 30.0, "Шанс получить лишнее зелье"),
    ENCHANTER("Зачарователь", Material.ENCHANTING_TABLE, 24, "§5", 1.0, 50.0, "Шанс вернуть уровни при зачаровании"),
    FISHER("Рыбак", Material.FISHING_ROD, 31, "§9", 1.0, 50.0, "Шанс двойного улова");

    private final String displayName;
    private final Material icon;
    private final int slot;
    private final String color;
    private final double perLevel;
    private final double cap;
    private final String bonusName;

    SkillType(String displayName, Material icon, int slot, String color, double perLevel, double cap, String bonusName) {
        this.displayName = displayName;
        this.icon = icon;
        this.slot = slot;
        this.color = color;
        this.perLevel = perLevel;
        this.cap = cap;
        this.bonusName = bonusName;
    }

    public String getDisplayName() { return displayName; }
    public Material getIcon() { return icon; }
    public int getSlot() { return slot; }
    public String getColor() { return color; }
    public String getBonusName() { return bonusName; }

    /** Бонус в процентах для данного уровня. */
    public double bonusPercent(int level) {
        return Math.min(cap, level * perLevel);
    }

    public static SkillType bySlot(int slot) {
        for (SkillType t : values()) if (t.slot == slot) return t;
        return null;
    }

    public static SkillType byName(String s) {
        for (SkillType t : values()) {
            if (t.name().equalsIgnoreCase(s) || t.displayName.equalsIgnoreCase(s)) return t;
        }
        return null;
    }
}
