package dev.skills;

import org.bukkit.Material;

import java.util.List;

public enum SkillType {
    FARMER("Фермер", Material.DIAMOND_HOE, 20, "❀",
            "Собирайте урожай, что бы прокачивать навык",
            List.of(
                    new Ability("Щедрый урожай", 2, 5, 5, 3, 3,
                            "{v}% 2х Урожай", "Шанс {v}% удвоить выпадаемый урожай"),
                    new Ability("Опытный фермер", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Сытный урожай", 4, 5, 5, 1, 1,
                            "+{v} Сытость", "+{v} к сытости от любой съеденной еды"),
                    new Ability("Семенной запас", 5, 5, 5, 5, 5,
                            "{v}% Доп. семена", "Шанс {v}% получить семена при сборе урожая"),
                    new Ability("Лёгкая поступь", 6, 5, 5, 20, 20,
                            "{v}% Защита грядок", "Шанс {v}% не растоптать грядку")),
            new Spell("Благодать урожая", 8, 45, "мотыга в руке",
                    List.of("Ускоряет рост культур в радиусе 6 блоков", "вокруг вас."))),

    MINER("Шахтёр", Material.IRON_PICKAXE, 21, "⛏",
            "Добывайте ископаемые, что бы прокачивать навык",
            List.of(
                    new Ability("Удачливый шахтер", 2, 5, 5, 3, 3,
                            "{v}% 2х Добыча", "Шанс {v}% удвоить выпадаемые ресурсы с руд"),
                    new Ability("Опытный шахтер", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Дробитель шахт", 4, 5, 5, 3, 3,
                            "+{v}% Урон от кирки", "+{v}% урона при ударе киркой"),
                    new Ability("Терминатор", 5, 5, 5, 1, 1,
                            "+{v} Стойкость", "+{v} к уровню прочности кирки"),
                    new Ability("Закалённая броня", 6, 5, 5, 3, 3,
                            "{v}% Нет потери прочности", "Шанс {v}% не повредить броню при уроне")),
            new Spell("Шахтёрский порыв", 10, 60, "кирка в руке",
                    List.of("Ускорение копания III и ночное зрение", "на 20 секунд."))),

    ARCHER("Лучник", Material.BOW, 22, "➶",
            "Попадайте стрелами по целям, что бы прокачивать навык",
            List.of(
                    new Ability("Меткий стрелок", 2, 5, 5, 3, 3,
                            "+{v}% Урон стрел", "+{v}% урона от стрел"),
                    new Ability("Опытный лучник", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Бесконечный колчан", 4, 5, 5, 3, 3,
                            "{v}% Без расхода", "Шанс {v}% не потратить стрелу при выстреле"),
                    new Ability("Дальний выстрел", 5, 5, 5, 5, 5,
                            "+{v}% Урон с 20+ блоков", "+{v}% урона при попадании с 20+ блоков"),
                    new Ability("Кровь охотника", 6, 5, 5, 5, 5,
                            "{v}% Лечение", "Шанс {v}% вылечить 1 сердце при попадании")),
            new Spell("Град стрел", 10, 40, "лук или арбалет в руке",
                    List.of("Выпускает залп из 10 стрел в направлении", "взгляда. Стрелы не тратятся."))),

    ALCHEMIST("Алхимик", Material.POTION, 23, "⚗",
            "Варите зелья, что бы прокачивать навык",
            List.of(
                    new Ability("Щедрый алхимик", 2, 5, 5, 3, 3,
                            "{v}% Доп. зелье", "Шанс {v}% получить лишнее зелье при варке"),
                    new Ability("Опытный алхимик", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Долгий эффект", 4, 5, 5, 10, 10,
                            "+{v}% Время зелий", "+{v}% к длительности выпитых зелий"),
                    new Ability("Защитный барьер", 5, 5, 5, 1, 1,
                            "+{v} Поглощение", "Выпив зелье, вы получаете +{v} сердец поглощения"),
                    new Ability("Огнеупорный алхимик", 6, 5, 5, 10, 10,
                            "-{v}% Урон от огня", "-{v}% урона от огня и лавы")),
            new Spell("Эликсир жизни", 12, 60, "зелье, бутылка или огненный порошок в руке",
                    List.of("Снимает вредные эффекты, даёт регенерацию III", "на 10 секунд и 4 сердца поглощения."))),

    ENCHANTER("Зачарователь", Material.ENCHANTING_TABLE, 24, "✦",
            "Зачаровывайте предметы, что бы прокачивать навык",
            List.of(
                    new Ability("Экономный чародей", 2, 5, 5, 3, 3,
                            "{v}% Возврат уровней", "Шанс {v}% вернуть уровни опыта при зачаровании"),
                    new Ability("Опытный чародей", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Кладезь знаний", 4, 5, 5, 10, 10,
                            "+{v}% Опыт Minecraft", "+{v}% к обычному опыту (шарики опыта)"),
                    new Ability("Двойное чарование", 5, 5, 5, 3, 3,
                            "{v}% Доп. чары", "Шанс {v}% получить лишнее зачарование"),
                    new Ability("Магический щит", 6, 5, 5, 5, 5,
                            "-{v}% Урон от магии", "-{v}% урона от магии, яда и иссушения")),
            new Spell("Чародейская волна", 12, 45, "книга или лазурит в руке",
                    List.of("Магический импульс бьёт враждебных существ", "в радиусе 6 блоков (8 урона) и отбрасывает их."))),

    FISHER("Рыбак", Material.FISHING_ROD, 31, "⚓",
            "Ловите рыбу, что бы прокачивать навык",
            List.of(
                    new Ability("Удачливый рыбак", 2, 5, 5, 3, 3,
                            "{v}% 2х Улов", "Шанс {v}% удвоить улов"),
                    new Ability("Опытный рыбак", 3, 5, 5, 10, 10,
                            "+{v}% ОПЫТ", "+{v}% опыта навыка"),
                    new Ability("Быстрая поклёвка", 4, 5, 5, 10, 10,
                            "-{v}% Время ловли", "Рыба клюёт на {v}% быстрее"),
                    new Ability("Рыбная диета", 5, 5, 5, 1, 1,
                            "+{v} Сытость от рыбы", "+{v} к сытости от съеденной рыбы"),
                    new Ability("Дары глубин", 6, 5, 5, 2, 2,
                            "{v}% Доп. дар", "Шанс {v}% получить дополнительный дар глубин")),
            new Spell("Благословение моря", 8, 120, "удочка в руке",
                    List.of("Удача II, подводное дыхание и грация дельфина", "на 90 секунд.")));

    private final String displayName;
    private final Material icon;
    private final int slot;
    private final String symbol;
    private final String description;
    private final List<Ability> abilities;
    private final Spell spell;

    SkillType(String displayName, Material icon, int slot, String symbol,
              String description, List<Ability> abilities, Spell spell) {
        this.displayName = displayName;
        this.icon = icon;
        this.slot = slot;
        this.symbol = symbol;
        this.description = description;
        this.abilities = abilities;
        this.spell = spell;
    }

    public String getDisplayName() { return displayName; }
    public Material getIcon() { return icon; }
    public int getSlot() { return slot; }
    public String getSymbol() { return symbol; }
    public String getDescription() { return description; }
    public List<Ability> getAbilities() { return abilities; }
    public Spell getSpell() { return spell; }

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
