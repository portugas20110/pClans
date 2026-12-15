package pclans.manager;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pclans.PClans;
import pclans.model.Clan;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

                                                               
public final class BankLogService {

    public record Entry(long time, String type, UUID clanId, String clan, String tag,
                        String player, double amount, double balance) {
    }

    private static final int MAX = 200;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm")
            .withZone(ZoneId.systemDefault());

    private final PClans plugin;
    private final File file;
    private final List<Entry> entries = new ArrayList<>();
    private boolean dirty;

    public BankLogService(PClans plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "banklog.yml");
    }

    public void load() {
        entries.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("log");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            String[] p = section.getString(key, "").split("\\|", 8);
            if (p.length < 8) {
                continue;
            }
            try {
                entries.add(new Entry(Long.parseLong(p[0]), p[1], UUID.fromString(p[2]), p[3], p[4], p[5],
                        Double.parseDouble(p[6]), Double.parseDouble(p[7])));
            } catch (RuntimeException ignored) {
            }
        }
    }

    public void add(String type, Clan clan, String player, double amount, double balance) {
        entries.add(0, new Entry(System.currentTimeMillis(), type, clan.id, clan.name, clan.tag, player, amount, balance));
        if (entries.size() > MAX) {
            entries.subList(MAX, entries.size()).clear();
        }
        markDirty();
    }

    public List<Entry> of(UUID clanId) {
        List<Entry> out = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.clanId().equals(clanId)) {
                out.add(entry);
            }
        }
        return out;
    }

    public static String time(Entry entry) {
        return TIME.format(Instant.ofEpochMilli(entry.time()));
    }

    private void markDirty() {
        if (dirty) {
            return;
        }
        dirty = true;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            dirty = false;
            String data = serialize();
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> write(data));
        }, 40L);
    }

    private String serialize() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            yaml.set("log." + i, String.join("|", String.valueOf(e.time()), e.type(), e.clanId().toString(),
                    e.clan(), e.tag(), e.player(), String.valueOf(e.amount()), String.valueOf(e.balance())));
        }
        return yaml.saveToString();
    }

    private void write(String data) {
        synchronized (file) {
            try {
                File parent = file.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                Files.writeString(file.toPath(), data, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                plugin.getLogger().warning("Nao foi possivel guardar banklog.yml: " + ex.getMessage());
            }
        }
    }

    public void clearAll() {
        entries.clear();
        saveNow();
    }

    public void saveNow() {
        write(serialize());
    }
}
