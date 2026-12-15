package pclans.manager;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.model.ClanStyle;
import pclans.model.Home;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ClanManager {

    private final PClans plugin;
    private final File file;
    private final Object fileLock = new Object();
    private final Map<UUID, Clan> clans = new LinkedHashMap<>();
    private final Map<UUID, Clan> byPlayer = new HashMap<>();
                                                                            
    private final Map<UUID, Clan> adminView = new HashMap<>();
    private boolean dirty;

    public ClanManager(PClans plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "clans.yml");
    }

    public void load() {
        clans.clear();
        byPlayer.clear();
        adminView.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("clans");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (s == null) {
                continue;
            }
            Clan clan = new Clan(id, s.getString("name", "Clan"), s.getString("tag", "TAG"));
            List<String> colors = new ArrayList<>(s.getStringList("style.colors"));
            if (colors.isEmpty()) {
                String start = s.getString("style.start", "#ffffff");
                String end = s.getString("style.end", start);
                colors.add(start);
                if (!start.equalsIgnoreCase(end)) {
                    colors.add(end);
                }
            }
            clan.style = new ClanStyle(colors, s.getBoolean("style.bold"), s.getBoolean("style.italic"),
                    s.getBoolean("style.underlined"), s.getString("style.glass"));
            clan.chests = Math.max(1, s.getInt("chests", plugin.getConfig().getInt("chest.initial", 1)));
            clan.memberFire = s.getBoolean("friendly-fire.members", false);
            clan.allyFire = s.getBoolean("friendly-fire.allies", false);
            for (String ally : s.getStringList("allies")) {
                try {
                    clan.allies.add(UUID.fromString(ally));
                } catch (IllegalArgumentException ignored) {
                }
            }
            String leader = s.getString("leader");
            clan.leader = leader == null ? null : UUID.fromString(leader);
            clan.created = s.getLong("created");
            clan.bank = s.getDouble("bank");
            clan.points = s.getInt("points");
            clan.kills = s.getInt("kills");
            clan.deaths = s.getInt("deaths");
            clan.wins = s.getInt("wins");
            clan.losses = s.getInt("losses");
            ConfigurationSection members = s.getConfigurationSection("members");
            if (members != null) {
                for (String uuid : members.getKeys(false)) {
                    clan.members.put(UUID.fromString(uuid), members.getString(uuid, "member"));
                }
            }
            ConfigurationSection homes = s.getConfigurationSection("homes");
            if (homes != null) {
                for (String name : homes.getKeys(false)) {
                    Home home = Home.parse(homes.getString(name, ""));
                    if (home != null) {
                        clan.homes.put(name, home);
                    }
                }
            }
            ConfigurationSection perms = s.getConfigurationSection("perms");
            if (perms != null) {
                for (String role : perms.getKeys(false)) {
                    Set<ClanPerm> set = EnumSet.noneOf(ClanPerm.class);
                    for (String name : perms.getStringList(role)) {
                        ClanPerm perm = ClanPerm.parse(name);
                        if (perm != null) {
                            set.add(perm);
                        }
                    }
                    clan.perms.put(role, set);
                }
            }
            if (clan.members.isEmpty()) {
                continue;
            }
            clans.put(id, clan);
            for (UUID member : clan.members.keySet()) {
                byPlayer.put(member, clan);
            }
        }
        for (Clan clan : clans.values()) {
            clan.allies.removeIf(id -> !clans.containsKey(id));
        }
    }

    private String serialize() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Clan clan : clans.values()) {
            String base = "clans." + clan.id + ".";
            yaml.set(base + "name", clan.name);
            yaml.set(base + "tag", clan.tag);
            yaml.set(base + "style.colors", clan.style.colors());
            yaml.set(base + "style.glass", clan.style.glass());
            yaml.set(base + "chests", clan.chests);
            yaml.set(base + "friendly-fire.members", clan.memberFire);
            yaml.set(base + "friendly-fire.allies", clan.allyFire);
            List<String> allyIds = new ArrayList<>();
            for (UUID ally : clan.allies) {
                allyIds.add(ally.toString());
            }
            yaml.set(base + "allies", allyIds);
            yaml.set(base + "style.bold", clan.style.bold());
            yaml.set(base + "style.italic", clan.style.italic());
            yaml.set(base + "style.underlined", clan.style.underlined());
            yaml.set(base + "leader", clan.leader == null ? null : clan.leader.toString());
            yaml.set(base + "created", clan.created);
            yaml.set(base + "bank", clan.bank);
            yaml.set(base + "points", clan.points);
            yaml.set(base + "kills", clan.kills);
            yaml.set(base + "deaths", clan.deaths);
            yaml.set(base + "wins", clan.wins);
            yaml.set(base + "losses", clan.losses);
            for (Map.Entry<UUID, String> entry : clan.members.entrySet()) {
                yaml.set(base + "members." + entry.getKey(), entry.getValue());
            }
            for (Map.Entry<String, Home> entry : clan.homes.entrySet()) {
                yaml.set(base + "homes." + entry.getKey(), entry.getValue().serialize());
            }
            for (Map.Entry<String, Set<ClanPerm>> entry : clan.perms.entrySet()) {
                List<String> names = new ArrayList<>();
                for (ClanPerm perm : entry.getValue()) {
                    names.add(perm.name());
                }
                yaml.set(base + "perms." + entry.getKey(), names);
            }
        }
        return yaml.saveToString();
    }

    private void write(String data) {
        synchronized (fileLock) {
            try {
                File parent = file.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                Files.writeString(file.toPath(), data, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                plugin.getLogger().warning("Nao foi possivel guardar clans.yml: " + ex.getMessage());
            }
        }
    }

    public void markDirty() {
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

    public void saveNow() {
        write(serialize());
    }

    public Clan of(UUID player) {
        return byPlayer.get(player);
    }

       
                                                                                
                                                                         
       
    public Clan view(UUID player) {
        Clan target = adminView.get(player);
        return target != null ? target : byPlayer.get(player);
    }

                                                                                           
    public Clan adminView(UUID player) {
        return adminView.get(player);
    }

    public boolean isAdminViewing(UUID player) {
        return adminView.containsKey(player);
    }

    public void setAdminView(UUID player, Clan clan) {
        adminView.put(player, clan);
    }

    public void clearAdminView(UUID player) {
        adminView.remove(player);
    }

                                                                 
    public boolean isOwner(UUID player, Clan clan) {
        if (clan == null) {
            return false;
        }
        if (player.equals(clan.leader)) {
            return true;
        }
        Clan target = adminView.get(player);
        return target != null && target.id.equals(clan.id);
    }

    public Clan byId(UUID id) {
        return clans.get(id);
    }

    public Clan byTag(String tag) {
        for (Clan clan : clans.values()) {
            if (clan.tag.equalsIgnoreCase(tag)) {
                return clan;
            }
        }
        return null;
    }

    public Clan byName(String name) {
        for (Clan clan : clans.values()) {
            if (clan.name.equalsIgnoreCase(name)) {
                return clan;
            }
        }
        return null;
    }

    public Clan find(String input) {
        Clan clan = byTag(input);
        return clan != null ? clan : byName(input);
    }

    public List<Clan> all() {
        return new ArrayList<>(clans.values());
    }

                                                                          
    public List<Clan> ranking() {
        return topByPoints();
    }

                                                                                  
    public List<Clan> rankingByKdr() {
        List<Clan> list = new ArrayList<>(clans.values());
        list.sort(Comparator.comparingDouble(Clan::kdr).reversed()
                .thenComparing(Comparator.comparingInt((Clan c) -> c.points).reversed())
                .thenComparing(c -> c.name.toLowerCase(Locale.ROOT)));
        return list;
    }

    public List<Clan> topByPoints() {
        List<Clan> list = new ArrayList<>(clans.values());
        list.sort(Comparator.comparingInt((Clan c) -> c.points).reversed()
                .thenComparing(Comparator.comparingDouble(Clan::kdr).reversed())
                .thenComparing(c -> c.name.toLowerCase(Locale.ROOT)));
        return list;
    }

    public int position(Clan clan) {
        return ranking().indexOf(clan) + 1;
    }

    public Clan create(String name, String tag, ClanStyle style, UUID leader, String leaderRole) {
        Clan clan = new Clan(UUID.randomUUID(), name, tag);
        clan.style = style;
        clan.leader = leader;
        clan.chests = Math.max(1, plugin.getConfig().getInt("chest.initial", 1));
        clan.memberFire = plugin.getConfig().getBoolean("settings.friendly-fire.members-default", false);
        clan.allyFire = plugin.getConfig().getBoolean("settings.friendly-fire.allies-default", false);
        clan.members.put(leader, leaderRole);
        clans.put(clan.id, clan);
        byPlayer.put(leader, clan);
        markDirty();
        return clan;
    }

    public void delete(Clan clan) {
        adminView.values().removeIf(c -> c.id.equals(clan.id));
        clans.remove(clan.id);
        for (Clan other : clans.values()) {
            other.allies.remove(clan.id);
        }
        for (UUID member : new ArrayList<>(clan.members.keySet())) {
            byPlayer.remove(member);
        }
        markDirty();
    }

                                                                  
    public int deleteAll() {
        int count = clans.size();
        clans.clear();
        byPlayer.clear();
        adminView.clear();
        saveNow();
        return count;
    }

    public void addMember(Clan clan, UUID player, String role) {
        clan.members.put(player, role);
        byPlayer.put(player, clan);
        markDirty();
    }

    public void removeMember(Clan clan, UUID player) {
        clan.members.remove(player);
        byPlayer.remove(player);
        markDirty();
    }
}
