package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.util.Text;

import java.util.ArrayList;
import java.util.List;

public final class BankMenu extends Menu {

    public BankMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.bank.title");
    }

    @Override
    protected int size() {
        return 45;
    }

    private List<Integer> presets() {
        List<Integer> list = new ArrayList<>(plugin.getConfig().getIntegerList("bank.presets"));
        int[] defaults = {100, 1000, 10000};
        for (int i = list.size(); i < 3; i++) {
            list.add(defaults[i]);
        }
        return list;
    }

    private void askAmount(boolean deposit) {
        plugin.prompts().ask(viewer, "prompt.amount", text -> {
            double value = Text.parseAmount(text);
            if (value <= 0) {
                msg().send(viewer, "err.invalid-amount");
                askAmount(deposit);
                return;
            }
            if (deposit) {
                plugin.actions().deposit(viewer, value);
            } else {
                plugin.actions().withdraw(viewer, value);
            }
            open();
        });
    }

    @Override
    protected void build() {
        Clan clan = clan();
        if (clan == null) {
            later(viewer::closeInventory);
            return;
        }
        fill();
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan), "wallet", Text.money(plugin.bank().balance(viewer)));
        set(4, icon(Material.GOLD_BLOCK, "menu.bank.info", pairs));
        List<Integer> presets = presets();
        int[] deposit = row(1, 5);
        int[] withdraw = row(3, 5);
        for (int i = 0; i < 3; i++) {
            int amount = presets.get(i);
            set(deposit[i], icon(Material.LIME_DYE, "menu.bank.deposit", "amount", Text.money(amount)), event -> {
                plugin.actions().deposit(viewer, amount);
                refresh();
            });
            set(withdraw[i], icon(Material.RED_DYE, "menu.bank.withdraw", "amount", Text.money(amount)), event -> {
                plugin.actions().withdraw(viewer, amount);
                refresh();
            });
        }
        set(deposit[3], icon(Material.LIME_CONCRETE, "menu.bank.deposit-all"), event -> {
            plugin.actions().deposit(viewer, Math.floor(plugin.bank().balance(viewer) * 100) / 100);
            refresh();
        });
        set(withdraw[3], icon(Material.RED_CONCRETE, "menu.bank.withdraw-all"), event -> {
            Clan current = clan();
            if (current != null) {
                plugin.actions().withdraw(viewer, Math.floor(current.bank * 100) / 100);
            }
            refresh();
        });
        set(deposit[4], icon(Material.WRITABLE_BOOK, "menu.bank.deposit-custom"), event -> askAmount(true));
        set(withdraw[4], icon(Material.WRITABLE_BOOK, "menu.bank.withdraw-custom"), event -> askAmount(false));
        set(44, icon(Material.BOOK, "menu.bank.log"), event -> go(new BankLogMenu(plugin, viewer)));
        set(40, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
