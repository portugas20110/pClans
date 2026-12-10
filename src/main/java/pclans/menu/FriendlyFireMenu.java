package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.Clan;

public final class FriendlyFireMenu extends Menu {

    public FriendlyFireMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.friendly.title");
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
        int[] slots = row(1, 2);
        toggle(slots[0], Material.IRON_SWORD, "menu.friendly.members", clan.memberFire, true);
        toggle(slots[1], Material.GOLDEN_SWORD, "menu.friendly.allies", clan.allyFire, false);
        set(22, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }

    private void toggle(int slot, Material material, String key, boolean enabled, boolean members) {
        set(slot, iconBuilder(material, key, "state",
                        msg().raw(enabled ? "menu.common.enabled" : "menu.common.disabled"))
                        .glow(enabled).build(),
                event -> later(() -> plugin.actions().toggleFriendlyFire(viewer, members)));
    }
}
