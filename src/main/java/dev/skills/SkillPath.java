package dev.skills;

import java.util.ArrayList;
import java.util.List;

/** Змейка из панелей уровней в меню навыка (строки 1-4 инвентаря 9x6). */
public final class SkillPath {

    public static final int[] SLOTS = build();
    public static final int MAX = SLOTS.length;

    private SkillPath() {}

    private static int[] build() {
        List<Integer> p = new ArrayList<>();
        for (int c = 0; c <= 8; c += 2) {
            boolean down = (c / 2) % 2 == 0;       // колонки 0,4,8 - вниз; 2,6 - вверх
            if (down) for (int r = 1; r <= 4; r++) p.add(r * 9 + c);
            else for (int r = 4; r >= 1; r--) p.add(r * 9 + c);
            if (c < 8) {
                // соединитель к следующей колонке
                int row = down ? 4 : 1;
                p.add(row * 9 + c + 1);
            }
        }
        int[] a = new int[p.size()];
        for (int i = 0; i < a.length; i++) a[i] = p.get(i);
        return a;
    }
}
