package pclans.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.menu.AdminClansMenu;
import pclans.menu.AlliancesMenu;
import pclans.menu.BankLogMenu;
import pclans.menu.BankMenu;
import pclans.menu.ChestsMenu;
import pclans.menu.FriendlyFireMenu;
import pclans.menu.ClanListMenu;
import pclans.menu.HomesMenu;
import pclans.menu.LeaguesMenu;
import pclans.menu.MainMenu;
import pclans.menu.MembersMenu;
import pclans.menu.PermissionsMenu;
import pclans.menu.StyleMenu;
import pclans.menu.WarMenu;
import pclans.menu.WarSelectMenu;
import pclans.model.Clan;
import pclans.util.Messages;
import pclans.util.Text;
import pclans.war.War;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ClanCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("recusar", "chat", "criar", "convidar", "aceitar", "sair", "expulsar", "promover",
            "rebaixar", "tag", "estilo", "deletar", "deletartodos", "resetclans", "resetar", "transferir", "banco", "home", "sethome", "delhome", "membros",
            "ranking", "ligas", "permissoes", "alianca", "fogoamigo", "bau", "guerra", "info", "ajuda", "admin", "reload");

    private final PClans plugin;

    public ClanCommand(PClans plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload") || sub.equals("recarregar")) {
            if (!sender.hasPermission("pclans.admin")) {
                msg().send(sender, "err.no-perm");
                return true;
            }
            plugin.reloadAll();
            msg().send(sender, "admin.reloaded");
            return true;
        }
        if (sub.equals("deletartodos") || sub.equals("apagartodos") || sub.equals("deleteall") || sub.equals("wipe")
                || sub.equals("resetar") || sub.equals("resetclans") || sub.equals("resetall")) {
            if (!sender.hasPermission("pclans.admin")) {
                msg().send(sender, "err.no-perm");
                return true;
            }
            if (args.length < 2 || !args[1].equalsIgnoreCase("confirmar")) {
                msg().send(sender, "admin.wipe-confirm");
                return true;
            }
            msg().send(sender, "admin.wiped", "count", plugin.actions().wipeAll());
            return true;
        }
        if (!(sender instanceof Player player)) {
            msg().send(sender, "err.players-only");
            return true;
        }
        if (args.length == 0) {
            openMain(player);
            return true;
        }
        ClanActions actions = plugin.actions();
        switch (sub) {
            case "admin" -> admin(player);
            case "criar", "create" -> create(player, args);
            case "convidar", "invite" -> {
                if (args.length < 2) {
                    msg().send(player, "usage.invite");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    msg().send(player, "err.player-offline", "player", args[1]);
                    return true;
                }
                actions.invite(player, target);
            }
            case "aceitar", "accept" -> actions.acceptInvite(player);
            case "recusar", "decline", "deny" -> actions.declineInvite(player);
            case "sair", "leave" -> actions.leave(player);
            case "expulsar", "kick" -> withMember(player, args, "usage.kick", actions::kick);
            case "promover", "promote" -> withMember(player, args, "usage.promote", actions::promote);
            case "rebaixar", "demote" -> withMember(player, args, "usage.demote", actions::demote);
            case "transferir", "transfer" -> withMember(player, args, "usage.transfer", actions::transfer);
            case "tag" -> {
                if (args.length < 2) {
                    msg().send(player, "usage.tag");
                    return true;
                }
                actions.changeTag(player, args[1]);
            }
            case "estilo", "style" -> style(player);
            case "deletar", "disband", "apagar" -> {
                if (args.length < 2 || !args[1].equalsIgnoreCase("confirmar")) {
                    msg().send(player, "clan.disband-confirm");
                    return true;
                }
                actions.disband(player);
            }
            case "banco", "bank" -> bank(player, args);
            case "home", "homes" -> home(player, args);
            case "sethome" -> {
                if (args.length < 2) {
                    msg().send(player, "usage.sethome");
                    return true;
                }
                actions.setHome(player, args[1]);
            }
            case "delhome" -> {
                if (args.length < 2) {
                    msg().send(player, "usage.delhome");
                    return true;
                }
                actions.delHome(player, args[1]);
            }
            case "membros", "members" -> requireClan(player, () -> new MembersMenu(plugin, player).open());
            case "ranking", "top" -> ClanListMenu.ranking(plugin, player, plugin.clans().view(player.getUniqueId()) == null
                    ? null : () -> new MainMenu(plugin, player)).open();
            case "ligas", "leagues" -> requireClan(player, () -> new LeaguesMenu(plugin, player).open());
            case "permissoes", "perms" -> requireClan(player, () -> {
                Clan clan = plugin.clans().view(player.getUniqueId());
                if (!plugin.clans().isOwner(player.getUniqueId(), clan)) {
                    msg().send(player, "err.leader-only");
                    return;
                }
                new PermissionsMenu(plugin, player).open();
            });
            case "alianca", "aliança", "aliados", "ally" -> alliance(player, args);
            case "fogoamigo", "ff" -> friendly(player, args);
            case "bau", "baú", "chest", "vault" -> chest(player, args);
            case "guerra", "war" -> war(player, args);
            case "chat", "c" -> {
                if (args.length < 2) {
                    plugin.chat().toggle(player);
                } else {
                    plugin.chat().send(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                }
            }
            case "info" -> info(player, args);
            default -> help(player);
        }
        return true;
    }

    private void admin(Player player) {
        if (!player.hasPermission("pclans.admin")) {
            msg().send(player, "admin.no-perm");
            return;
        }
        plugin.clans().clearAdminView(player.getUniqueId());
        new AdminClansMenu(plugin, player).open();
    }

    private void openMain(Player player) {
        if (plugin.clans().view(player.getUniqueId()) == null) {
            ClanListMenu.noClan(plugin, player).open();
        } else {
            new MainMenu(plugin, player).open();
        }
    }

    private void requireClan(Player player, Runnable runnable) {
        if (plugin.clans().view(player.getUniqueId()) == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        runnable.run();
    }

    private interface MemberAction {
        boolean run(Player actor, UUID target);
    }

    private void withMember(Player player, String[] args, String usage, MemberAction action) {
        if (args.length < 2) {
            msg().send(player, usage);
            return;
        }
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        UUID target = plugin.actions().memberByName(clan, args[1]);
        if (target == null) {
            msg().send(player, "err.not-member");
            return;
        }
        action.run(player, target);
    }

    private void create(Player player, String[] args) {
        if (args.length < 3) {
            plugin.actions().beginCreate(player);
            return;
        }
        if (plugin.clans().of(player.getUniqueId()) != null) {
            msg().send(player, "err.has-clan");
            return;
        }
        if (!plugin.actions().validTag(player, args[1]) || !plugin.actions().validName(player, args[2])) {
            return;
        }
        plugin.actions().openStyle(player, args[1], args[2]);
    }

    private void style(Player player) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (!plugin.clans().isOwner(player.getUniqueId(), clan)) {
            msg().send(player, "err.leader-only");
            return;
        }
        new StyleMenu(plugin, player, clan.tag, clan.name, clan.style, result -> plugin.actions().changeStyle(player, result)).open();
    }

    private void bank(Player player, String[] args) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2) {
            new BankMenu(plugin, player).open();
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("saldo") || action.equals("balance")) {
            msg().send(player, "bank.balance", "balance", Text.money(clan.bank));
            return;
        }
        if (action.equals("transacoes") || action.equals("transações") || action.equals("logs") || action.equals("log")) {
            new BankLogMenu(plugin, player).open();
            return;
        }
        if (args.length < 3) {
            msg().send(player, "usage.bank");
            return;
        }
        double amount = Text.parseAmount(args[2]);
        if (amount <= 0) {
            msg().send(player, "err.invalid-amount");
            return;
        }
        switch (action) {
            case "depositar", "deposit" -> plugin.actions().deposit(player, amount);
            case "sacar", "withdraw" -> plugin.actions().withdraw(player, amount);
            default -> msg().send(player, "usage.bank");
        }
    }

    private void home(Player player, String[] args) {
        if (plugin.clans().view(player.getUniqueId()) == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2) {
            new HomesMenu(plugin, player).open();
            return;
        }
        plugin.actions().teleportHome(player, args[1]);
    }

    private void alliance(Player player, String[] args) {
        if (plugin.clans().view(player.getUniqueId()) == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2 || args[1].equalsIgnoreCase("lista") || args[1].equalsIgnoreCase("list")) {
            new AlliancesMenu(plugin, player).open();
            return;
        }
        if (args.length < 3) {
            msg().send(player, "usage.ally");
            return;
        }
        Clan other = plugin.clans().find(args[2]);
        if (other == null) {
            msg().send(player, "err.clan-not-found", "clan", args[2]);
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "convidar", "invite" -> plugin.alliances().invite(player, other);
            case "aceitar", "accept" -> plugin.alliances().accept(player, other);
            case "recusar", "decline", "deny" -> plugin.alliances().decline(player, other);
            case "remover", "remove", "quebrar" -> plugin.alliances().remove(player, other);
            default -> msg().send(player, "usage.ally");
        }
    }

    private void chest(Player player, String[] args) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2) {
            new ChestsMenu(plugin, player).open();
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("comprar") || action.equals("buy")) {
            plugin.vaults().buy(player);
            return;
        }
        try {
            plugin.vaults().open(player, Integer.parseInt(action));
        } catch (NumberFormatException ex) {
            msg().send(player, "usage.chest");
        }
    }

    private void friendly(Player player, String[] args) {
        if (plugin.clans().view(player.getUniqueId()) == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2) {
            new FriendlyFireMenu(plugin, player).open();
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "membros", "members" -> plugin.actions().toggleFriendlyFire(player, true);
            case "aliados", "allies" -> plugin.actions().toggleFriendlyFire(player, false);
            default -> msg().send(player, "usage.friendly");
        }
    }

    private void war(Player player, String[] args) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, "err.no-clan");
            return;
        }
        if (args.length < 2) {
            new WarMenu(plugin, player).open();
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("selecionar") || action.equals("select")) {
            War war = plugin.wars().warOf(clan);
            if (war == null || war.state != War.State.SELECTING) {
                msg().send(player, "war.err-not-selecting");
                return;
            }
            new WarSelectMenu(plugin, player, war).open();
            return;
        }
        if (action.equals("aceitar") || action.equals("accept")) {
            Clan challenger = args.length < 3 ? null : plugin.clans().find(args[2]);
            if (challenger == null) {
                msg().send(player, "war.err-no-request");
                return;
            }
            plugin.wars().accept(player, challenger);
            return;
        }
        if (action.equals("recusar") || action.equals("decline") || action.equals("deny")) {
            Clan challenger = args.length < 3 ? null : plugin.clans().find(args[2]);
            if (challenger == null) {
                msg().send(player, "war.err-no-request");
                return;
            }
            plugin.wars().decline(player, challenger);
            return;
        }
        Clan target = plugin.clans().find(args[1]);
        if (target == null) {
            msg().send(player, "err.clan-not-found", "clan", args[1]);
            return;
        }
        if (args.length < 3) {
            msg().send(player, "usage.war");
            return;
        }
        int size;
        try {
            size = Integer.parseInt(args[2].toLowerCase(Locale.ROOT).split("x")[0]);
        } catch (NumberFormatException ex) {
            msg().send(player, "usage.war");
            return;
        }
        plugin.wars().sendRequest(player, target, size);
    }

    private void info(Player player, String[] args) {
        Clan clan = args.length >= 2 ? plugin.clans().find(args[1]) : plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            msg().send(player, args.length >= 2 ? "err.clan-not-found" : "err.no-clan", "clan", args.length >= 2 ? args[1] : "");
            return;
        }
        Object[] pairs = plugin.actions().pairs(clan);
        for (String line : msg().list("clan.info")) {
            player.sendMessage(Text.mini(msg().apply(line, pairs)));
        }
    }

    private void help(Player player) {
        for (String line : msg().list("help")) {
            if ((line.contains("/clan admin") || line.contains("/clan deletartodos"))
                    && !player.hasPermission("pclans.admin")) {
                continue;
            }
            player.sendMessage(Text.mini(msg().apply(line)));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String sub : SUBS) {
                if ((sub.equals("reload") || sub.equals("admin") || sub.equals("deletartodos")
                        || sub.equals("resetclans") || sub.equals("resetar"))
                        && !sender.hasPermission("pclans.admin")) {
                    continue;
                }
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (!(sender instanceof Player player)) {
            return out;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String current = args[args.length - 1].toLowerCase(Locale.ROOT);
        Clan own = plugin.clans().view(player.getUniqueId());
        List<String> options = new ArrayList<>();
        if (args.length == 2) {
            switch (sub) {
                case "convidar" -> Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
                case "expulsar", "promover", "rebaixar", "transferir" -> {
                    if (own != null) {
                        own.members.keySet().forEach(id -> options.add(plugin.actions().nameOf(id)));
                    }
                }
                case "banco" -> options.addAll(List.of("saldo", "depositar", "sacar", "transacoes"));
                case "home", "delhome" -> {
                    if (own != null) {
                        options.addAll(own.homes.keySet());
                    }
                }
                case "guerra" -> {
                    options.addAll(List.of("aceitar", "selecionar"));
                    plugin.clans().all().forEach(c -> options.add(c.tag));
                }
                case "info" -> plugin.clans().all().forEach(c -> options.add(c.tag));
                case "alianca" -> options.addAll(List.of("convidar", "aceitar", "recusar", "remover", "lista"));
                case "fogoamigo" -> options.addAll(List.of("membros", "aliados"));
                case "bau" -> {
                    options.add("comprar");
                    if (own != null) {
                        for (int i = 1; i <= own.chests; i++) {
                            options.add(String.valueOf(i));
                        }
                    }
                }
                case "deletar", "deletartodos", "apagartodos", "deleteall", "wipe", "resetar", "resetclans" -> options.add("confirmar");
                default -> {
                }
            }
        } else if (args.length == 3 && sub.equals("alianca")) {
            plugin.clans().all().forEach(c -> options.add(c.tag));
        } else if (args.length == 3 && sub.equals("guerra")) {
            if (args[1].equalsIgnoreCase("aceitar")) {
                plugin.clans().all().forEach(c -> options.add(c.tag));
            } else {
                int min = plugin.getConfig().getInt("war.min-size", 2);
                int max = plugin.getConfig().getInt("war.max-size", 10);
                for (int i = min; i <= max; i++) {
                    options.add(String.valueOf(i));
                }
            }
        }
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(current)) {
                out.add(option);
            }
        }
        return out;
    }
}
