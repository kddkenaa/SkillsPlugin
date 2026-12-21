package dev.skills;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Все меню плагина: главное, навык (путь уровней), способности, источники опыта. */
public class Menus implements Listener {

    // слоты в меню навыка (54)
    private static final int S_BACK = 0, S_ABILITIES = 3, S_SOURCES = 5, S_INFO = 49;
    // слоты в меню способностей (36)
    private static final int A_BACK = 27, A_ACTIVE = 22;
    // слоты в меню источников опыта (54)
    private static final int X_BACK = 45, X_PREV = 48, X_PAGE = 49, X_NEXT = 50;
    private static final int[] SOURCE_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private final SkillsPlugin plugin;

    public Menus(SkillsPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------- держатели инвентарей ----------------

    public static final class MainHolder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class SkillHolder implements InventoryHolder {
        final SkillType type;
        Inventory inv;
        SkillHolder(SkillType type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class AbilityHolder implements InventoryHolder {
        final SkillType type;
        Inventory inv;
        AbilityHolder(SkillType type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class SourcesHolder implements InventoryHolder {
        final SkillType type;
        final int page;
        Inventory inv;
        SourcesHolder(SkillType type, int page) { this.type = type; this.page = page; }
        @Override public Inventory getInventory() { return inv; }
    }

    // ---------------- помощники ----------------

    public static String roman(int n) {
        if (n <= 0) return "0";
        int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] s = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length; i++) {
            while (n >= v[i]) { sb.append(s[i]); n -= v[i]; }
        }
        return sb.toString();
    }

    /** §r в начале убирает курсив, который Minecraft ставит на кастомные названия. */
    private static String n(String s) { return "§r" + s; }

    private static ItemStack item(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (name != null) meta.setDisplayName(n(name));
        if (lore != null && !lore.isEmpty()) {
            List<String> l = new ArrayList<>();
            for (String s : lore) l.add(n(s));
            meta.setLore(l);
        }
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(" ");
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack backButton() {
        return item(Material.SPECTRAL_ARROW, "§cНазад", List.of("§7Вернуться в предыдущее меню"));
    }

    private static void fill(Inventory inv, Material m) {
        ItemStack p = pane(m);
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, p);
    }

    private static String bar(double frac) {
        int total = 16;
        int g = (int) Math.floor(frac * total);
        if (g > total) g = total;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < total; i++) {
            if (i < g) sb.append("§a■");
            else if (i == g && g < total && frac * total - g > 0) sb.append("§e■");
            else sb.append("§7■");
        }
        return sb.toString();
    }

    private static String pct(double frac) {
        return String.format(Locale.US, "%.2f", frac * 100.0);
    }

    /** Предметы появляются по одному (или пачками) с лёгким звуком. */
    private static void animate(SkillsPlugin plugin, Player p, Inventory inv, List<Integer> slots,
                                Map<Integer, ItemStack> items, long period, int perTick) {
        new BukkitRunnable() {
            int i = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.getOpenInventory().getTopInventory() != inv) {
                    cancel();
                    return;
                }
                for (int k = 0; k < perTick && i < slots.size(); k++) {
                    int s = slots.get(i++);
                    inv.setItem(s, items.get(s));
                }
                p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.35f, 0.8f + Math.min(i, 24) * 0.03f);
                if (i >= slots.size()) cancel();
            }
        }.runTaskTimer(plugin, 2L, period);
    }

    // ---------------- главное меню ----------------

    public static void openMain(SkillsPlugin plugin, Player p) {
        MainHolder h = new MainHolder();
        Inventory inv = Bukkit.createInventory(h, 45, "§8Ваши навыки");
        h.inv = inv;

        ItemStack red = pane(Material.RED_STAINED_GLASS_PANE);
        ItemStack orange = pane(Material.ORANGE_STAINED_GLASS_PANE);
        for (int i = 0; i < 45; i++) {
            int row = i / 9, col = i % 9;
            boolean border = col == 0 || col == 8 || ((row == 0 || row == 4) && (col == 1 || col == 7));
            inv.setItem(i, border ? red : orange);
        }
        inv.setItem(13, infoHead(p));
        p.openInventory(inv);

        List<Integer> slots = new ArrayList<>();
        Map<Integer, ItemStack> items = new HashMap<>();
        for (SkillType t : SkillType.values()) {
            slots.add(t.getSlot());
            items.put(t.getSlot(), skillIcon(plugin, p, t, true));
        }
        animate(plugin, p, inv, slots, items, 4L, 1);
    }

    private static ItemStack infoHead(Player p) {
        ItemStack it = item(Material.PLAYER_HEAD, "§6[✪] §eНавыки", List.of(
                "§7Улучшайте навыки выполняя определенные действия,",
                "§7и получите много новых возможностей!",
                "",
                "§eНажми на навык, §fчто бы посмотреть прогресс"));
        ItemMeta meta = it.getItemMeta();
        if (meta instanceof SkullMeta sm) {
            sm.setOwningPlayer(p);
            it.setItemMeta(sm);
        }
        return it;
    }

    /** Иконка навыка: название с уровнем, способности, прогресс. */
    private static ItemStack skillIcon(SkillsPlugin plugin, Player p, SkillType t, boolean hint) {
        PlayerSkills ps = plugin.get(p.getUniqueId());
        int lvl = ps.getLevel(t);
        double xp = ps.getXp(t);
        boolean maxed = lvl >= SkillPath.MAX;

        List<String> lore = new ArrayList<>();
        lore.add("§7" + t.getDescription());
        lore.add("");
        lore.add("§7Уровни способностей:");
        for (Ability a : t.getAbilities()) {
            int al = a.levelFor(lvl);
            if (al > 0) {
                lore.add("  §6" + a.name() + " §e" + roman(al) + " §8(§7"
                        + a.shortText(Ability.fmt(a.value(al))) + "§8)");
            } else {
                lore.add("  §8" + a.name() + " (откроется на " + roman(a.firstLevel()) + " ур.)");
            }
        }
        lore.add("");
        if (maxed) {
            lore.add("§6Максимальный уровень");
        } else {
            int need = plugin.xpForNext(lvl);
            double frac = Math.min(1.0, xp / need);
            lore.add("§7Прогресс до уровня: §f" + roman(lvl + 1) + "§7: §e" + pct(frac) + "%");
            lore.add(bar(frac));
            lore.add("§f" + XpTable.fmt(xp) + "§7/§f" + need + " §7Опыт");
        }
        if (hint) {
            lore.add("");
            lore.add("§eНажми, §fчто бы посмотреть прогресс");
        }
        return item(t.getIcon(), t.title() + " §b" + roman(lvl), lore);
    }

    // ---------------- меню навыка ----------------

    public static void openSkill(SkillsPlugin plugin, Player p, SkillType t) {
        SkillHolder h = new SkillHolder(t);
        Inventory inv = Bukkit.createInventory(h, 54, t.title());
        h.inv = inv;
        fill(inv, Material.GRAY_STAINED_GLASS_PANE);

        inv.setItem(S_BACK, backButton());
        inv.setItem(S_ABILITIES, item(Material.ENDER_EYE, "§6[❀] §eСкиллы", List.of(
                "§7Прокачивая уровень навыка, вы так же открываете",
                "§7новые §eПассивные §7и §6Активные способности§7!",
                "",
                "§eНажми, §fчто-бы увидеть список способностей")));
        inv.setItem(S_SOURCES, item(Material.EXPERIENCE_BOTTLE, "§a[✦] Источники опыта", List.of(
                "§fЗдесь указаны все способы,",
                "§fс помощью которых можно получать опыт",
                "§fдля прокачки навыков",
                "",
                "§eНажми, §fчтобы посмотреть")));
        inv.setItem(S_INFO, skillIcon(plugin, p, t, false));
        p.openInventory(inv);

        int cur = plugin.get(p.getUniqueId()).getLevel(t);
        List<Integer> slots = new ArrayList<>();
        Map<Integer, ItemStack> items = new HashMap<>();
        for (int level = 1; level <= SkillPath.MAX; level++) {
            int slot = SkillPath.SLOTS[level - 1];
            slots.add(slot);
            items.put(slot, levelPane(t, level, cur));
        }
        animate(plugin, p, inv, slots, items, 1L, 1);
    }

    private static ItemStack levelPane(SkillType t, int level, int cur) {
        boolean reached = level <= cur;
        boolean now = level == cur;
        Material m = now ? Material.YELLOW_STAINED_GLASS_PANE
                : reached ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
        String color = now ? "§e" : reached ? "§a" : "§c";

        List<String> lore = new ArrayList<>();
        lore.add("");
        boolean any = false;
        for (Ability a : t.getAbilities()) {
            for (int k = 1; k <= a.maxLevel(); k++) {
                if (a.unlockAt(k) == level) {
                    any = true;
                    lore.add("§6" + a.name() + " §a" + (k == 1 ? "Разблокировка способности"
                            : "Улучшение до " + roman(k)));
                    lore.add("§7  " + a.longText(Ability.fmt(a.value(k))));
                }
            }
        }
        Spell sp = t.getSpell();
        if (sp != null && sp.unlockLevel() == level) {
            any = true;
            lore.add("§d★ Активная способность: §f" + sp.name());
        }
        if (!any) lore.add("§8Новых способностей нет");
        lore.add("");
        lore.add("§7Награда:");
        for (String r : Rewards.describe(t, level)) lore.add("§7  • " + r);
        lore.add("");
        lore.add(reached ? "§aРазблокировано" : "§cЗаблокировано");
        String name = color + "Уровень: " + level + (now ? " §7(текущий)" : "");
        return item(m, name, lore);
    }

    // ---------------- меню способностей ----------------

    public static void openAbilities(SkillsPlugin plugin, Player p, SkillType t) {
        AbilityHolder h = new AbilityHolder(t);
        Inventory inv = Bukkit.createInventory(h, 36, t.title() + " §6способности");
        h.inv = inv;
        fill(inv, Material.GRAY_STAINED_GLASS_PANE);
        inv.setItem(A_BACK, backButton());
        p.openInventory(inv);

        int lvl = plugin.get(p.getUniqueId()).getLevel(t);
        List<Ability> list = t.getAbilities();
        int start = 13 - list.size() / 2;

        List<Integer> slots = new ArrayList<>();
        Map<Integer, ItemStack> items = new HashMap<>();
        for (int i = 0; i < list.size(); i++) {
            Ability a = list.get(i);
            int al = a.levelFor(lvl);
            List<String> lore = new ArrayList<>();
            ItemStack it;
            if (al > 0) {
                lore.add("§7Уровень: §b" + al);
                lore.add("");
                if (al < a.maxLevel()) {
                    lore.add("§7Следующее улучшение на " + t.title() + " §b" + roman(a.unlockAt(al + 1)));
                    lore.add("§7  " + a.longText(Ability.fmt(a.value(al)) + "→" + Ability.fmt(a.value(al + 1))));
                } else {
                    lore.add("§6Максимальный уровень способности");
                    lore.add("§7  " + a.longText(Ability.fmt(a.value(al))));
                }
                lore.add("");
                lore.add("§aРазблокировано");
                it = item(Material.LIGHT_BLUE_DYE, "§b" + a.name(), lore);
            } else {
                lore.add("§7Откроется на уровне навыка §f" + roman(a.firstLevel()));
                lore.add("§7  " + a.longText(Ability.fmt(a.value(1))));
                lore.add("");
                lore.add("§cЗаблокировано");
                it = item(Material.GRAY_DYE, "§7" + a.name(), lore);
            }
            slots.add(start + i);
            items.put(start + i, it);
        }
        if (t.getSpell() != null) {
            slots.add(A_ACTIVE);
            items.put(A_ACTIVE, spellItem(plugin, p, t));
        }
        animate(plugin, p, inv, slots, items, 2L, 1);
    }

    private static ItemStack spellItem(SkillsPlugin plugin, Player p, SkillType t) {
        Spell sp = t.getSpell();
        int lvl = plugin.get(p.getUniqueId()).getLevel(t);
        boolean open = lvl >= sp.unlockLevel();
        List<String> lore = new ArrayList<>();
        lore.add("§7Тип: §dАктивная способность");
        lore.add("");
        for (String l : sp.lines()) lore.add("§7" + l);
        lore.add("");
        lore.add("§7Перезарядка: §f" + sp.cooldownSec() + " с");
        lore.add("§7Применение: §fShift + F §7(" + sp.hint() + ")");
        lore.add("§7Или команда: §f/skills cast " + t.name().toLowerCase());
        lore.add("");
        if (open) {
            long left = Spells.remainingSec(p, t);
            lore.add(left > 0 ? "§eПерезарядка: §f" + left + " с" : "§aДоступно");
        } else {
            lore.add("§7Откроется на уровне навыка §f" + roman(sp.unlockLevel()));
            lore.add("§cЗаблокировано");
        }
        return item(open ? Material.NETHER_STAR : Material.GRAY_DYE,
                (open ? "§d§l" : "§8") + sp.name(), lore);
    }

    // ---------------- меню источников опыта ----------------

    public static void openSources(SkillsPlugin plugin, Player p, SkillType t, int requestedPage) {
        List<XpTable.Source> all = XpTable.sources(t);
        int per = SOURCE_SLOTS.length;
        int pages = Math.max(1, (all.size() + per - 1) / per);
        final int page = Math.max(0, Math.min(pages - 1, requestedPage));

        SourcesHolder h = new SourcesHolder(t, page);
        Inventory inv = Bukkit.createInventory(h, 54, t.title() + " XP источники (" + (page + 1) + "/" + pages + ")");
        h.inv = inv;
        fill(inv, Material.GRAY_STAINED_GLASS_PANE);
        inv.setItem(X_BACK, backButton());
        if (page > 0) inv.setItem(X_PREV, item(Material.ARROW, "§eПредыдущая страница", null));
        if (page < pages - 1) inv.setItem(X_NEXT, item(Material.ARROW, "§eСледующая страница", null));
        inv.setItem(X_PAGE, item(Material.HOPPER, "§7Страница §f" + (page + 1) + "§7/§f" + pages,
                List.of("§7Навык: " + t.title())));
        p.openInventory(inv);

        List<Integer> slots = new ArrayList<>();
        Map<Integer, ItemStack> items = new HashMap<>();
        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= all.size()) break;
            XpTable.Source s = all.get(idx);
            ItemStack src = item(s.icon(), s.label(), List.of("§7Опыт: §a" + s.xpText()));
            if (s.color() != null && src.getItemMeta() instanceof PotionMeta pm) {
                pm.setColor(Color.fromRGB(s.color()));
                src.setItemMeta(pm);
            }
            items.put(SOURCE_SLOTS[i], src);
            slots.add(SOURCE_SLOTS[i]);
        }
        animate(plugin, p, inv, slots, items, 1L, 3);
    }

    // ---------------- клики ----------------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        InventoryHolder holder = e.getView().getTopInventory().getHolder();
        boolean ours = holder instanceof MainHolder || holder instanceof SkillHolder
                || holder instanceof AbilityHolder || holder instanceof SourcesHolder;
        if (!ours) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        ItemStack cur = e.getCurrentItem();
        if (cur == null || cur.getType() == Material.AIR) return;
        int slot = e.getSlot();

        if (holder instanceof MainHolder) {
            SkillType t = SkillType.bySlot(slot);
            if (t != null && cur.getType() == t.getIcon()) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSkill(plugin, p, t));
            }
        } else if (holder instanceof SkillHolder sh) {
            if (slot == S_BACK) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openMain(plugin, p));
            } else if (slot == S_ABILITIES) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openAbilities(plugin, p, sh.type));
            } else if (slot == S_SOURCES) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSources(plugin, p, sh.type, 0));
            }
        } else if (holder instanceof AbilityHolder ah) {
            if (slot == A_BACK) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSkill(plugin, p, ah.type));
            }
        } else if (holder instanceof SourcesHolder xh) {
            if (slot == X_BACK) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSkill(plugin, p, xh.type));
            } else if (slot == X_PREV && cur.getType() == Material.ARROW) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSources(plugin, p, xh.type, xh.page - 1));
            } else if (slot == X_NEXT && cur.getType() == Material.ARROW) {
                click(p);
                Bukkit.getScheduler().runTask(plugin, () -> openSources(plugin, p, xh.type, xh.page + 1));
            }
        }
    }

    private static void click(Player p) {
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder holder = e.getView().getTopInventory().getHolder();
        if (holder instanceof MainHolder || holder instanceof SkillHolder
                || holder instanceof AbilityHolder || holder instanceof SourcesHolder) {
            e.setCancelled(true);
        }
    }
}
