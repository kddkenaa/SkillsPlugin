package dev.skills;

import org.bukkit.Bukkit;
import org.bukkit.Material;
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

import java.util.ArrayList;
import java.util.List;

public class SkillsMenu implements Listener {

    private static final String TITLE = "§8Ваши навыки";
    private static final int LOCKED_SLOT = 13;

    private final SkillsPlugin plugin;

    public SkillsMenu(SkillsPlugin plugin) {
        this.plugin = plugin;
    }

    public static class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }

    public static void open(SkillsPlugin plugin, Player p) {
        Inventory inv = Bukkit.createInventory(new Holder(), 45, TITLE);

        ItemStack red = pane(Material.RED_STAINED_GLASS_PANE);
        ItemStack orange = pane(Material.ORANGE_STAINED_GLASS_PANE);

        for (int i = 0; i < 45; i++) {
            int row = i / 9, col = i % 9;
            boolean border = col == 0 || col == 8 || ((row == 0 || row == 4) && (col == 1 || col == 7));
            inv.setItem(i, border ? red : orange);
        }

        PlayerSkills ps = plugin.get(p.getUniqueId());
        for (SkillType t : SkillType.values()) {
            inv.setItem(t.getSlot(), skillItem(plugin, ps, t));
        }

        ItemStack locked = new ItemStack(Material.GRAY_SHULKER_BOX);
        ItemMeta lm = locked.getItemMeta();
        lm.setDisplayName("§7§l???");
        List<String> ll = new ArrayList<>();
        ll.add("§8Новый навык появится позже");
        lm.setLore(ll);
        locked.setItemMeta(lm);
        inv.setItem(LOCKED_SLOT, locked);

        p.openInventory(inv);
    }

    private static ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(" ");
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack skillItem(SkillsPlugin plugin, PlayerSkills ps, SkillType t) {
        int lvl = ps.getLevel(t);
        int xp = ps.getXp(t);
        int max = plugin.getMaxLevel();
        boolean maxed = lvl >= max;
        int need = maxed ? 0 : plugin.xpForNext(lvl);

        ItemStack it = new ItemStack(t.getIcon());
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(t.getColor() + "§l" + t.getDisplayName());

        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add("§7Уровень: §f" + lvl + " §8/ §f" + max);
        if (maxed) {
            lore.add("§7Опыт: §6МАКСИМУМ");
            lore.add(bar(1.0));
        } else {
            lore.add("§7Опыт: §f" + xp + " §8/ §f" + need);
            lore.add(bar((double) xp / need));
        }
        lore.add("");
        lore.add("§6Бонус:");
        lore.add("§7" + t.getBonusName() + ": §a" + fmt(t.bonusPercent(lvl)) + "%");
        if (!maxed) {
            lore.add("§7След. уровень: §a" + fmt(t.bonusPercent(lvl + 1)) + "%");
        }
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private static String bar(double frac) {
        int total = 20;
        int filled = (int) Math.round(Math.max(0, Math.min(1, frac)) * total);
        StringBuilder sb = new StringBuilder("§a");
        for (int i = 0; i < total; i++) {
            if (i == filled) sb.append("§7");
            sb.append("|");
        }
        return sb.toString();
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.format(java.util.Locale.US, "%.1f", d);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }
}
