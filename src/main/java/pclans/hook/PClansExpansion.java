package pclans.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.League;
import pclans.util.Text;

import java.util.List;
import java.util.Locale;

public final class PClansExpansion extends PlaceholderExpansion {

    private final PClans plugin;

    public PClansExpansion(PClans plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "pclan";
    }

    @Override
    public String getAuthor() {
        return "pClans";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.startsWith("top_")) {
            return top(key);
        }
        String text = plugin.getConfig().getString("placeholders.no-clan-text", "");
        String number = plugin.getConfig().getString("placeholders.no-clan-number", "0");
        Clan clan = player == null ? null : plugin.clans().of(player.getUniqueId());
        if (key.equals("has_clan")) {
            return String.valueOf(clan != null);
        }
        if (clan == null) {
            return switch (key) {
                case "points", "kdr", "kills", "deaths", "members", "bank", "wins", "losses", "rank" -> number;
                default -> text;
            };
        }
        League league = plugin.leagues().of(clan.points);
        return switch (key) {
            case "tag" -> clan.tag;
            case "tag_color" -> Text.legacy(clan.tagMini());
            case "nome", "name" -> clan.name;
            case "nome_color", "name_color" -> Text.legacy(clan.nameMini());
            case "role" -> Text.plain(plugin.roles().roleOf(clan, player.getUniqueId()).display());
            case "role_color" -> Text.legacy(plugin.roles().roleOf(clan, player.getUniqueId()).display());
            case "points" -> String.valueOf(clan.points);
            case "kdr" -> Text.ratio(clan.kdr());
            case "kills" -> String.valueOf(clan.kills);
            case "deaths" -> String.valueOf(clan.deaths);
            case "wins" -> String.valueOf(clan.wins);
            case "losses" -> String.valueOf(clan.losses);
            case "members" -> String.valueOf(clan.members.size());
            case "bank" -> Text.money(clan.bank);
            case "league" -> Text.plain(league.display());
            case "league_color" -> Text.legacy(league.display());
            case "rank" -> String.valueOf(plugin.clans().position(clan));
            case "leader" -> plugin.actions().nameOf(clan.leader);
            default -> null;
        };
    }

    private String top(String key) {
        String rest = key.substring(4);
        boolean byKdr = false;
        if (rest.startsWith("points_")) {
            rest = rest.substring(7);
        } else if (rest.startsWith("kdr_")) {
            byKdr = true;
            rest = rest.substring(4);
        }
        String[] parts = rest.split("_", 2);
        if (parts.length != 2) {
            return null;
        }
        int position;
        try {
            position = Integer.parseInt(parts[0]);
        } catch (NumberFormatException ex) {
            return null;
        }
        List<Clan> ranking = byKdr ? plugin.clans().rankingByKdr() : plugin.clans().topByPoints();
        int limit = plugin.getConfig().getInt("placeholders.top-size", 10);
        if (position < 1 || position > limit || position > ranking.size()) {
            return plugin.getConfig().getString("placeholders.no-clan-text", "");
        }
        Clan clan = ranking.get(position - 1);
        League league = plugin.leagues().of(clan.points);
        return switch (parts[1]) {
            case "tag" -> clan.tag;
            case "tag_color" -> Text.legacy(clan.tagMini());
            case "name", "nome" -> clan.name;
            case "name_color", "nome_color" -> Text.legacy(clan.nameMini());
            case "points" -> String.valueOf(clan.points);
            case "kdr" -> Text.ratio(clan.kdr());
            case "kills" -> String.valueOf(clan.kills);
            case "deaths" -> String.valueOf(clan.deaths);
            case "wins" -> String.valueOf(clan.wins);
            case "losses" -> String.valueOf(clan.losses);
            case "members" -> String.valueOf(clan.members.size());
            case "league" -> Text.plain(league.display());
            case "league_color" -> Text.legacy(league.display());
            case "leader" -> plugin.actions().nameOf(clan.leader);
            default -> null;
        };
    }
}
