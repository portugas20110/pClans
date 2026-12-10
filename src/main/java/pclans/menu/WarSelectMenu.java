package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.model.Clan;
import pclans.war.War;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WarSelectMenu extends PagedMenu<UUID> {

    private final War war;

    public WarSelectMenu(PClans plugin, Player viewer, War war) {
        super(plugin, viewer);
        this.war = war;
    }

    @Override
    protected Component title() {
        return msg().get("menu.warselect.title", "size", war.size);
    }

    @Override
    protected List<UUID> items() {
        Clan clan = clan();
        List<UUID> list = new ArrayList<>();
        if (clan == null) {
            return list;
        }
        for (UUID id : clan.members.keySet()) {
            if (Bukkit.getPlayer(id) != null) {
                list.add(id);
            }
        }
        list.sort((a, b) -> plugin.actions().nameOf(a).compareToIgnoreCase(plugin.actions().nameOf(b)));
        return list;
    }

    @Override
    protected ItemStack icon(UUID id, int index) {
        Clan clan = clan();
        boolean selected = clan != null && war.selection(clan).contains(id);
        return iconBuilder(Material.PLAYER_HEAD, "menu.warselect.entry", "player", plugin.actions().nameOf(id),
                "state", msg().raw(selected ? "menu.warselect.selected" : "menu.warselect.not-selected"))
                .owner(plugin.actions().offline(id)).glow(selected).build();
    }

    @Override
    protected void click(UUID id, InventoryClickEvent event) {
        plugin.wars().toggle(viewer, id);
        refresh();
    }

    @Override
    protected void extra() {
        Clan clan = clan();
        int count = clan == null ? 0 : war.selection(clan).size();
        set(49, icon(Material.LIME_CONCRETE, "menu.warselect.confirm", "count", count, "size", war.size), event -> {
            plugin.wars().confirm(viewer);
            refresh();
        });
    }
}
