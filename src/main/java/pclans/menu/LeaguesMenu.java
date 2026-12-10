package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.model.League;

import java.util.List;

public final class LeaguesMenu extends Menu {

    public LeaguesMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Component title() {
        return msg().get("menu.leagues.title");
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
        Object[] pairs = plugin.actions().pairs(clan);
        set(4, icon(Material.PAPER, "menu.leagues.info", pairs));
        League current = plugin.leagues().of(clan.points);
        List<League> leagues = plugin.leagues().all();
        int[] slots = grid(2, Math.min(leagues.size(), 6), 3);
        for (int i = 0; i < slots.length; i++) {
            League league = leagues.get(i);
            String state = league.equals(current) ? "menu.leagues.state-current"
                    : clan.points >= league.minPoints() ? "menu.leagues.state-unlocked" : "menu.leagues.state-locked";
            set(slots[i], iconBuilder(league.icon(), "menu.leagues.entry", ClanActions.concat(pairs,
                    "league_name", league.display(), "min", league.minPoints(), "state", msg().raw(state)))
                    .glow(league.equals(current)).build());
        }
        set(40, backIcon(), event -> go(new MainMenu(plugin, viewer)));
    }
}
