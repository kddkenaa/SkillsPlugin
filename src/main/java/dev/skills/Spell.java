package dev.skills;

import java.util.List;

/** null у навыка = активной способности нет. Активная способность навыка (спелл). Применяется Shift + F с предметом навыка в руке. */
public record Spell(String name, int unlockLevel, int cooldownSec, String hint, List<String> lines) {}
