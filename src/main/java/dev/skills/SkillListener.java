package dev.skills;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class SkillListener implements Listener {

    private final SkillsPlugin plugin;

    /** Блоки, поставленные игроками (ограниченный по размеру список) - за них нет опыта. */
    private final Set<String> placed = Collections.newSetFromMap(
            new LinkedHashMap<String, Boolean>(16, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > 200_000;
                }
            });

    /** Последний игрок, открывший варочную стойку. */
    private final Map<String, UUID> brewers = new HashMap<>();

    // индексы способностей шахтёра в SkillType.MINER
    private static final int M_LUCKY = 0, M_XP = 1, M_CRUSHER = 2, M_TERMINATOR = 3, M_ARMOR = 4;

    public SkillListener(SkillsPlugin plugin) {
        this.plugin = plugin;
    }

    private static String key(Location l) {
        return l.getWorld().getName() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
    }

    private static boolean isOre(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private static boolean isPickaxe(ItemStack it) {
        return it != null && it.getType().name().endsWith("_PICKAXE");
    }

    // ---------- отслеживание поставленных блоков ----------
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Material m = e.getBlockPlaced().getType();
        if (XpTable.farmerXp(m) > 0 || Tag.MINEABLE_PICKAXE.isTagged(m)) {
            placed.add(key(e.getBlockPlaced().getLocation()));
        }
    }

    // ---------- ФЕРМЕР и ШАХТЁР ----------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() != GameMode.SURVIVAL) return;
        Block b = e.getBlock();
        Material m = b.getType();
        boolean wasPlaced = placed.remove(key(b.getLocation()));
        ItemStack tool = p.getInventory().getItemInMainHand();

        // Фермер
        double farmXp = XpTable.farmerXp(m);
        if (farmXp > 0) {
            boolean ready = true;
            if (b.getBlockData() instanceof Ageable a) ready = a.getAge() >= a.getMaximumAge();
            if (ready && !wasPlaced) {
                plugin.addXp(p, SkillType.FARMER, farmXp);
                if (plugin.roll(p, SkillType.FARMER)) dropAgain(b, tool, p);
            }
            return;
        }

        // Шахтёр: любые блоки, добываемые киркой
        if (isPickaxe(tool) && Tag.MINEABLE_PICKAXE.isTagged(m) && !wasPlaced) {
            double xp = XpTable.minerXp(m);
            if (xp > 0) {
                xp *= 1.0 + plugin.abilityValue(p, SkillType.MINER, M_XP) / 100.0;
                plugin.addXp(p, SkillType.MINER, xp);
            }
            boolean silk = tool.containsEnchantment(Enchantment.SILK_TOUCH);
            if (isOre(m) && !silk && plugin.roll(p, SkillType.MINER)) dropAgain(b, tool, p);
        }
    }

    private static void dropAgain(Block b, ItemStack tool, Player p) {
        for (ItemStack drop : b.getDrops(tool, p)) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), drop);
        }
    }

    // ---------- ЛУЧНИК + Дробитель шахт ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) return;

        // стрелы
        if (e.getDamager() instanceof AbstractArrow arrow && !(arrow instanceof Trident)) {
            if (!(arrow.getShooter() instanceof Player p) || target.equals(p)) return;
            double pct = plugin.bonus(p, SkillType.ARCHER);
            if (pct > 0) e.setDamage(e.getDamage() * (1.0 + pct / 100.0));
            plugin.addXp(p, SkillType.ARCHER, XpTable.ARCHER_BASE + Math.min(10, e.getFinalDamage()));
            return;
        }

        // удар киркой
        if (e.getDamager() instanceof Player p && isPickaxe(p.getInventory().getItemInMainHand())) {
            double pct = plugin.abilityValue(p, SkillType.MINER, M_CRUSHER);
            if (pct > 0) e.setDamage(e.getDamage() * (1.0 + pct / 100.0));
        }
    }

    // ---------- Терминатор (+стойкость кирки) и Закалённая броня ----------
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent e) {
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        String n = it.getType().name();

        if (n.endsWith("_PICKAXE")) {
            double extra = plugin.abilityValue(p, SkillType.MINER, M_TERMINATOR);
            if (extra > 0) {
                int u = it.getEnchantmentLevel(Enchantment.UNBREAKING);
                double cancel = 1.0 - (u + 1.0) / (u + 1.0 + extra);
                if (Math.random() < cancel) e.setCancelled(true);
            }
        } else if (n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE")
                || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS")) {
            if (SkillsPlugin.chance(plugin.abilityValue(p, SkillType.MINER, M_ARMOR))) {
                e.setCancelled(true);
            }
        }
    }

    // ---------- АЛХИМИК ----------
    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        if (e.getInventory() instanceof BrewerInventory bi && bi.getLocation() != null
                && e.getPlayer() instanceof Player p) {
            brewers.put(key(bi.getLocation()), p.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBrew(BrewEvent e) {
        UUID id = brewers.get(key(e.getBlock().getLocation()));
        if (id == null) return;
        Player p = org.bukkit.Bukkit.getPlayer(id);
        if (p == null) return;

        ItemStack sample = null;
        int count = 0;
        for (ItemStack it : e.getResults()) {
            if (it != null && it.getType() != Material.AIR) {
                count++;
                if (sample == null) sample = it.clone();
            }
        }
        if (count == 0) return;
        plugin.addXp(p, SkillType.ALCHEMIST, XpTable.ALCHEMIST_PER_POTION * count);
        if (sample != null && plugin.roll(p, SkillType.ALCHEMIST)) {
            ItemStack extra = sample;
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () ->
                    p.getInventory().addItem(extra).values()
                            .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest)));
        }
    }

    // ---------- ЗАЧАРОВАТЕЛЬ ----------
    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        Player p = e.getEnchanter();
        int cost = e.getExpLevelCost();
        plugin.addXp(p, SkillType.ENCHANTER, cost * XpTable.ENCHANTER_PER_COST + e.getEnchantsToAdd().size());
        if (plugin.roll(p, SkillType.ENCHANTER)) {
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> p.giveExpLevels(cost));
        }
    }

    // ---------- РЫБАК ----------
    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        if (!(e.getCaught() instanceof Item item)) return;
        Player p = e.getPlayer();
        ItemStack stack = item.getItemStack();
        Material m = stack.getType();
        boolean fish = m == Material.COD || m == Material.SALMON
                || m == Material.PUFFERFISH || m == Material.TROPICAL_FISH;
        plugin.addXp(p, SkillType.FISHER, fish ? XpTable.FISH : XpTable.FISH_OTHER);
        if (plugin.roll(p, SkillType.FISHER)) {
            p.getWorld().dropItem(p.getLocation(), stack.clone());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.saveData();
    }
}
