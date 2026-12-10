package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.war.War;
import pclans.war.WarRequest;

import java.util.List;

public final class WarMenu extends Menu {

    public WarMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.war.title");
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
        War war = plugin.wars().warOf(clan);
        Object[] pairs = plugin.actions().pairs(clan);
        set(4, icon(Material.DIAMOND_SWORD, war == null ? "menu.war.info" : "menu.war.info-active", pairs));
        int min = plugin.getConfig().getInt("war.min-size", 2);
        int max = Math.min(plugin.getConfig().getInt("war.max-size", 10), min + 9);
        int count = Math.max(0, max - min + 1);
        int[] sizes = grid(1, count, 5);
        for (int i = 0; i < count; i++) {
            int chosen = min + i;
            set(sizes[i], iconBuilder(Material.IRON_SWORD, "menu.war.size", "size", chosen).amount(chosen).build(),
                    event -> go(ClanListMenu.chooser(plugin, viewer, target -> {
                        plugin.wars().sendRequest(viewer, target, chosen);
                        later(viewer::closeInventory);
                    }, () -> new WarMenu(plugin, viewer))));
        }
        List<WarRequest> requests = plugin.wars().incoming(clan);
        int shown = Math.min(requests.size(), 7);
        int[] slots = row(3, shown);
        for (int i = 0; i < shown; i++) {
            WarRequest request = requests.get(i);
            long seconds = Math.max(0, (request.expires() - System.currentTimeMillis()) / 1000);
            set(slots[i], icon(Material.PAPER, "menu.war.request", ClanActions.concat(plugin.actions().pairs(request.from()),
                    "size", request.size(), "seconds", seconds)), event ->
                    later(() -> {
                        if (event.isRightClick()) {
                            plugin.wars().decline(viewer, request.from());
                            new WarMenu(plugin, viewer).open();
                        } else {
                            plugin.wars().accept(viewer, request.from());
                        }
                    }));
        }
        if (war != null && war.state == War.State.SELECTING && plugin.clans().isOwner(viewer.getUniqueId(), clan)) {
            set(40, icon(Material.WRITABLE_BOOK, "menu.war.select"), event -> go(new WarSelectMenu(plugin, viewer, war)));
        }
        set(49, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
