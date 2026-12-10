package pclans.manager;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import pclans.PClans;
import pclans.model.League;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LeagueManager {

    private final PClans plugin;
    private final List<League> leagues = new ArrayList<>();

    public LeagueManager(PClans plugin) {
        this.plugin = plugin;
    }

    public void load() {
        leagues.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("leagues");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection league = section.getConfigurationSection(id);
                if (league == null) {
                    continue;
                }
                Material icon = Material.matchMaterial(league.getString("icon", "STONE"));
                leagues.add(new League(id, league.getString("display", id), league.getInt("min-points", 0),
                        icon == null ? Material.STONE : icon));
            }
        }
        leagues.sort(Comparator.comparingInt(League::minPoints));
        if (leagues.isEmpty()) {
            leagues.add(new League("default", "Liga", 0, Material.STONE));
        }
    }

    public List<League> all() {
        return new ArrayList<>(leagues);
    }

    public League of(int points) {
        League found = leagues.get(0);
        for (League league : leagues) {
            if (points >= league.minPoints()) {
                found = league;
            }
        }
        return found;
    }

    public League next(League current) {
        int index = leagues.indexOf(current);
        if (index < 0 || index + 1 >= leagues.size()) {
            return null;
        }
        return leagues.get(index + 1);
    }
}
