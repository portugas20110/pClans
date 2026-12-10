package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.model.Role;

public final class RolePermsMenu extends Menu {

    private final Role role;

    public RolePermsMenu(PClans plugin, Player viewer, Role role) {
        super(plugin, viewer);
        this.role = role;
    }

    @Override
    protected Component title() {
        return msg().get("menu.perms.role-title", "role", role.display());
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
        ClanPerm[] values = ClanPerm.values();
        int[] slots = grid(1, values.length, 5);
        for (int i = 0; i < values.length; i++) {
            ClanPerm perm = values[i];
            boolean enabled = plugin.roles().permsOf(clan, role.id()).contains(perm);
            set(slots[i], iconBuilder(perm.icon(), "menu.perms.perm", "perm", msg().raw("perm." + perm.name()),
                    "state", msg().raw(enabled ? "menu.common.enabled" : "menu.common.disabled")).glow(enabled).build(), event -> {
                plugin.actions().togglePerm(viewer, role.id(), perm);
                refresh();
            });
        }
        set(40, backIcon(), event -> go(new PermissionsMenu(plugin, viewer)));
    }
}
