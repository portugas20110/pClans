package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;

import java.util.List;

                                                                                                        
public final class AdminClansMenu extends PagedMenu<Clan> {

    public AdminClansMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
        plugin.clans().clearAdminView(viewer.getUniqueId());
    }

    @Override
    protected Component title() {
        return msg().get("menu.admin.title");
    }

    @Override
    protected List<Clan> items() {
        return plugin.clans().ranking();
    }

    @Override
    protected ItemStack icon(Clan clan, int index) {
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan), "position", index + 1);
        return iconBuilder(Material.WHITE_BANNER, "menu.admin.entry", pairs).build();
    }

    @Override
    protected void click(Clan clan, InventoryClickEvent event) {
        plugin.clans().setAdminView(viewer.getUniqueId(), clan);
        go(new MainMenu(plugin, viewer));
    }

    @Override
    protected void extra() {
        set(49, icon(Material.BOOK, "menu.admin.info"));
    }
}
