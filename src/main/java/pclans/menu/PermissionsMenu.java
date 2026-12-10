package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.Role;

import java.util.ArrayList;
import java.util.List;

public final class PermissionsMenu extends Menu {

    public PermissionsMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.perms.title");
    }

    @Override
    protected int size() {
        return 45;
    }

    @Override
    protected void build() {
        fill();
        List<Role> list = new ArrayList<>();
        for (Role role : plugin.roles().all()) {
            if (!plugin.roles().isLeader(role.id())) {
                list.add(role);
            }
        }
        int[] slots = grid(1, Math.min(list.size(), 15), 5);
        for (int i = 0; i < slots.length; i++) {
            Role role = list.get(i);
            set(slots[i], icon(Material.PAPER, "menu.perms.role", "role", role.display()), event ->
                    go(new RolePermsMenu(plugin, viewer, role)));
        }
        set(40, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
