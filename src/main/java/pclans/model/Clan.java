package pclans.model;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Clan {

    public final UUID id;
    public String name;
    public String tag;
    public ClanStyle style = ClanStyle.defaults();
    public UUID leader;
    public long created = System.currentTimeMillis();
    public double bank;
    public int points;
    public int kills;
    public int deaths;
    public int wins;
    public int losses;
    public int chests = 1;
    public boolean memberFire;
    public boolean allyFire;
    public final Set<UUID> allies = new LinkedHashSet<>();
    public final Map<UUID, String> members = new LinkedHashMap<>();
    public final Map<String, Home> homes = new LinkedHashMap<>();
    public final Map<String, Set<ClanPerm>> perms = new HashMap<>();

    public Clan(UUID id, String name, String tag) {
        this.id = id;
        this.name = name;
        this.tag = tag;
    }

    public double kdr() {
        if (deaths == 0) {
            return kills;
        }
        return Math.round(kills * 100.0 / deaths) / 100.0;
    }

    public String tagMini() {
        return style.wrap(tag);
    }

    public String nameMini() {
        return style.wrap(name);
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }
}
