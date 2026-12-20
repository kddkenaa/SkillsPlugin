package dev.skills;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class SkillListener implements Listener {

    private final SkillsPlugin plugin;

    /** Блоки, поставленные игроками (чтобы не фармить опыт ставя и ломая). */
    private final Set<String> placed = new HashSet<>();
    /** Последний игрок, открывший варочную стойку. */
    private final Map<String, UUID> brewers = new HashMap<>();

    private static final Set<Material> CROPS = EnumSet.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.NETHER_WART);

    public SkillListener(SkillsPlugin plugin) {
        this.plugin = plugin;
    }

    private static String key(Location l) {
        return l.getWorld().getName() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
    }

    private static boolean isOre(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private static int oreXp(Material m) {
        String n = m.name();
        if (n.contains("DIAMOND") || n.contains("EMERALD")) return 15;
        if (m == Material.ANCIENT_DEBRIS) return 25;
        if (n.contains("LAPIS") || n.contains("GOLD")) return 6;
        if (n.contains("IRON") || n.contains("REDSTONE")) return 5;
        if (n.contains("COAL") || n.contains("COPPER")) return 3;
        return 4;
    }

    // ---------- отслеживание поставленных блоков ----------
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Material m = e.getBlockPlaced().getType();
        if (isOre(m) || CROPS.contains(m) || m == Material.MELON || m == Material.PUMPKIN) {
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
        String k = key(b.getLocation());
        boolean wasPlaced = placed.remove(k);
        ItemStack tool = p.getInventory().getItemInMainHand();

        // Фермер: выросшие культуры, арбуз, тыква
        boolean grownCrop = false;
        if (CROPS.contains(m) && b.getBlockData() instanceof Ageable a) {
            grownCrop = a.getAge() >= a.getMaximumAge();
        }
        boolean gourd = (m == Material.MELON || m == Material.PUMPKIN);

        if ((grownCrop || gourd) && !wasPlaced) {
            plugin.addXp(p, SkillType.FARMER, gourd ? 3 : 5);
            if (plugin.roll(p, SkillType.FARMER)) {
                for (ItemStack drop : b.getDrops(tool, p)) {
                    b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), drop);
                }
            }
            return;
        }

        // Шахтёр: руды
        if (isOre(m) && !wasPlaced) {
            plugin.addXp(p, SkillType.MINER, oreXp(m));
            boolean silk = tool.containsEnchantment(Enchantment.SILK_TOUCH);
            if (!silk && plugin.roll(p, SkillType.MINER)) {
                for (ItemStack drop : b.getDrops(tool, p)) {
                    b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), drop);
                }
            }
        }
    }

    // ---------- ЛУЧНИК ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArrowHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof AbstractArrow arrow) || arrow instanceof Trident) return;
        if (!(arrow.getShooter() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) return;
        if (target.equals(p)) return;

        double pct = plugin.bonus(p, SkillType.ARCHER);
        if (pct > 0) e.setDamage(e.getDamage() * (1.0 + pct / 100.0));
        plugin.addXp(p, SkillType.ARCHER, 2 + (int) Math.min(10, e.getFinalDamage()));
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
        plugin.addXp(p, SkillType.ALCHEMIST, 6 * count);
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
        plugin.addXp(p, SkillType.ENCHANTER, cost * 3 + e.getEnchantsToAdd().size());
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
        plugin.addXp(p, SkillType.FISHER, fish ? 10 : 20);
        if (plugin.roll(p, SkillType.FISHER)) {
            p.getWorld().dropItem(p.getLocation(), stack.clone());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.saveData();
    }
}
