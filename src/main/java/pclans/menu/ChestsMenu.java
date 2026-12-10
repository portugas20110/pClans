package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.util.Text;

public final class ChestsMenu extends Menu {

    public ChestsMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.chests.title");
    }

    @Override
    protected int size() {
        return 45;
    }

    @Override
    protected void build() {
        Clan clan = clan();
        if (clan == null) {
            later(viewer::closeInventory);
            return;
        }
        fill();
        int max = plugin.vaults().max();
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan), "owned", clan.chests, "max_chests", max);
        set(4, icon(Material.ENDER_CHEST, "menu.chests.info", pairs));
        int shown = Math.min(Math.max(max, clan.chests), 10);
        int[] slots = grid(2, shown, 5);
        String source = msg().raw(plugin.vaults().payFromPlayer() ? "menu.chests.source-player" : "menu.chests.source-bank");
        for (int i = 0; i < shown; i++) {
            int number = i + 1;
            if (number <= clan.chests) {
                set(slots[i], icon(Material.CHEST, "menu.chests.entry", "number", number,
                        "items", plugin.vaults().items(clan, number)), event ->
                        later(() -> plugin.vaults().open(viewer, number)));
            } else if (number == clan.chests + 1) {
                set(slots[i], icon(Material.ENDER_CHEST, "menu.chests.buy", "number", number,
                        "price", Text.money(plugin.vaults().priceFor(number)), "source", source), event -> {
                    plugin.vaults().buy(viewer);
                    refresh();
                });
            } else {
                set(slots[i], icon(Material.RED_STAINED_GLASS, "menu.chests.locked", "number", number));
            }
        }
        set(40, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
