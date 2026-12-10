package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.Home;

import java.util.ArrayList;
import java.util.List;

public final class HomesMenu extends Menu {

    public HomesMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.homes.title");
    }

    @Override
    protected int size() {
        return 27;
    }

    @Override
    protected void build() {
        Clan clan = clan();
        if (clan == null) {
            later(viewer::closeInventory);
            return;
        }
        fill();
        int max = Math.max(1, Math.min(9, plugin.getConfig().getInt("settings.max-homes", 3)));
        List<String> names = new ArrayList<>(clan.homes.keySet());
        int[] slots = row(1, max);
        for (int i = 0; i < max; i++) {
            int slot = slots[i];
            if (i < names.size()) {
                String name = names.get(i);
                Home home = clan.homes.get(name);
                set(slot, icon(Material.RED_BED, "menu.homes.entry", "name", name, "world", home.world(),
                        "x", (int) home.x(), "y", (int) home.y(), "z", (int) home.z()), event -> {
                    if (event.isRightClick()) {
                        plugin.actions().delHome(viewer, name);
                        refresh();
                    } else {
                        plugin.actions().teleportHome(viewer, name);
                        later(viewer::closeInventory);
                    }
                });
            } else {
                set(slot, icon(Material.GRAY_BED, "menu.homes.empty"), event -> {
                    int n = 1;
                    while (clan.homes.containsKey("home" + n)) {
                        n++;
                    }
                    plugin.actions().setHome(viewer, "home" + n);
                    refresh();
                });
            }
        }
        set(22, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
