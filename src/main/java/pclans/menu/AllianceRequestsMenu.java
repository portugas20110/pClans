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

public final class AllianceRequestsMenu extends PagedMenu<Clan> {

    public AllianceRequestsMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.allyreq.title");
    }

    @Override
    protected List<Clan> items() {
        Clan clan = clan();
        return clan == null ? new ArrayList<>() : plugin.alliances().requestsFor(clan);
    }

    @Override
    protected ItemStack icon(Clan from, int index) {
        return icon(Material.PAPER, "menu.allyreq.entry", plugin.actions().pairs(from));
    }

    @Override
    protected void click(Clan from, InventoryClickEvent event) {
        if (event.isRightClick()) {
            plugin.alliances().decline(viewer, from);
        } else {
            plugin.alliances().accept(viewer, from);
        }
        later(() -> new AlliancesMenu(plugin, viewer).open());
    }

    @Override
    protected void extra() {
        set(49, backIcon(), event -> go(new AlliancesMenu(plugin, viewer)));
    }
}
