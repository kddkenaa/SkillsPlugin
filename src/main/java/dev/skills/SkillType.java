package dev.skills;

import org.bukkit.Material;

import java.util.List;

public enum SkillType {
    FARMER("Фермер", Material.DIAMOND_HOE, 20, "❀",
            "Собирайте урожай, что бы прокачивать навык",
            List.of(new Ability("Щедрый урожай", 2, 5, 5, 3, 3,
                    "{v}% 2х Урожай", "Шанс {v}% удвоить выпадаемый урожай"))),

    MINER("Шахтёр", Material.IRON_PICKAXE, 21, "⛏",
            "Добывайте ископаемые, что бы прокачивать навык",
            List.of(
                    new Ability("Удачливый шахтер", 2, 5, 5, 3, 3,
                            "{v}% 2х Добыча", "Шанс {v}% удвоить выпадаемые ресурсы с руд"),
                    new Ability("Опытный шахтер", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта за добычу"),
                    new Ability("Дробитель шахт", 4, 5, 5, 3, 3,
                            "+{v}% Урон от кирки", "+{v}% урона при ударе киркой"),
                    new Ability("Терминатор", 5, 5, 5, 1, 1,
                            "+{v} Стойкость", "+{v} к уровню прочности кирки"),
                    new Ability("Закалённая броня", 6, 5, 5, 3, 3,
                            "{v}% Нет потери прочности", "Шанс {v}% не повредить броню при уроне"))),

    ARCHER("Лучник", Material.BOW, 22, "➶",
            "Попадайте стрелами по целям, что бы прокачивать навык",
            List.of(new Ability("Меткий стрелок", 2, 5, 5, 3, 3,
                    "+{v}% Урон стрел", "+{v}% урона от стрел"))),

    ALCHEMIST("Алхимик", Material.POTION, 23, "⚗",
            "Варите зелья, что бы прокачивать навык",
            List.of(new Ability("Щедрый алхимик", 2, 5, 5, 3, 3,
                    "{v}% Доп. зелье", "Шанс {v}% получить лишнее зелье при варке"))),

    ENCHANTER("Зачарователь", Material.ENCHANTING_TABLE, 24, "✦",
            "Зачаровывайте предметы, что бы прокачивать навык",
            List.of(new Ability("Экономный чародей", 2, 5, 5, 3, 3,
                    "{v}% Возврат уровней", "Шанс {v}% вернуть уровни опыта при зачаровании"))),

    FISHER("Рыбак", Material.FISHING_ROD, 31, "⚓",
            "Ловите рыбу, что бы прокачивать навык",
            List.of(new Ability("Удачливый рыбак", 2, 5, 5, 3, 3,
                    "{v}% 2х Улов", "Шанс {v}% удвоить улов")));

    private final String displayName;
    private final Material icon;
    private final int slot;
    private final String symbol;
    private final String description;
    private final List<Ability> abilities;

    SkillType(String displayName, Material icon, int slot, String symbol,
              String description, List<Ability> abilities) {
        this.displayName = displayName;
        this.icon = icon;
        this.slot = slot;
        this.symbol = symbol;
        this.description = description;
        this.abilities = abilities;
    }

    public String getDisplayName() { return displayName; }
    public Material getIcon() { return icon; }
    public int getSlot() { return slot; }
    public String getSymbol() { return symbol; }
    public String getDescription() { return description; }
    public List<Ability> getAbilities() { return abilities; }

    /** Заголовок вида [⛏] Шахтёр в цветах меню. */
    public String title() {
        return "§c[" + symbol + "] §6" + displayName;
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
