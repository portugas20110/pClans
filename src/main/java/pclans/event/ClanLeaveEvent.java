package pclans.event;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pclans.model.Clan;

import java.util.UUID;

public final class ClanLeaveEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final Clan clan;
    private final boolean kicked;

    public ClanLeaveEvent(UUID playerId, Clan clan, boolean kicked) {
        this.playerId = playerId;
        this.clan = clan;
        this.kicked = kicked;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public @Nullable Player getPlayer() {
        return Bukkit.getPlayer(playerId);
    }

    public Clan getClan() {
        return clan;
    }

    public boolean isKicked() {
        return kicked;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
