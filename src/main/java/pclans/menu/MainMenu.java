package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.model.Role;

public final class MainMenu extends Menu {

    public MainMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        Clan clan = clan();
        if (clan == null) {
            return msg().get("menu.main.title", "tag", "", "clan", "");
        }
        return msg().get("menu.main.title", plugin.actions().pairs(clan));
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected void build() {
        Clan clan = clan();
        if (clan == null) {
            later(viewer::closeInventory);
            return;
        }
        fill();
        boolean admin = plugin.clans().isAdminViewing(viewer.getUniqueId());
        Role role = plugin.roles().roleOf(clan, viewer.getUniqueId());
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan), "role",
                admin ? msg().raw("menu.admin.role") : role.display(),
                "requests", plugin.wars().incoming(clan).size(),
                "ally_requests", plugin.alliances().requestsFor(clan).size(),
                "owned", clan.chests, "max_chests", plugin.vaults().max());
        set(4, icon(Material.WHITE_BANNER, "menu.main.info", pairs));

        if (admin) {
            set(0, icon(Material.BARRIER, "menu.admin.back"), event -> go(new AdminClansMenu(plugin, viewer)));
            set(1, icon(Material.NAME_TAG, "menu.admin.tag"), event ->
                    plugin.prompts().ask(viewer, "prompt.admin-tag", tag -> plugin.actions().changeTag(viewer, tag)));
            set(2, icon(Material.BOOK, "menu.admin.help"));
        }

        boolean leader = plugin.clans().isOwner(viewer.getUniqueId(), clan);
        int[] slots = grid(2, 11, 6);
        int next = 0;
        set(slots[next++], iconBuilder(Material.PLAYER_HEAD, "menu.main.members", pairs).owner(viewer).build(),
                event -> go(new MembersMenu(plugin, viewer)));
        set(slots[next++], icon(Material.GOLD_INGOT, "menu.main.bank", pairs), event -> go(new BankMenu(plugin, viewer)));
        set(slots[next++], icon(Material.CHEST, "menu.main.chest", pairs), event -> go(new ChestsMenu(plugin, viewer)));
        set(slots[next++], icon(Material.RED_BED, "menu.main.homes", pairs), event -> go(new HomesMenu(plugin, viewer)));
        set(slots[next++], icon(Material.DIAMOND_SWORD, "menu.main.war", pairs), event -> go(new WarMenu(plugin, viewer)));
        set(slots[next++], icon(Material.NETHERITE_INGOT, "menu.main.leagues", pairs), event -> go(new LeaguesMenu(plugin, viewer)));
        set(slots[next++], icon(Material.BOOK, "menu.main.ranking", pairs), event ->
                go(ClanListMenu.ranking(plugin, viewer, () -> new MainMenu(plugin, viewer))));
        set(slots[next++], icon(Material.SHIELD, "menu.main.alliances", pairs), event -> go(new AlliancesMenu(plugin, viewer)));
        set(slots[next++], icon(Material.IRON_SWORD, "menu.main.friendly", pairs), event ->
                go(new FriendlyFireMenu(plugin, viewer)));
        if (leader) {
            set(slots[next++], icon(Material.ORANGE_DYE, "menu.main.style", pairs), event ->
                    go(new StyleMenu(plugin, viewer, clan.tag, clan.name, clan.style, style -> {
                        plugin.actions().changeStyle(viewer, style);
                        new MainMenu(plugin, viewer).open();
                    })));
            set(slots[next], icon(Material.COMPARATOR, "menu.main.permissions", pairs), event ->
                    go(new PermissionsMenu(plugin, viewer)));
        } else {
            set(slots[next++], icon(Material.BARRIER, "menu.main.style-locked", pairs));
            set(slots[next], icon(Material.BARRIER, "menu.main.permissions-locked", pairs));
        }

        if (leader) {
            set(49, icon(Material.TNT, "menu.main.disband", pairs), event -> {
                if (event.isShiftClick() && plugin.actions().disband(viewer)) {
                    later(viewer::closeInventory);
                }
            });
        } else {
            set(49, icon(Material.OAK_DOOR, "menu.main.leave", pairs), event -> {
                if (plugin.actions().leave(viewer)) {
                    later(viewer::closeInventory);
                }
            });
        }
    }
}
