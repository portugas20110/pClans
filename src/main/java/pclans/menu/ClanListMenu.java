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
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ClanListMenu extends PagedMenu<Clan> {

    private final String titleKey;
    private final Consumer<Clan> onSelect;
    private final boolean createButton;
    private final Supplier<Menu> back;

    private ClanListMenu(PClans plugin, Player viewer, String titleKey, Consumer<Clan> onSelect,
                         boolean createButton, Supplier<Menu> back) {
        super(plugin, viewer);
        this.titleKey = titleKey;
        this.onSelect = onSelect;
        this.createButton = createButton;
        this.back = back;
    }

    public static ClanListMenu noClan(PClans plugin, Player viewer) {
        return new ClanListMenu(plugin, viewer, "menu.noclan.title", null, true, null);
    }

    public static ClanListMenu ranking(PClans plugin, Player viewer, Supplier<Menu> back) {
        return new ClanListMenu(plugin, viewer, "menu.ranking.title", null, false, back);
    }

    public static ClanListMenu chooser(PClans plugin, Player viewer, Consumer<Clan> onSelect, Supplier<Menu> back) {
        return new ClanListMenu(plugin, viewer, "menu.chooser.title", onSelect, false, back);
    }

    @Override
    protected Component title() {
        return msg().get(titleKey);
    }

    @Override
    protected List<Clan> items() {
        return plugin.clans().ranking();
    }

    @Override
    protected ItemStack icon(Clan clan, int index) {
        Material material = switch (index) {
            case 0 -> Material.GOLD_BLOCK;
            case 1 -> Material.IRON_BLOCK;
            case 2 -> Material.COPPER_BLOCK;
            default -> Material.WHITE_BANNER;
        };
        String key = onSelect != null ? "menu.clanlist.entry-select" : "menu.clanlist.entry";
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan), "position", index + 1);
        return iconBuilder(material, key, pairs).build();
    }

    @Override
    protected void click(Clan clan, InventoryClickEvent event) {
        if (onSelect != null) {
            onSelect.accept(clan);
        }
    }

    @Override
    protected void extra() {
        if (createButton) {
            set(49, icon(Material.NAME_TAG, "menu.noclan.create"), event -> plugin.actions().beginCreate(viewer));
        } else if (back != null) {
            set(49, backIcon(), event -> go(back.get()));
        }
    }
}
