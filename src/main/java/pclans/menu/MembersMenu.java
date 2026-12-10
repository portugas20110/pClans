package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MembersMenu extends PagedMenu<UUID> {

    public MembersMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.members.title");
    }

    @Override
    protected List<UUID> items() {
        Clan clan = clan();
        List<UUID> list = new ArrayList<>();
        if (clan == null) {
            return list;
        }
        list.addAll(clan.members.keySet());
        list.sort((a, b) -> {
            int weight = Integer.compare(plugin.roles().roleOf(clan, b).weight(), plugin.roles().roleOf(clan, a).weight());
            if (weight != 0) {
                return weight;
            }
            return plugin.actions().nameOf(a).compareToIgnoreCase(plugin.actions().nameOf(b));
        });
        return list;
    }

    @Override
    protected ItemStack icon(UUID id, int index) {
        Clan clan = clan();
        Role role = plugin.roles().roleOf(clan, id);
        boolean online = Bukkit.getPlayer(id) != null;
        return iconBuilder(Material.PLAYER_HEAD, "menu.members.entry", "player", plugin.actions().nameOf(id),
                "role", role.display(), "status", msg().raw(online ? "menu.common.online" : "menu.common.offline"))
                .owner(plugin.actions().offline(id)).build();
    }

    @Override
    protected void click(UUID id, InventoryClickEvent event) {
        switch (event.getClick()) {
            case LEFT -> plugin.actions().promote(viewer, id);
            case RIGHT -> plugin.actions().demote(viewer, id);
            case SHIFT_LEFT, SHIFT_RIGHT -> plugin.actions().kick(viewer, id);
            default -> {
            }
        }
        refresh();
    }

    @Override
    protected void extra() {
        set(49, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
