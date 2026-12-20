package dev.skills;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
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
    private int maxLevel;
    private int xpBase;
    private int xpStep;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        dataFile = new File(getDataFolder(), "data.yml");
        loadData();

        getServer().getPluginManager().registerEvents(new SkillsMenu(this), this);
        getServer().getPluginManager().registerEvents(new SkillListener(this), this);

        // автосохранение раз в 5 минут
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, this::saveData, 20L * 300, 20L * 300);
    }

    @Override
    public void onDisable() {
        saveData();
    }

    private void loadSettings() {
        maxLevel = getConfig().getInt("max-level", 50);
        xpBase = getConfig().getInt("xp-base", 100);
        xpStep = getConfig().getInt("xp-step", 60);
    }

    public int getMaxLevel() { return maxLevel; }

    public int xpForNext(int level) {
        return xpBase + level * xpStep;
    }

    public PlayerSkills get(UUID id) {
        return data.computeIfAbsent(id, k -> new PlayerSkills());
    }

    public double bonus(Player p, SkillType t) {
        return t.bonusPercent(get(p.getUniqueId()).getLevel(t));
    }

    /** true с шансом, равным бонусу навыка игрока. */
    public boolean roll(Player p, SkillType t) {
        double b = bonus(p, t);
        return b > 0 && Math.random() * 100.0 < b;
    }

    public void addXp(Player p, SkillType t, int amount) {
        if (amount <= 0) return;
        PlayerSkills ps = get(p.getUniqueId());
        int lvl = ps.getLevel(t);
        if (lvl >= maxLevel) return;
        int xp = ps.getXp(t) + amount;
        boolean up = false;
        while (lvl < maxLevel && xp >= xpForNext(lvl)) {
            xp -= xpForNext(lvl);
            lvl++;
            up = true;
        }
        if (lvl >= maxLevel) xp = 0;
        ps.setLevel(t, lvl);
        ps.setXp(t, xp);

        if (up) {
            p.sendMessage("§6§l[Навыки] §fНавык " + t.getColor() + t.getDisplayName() + " §fповышен до §e" + lvl + " §fуровня!");
            if (getConfig().getBoolean("level-up-sound", true)) {
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
        }
        String bar = t.getColor() + t.getDisplayName() + " §7+" + amount + " §8(§f" + xp + "§8/§f"
                + (lvl >= maxLevel ? "MAX" : String.valueOf(xpForNext(lvl))) + "§8)";
        p.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(bar));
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
                ps.setLevel(t, y.getInt(key + "." + t.name() + ".level", 0));
                ps.setXp(t, y.getInt(key + "." + t.name() + ".xp", 0));
            }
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
            SkillsMenu.open(this, p);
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
        // /skills set|addxp <игрок> <навык> <число>
        if (args.length == 4 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("addxp"))) {
            Player target = Bukkit.getPlayerExact(args[1]);
            SkillType t = SkillType.byName(args[2]);
            if (target == null || t == null) {
                sender.sendMessage("§cИгрок или навык не найден.");
                return true;
            }
            int n;
            try { n = Integer.parseInt(args[3]); } catch (NumberFormatException e) {
                sender.sendMessage("§cЧисло неверное.");
                return true;
            }
            if (args[0].equalsIgnoreCase("set")) {
                PlayerSkills ps = get(target.getUniqueId());
                ps.setLevel(t, Math.max(0, Math.min(maxLevel, n)));
                ps.setXp(t, 0);
            } else {
                addXp(target, t, n);
            }
            sender.sendMessage("§aГотово.");
            return true;
        }
        sender.sendMessage("§e/skills §7| §e/skills set <игрок> <навык> <ур> §7| §e/skills addxp <игрок> <навык> <xp> §7| §e/skills reload");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("skills.admin")) return out;
        if (args.length == 1) out.addAll(List.of("set", "addxp", "reload"));
        else if (args.length == 2) Bukkit.getOnlinePlayers().forEach(pl -> out.add(pl.getName()));
        else if (args.length == 3) for (SkillType t : SkillType.values()) out.add(t.name().toLowerCase());
        return out;
    }
}
