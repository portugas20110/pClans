package pclans.war;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.util.BlockVector;
import pclans.model.Clan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class War {

    public enum State {
        SELECTING, COUNTDOWN, RUNNING
    }

    public record Snapshot(Location location, GameMode mode) {
    }

    public final Clan a;
    public final Clan b;
    public final int size;
    public final long selectionDeadline;
    public State state = State.SELECTING;
    public final Set<UUID> selA = new LinkedHashSet<>();
    public final Set<UUID> selB = new LinkedHashSet<>();
    public boolean confirmedA;
    public boolean confirmedB;
    public final Set<UUID> aliveA = new HashSet<>();
    public final Set<UUID> aliveB = new HashSet<>();
    public final Map<UUID, Snapshot> snapshots = new HashMap<>();
    public final Map<BlockVector, BlockState> changes = new LinkedHashMap<>();
    public final Map<UUID, Long> outside = new HashMap<>();
    public final Map<UUID, BossBar> warnBars = new HashMap<>();
    public int killsA;
    public int killsB;
    public long pvpAt;
    public long endAt;
    public BossBar bar;
    public World world;
    public double cx;
    public double cz;
    public double half;
    public Location spawnA;
    public Location spawnB;
    public int ticks;
    public boolean ended;

    public War(Clan a, Clan b, int size, long selectionDeadline) {
        this.a = a;
        this.b = b;
        this.size = size;
        this.selectionDeadline = selectionDeadline;
    }

    public Set<UUID> selection(Clan clan) {
        return clan == a ? selA : selB;
    }

    public boolean confirmed(Clan clan) {
        return clan == a ? confirmedA : confirmedB;
    }

    public void confirm(Clan clan) {
        if (clan == a) {
            confirmedA = true;
        } else {
            confirmedB = true;
        }
    }

    public List<UUID> participants() {
        List<UUID> list = new ArrayList<>(selA);
        list.addAll(selB);
        return list;
    }

    public boolean isAlive(UUID id) {
        return aliveA.contains(id) || aliveB.contains(id);
    }

    public boolean sameTeam(UUID first, UUID second) {
        return (selA.contains(first) && selA.contains(second)) || (selB.contains(first) && selB.contains(second));
    }

    public Clan teamOf(UUID id) {
        return selA.contains(id) ? a : b;
    }
}
