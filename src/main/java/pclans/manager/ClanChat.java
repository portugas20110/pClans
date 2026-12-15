package pclans.manager;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import pclans.PClans;
import pclans.model.Clan;
import pclans.util.Text;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClanChat implements Listener {

    private final PClans plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public ClanChat(PClans plugin) {
        this.plugin = plugin;
    }

    public boolean toggle(Player player) {
        Clan clan = plugin.clans().of(player.getUniqueId());
        if (clan == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        boolean enabled = toggled.add(player.getUniqueId());
        if (!enabled) {
            toggled.remove(player.getUniqueId());
        }
        plugin.messages().send(player, enabled ? "chat.enabled" : "chat.disabled");
        return enabled;
    }

    public boolean send(Player player, String text) {
        Clan clan = plugin.clans().of(player.getUniqueId());
        if (clan == null) {
            toggled.remove(player.getUniqueId());
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        String clean = text.trim();
        if (clean.isEmpty()) {
            return false;
        }
        Object[] pairs = ClanActions.concat(plugin.actions().pairs(clan),
                "player", player.getName(),
                "role", plugin.roles().roleOf(clan, player.getUniqueId()).display(),
                "message", MiniMessage.miniMessage().escapeTags(clean));
        var component = plugin.messages().get("chat.format", pairs);
        for (UUID id : clan.members.keySet()) {
            Player target = Bukkit.getPlayer(id);
            if (target != null) {
                target.sendMessage(component);
            }
        }
        plugin.getLogger().info("[ClanChat] " + clan.tag + " " + player.getName() + ": " + clean);
        return true;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!toggled.contains(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String text = Text.plain(event.message());
        plugin.getServer().getScheduler().runTask(plugin, () -> send(player, text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        toggled.remove(event.getPlayer().getUniqueId());
    }

    public void clearAll() {
        toggled.clear();
    }
}
