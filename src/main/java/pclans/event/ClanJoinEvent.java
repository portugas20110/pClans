package pclans.event;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pclans.model.Clan;

import java.util.UUID;

public final class ClanJoinEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final Clan clan;
    private final UUID inviterId;

    public ClanJoinEvent(UUID playerId, Clan clan, UUID inviterId) {
        this.playerId = playerId;
        this.clan = clan;
        this.inviterId = inviterId;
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

    public @Nullable UUID getInviterId() {
        return inviterId;
    }

    public @Nullable Player getInviter() {
        return inviterId == null ? null : Bukkit.getPlayer(inviterId);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
