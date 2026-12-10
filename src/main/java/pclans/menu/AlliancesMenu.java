package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.model.Clan;

import java.util.ArrayList;
import java.util.List;

public final class AlliancesMenu extends PagedMenu<Clan> {

    public AlliancesMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.alliances.title");
    }

    @Override
    protected List<Clan> items() {
        Clan clan = clan();
        return clan == null ? new ArrayList<>() : plugin.alliances().allies(clan);
    }

    @Override
    protected ItemStack icon(Clan ally, int index) {
        return icon(Material.SHIELD, "menu.alliances.entry", plugin.actions().pairs(ally));
    }

    @Override
    protected void click(Clan ally, InventoryClickEvent event) {
        if (event.isShiftClick()) {
            plugin.alliances().remove(viewer, ally);
            refresh();
        }
    }

    @Override
    protected void extra() {
        Clan clan = clan();
        int requests = clan == null ? 0 : plugin.alliances().requestsFor(clan).size();
        set(47, icon(Material.WRITABLE_BOOK, "menu.alliances.invite"), event ->
                go(ClanListMenu.chooser(plugin, viewer, target -> {
                    plugin.alliances().invite(viewer, target);
                    later(() -> new AlliancesMenu(plugin, viewer).open());
                }, () -> new AlliancesMenu(plugin, viewer))));
        set(49, backIcon(), event -> go(new MainMenu(plugin, viewer)));
        set(51, icon(Material.PAPER, "menu.alliances.requests", "requests", requests), event ->
                go(new AllianceRequestsMenu(plugin, viewer)));
    }
}
