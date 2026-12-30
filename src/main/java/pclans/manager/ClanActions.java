package pclans.manager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.event.ClanJoinEvent;
import pclans.event.ClanKickEvent;
import pclans.event.ClanLeaveEvent;
import pclans.menu.FriendlyFireMenu;
import pclans.menu.Menu;
import pclans.menu.StyleMenu;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.model.ClanStyle;
import pclans.model.Home;
import pclans.model.League;
import pclans.model.Role;
import pclans.util.Messages;
import pclans.util.Text;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class ClanActions {

    private record Invite(UUID clanId, UUID inviter, long expires) {
    }

    private final PClans plugin;
    private final Map<UUID, Invite> invites = new HashMap<>();

    public ClanActions(PClans plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    public static Object[] concat(Object[] first, Object... second) {
        Object[] out = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, out, first.length, second.length);
        return out;
    }

    public String nameOf(UUID id) {
        if (id == null) {
            return "?";
        }
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "?" : name;
    }

    public Object[] pairs(Clan clan) {
        League league = plugin.leagues().of(clan.points);
        League next = plugin.leagues().next(league);
        return new Object[]{
                "clan", clan.nameMini(),
                "tag", clan.tagMini(),
                "clan_plain", clan.name,
                "tag_plain", clan.tag,
                "league", league.display(),
                "next_league", next == null ? "-" : next.display(),
                "needed", next == null ? 0 : Math.max(0, next.minPoints() - clan.points),
                "points", clan.points,
                "kdr", Text.ratio(clan.kdr()),
                "kills", clan.kills,
                "deaths", clan.deaths,
                "wins", clan.wins,
                "losses", clan.losses,
                "members", clan.members.size(),
                "max", cfg().getInt("settings.max-members", 25),
                "bank", Text.money(clan.bank),
                "leader", nameOf(clan.leader),
                "rank", plugin.clans().position(clan),
                "allies", clan.allies.size(),
                "max_allies", cfg().getInt("settings.max-alliances", 5)
        };
    }

    public void broadcast(Clan clan, String key, Object... pairs) {
        Component component = msg().get(key, pairs);
        for (UUID id : clan.members.keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.sendMessage(component);
            }
        }
    }

    public UUID memberByName(Clan clan, String name) {
        for (UUID id : clan.members.keySet()) {
            String known = Bukkit.getOfflinePlayer(id).getName();
            if (known != null && known.equalsIgnoreCase(name)) {
                return id;
            }
        }
        return null;
    }

    private Clan clanOrError(Player player) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
        }
        return clan;
    }

    private boolean allowed(Player player, Clan clan, ClanPerm perm) {
        if (plugin.clans().isAdminViewing(player.getUniqueId())) {
            return true;
        }
        if (plugin.roles().has(clan, player.getUniqueId(), perm)) {
            return true;
        }
        msg().send(player, "err.no-perm");
        return false;
    }

    private boolean isLeader(Player player, Clan clan) {
        if (plugin.clans().isOwner(player.getUniqueId(), clan)) {
            return true;
        }
        msg().send(player, "err.leader-only");
        return false;
    }

                                                                                     
    private Role effectiveRole(Player player, Clan clan) {
        return plugin.clans().isAdminViewing(player.getUniqueId())
                ? plugin.roles().leader()
                : plugin.roles().roleOf(clan, player.getUniqueId());
    }

                                                                                 
    private static final String SYMBOL_CHARS = "[\\p{L}\\p{N}\\p{M}\\p{S}\\p{P}_\\uE000-\\uF8FF\\uFE0F&&[^<>&§%{}\\s/\\\\|;:\"]]+";

    private boolean allowedChars(String text, String key) {
        String configured = cfg().getString(key, SYMBOL_CHARS);
        return text.matches(SYMBOL_CHARS) || text.matches(configured);
    }

    public boolean validTag(CommandSender sender, String tag) {
        int min = cfg().getInt("settings.tag.min-length", 2);
        int max = cfg().getInt("settings.tag.max-length", 5);
        if (tag.length() < min || tag.length() > max) {
            msg().send(sender, "err.tag-length", "min", min, "max", max);
            return false;
        }
        if (!allowedChars(tag, "settings.tag.pattern")) {
            msg().send(sender, "err.tag-chars");
            return false;
        }
        return notBlocked(sender, tag);
    }

    public boolean validName(CommandSender sender, String name) {
        int min = cfg().getInt("settings.name.min-length", 3);
        int max = cfg().getInt("settings.name.max-length", 16);
        if (name.length() < min || name.length() > max) {
            msg().send(sender, "err.name-length", "min", min, "max", max);
            return false;
        }
        if (!allowedChars(name, "settings.name.pattern")) {
            msg().send(sender, "err.name-chars");
            return false;
        }
        return notBlocked(sender, name);
    }

    private boolean notBlocked(CommandSender sender, String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String word : cfg().getStringList("settings.blocked-words")) {
            if (!word.isBlank() && lower.contains(word.toLowerCase(Locale.ROOT))) {
                msg().send(sender, "err.blocked-word");
                return false;
            }
        }
        return true;
    }

    public void beginCreate(Player player) {
        if (plugin.clans().of(player.getUniqueId()) != null) {
            msg().send(player, "err.has-clan");
            return;
        }
        askTag(player);
    }

    private void sound(Player player, String name, float pitch) {
        if (!cfg().getBoolean("sounds.enabled", true)) {
            return;
        }
        Text.sound(player, cfg().getString("sounds." + name, ""), (float) cfg().getDouble("sounds.volume", 1.0), pitch);
    }

    private void askTag(Player player) {
        sound(player, "prompt", 1.2f);
        plugin.prompts().ask(player, "prompt.tag", tag -> {
            if (!validTag(player, tag)) {
                sound(player, "error", 1f);
                askTag(player);
                return;
            }
            if (plugin.clans().byTag(tag) != null) {
                msg().send(player, "err.tag-taken");
                sound(player, "error", 1f);
                askTag(player);
                return;
            }
            sound(player, "accepted", 1.2f);
            askName(player, tag);
        });
    }

    private void askName(Player player, String tag) {
        sound(player, "prompt", 1.5f);
        plugin.prompts().ask(player, "prompt.name", name -> {
            if (!validName(player, name)) {
                sound(player, "error", 1f);
                askName(player, tag);
                return;
            }
            if (plugin.clans().byName(name) != null) {
                msg().send(player, "err.name-taken");
                sound(player, "error", 1f);
                askName(player, tag);
                return;
            }
            sound(player, "accepted", 1.5f);
            openStyle(player, tag, name);
        });
    }

    public void openStyle(Player player, String tag, String name) {
        if (plugin.clans().of(player.getUniqueId()) != null) {
            msg().send(player, "err.has-clan");
            return;
        }
        if (plugin.clans().byTag(tag) != null) {
            msg().send(player, "err.tag-taken");
            return;
        }
        if (plugin.clans().byName(name) != null) {
            msg().send(player, "err.name-taken");
            return;
        }
        new StyleMenu(plugin, player, tag, name, ClanStyle.defaults(), style -> create(player, tag, name, style)).open();
    }

    public boolean create(Player player, String tag, String name, ClanStyle style) {
        if (plugin.clans().of(player.getUniqueId()) != null) {
            msg().send(player, "err.has-clan");
            return false;
        }
        if (!validTag(player, tag) || !validName(player, name)) {
            return false;
        }
        if (plugin.clans().byTag(tag) != null) {
            msg().send(player, "err.tag-taken");
            return false;
        }
        if (plugin.clans().byName(name) != null) {
            msg().send(player, "err.name-taken");
            return false;
        }
        double cost = cfg().getDouble("settings.creation-cost", 0);
        if (cost > 0) {
            if (!plugin.bank().available()) {
                msg().send(player, "err.no-economy");
                return false;
            }
            if (!plugin.bank().take(player, cost)) {
                msg().send(player, "err.no-money", "amount", Text.money(cost));
                return false;
            }
        }
        Clan clan = plugin.clans().create(name, tag, style, player.getUniqueId(), plugin.roles().leader().id());
        msg().send(player, "clan.created", pairs(clan));
        sound(player, "created", 1f);
        if (cfg().getBoolean("settings.create-title", true)) {
            player.showTitle(Title.title(msg().get("clan.created-title", pairs(clan)),
                    msg().get("clan.created-subtitle", pairs(clan)),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(4), Duration.ofMillis(800))));
        }
        if (cfg().getBoolean("settings.broadcast-clan-creation", true)) {
            plugin.getServer().broadcast(msg().get("clan.created-broadcast", concat(pairs(clan), "player", player.getName())));
        }
        return true;
    }

    public boolean changeStyle(Player player, ClanStyle style) {
        Clan clan = clanOrError(player);
        if (clan == null || !isLeader(player, clan)) {
            return false;
        }
        clan.style = style;
        plugin.clans().markDirty();
        msg().send(player, "clan.style-changed", pairs(clan));
        return true;
    }

    public boolean invite(Player actor, Player target) {
        Clan clan = clanOrError(actor);
        if (clan == null || !allowed(actor, clan, ClanPerm.INVITE)) {
            return false;
        }
        if (target.getUniqueId().equals(actor.getUniqueId())) {
            msg().send(actor, "err.self");
            return false;
        }
        if (plugin.clans().of(target.getUniqueId()) != null) {
            msg().send(actor, "err.target-has-clan", "player", target.getName());
            return false;
        }
        if (clan.members.size() >= cfg().getInt("settings.max-members", 25)) {
            msg().send(actor, "err.clan-full");
            return false;
        }
        long expires = System.currentTimeMillis() + cfg().getInt("settings.invite-expire-seconds", 60) * 1000L;
        invites.put(target.getUniqueId(), new Invite(clan.id, actor.getUniqueId(), expires));
        msg().send(actor, "clan.invite-sent", concat(pairs(clan), "player", target.getName()));
        msg().send(target, "clan.invite-received", concat(pairs(clan), "inviter", actor.getName(),
                "seconds", cfg().getInt("settings.invite-expire-seconds", 60)));
        return true;
    }

    public boolean declineInvite(Player player) {
        Invite invite = invites.remove(player.getUniqueId());
        if (invite == null || invite.expires() < System.currentTimeMillis()) {
            msg().send(player, "clan.no-invite");
            return false;
        }
        msg().send(player, "clan.invite-declined-self");
        Player inviter = Bukkit.getPlayer(invite.inviter());
        if (inviter != null) {
            msg().send(inviter, "clan.invite-declined", "player", player.getName());
        }
        return true;
    }

    public boolean acceptInvite(Player player) {
        if (plugin.clans().of(player.getUniqueId()) != null) {
            msg().send(player, "err.has-clan");
            return false;
        }
        Invite invite = invites.remove(player.getUniqueId());
        Clan clan = invite == null ? null : plugin.clans().byId(invite.clanId());
        if (invite == null || clan == null || invite.expires() < System.currentTimeMillis()) {
            msg().send(player, "clan.no-invite");
            return false;
        }
        if (clan.members.size() >= cfg().getInt("settings.max-members", 25)) {
            msg().send(player, "err.clan-full");
            return false;
        }
        plugin.clans().addMember(clan, player.getUniqueId(), plugin.roles().base().id());
        Bukkit.getPluginManager().callEvent(new ClanJoinEvent(player.getUniqueId(), clan, invite.inviter()));
        msg().send(player, "clan.joined", pairs(clan));
        broadcast(clan, "clan.member-joined", "player", player.getName());
        return true;
    }

    public boolean leave(Player player) {
        Clan clan = plugin.clans().of(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return false;
        }
        if (player.getUniqueId().equals(clan.leader)) {
            msg().send(player, "clan.leader-cannot-leave");
            return false;
        }
        plugin.clans().removeMember(clan, player.getUniqueId());
        Bukkit.getPluginManager().callEvent(new ClanLeaveEvent(player.getUniqueId(), clan, false));
        msg().send(player, "clan.left", pairs(clan));
        broadcast(clan, "clan.member-left", "player", player.getName());
        return true;
    }

    public boolean kick(Player actor, UUID target) {
        Clan clan = clanOrError(actor);
        if (clan == null || !allowed(actor, clan, ClanPerm.KICK)) {
            return false;
        }
        if (!clan.isMember(target)) {
            msg().send(actor, "err.not-member");
            return false;
        }
        if (target.equals(actor.getUniqueId())) {
            msg().send(actor, "err.self");
            return false;
        }
        if (plugin.roles().roleOf(clan, target).weight() >= effectiveRole(actor, clan).weight()) {
            msg().send(actor, "err.higher-rank");
            return false;
        }
        String name = nameOf(target);
        plugin.clans().removeMember(clan, target);
        Bukkit.getPluginManager().callEvent(new ClanLeaveEvent(target, clan, true));
        Bukkit.getPluginManager().callEvent(new ClanKickEvent(target, clan, actor.getUniqueId()));
        broadcast(clan, "clan.member-kicked", "player", name, "actor", actor.getName());
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            online.closeInventory();
            msg().send(online, "clan.you-kicked", concat(pairs(clan), "actor", actor.getName()));
        }
        return true;
    }

    public boolean promote(Player actor, UUID target) {
        Clan clan = clanOrError(actor);
        if (clan == null || !allowed(actor, clan, ClanPerm.PROMOTE)) {
            return false;
        }
        if (!clan.isMember(target)) {
            msg().send(actor, "err.not-member");
            return false;
        }
        Role actorRole = effectiveRole(actor, clan);
        Role current = plugin.roles().roleOf(clan, target);
        if (plugin.roles().isLeader(current.id()) || current.weight() >= actorRole.weight()) {
            msg().send(actor, "err.higher-rank");
            return false;
        }
        Role next = plugin.roles().next(current);
        if (next == null || next.weight() >= actorRole.weight()) {
            msg().send(actor, "err.cannot-promote");
            return false;
        }
        clan.members.put(target, next.id());
        plugin.clans().markDirty();
        broadcast(clan, "clan.promoted", "player", nameOf(target), "role", next.display(), "actor", actor.getName());
        return true;
    }

    public boolean demote(Player actor, UUID target) {
        Clan clan = clanOrError(actor);
        if (clan == null || !allowed(actor, clan, ClanPerm.DEMOTE)) {
            return false;
        }
        if (!clan.isMember(target)) {
            msg().send(actor, "err.not-member");
            return false;
        }
        Role actorRole = effectiveRole(actor, clan);
        Role current = plugin.roles().roleOf(clan, target);
        if (plugin.roles().isLeader(current.id()) || current.weight() >= actorRole.weight()) {
            msg().send(actor, "err.higher-rank");
            return false;
        }
        Role previous = plugin.roles().previous(current);
        if (previous == null) {
            msg().send(actor, "err.cannot-demote");
            return false;
        }
        clan.members.put(target, previous.id());
        plugin.clans().markDirty();
        broadcast(clan, "clan.demoted", "player", nameOf(target), "role", previous.display(), "actor", actor.getName());
        return true;
    }

    public boolean changeTag(Player player, String tag) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.TAG_CHANGE) || !validTag(player, tag)) {
            return false;
        }
        Clan other = plugin.clans().byTag(tag);
        if (other != null && other != clan) {
            msg().send(player, "err.tag-taken");
            return false;
        }
        double cost = cfg().getDouble("settings.tag-change-cost", 0);
        if (cost > 0 && !plugin.clans().isAdminViewing(player.getUniqueId())) {
            if (!plugin.bank().available()) {
                msg().send(player, "err.no-economy");
                return false;
            }
            if (!plugin.bank().take(player, cost)) {
                msg().send(player, "err.no-money", "amount", Text.money(cost));
                return false;
            }
        }
        clan.tag = tag;
        plugin.clans().markDirty();
        broadcast(clan, "clan.tag-changed", concat(pairs(clan), "player", player.getName()));
        return true;
    }

    public boolean disband(Player player) {
        Clan clan = clanOrError(player);
        if (clan == null || !isLeader(player, clan)) {
            return false;
        }
        if (plugin.wars().isBusy(clan)) {
            msg().send(player, "war.err-busy-self");
            return false;
        }
        broadcast(clan, "clan.disbanded", pairs(clan));
        plugin.vaults().purge(clan);
        plugin.clans().delete(clan);
        return true;
    }

    public boolean transfer(Player player, UUID target) {
        Clan clan = clanOrError(player);
        if (clan == null || !isLeader(player, clan)) {
            return false;
        }
        if (!clan.isMember(target) || target.equals(clan.leader)) {
            msg().send(player, "err.not-member");
            return false;
        }
        Role leaderRole = plugin.roles().leader();
        Role fallback = plugin.roles().previous(leaderRole);
        if (clan.leader != null) {
            clan.members.put(clan.leader, fallback == null ? plugin.roles().base().id() : fallback.id());
        }
        clan.members.put(target, leaderRole.id());
        clan.leader = target;
        plugin.clans().markDirty();
        broadcast(clan, "clan.transferred", "player", nameOf(target));
        return true;
    }

    public boolean deposit(Player player, double amount) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.BANK_DEPOSIT)) {
            return false;
        }
        if (!plugin.bank().available()) {
            msg().send(player, "err.no-economy");
            return false;
        }
        if (amount <= 0) {
            msg().send(player, "err.invalid-amount");
            return false;
        }
        if (!plugin.bank().take(player, amount)) {
            msg().send(player, "err.no-money", "amount", Text.money(amount));
            return false;
        }
        clan.bank += amount;
        plugin.clans().markDirty();
        plugin.logs().add("deposit", clan, player.getName(), amount, clan.bank);
        Menu.refreshBank(clan.id);
        msg().send(player, "bank.deposited", "amount", Text.money(amount), "balance", Text.money(clan.bank));
        return true;
    }

    public boolean withdraw(Player player, double amount) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.BANK_WITHDRAW)) {
            return false;
        }
        if (!plugin.bank().available()) {
            msg().send(player, "err.no-economy");
            return false;
        }
        if (amount <= 0) {
            msg().send(player, "err.invalid-amount");
            return false;
        }
        if (clan.bank < amount) {
            msg().send(player, "bank.insufficient", "balance", Text.money(clan.bank));
            return false;
        }
        if (!plugin.bank().give(player, amount)) {
            msg().send(player, "err.no-economy");
            return false;
        }
        clan.bank -= amount;
        plugin.clans().markDirty();
        plugin.logs().add("withdraw", clan, player.getName(), amount, clan.bank);
        Menu.refreshBank(clan.id);
        msg().send(player, "bank.withdrawn", "amount", Text.money(amount), "balance", Text.money(clan.bank));
        return true;
    }

    public boolean setHome(Player player, String name) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.HOME_SET)) {
            return false;
        }
        if (!name.matches(SYMBOL_CHARS.replace("+", "{1,16}"))) {
            msg().send(player, "home.invalid-name");
            return false;
        }
        if (plugin.wars().isInWar(player.getUniqueId())) {
            msg().send(player, "home.in-war");
            return false;
        }
        String key = name.toLowerCase(Locale.ROOT);
        int max = cfg().getInt("settings.max-homes", 3);
        if (!clan.homes.containsKey(key) && clan.homes.size() >= max) {
            msg().send(player, "home.max", "max", max);
            return false;
        }
        clan.homes.put(key, Home.of(player.getLocation()));
        plugin.clans().markDirty();
        msg().send(player, "home.set", "name", key);
        return true;
    }

    public boolean delHome(Player player, String name) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.HOME_DELETE)) {
            return false;
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (clan.homes.remove(key) == null) {
            msg().send(player, "home.not-found", "name", key);
            return false;
        }
        plugin.clans().markDirty();
        msg().send(player, "home.deleted", "name", key);
        return true;
    }

    public boolean teleportHome(Player player, String name) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.HOME_TELEPORT)) {
            return false;
        }
        if (plugin.wars().isInWar(player.getUniqueId())) {
            msg().send(player, "home.in-war");
            return false;
        }
        String key = name.toLowerCase(Locale.ROOT);
        Home home = clan.homes.get(key);
        Location target = home == null ? null : home.toLocation();
        if (target == null) {
            msg().send(player, "home.not-found", "name", key);
            return false;
        }
        int delay = cfg().getInt("settings.home-teleport-delay-seconds", 3);
        if (delay <= 0) {
            player.teleport(target);
            msg().send(player, "home.teleported", "name", key);
            return true;
        }
        Location start = player.getLocation();
        msg().send(player, "home.teleporting", "name", key, "seconds", delay);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            Location now = player.getLocation();
            if (now.getWorld() != start.getWorld() || now.distanceSquared(start) > 1.5) {
                msg().send(player, "home.cancelled");
                return;
            }
            if (plugin.wars().isInWar(player.getUniqueId())) {
                return;
            }
            player.teleport(target);
            msg().send(player, "home.teleported", "name", key);
        }, delay * 20L);
        return true;
    }

    public List<String> homeNames(Clan clan) {
        return new ArrayList<>(clan.homes.keySet());
    }

    public boolean togglePerm(Player player, String roleId, ClanPerm perm) {
        Clan clan = clanOrError(player);
        if (clan == null || !isLeader(player, clan)) {
            return false;
        }
        if (plugin.roles().isLeader(roleId)) {
            return false;
        }
        EnumSet<ClanPerm> set = EnumSet.noneOf(ClanPerm.class);
        set.addAll(plugin.roles().permsOf(clan, roleId));
        if (!set.remove(perm)) {
            set.add(perm);
        }
        clan.perms.put(roleId, set);
        plugin.clans().markDirty();
        return true;
    }

    public boolean toggleFriendlyFire(Player player, boolean members) {
        Clan clan = clanOrError(player);
        if (clan == null || !allowed(player, clan, ClanPerm.FRIENDLY_FIRE)) {
            return false;
        }
        boolean value;
        if (members) {
            clan.memberFire = !clan.memberFire;
            value = clan.memberFire;
        } else {
            clan.allyFire = !clan.allyFire;
            value = clan.allyFire;
        }
        plugin.clans().markDirty();
                                                                               
                                                                                
        Menu.refreshOpen(FriendlyFireMenu.class, members ? clan.id : null);
        broadcast(clan, members ? "friendly.members-toggled" : "friendly.allies-toggled",
                "state", msg().raw(value ? "menu.common.enabled" : "menu.common.disabled"), "player", player.getName());
        return true;
    }

    public OfflinePlayer offline(UUID id) {
        return Bukkit.getOfflinePlayer(id);
    }

                                                                                                
    public int wipeAll() {
        plugin.wars().cancelAll();
        int count = plugin.clans().deleteAll();
        invites.clear();
        plugin.alliances().clearAll();
        plugin.vaults().purgeAll();
        plugin.logs().clearAll();
        plugin.limiter().clearAll();
        plugin.chat().clearAll();
        return count;
    }
}
