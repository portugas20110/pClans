package pclans.listener;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import pclans.PClans;
import pclans.manager.ClanActions;
import pclans.model.Clan;
import pclans.model.League;

public final class GameListener implements Listener {

    private final PClans plugin;

    public GameListener(PClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = null;
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        } else if (damager instanceof Player direct) {
            attacker = direct;
        }
        if (attacker == null || attacker.equals(victim) || plugin.wars().isInWar(victim.getUniqueId())) {
            return;
        }
        Clan attackerClan = plugin.clans().of(attacker.getUniqueId());
        Clan victimClan = plugin.clans().of(victim.getUniqueId());
        if (attackerClan == null || victimClan == null) {
            return;
        }
        if (attackerClan == victimClan) {
            if (!attackerClan.memberFire) {
                event.setCancelled(true);
                attacker.sendActionBar(plugin.messages().get("friendly.members-blocked"));
            }
            return;
        }
        if (plugin.alliances().areAllies(attackerClan, victimClan) && !(attackerClan.allyFire && victimClan.allyFire)) {
            event.setCancelled(true);
            attacker.sendActionBar(plugin.messages().get("friendly.allies-blocked"));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || plugin.wars().isInWar(victim.getUniqueId())) {
            return;
        }
        Clan killerClan = plugin.clans().of(killer.getUniqueId());
        if (killerClan == null) {
            return;
        }
        Clan victimClan = plugin.clans().of(victim.getUniqueId());
        if (victimClan == killerClan || plugin.alliances().areAllies(killerClan, victimClan)) {
            return;
        }
        if (!plugin.limiter().allowed(killer.getUniqueId(), victim.getUniqueId())) {
            plugin.messages().send(killer, "points.limit-reached", "player", victim.getName());
            if (plugin.getConfig().getBoolean("points.count-kills-over-limit", false)) {
                killerClan.kills++;
                if (victimClan != null) {
                    victimClan.deaths++;
                }
                plugin.clans().markDirty();
            }
            return;
        }
        plugin.limiter().register(killer.getUniqueId(), victim.getUniqueId());
        int gain = plugin.getConfig().getInt("points.per-kill", 10);
        int loss = plugin.getConfig().getInt("points.death-loss", 5);
        League before = plugin.leagues().of(killerClan.points);
        killerClan.kills++;
        killerClan.points += gain;
        if (victimClan != null) {
            victimClan.deaths++;
            victimClan.points = Math.max(0, victimClan.points - loss);
            plugin.messages().send(victim, "points.lost", "points", loss, "player", killer.getName());
        }
        plugin.clans().markDirty();
        plugin.messages().send(killer, "points.gained", "points", gain, "player", victim.getName());
        League after = plugin.leagues().of(killerClan.points);
        if (after.minPoints() > before.minPoints()) {
            plugin.actions().broadcast(killerClan, "league.up", ClanActions.concat(plugin.actions().pairs(killerClan),
                    "league_name", after.display()));
        }
    }
}
