package pclans.manager;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.model.Role;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class RoleManager {

    private final PClans plugin;
    private final Map<String, Role> roles = new LinkedHashMap<>();
    private final Map<String, Set<ClanPerm>> defaults = new HashMap<>();
    private String leaderId = "leader";
    private String defaultId = "member";

    public RoleManager(PClans plugin) {
        this.plugin = plugin;
    }

    public void load() {
        roles.clear();
        defaults.clear();
        FileConfiguration config = plugin.getConfig();
        leaderId = config.getString("leader-role", "leader").toLowerCase();
        defaultId = config.getString("default-role", "member").toLowerCase();
        ConfigurationSection section = config.getConfigurationSection("roles");
        List<Role> list = new ArrayList<>();
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection role = section.getConfigurationSection(id);
                if (role == null) {
                    continue;
                }
                String key = id.toLowerCase();
                list.add(new Role(key, role.getString("display", id), role.getInt("weight", 0)));
                Set<ClanPerm> set = EnumSet.noneOf(ClanPerm.class);
                for (String name : role.getStringList("permissions")) {
                    ClanPerm perm = ClanPerm.parse(name);
                    if (perm != null) {
                        set.add(perm);
                    }
                }
                defaults.put(key, set);
            }
        }
        list.sort(Comparator.comparingInt(Role::weight).reversed());
        for (Role role : list) {
            roles.put(role.id(), role);
        }
        if (!list.isEmpty()) {
            if (!roles.containsKey(leaderId)) {
                leaderId = list.get(0).id();
            }
            if (!roles.containsKey(defaultId)) {
                defaultId = list.get(list.size() - 1).id();
            }
        }
    }

    public List<Role> all() {
        return Collections.unmodifiableList(new ArrayList<>(roles.values()));
    }

    public Role get(String id) {
        Role role = id == null ? null : roles.get(id.toLowerCase());
        return role != null ? role : roles.get(defaultId);
    }

    public Role leader() {
        return roles.get(leaderId);
    }

    public Role base() {
        return roles.get(defaultId);
    }

    public boolean isLeader(String id) {
        return leaderId.equalsIgnoreCase(id);
    }

    public Role next(Role current) {
        Role best = null;
        for (Role role : roles.values()) {
            if (role.weight() > current.weight() && !role.id().equals(leaderId)) {
                if (best == null || role.weight() < best.weight()) {
                    best = role;
                }
            }
        }
        return best;
    }

    public Role previous(Role current) {
        Role best = null;
        for (Role role : roles.values()) {
            if (role.weight() < current.weight()) {
                if (best == null || role.weight() > best.weight()) {
                    best = role;
                }
            }
        }
        return best;
    }

    public Set<ClanPerm> permsOf(Clan clan, String roleId) {
        if (isLeader(roleId)) {
            return EnumSet.allOf(ClanPerm.class);
        }
        Set<ClanPerm> custom = clan.perms.get(roleId);
        if (custom != null) {
            return custom;
        }
        return defaults.getOrDefault(roleId, EnumSet.noneOf(ClanPerm.class));
    }

    public Role roleOf(Clan clan, UUID player) {
        return get(clan.members.get(player));
    }

    public boolean has(Clan clan, UUID player, ClanPerm perm) {
        if (!clan.isMember(player)) {
            return false;
        }
        return permsOf(clan, clan.members.get(player)).contains(perm);
    }
}
