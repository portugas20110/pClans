package pclans.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import pclans.PClans;

                                                                              
public final class AdminListener implements Listener {

    private final PClans plugin;

    public AdminListener(PClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.clans().clearAdminView(event.getPlayer().getUniqueId());
    }
}
