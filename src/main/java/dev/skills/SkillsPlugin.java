package dev.skills;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class SkillsPlugin extends JavaPlugin {

    private final Map<UUID, PlayerSkills> data = new HashMap<>();
    private File dataFile;
    private double xpBase;
    private double xpScale;
    private double xpPower;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        dataFile = new File(getDataFolder(), "data.yml");
        loadData();

        getServer().getPluginManager().registerEvents(new Menus(this), this);
        getServer().getPluginManager().registerEvents(new SkillListener(this), this);

        // автосохранение раз в 5 минут
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, this::saveData, 20L * 300, 20L * 300);
    }

    @Override
    public void onDisable() {
        saveData();
    }

    private void loadSettings() {
        xpBase = getConfig().getDouble("xp.base", 200);
        xpScale = getConfig().getDouble("xp.scale", 72.28);
        xpPower = getConfig().getDouble("xp.power", 1.8);
        for (SkillType t : SkillType.values()) {
            double def = switch (t) {
                case FARMER, FISHER -> 3;
                case MINER -> 2;
                case ALCHEMIST -> 10;
                case ARCHER, ENCHANTER -> 1;
            };
            XpTable.setMultiplier(t, getConfig().getDouble("xp.multiplier." + t.name().toLowerCase(), def));
        }
    }

    public int getMaxLevel() { return SkillPath.MAX; }

    /** Опыта до следующего уровня. */
    public int xpForNext(int level) {
        double x = xpBase + xpScale * Math.pow(level + 1, xpPower);
        return (int) (Math.round(x / 10.0) * 10);
    }

    public PlayerSkills get(UUID id) {
        return data.computeIfAbsent(id, k -> new PlayerSkills());
    }

    /** Текущее значение способности (0 если закрыта). */
    public double abilityValue(Player p, SkillType t, int abilityIndex) {
        Ability a = t.getAbilities().get(abilityIndex);
        int lvl = a.levelFor(get(p.getUniqueId()).getLevel(t));
        return lvl <= 0 ? 0 : a.value(lvl);
    }

    /** Значение главной (первой) способности навыка. */
    public double bonus(Player p, SkillType t) {
        return abilityValue(p, t, 0);
    }

    /** true с шансом (в %), равным главной способности навыка. */
    public boolean roll(Player p, SkillType t) {
        return chance(bonus(p, t));
    }

    public static boolean chance(double percent) {
        return percent > 0 && Math.random() * 100.0 < percent;
    }

    /** Опыт за игровое действие (с множителем из config.yml). */
    public void gainXp(Player p, SkillType t, double amount) {
        addXp(p, t, amount * XpTable.multiplier(t));
    }

    public void addXp(Player p, SkillType t, double amount) {
        if (amount <= 0) return;
        // пассивка "Опытный ..." (вторая способность каждого навыка): +% опыта
        amount *= 1.0 + abilityValue(p, t, 1) / 100.0;
        PlayerSkills ps = get(p.getUniqueId());
        int lvl = ps.getLevel(t);
        int max = getMaxLevel();
        if (lvl >= max) return;
        double xp = ps.getXp(t) + amount;
        boolean up = false;
        List<Integer> gained = new ArrayList<>();
        while (lvl < max && xp >= xpForNext(lvl)) {
            xp -= xpForNext(lvl);
            lvl++;
            up = true;
            gained.add(lvl);
        }
        if (lvl >= max) xp = 0;
        ps.setLevel(t, lvl);
        ps.setXp(t, xp);

        if (up) {
            announce(p, t, gained);
            if (getConfig().getBoolean("level-up-sound", true)) {
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
        }
        String bar = "§6" + t.getDisplayName() + " §7+" + XpTable.fmt(amount) + " §8(§f"
                + XpTable.fmt(xp) + "§8/§f" + (lvl >= max ? "MAX" : String.valueOf(xpForNext(lvl))) + "§8)";
        p.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(bar));
    }

    /** Сообщение в чат о новом уровне: что открылось, что прокачалось и награда. */
    private void announce(Player p, SkillType t, List<Integer> gained) {
        String line = "§8§m                                             ";
        int to = gained.get(gained.size() - 1);
        p.sendMessage(line);
        p.sendMessage("  " + t.title() + " §e§lНОВЫЙ УРОВЕНЬ!  §7"
                + Menus.roman(gained.get(0) - 1) + " §8➜ §b§l" + Menus.roman(to));
        for (int g : gained) {
            p.sendMessage("");
            p.sendMessage("  §6Уровень " + Menus.roman(g));
            for (Ability a : t.getAbilities()) {
                for (int k = 1; k <= a.maxLevel(); k++) {
                    if (a.unlockAt(k) != g) continue;
                    String value = Ability.fmt(a.value(k));
                    if (k == 1) {
                        p.sendMessage("  §a✚ Новый пассивный навык: §f" + a.name());
                    } else {
                        p.sendMessage("  §b⬆ Прокачан пассивный навык: §f" + a.name() + " " + Menus.roman(k));
                        value = Ability.fmt(a.value(k - 1)) + " ➜ " + value;
                    }
                    p.sendMessage("     §7" + a.longText(value));
                }
            }
            Spell sp = t.getSpell();
            if (sp != null && sp.unlockLevel() == g) {
                p.sendMessage("  §d§l★ ОТКРЫТА АКТИВНАЯ СПОСОБНОСТЬ: §f" + sp.name());
                for (String s : sp.lines()) p.sendMessage("     §7" + s);
                p.sendMessage("     §7Применение: §fShift + F §7(" + sp.hint() + ")");
            }
            p.sendMessage("  §e✦ Награда: " + Rewards.give(p, t, g));
        }
        p.sendMessage(line);
    }

    private void loadData() {
        data.clear();
        if (!dataFile.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        for (String key : y.getKeys(false)) {
            UUID id;
            try { id = UUID.fromString(key); } catch (IllegalArgumentException e) { continue; }
            PlayerSkills ps = new PlayerSkills();
            for (SkillType t : SkillType.values()) {
                ps.setLevel(t, Math.min(SkillPath.MAX, y.getInt(key + "." + t.name() + ".level", 0)));
                ps.setXp(t, y.getDouble(key + "." + t.name() + ".xp", 0));
            }
            ps.setFishDry(y.getInt(key + ".fishDry", 0));
            data.put(id, ps);
        }
    }

    public synchronized void saveData() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerSkills> e : new HashMap<>(data).entrySet()) {
            for (SkillType t : SkillType.values()) {
                y.set(e.getKey() + "." + t.name() + ".level", e.getValue().getLevel(t));
                y.set(e.getKey() + "." + t.name() + ".xp", e.getValue().getXp(t));
            }
        }
        for (Map.Entry<UUID, PlayerSkills> e : new HashMap<>(data).entrySet()) {
            y.set(e.getKey() + ".fishDry", e.getValue().getFishDry());
        }
        try {
            getDataFolder().mkdirs();
            y.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Не удалось сохранить data.yml: " + ex.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Только для игроков.");
                return true;
            }
            Menus.openMain(this, p);
            return true;
        }
        if (args[0].equalsIgnoreCase("cast") && args.length == 2 && sender instanceof Player cp) {
            SkillType st = SkillType.byName(args[1]);
            if (st == null) {
                cp.sendMessage("§cНавык не найден.");
                return true;
            }
            Spells.cast(this, cp, st);
            return true;
        }
        if (!sender.hasPermission("skills.admin")) {
            sender.sendMessage("§cНет прав.");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            loadSettings();
            sender.sendMessage("§aПерезагружено.");
            return true;
        }
        // /skills reset <игрок> [навык]
        if (args[0].equalsIgnoreCase("reset")) {
            if (args.length != 2 && args.length != 3) {
                sender.sendMessage("§e/skills reset <игрок> [навык]");
                return true;
            }
            Player online = Bukkit.getPlayerExact(args[1]);
            OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                sender.sendMessage("§cИгрок не найден.");
                return true;
            }
            SkillType only = args.length == 3 ? SkillType.byName(args[2]) : null;
            if (args.length == 3 && only == null) {
                sender.sendMessage("§cНавык не найден.");
                return true;
            }
            PlayerSkills ps = get(target.getUniqueId());
            for (SkillType t : SkillType.values()) {
                if (only != null && t != only) continue;
                ps.setLevel(t, 0);
                ps.setXp(t, 0);
            }
            if (only == null || only == SkillType.FISHER) ps.setFishDry(0);
            Spells.reset(target.getUniqueId(), only);
            saveData();
            String what = only == null ? "все навыки" : "навык " + only.getDisplayName();
            sender.sendMessage("§aСброшено: " + what + " у " + args[1] + ".");
            if (online != null && online != sender) online.sendMessage("§c[Навыки] Администратор сбросил вам " + what + ".");
            return true;
        }
        // /skills set|addxp <игрок> <навык> <число>
        if (args.length == 4 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("addxp"))) {
            Player target = Bukkit.getPlayerExact(args[1]);
            SkillType t = SkillType.byName(args[2]);
            if (target == null || t == null) {
                sender.sendMessage("§cИгрок или навык не найден.");
                return true;
            }
            double n;
            try { n = Double.parseDouble(args[3]); } catch (NumberFormatException e) {
                sender.sendMessage("§cЧисло неверное.");
                return true;
            }
            if (args[0].equalsIgnoreCase("set")) {
                PlayerSkills ps = get(target.getUniqueId());
                ps.setLevel(t, (int) Math.max(0, Math.min(getMaxLevel(), n)));
                ps.setXp(t, 0);
            } else {
                addXp(target, t, n);
            }
            sender.sendMessage("§aГотово.");
            return true;
        }
        sender.sendMessage("§e/skills §7| §e/skills set <игрок> <навык> <ур> §7| §e/skills addxp <игрок> <навык> <xp> §7| §e/skills reset <игрок> [навык] §7| §e/skills reload");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 2 && args[0].equalsIgnoreCase("cast")) {
            for (SkillType t : SkillType.values()) if (t.getSpell() != null) out.add(t.name().toLowerCase());
            return out;
        }
        if (!sender.hasPermission("skills.admin")) {
            if (args.length == 1) out.add("cast");
            return out;
        }
        if (args.length == 1) out.addAll(List.of("set", "addxp", "reset", "reload", "cast"));
        else if (args.length == 2) Bukkit.getOnlinePlayers().forEach(pl -> out.add(pl.getName()));
        else if (args.length == 3 && !args[0].equalsIgnoreCase("cast")) for (SkillType t : SkillType.values()) out.add(t.name().toLowerCase());
        return out;
    }
}
