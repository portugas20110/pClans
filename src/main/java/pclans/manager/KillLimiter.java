package pclans.manager;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pclans.PClans;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class KillLimiter {

    private final PClans plugin;
    private final File file;
    private final Map<String, Integer> counts = new HashMap<>();
    private LocalDate date = LocalDate.now();

    public KillLimiter(PClans plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "killlimits.yml");
    }

    public void load() {
        counts.clear();
        date = LocalDate.now();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!date.toString().equals(yaml.getString("date"))) {
            return;
        }
        ConfigurationSection section = yaml.getConfigurationSection("entries");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            counts.put(key, section.getInt(key));
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("date", date.toString());
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            yaml.set("entries." + entry.getKey(), entry.getValue());
        }
        try {
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nao foi possivel guardar killlimits.yml: " + ex.getMessage());
        }
    }

    private void rollover() {
        LocalDate today = LocalDate.now();
        if (!today.equals(date)) {
            counts.clear();
            date = today;
        }
    }

    public boolean allowed(UUID killer, UUID victim) {
        rollover();
        int max = plugin.getConfig().getInt("points.max-kills-per-victim", 2);
        return counts.getOrDefault(killer + "|" + victim, 0) < max;
    }

    public void register(UUID killer, UUID victim) {
        rollover();
        counts.merge(killer + "|" + victim, 1, Integer::sum);
    }

    public void clearAll() {
        counts.clear();
        save();
    }
}
