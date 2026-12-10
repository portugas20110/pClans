package pclans.manager;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pclans.PClans;
import pclans.util.Text;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class PromptManager implements Listener {

    private final PClans plugin;
    private final Set<UUID> consumed = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    public PromptManager(PClans plugin) {
        this.plugin = plugin;
    }

    public void ask(Player player, String messageKey, Consumer<String> callback) {
        prompts.put(player.getUniqueId(), callback);
        plugin.getServer().getScheduler().runTask(plugin, () -> player.closeInventory());
        plugin.messages().send(player, messageKey);
        plugin.messages().send(player, "prompt.cancel-hint");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLegacyChat(AsyncPlayerChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (prompts.containsKey(id) || consumed.contains(id)) {
            event.setCancelled(true);
            event.getRecipients().clear();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Consumer<String> callback = prompts.remove(id);
        if (callback == null) {
            if (consumed.contains(id)) {
                event.setCancelled(true);
                event.viewers().clear();
            }
            return;
        }
        consumed.add(id);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> consumed.remove(id), 2L);
        event.setCancelled(true);
        event.viewers().clear();
        Player player = event.getPlayer();
        String text = Text.plain(event.message()).trim();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (text.equalsIgnoreCase("cancelar") || text.equalsIgnoreCase("cancel")) {
                plugin.messages().send(player, "prompt.cancelled");
                return;
            }
            callback.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.remove(event.getPlayer().getUniqueId());
    }
}
