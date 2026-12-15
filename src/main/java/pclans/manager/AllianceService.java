package pclans.manager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.ClanPerm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AllianceService {

    private final PClans plugin;
    private final Map<UUID, Map<UUID, Long>> requests = new HashMap<>();

    public AllianceService(PClans plugin) {
        this.plugin = plugin;
    }

    private int max() {
        return plugin.getConfig().getInt("settings.max-alliances", 5);
    }

    public boolean areAllies(Clan first, Clan second) {
        return first != null && second != null && first.allies.contains(second.id);
    }

    private Clan own(Player player) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            plugin.messages().send(player, "err.no-clan");
        }
        return clan;
    }

    private boolean allowed(Player player, Clan clan) {
        if (plugin.clans().isAdminViewing(player.getUniqueId())) {
            return true;
        }
        if (plugin.roles().has(clan, player.getUniqueId(), ClanPerm.ALLIANCE)) {
            return true;
        }
        plugin.messages().send(player, "err.no-perm");
        return false;
    }

    public List<Clan> allies(Clan clan) {
        List<Clan> list = new ArrayList<>();
        for (UUID id : clan.allies) {
            Clan ally = plugin.clans().byId(id);
            if (ally != null) {
                list.add(ally);
            }
        }
        list.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return list;
    }

    public List<Clan> requestsFor(Clan clan) {
        List<Clan> list = new ArrayList<>();
        Map<UUID, Long> map = requests.get(clan.id);
        if (map == null) {
            return list;
        }
        long now = System.currentTimeMillis();
        map.values().removeIf(expires -> expires < now);
        for (UUID id : new ArrayList<>(map.keySet())) {
            Clan from = plugin.clans().byId(id);
            if (from != null) {
                list.add(from);
            }
        }
        return list;
    }

    public boolean invite(Player player, Clan target) {
        Clan own = own(player);
        if (own == null || !allowed(player, own)) {
            return false;
        }
        if (target == own) {
            plugin.messages().send(player, "ally.err-self");
            return false;
        }
        if (own.allies.contains(target.id)) {
            plugin.messages().send(player, "ally.err-already", plugin.actions().pairs(target));
            return false;
        }
        if (own.allies.size() >= max()) {
            plugin.messages().send(player, "ally.err-max-self", "max", max());
            return false;
        }
        if (target.allies.size() >= max()) {
            plugin.messages().send(player, "ally.err-max-target", "max", max());
            return false;
        }
        if (requestsFor(own).contains(target)) {
            return accept(player, target);
        }
        Map<UUID, Long> map = requests.computeIfAbsent(target.id, key -> new HashMap<>());
        long now = System.currentTimeMillis();
        Long existing = map.get(own.id);
        if (existing != null && existing > now) {
            plugin.messages().send(player, "ally.err-pending", plugin.actions().pairs(target));
            return false;
        }
        int seconds = plugin.getConfig().getInt("settings.alliance-request-expire-seconds", 120);
        map.put(own.id, now + seconds * 1000L);
        plugin.messages().send(player, "ally.sent", plugin.actions().pairs(target));
        for (UUID id : target.members.keySet()) {
            Player online = Bukkit.getPlayer(id);
            if (online != null && plugin.roles().has(target, id, ClanPerm.ALLIANCE)) {
                plugin.messages().send(online, "ally.received", ClanActions.concat(plugin.actions().pairs(own),
                        "seconds", seconds));
            }
        }
        return true;
    }

    public boolean decline(Player player, Clan from) {
        Clan own = own(player);
        if (own == null || !allowed(player, own)) {
            return false;
        }
        if (!requestsFor(own).contains(from)) {
            plugin.messages().send(player, "ally.err-no-request");
            return false;
        }
        Map<UUID, Long> incoming = requests.get(own.id);
        if (incoming != null) {
            incoming.remove(from.id);
        }
        plugin.messages().send(player, "ally.declined-self", plugin.actions().pairs(from));
        plugin.actions().broadcast(from, "ally.declined", plugin.actions().pairs(own));
        return true;
    }

    public boolean accept(Player player, Clan from) {
        Clan own = own(player);
        if (own == null || !allowed(player, own)) {
            return false;
        }
        if (!requestsFor(own).contains(from)) {
            plugin.messages().send(player, "ally.err-no-request");
            return false;
        }
        if (own.allies.size() >= max()) {
            plugin.messages().send(player, "ally.err-max-self", "max", max());
            return false;
        }
        if (from.allies.size() >= max()) {
            plugin.messages().send(player, "ally.err-max-target", "max", max());
            return false;
        }
        Map<UUID, Long> incoming = requests.get(own.id);
        if (incoming != null) {
            incoming.remove(from.id);
        }
        Map<UUID, Long> outgoing = requests.get(from.id);
        if (outgoing != null) {
            outgoing.remove(own.id);
        }
        own.allies.add(from.id);
        from.allies.add(own.id);
        plugin.clans().markDirty();
        plugin.actions().broadcast(own, "ally.formed", plugin.actions().pairs(from));
        plugin.actions().broadcast(from, "ally.formed", plugin.actions().pairs(own));
        return true;
    }

    public boolean remove(Player player, Clan other) {
        Clan own = own(player);
        if (own == null || !allowed(player, own)) {
            return false;
        }
        if (!own.allies.contains(other.id)) {
            plugin.messages().send(player, "ally.err-not-allied");
            return false;
        }
        own.allies.remove(other.id);
        other.allies.remove(own.id);
        plugin.clans().markDirty();
        plugin.actions().broadcast(own, "ally.broken", plugin.actions().pairs(other));
        plugin.actions().broadcast(other, "ally.broken", plugin.actions().pairs(own));
        return true;
    }

    public void clearAll() {
        requests.clear();
    }
}
