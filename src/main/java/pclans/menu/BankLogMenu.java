package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.manager.BankLogService;
import pclans.model.Clan;
import pclans.util.Text;

import java.util.List;

                                                                      
public final class BankLogMenu extends PagedMenu<BankLogService.Entry> {

    public BankLogMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        Clan clan = clan();
        return clan == null ? msg().get("menu.banklog.title")
                : msg().get("menu.banklog.title", plugin.actions().pairs(clan));
    }

    @Override
    protected List<BankLogService.Entry> items() {
        Clan clan = clan();
        return clan == null ? List.of() : plugin.logs().of(clan.id);
    }

    @Override
    protected ItemStack icon(BankLogService.Entry entry, int index) {
        Material material = switch (entry.type()) {
            case "deposit" -> Material.LIME_DYE;
            case "chest" -> Material.CHEST;
            case "war" -> Material.DIAMOND_SWORD;
            default -> Material.RED_DYE;
        };
        return iconBuilder(material, "menu.banklog.entry",
                "player", entry.player(), "clan", entry.clan(), "tag", entry.tag(),
                "amount", Text.money(Math.abs(entry.amount())), "balance", Text.money(entry.balance()),
                "date", BankLogService.time(entry),
                "type", msg().raw("menu.banklog.type-" + entry.type())).build();
    }

    @Override
    protected void extra() {
        set(49, backIcon(), event -> go(new BankMenu(plugin, viewer)));
    }
}
