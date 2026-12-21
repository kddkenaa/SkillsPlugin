package dev.skills;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public class SkillListener implements Listener {

    private final SkillsPlugin plugin;

    /** Блоки, поставленные игроками (ограниченный по размеру список) - за них нет опыта. */
    private static final Set<String> placed = Collections.newSetFromMap(
            new LinkedHashMap<String, Boolean>(16, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > 200_000;
                }
            });

    /** Последний игрок, открывший варочную стойку. */
    private final Map<String, UUID> brewers = new HashMap<>();

    // Индексы пассивок в SkillType (порядок в списке abilities). 0 - главная, 1 - "+% опыта" у всех.
    private static final int M_RICH = 2, M_TERMINATOR = 3, M_VEIN = 4;
    private static final int F_FOOD = 2, F_ORBS = 3, F_GIANT = 4;
    private static final int A_FREE = 2, A_SNIPER = 3, A_HEAL = 4;
    private static final int AL_LONG = 2, AL_ABSORB = 3, AL_FIRE = 4;
    private static final int E_EXP = 2, E_EXTRA = 3, E_MAGIC = 4;
    private static final int FI_FAST = 2, FI_DIET = 3, FI_LUCK = 4;

    private static final Set<String> NO_EXTRA_ENCHANTS = Set.of("mending", "soul_speed", "swift_sneak",
            "wind_burst", "frost_walker", "binding_curse", "vanishing_curse");

    /** Игроки, у которых прямо сейчас ломается жила (чтобы она не запускала саму себя). */
    private final Set<UUID> veinMining = new HashSet<>();
    private static final int VEIN_LIMIT = 32;

    public SkillListener(SkillsPlugin plugin) {
        this.plugin = plugin;
    }

    private static String key(Location l) {
        return l.getWorld().getName() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
    }

    static boolean isPlaced(Block b) {
        return placed.contains(key(b.getLocation()));
    }

    private static boolean isOre(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private static boolean isPickaxe(ItemStack it) {
        return it != null && it.getType().name().endsWith("_PICKAXE");
    }

    private double val(Player p, SkillType t, int idx) {
        return plugin.abilityValue(p, t, idx);
    }

    private static void give(Player p, ItemStack it) {
        p.getInventory().addItem(it).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    // ---------- отслеживание поставленных блоков ----------
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Material m = e.getBlockPlaced().getType();
        // культуры не отслеживаем: их сажают специально и ждут роста
        boolean farm = XpTable.farmerXp(m) > 0 && !XpTable.isCrop(m);
        if (farm || XpTable.minerXp(m) > 0) {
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
            boolean ok;
            boolean crop = XpTable.isCrop(m);
            if (crop) {
                ok = true;
                if (b.getBlockData() instanceof Ageable a) ok = a.getAge() >= a.getMaximumAge();
            } else {
                ok = !wasPlaced;
            }
            if (ok) {
                plugin.gainXp(p, SkillType.FARMER, farmXp);
                if (plugin.roll(p, SkillType.FARMER)) dropAgain(b, tool, p);
                if (SkillsPlugin.chance(val(p, SkillType.FARMER, F_ORBS))) {
                    int orbs = 1 + (int) (Math.random() * 3);
                    b.getWorld().spawn(b.getLocation().add(0.5, 0.5, 0.5), ExperienceOrb.class,
                            o -> o.setExperience(orbs));
                }
                if (SkillsPlugin.chance(val(p, SkillType.FARMER, F_GIANT))) {
                    int extra = 2 + (int) (Math.random() * 3); // всего x3-x5
                    for (int i = 0; i < extra; i++) dropAgain(b, tool, p);
                    p.sendMessage("§6[Фермер] §fГигантский урожай! §ax" + (extra + 1));
                }
            }
            return;
        }

        // Шахтёр: блоки из списка "XP источники"
        double mineXp = XpTable.minerXp(m);
        if (mineXp > 0 && isPickaxe(tool) && !wasPlaced) {
            plugin.gainXp(p, SkillType.MINER, mineXp);
            boolean silk = tool.containsEnchantment(Enchantment.SILK_TOUCH);
            if (isOre(m) && !silk && plugin.roll(p, SkillType.MINER)) dropAgain(b, tool, p);
            if (isOre(m) && !veinMining.contains(p.getUniqueId())
                    && SkillsPlugin.chance(val(p, SkillType.MINER, M_VEIN))) {
                Bukkit.getScheduler().runTask(plugin, () -> breakVein(p, b, m));
            }
        }
    }

    // ---------- Фермер: «Жатва с посевом» ----------
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onReplant(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() != GameMode.SURVIVAL || !Spells.isReplantActive(p)) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!tool.getType().name().endsWith("_HOE")) return;
        Block b = e.getBlock();
        Material m = b.getType();
        if (!XpTable.isCrop(m) || !(b.getBlockData() instanceof Ageable age)
                || age.getAge() < age.getMaximumAge()) return;

        Material seed = seedFor(m);
        List<ItemStack> drops = new ArrayList<>(b.getDrops(tool, p));
        // одно семя на посадку берём из урожая, а если его там нет - из инвентаря
        boolean paid = false;
        for (ItemStack d : drops) {
            if (d.getType() == seed && d.getAmount() > 0) {
                d.setAmount(d.getAmount() - 1);
                paid = true;
                break;
            }
        }
        if (!paid) paid = p.getInventory().removeItem(new ItemStack(seed, 1)).isEmpty();
        if (!paid) return;

        e.setDropItems(false);
        for (ItemStack d : drops) {
            if (d.getAmount() > 0) b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), d);
        }
        age.setAge(0);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (b.getType() == Material.AIR) b.setBlockData(age);
        });
    }

    private static String oreType(Material m) {
        return m.name().replace("DEEPSLATE_", "");
    }

    /** Ломает все соприкасающиеся блоки той же руды (обычная и глубинная считаются одной). */
    private void breakVein(Player p, Block start, Material ore) {
        if (!p.isOnline()) return;
        String type = oreType(ore);
        Set<Block> seen = new HashSet<>();
        List<Block> vein = new ArrayList<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && vein.size() < VEIN_LIMIT) {
            Block c = queue.poll();
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        Block n = c.getRelative(x, y, z);
                        if (!seen.add(n) || !isOre(n.getType()) || !oreType(n.getType()).equals(type)
                                || placed.contains(key(n.getLocation()))) continue;
                        queue.add(n);
                        if (vein.size() < VEIN_LIMIT) vein.add(n);
                    }
                }
            }
        }
        if (vein.isEmpty()) return;

        veinMining.add(p.getUniqueId());
        try {
            for (Block n : vein) {
                if (!isPickaxe(p.getInventory().getItemInMainHand())) break; // кирка сломалась
                // как обычная добыча: дроп, прочность, опыт и защита регионов
                p.breakBlock(n);
            }
        } finally {
            veinMining.remove(p.getUniqueId());
        }
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1f);
        p.sendMessage("§6[Шахтёр] §fСработал §dЖильный удар§f!");
    }

    private static Material seedFor(Material crop) {
        return switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case NETHER_WART -> Material.NETHER_WART;
            case COCOA -> Material.COCOA_BEANS;
            default -> null;
        };
    }

    /** Ягоды собираются правым кликом - это отдельное событие. */
    @EventHandler(ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent e) {
        double xp = XpTable.harvestXp(e.getHarvestedBlock().getType());
        if (xp > 0) plugin.gainXp(e.getPlayer(), SkillType.FARMER, xp);
    }

    private static void dropAgain(Block b, ItemStack tool, Player p) {
        for (ItemStack drop : b.getDrops(tool, p)) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), drop);
        }
    }

    // ---------- Шахтёр: «Богатая порода» ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOreExp(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        if (!isOre(b.getType()) || e.getExpToDrop() <= 0 || placed.contains(key(b.getLocation()))
                || !isPickaxe(p.getInventory().getItemInMainHand())) return;
        double v = val(p, SkillType.MINER, M_RICH);
        if (v > 0) e.setExpToDrop((int) Math.round(e.getExpToDrop() * (1.0 + v / 100.0)));
    }

    // ---------- ЛУЧНИК ----------
    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (SkillsPlugin.chance(val(p, SkillType.ARCHER, A_FREE))) e.setConsumeItem(false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) return;

        // стрелы: опыт зависит от сложности цели
        if (e.getDamager() instanceof AbstractArrow arrow && !(arrow instanceof Trident)) {
            if (!(arrow.getShooter() instanceof Player p) || target.equals(p)) return;
            double pct = plugin.bonus(p, SkillType.ARCHER);
            if (p.getWorld().equals(target.getWorld())
                    && p.getLocation().distanceSquared(target.getLocation()) >= 400) {
                pct += val(p, SkillType.ARCHER, A_SNIPER);
            }
            if (pct > 0) e.setDamage(e.getDamage() * (1.0 + pct / 100.0));
            if (SkillsPlugin.chance(val(p, SkillType.ARCHER, A_HEAL))) heal(p, 2.0);
            plugin.gainXp(p, SkillType.ARCHER, XpTable.hitXp(target));
            return;
        }
    }

    private static void heal(Player p, double hp) {
        AttributeInstance ai = p.getAttribute(Attribute.MAX_HEALTH);
        double max = ai == null ? 20.0 : ai.getValue();
        p.setHealth(Math.min(max, p.getHealth() + hp));
    }

    // ---------- Алхимик (огонь) и Зачарователь (магия): снижение урона ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        double red = 0;
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> red = val(p, SkillType.ALCHEMIST, AL_FIRE);
            case MAGIC, POISON, WITHER, DRAGON_BREATH -> red = val(p, SkillType.ENCHANTER, E_MAGIC);
            default -> { }
        }
        if (red > 0) e.setDamage(e.getDamage() * (1.0 - Math.min(90.0, red) / 100.0));
    }

    // ---------- Терминатор (+стойкость кирки) и Закалённая броня ----------
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent e) {
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        String n = it.getType().name();

        if (n.endsWith("_PICKAXE")) {
            double extra = val(p, SkillType.MINER, M_TERMINATOR);
            if (extra > 0) {
                int u = it.getEnchantmentLevel(Enchantment.UNBREAKING);
                double cancel = 1.0 - (u + 1.0) / (u + 1.0 + extra);
                if (Math.random() < cancel) e.setCancelled(true);
            }
        }
    }

    // ---------- Еда и зелья: Фермер, Рыбак, Алхимик ----------
    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        Material m = e.getItem().getType();

        if (m == Material.POTION) {
            Map<PotionEffectType, Integer> before = new HashMap<>();
            for (PotionEffect pe : p.getActivePotionEffects()) before.put(pe.getType(), pe.getDuration());
            double ext = val(p, SkillType.ALCHEMIST, AL_LONG);
            double abs = val(p, SkillType.ALCHEMIST, AL_ABSORB);
            if (ext > 0 || abs > 0) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (ext > 0) {
                        for (PotionEffect pe : new ArrayList<>(p.getActivePotionEffects())) {
                            Integer old = before.get(pe.getType());
                            if (old == null || pe.getDuration() > old) {
                                int nd = (int) (pe.getDuration() * (1.0 + ext / 100.0));
                                p.addPotionEffect(new PotionEffect(pe.getType(), nd, pe.getAmplifier(),
                                        pe.isAmbient(), pe.hasParticles(), pe.hasIcon()));
                            }
                        }
                    }
                    if (abs > 0) p.setAbsorptionAmount(Math.min(20.0, p.getAbsorptionAmount() + abs * 2.0));
                });
            }
            return;
        }

        if (m.isEdible()) {
            double bonus = val(p, SkillType.FARMER, F_FOOD);
            boolean fish = m == Material.COD || m == Material.SALMON || m == Material.COOKED_COD
                    || m == Material.COOKED_SALMON || m == Material.TROPICAL_FISH || m == Material.PUFFERFISH;
            if (fish) bonus += val(p, SkillType.FISHER, FI_DIET);
            if (bonus > 0) {
                int add = (int) Math.round(bonus);
                Bukkit.getScheduler().runTask(plugin,
                        () -> p.setFoodLevel(Math.min(20, p.getFoodLevel() + add)));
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
        Player p = Bukkit.getPlayer(id);
        if (p == null) return;

        ItemStack sample = null;
        double xp = 0;
        for (ItemStack it : e.getResults()) {
            if (it != null && it.getType() != Material.AIR) {
                xp += XpTable.POTION_XP[XpTable.potionCategory(it)];
                if (sample == null) sample = it.clone();
            }
        }
        if (sample == null) return;
        plugin.gainXp(p, SkillType.ALCHEMIST, xp);
        if (plugin.roll(p, SkillType.ALCHEMIST)) {
            ItemStack extra = sample;
            Bukkit.getScheduler().runTask(plugin, () -> give(p, extra));
        }
    }

    // ---------- ЗАЧАРОВАТЕЛЬ ----------
    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        Player p = e.getEnchanter();
        int cost = e.getExpLevelCost();
        if (plugin.roll(p, SkillType.ENCHANTER)) {
            Bukkit.getScheduler().runTask(plugin, () -> p.giveExpLevels(cost));
        }
        if (SkillsPlugin.chance(val(p, SkillType.ENCHANTER, E_EXTRA))) addExtraEnchant(e);
        int levels = 0;
        for (int l : e.getEnchantsToAdd().values()) levels += l;
        plugin.gainXp(p, SkillType.ENCHANTER, levels * XpTable.ENCHANT_LEVEL_XP);
    }

    private static void addExtraEnchant(EnchantItemEvent e) {
        Map<Enchantment, Integer> add = e.getEnchantsToAdd();
        List<Enchantment> pool = new ArrayList<>();
        for (Enchantment en : Registry.ENCHANTMENT) {
            if (add.containsKey(en) || NO_EXTRA_ENCHANTS.contains(en.getKey().getKey())) continue;
            if (!en.canEnchantItem(e.getItem())) continue;
            boolean conflict = false;
            for (Enchantment ex : add.keySet()) {
                if (en.conflictsWith(ex)) { conflict = true; break; }
            }
            if (!conflict) pool.add(en);
        }
        if (!pool.isEmpty()) add.put(pool.get((int) (Math.random() * pool.size())), 1);
    }

    @EventHandler
    public void onExp(PlayerExpChangeEvent e) {
        double v = val(e.getPlayer(), SkillType.ENCHANTER, E_EXP);
        if (v > 0 && e.getAmount() > 0) e.setAmount((int) Math.round(e.getAmount() * (1.0 + v / 100.0)));
    }

    // ---------- РЫБАК ----------
    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();

        if (e.getState() == PlayerFishEvent.State.FISHING) {
            double v = val(p, SkillType.FISHER, FI_FAST);
            if (v > 0) {
                FishHook h = e.getHook();
                double f = 1.0 - Math.min(80.0, v) / 100.0;
                int min = Math.max(10, (int) (h.getMinWaitTime() * f));
                int max = Math.max(min + 1, (int) (h.getMaxWaitTime() * f));
                h.setMinWaitTime(min);
                h.setMaxWaitTime(max);
            }
            return;
        }

        if (e.getState() == PlayerFishEvent.State.BITE) {
            if (isSmallWater(e.getHook())) {
                e.setCancelled(true);
                p.sendActionBar(net.kyori.adventure.text.Component.text(
                        "Здесь не клюёт: водоём слишком маленький"));
            }
            return;
        }

        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        if (!(e.getCaught() instanceof Item item)) return;
        ItemStack stack = item.getItemStack();

        if (isSmallWater(e.getHook())) {
            e.setCancelled(true);
            e.getHook().remove();
            return;
        }

        plugin.gainXp(p, SkillType.FISHER, XpTable.fishXp(stack.getType()));
        if (plugin.roll(p, SkillType.FISHER)) {
            p.getWorld().dropItem(p.getLocation(), stack.clone());
        }
        // редкий и эпический дроп + гарант
        double luck = 1.0 + val(p, SkillType.FISHER, FI_LUCK) / 100.0;
        double epic = XpTable.EPIC_CHANCE * luck;
        double rare = XpTable.RARE_CHANCE * luck;
        double r = Math.random() * 100.0;
        PlayerSkills ps = plugin.get(p.getUniqueId());
        int pity = Math.max(1, plugin.getConfig().getInt("fishing.guarantee-every", 64));

        boolean isEpic = r < epic;
        boolean found = isEpic || r < epic + rare;
        if (!found && ps.getFishDry() + 1 >= pity) {
            found = true;
            isEpic = Math.random() < 0.2;
        }
        if (!found) {
            ps.setFishDry(ps.getFishDry() + 1);
            return;
        }
        ps.setFishDry(0);
        if (isEpic) reward(p, epicReward(), "§5Эпическая находка", XpTable.FISH_EPIC);
        else reward(p, rareReward(), "§6Редкая находка", XpTable.FISH_RARE);
    }

    private static int random(int bound) {
        return (int) (Math.random() * bound);
    }

    private static ItemStack rareReward() {
        return switch (random(4)) {
            case 0 -> switch (random(4)) {
                case 0 -> book(Enchantment.EFFICIENCY, 5);
                case 1 -> book(Enchantment.FORTUNE, 3);
                case 2 -> book(Enchantment.LOOTING, 3);
                default -> book(Enchantment.UNBREAKING, 3);
            };
            case 1 -> new ItemStack(Material.FIREWORK_ROCKET, 32);
            case 2 -> new ItemStack(Material.SHULKER_SHELL, 2);
            default -> new ItemStack(Material.EXPERIENCE_BOTTLE, 16 + random(17));
        };
    }

    private static ItemStack epicReward() {
        return switch (random(4)) {
            case 0 -> book(Enchantment.MENDING, 1);
            case 1 -> new ItemStack(Material.TOTEM_OF_UNDYING);
            case 2 -> new ItemStack(Material.TRIDENT);
            default -> new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        };
    }

    private static ItemStack book(Enchantment enchant, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.addStoredEnchant(enchant, level, true);
        book.setItemMeta(meta);
        return book;
    }

    private void reward(Player p, ItemStack it, String title, double xp) {
        give(p, it);
        p.sendMessage(net.kyori.adventure.text.Component.text()
                .append(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                        .deserialize("§6[Рыбак] " + title + "§f: "))
                .append(it.displayName())
                .append(net.kyori.adventure.text.Component.text(" x" + it.getAmount()))
                .build());
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
        plugin.addXp(p, SkillType.FISHER, xp);
    }

    // ---------- защита от авторыбалки: в маленькой воде не клюёт ----------
    private static boolean isWater(Block b) {
        return switch (b.getType()) {
            case WATER, SEAGRASS, TALL_SEAGRASS, KELP, KELP_PLANT -> true;
            default -> false;
        };
    }

    /** true, если вокруг поплавка нет ни одного квадрата воды 4x4 (лужа 1x1, 3x3, узкий канал). */
    private static boolean isSmallWater(FishHook hook) {
        Block c = hook.getLocation().getBlock();
        if (!isWater(c)) c = c.getRelative(0, -1, 0);
        for (int ox = -3; ox <= 0; ox++) {
            for (int oz = -3; oz <= 0; oz++) {
                boolean full = true;
                for (int x = 0; x < 4 && full; x++) {
                    for (int z = 0; z < 4 && full; z++) {
                        full = isWater(c.getRelative(ox + x, 0, oz + z));
                    }
                }
                if (full) return false;
            }
        }
        return true;
    }

    // ---------- СПЕЛЛЫ: Shift + F с предметом навыка ----------
    @EventHandler(priority = EventPriority.HIGH)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        SkillType t = Spells.skillForItem(p.getInventory().getItemInMainHand());
        if (t == null) return;
        e.setCancelled(true);
        Spells.cast(plugin, p, t);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.saveData();
    }
}
