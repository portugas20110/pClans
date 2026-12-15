package pclans.war;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BlockVector;
import org.bukkit.block.data.BlockData;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import pclans.PClans;
import pclans.hook.BetterRtp;
import pclans.manager.ClanActions;
import pclans.menu.Menu;
import pclans.menu.WarSelectMenu;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.model.Home;
import pclans.util.Text;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class WarManager implements Listener {

    private final PClans plugin;
    private final List<WarRequest> requests = new ArrayList<>();
    private final Map<UUID, War> byClan = new HashMap<>();
    private final Map<UUID, War> byPlayer = new HashMap<>();
    private final Map<UUID, War.Snapshot> pending = new HashMap<>();
    private final BukkitTask task;
    private Particle particle = Particle.FLAME;
    private Object particleData;
    private Material wallMaterial = Material.RED_STAINED_GLASS;
    private final Map<UUID, WallView> walls = new HashMap<>();
    private final Map<UUID, War.Snapshot> respawn = new HashMap<>();
    private final Map<String, Long> rematch = new HashMap<>();
    private final Set<War> returning = new HashSet<>();

    private boolean allowed(Player player, Clan clan, ClanPerm perm) {
        return plugin.clans().isAdminViewing(player.getUniqueId())
                || plugin.roles().has(clan, player.getUniqueId(), perm);
    }

    private void record(War war, Block block) {
        war.changes.putIfAbsent(new BlockVector(block.getX(), block.getY(), block.getZ()), block.getState());
    }

    private void recordAround(War war, Block block) {
        record(war, block);
        for (BlockFace face : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
                BlockFace.EAST, BlockFace.WEST}) {
            record(war, block.getRelative(face));
        }
    }

    private void restoreBlocks(War war) {
        List<BlockState> states = new ArrayList<>(war.changes.values());
        war.changes.clear();
        for (BlockState state : states) {
            try {
                state.update(true, false);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao restaurar bloco da arena", ex);
            }
        }
    }

    private void completeEnd(War war) {
        returning.remove(war);
        try {
            restoreBlocks(war);
            restore(war);
        } finally {
            release(war);
        }
    }

    private void scheduleReturn(War war) {
        int seconds = Math.max(0, cfg().getInt("war.end-delay-seconds", 15));
        if (seconds <= 0 || !plugin.isEnabled()) {
            completeEnd(war);
            return;
        }
        returning.add(war);
        notifyWar(war, "war.returning", "seconds", seconds);
        int[] left = {seconds};
        plugin.getServer().getScheduler().runTaskTimer(plugin, timer -> {
            if (!returning.contains(war)) {
                timer.cancel();
                return;
            }
            left[0]--;
            if (left[0] <= 0) {
                timer.cancel();
                try {
                    completeEnd(war);
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "Erro ao devolver jogadores", ex);
                }
                return;
            }
            if (war.bar != null) {
                war.bar.name(plugin.messages().get("war.returning-bossbar", "seconds", left[0]));
                war.bar.progress(Math.max(0f, Math.min(1f, left[0] / (float) seconds)));
            }
        }, 20L, 20L);
    }

    private String pairKey(Clan x, Clan y) {
        String first = x.id.toString();
        String second = y.id.toString();
        return first.compareTo(second) < 0 ? first + ":" + second : second + ":" + first;
    }

    private long rematchLeft(Clan x, Clan y) {
        Long until = rematch.get(pairKey(x, y));
        if (until == null) {
            return 0;
        }
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            rematch.remove(pairKey(x, y));
            return 0;
        }
        return (left + 999) / 1000;
    }

    private void dropItems(Player player) {
        Location at = player.getLocation();
        PlayerInventory inventory = player.getInventory();
        for (ItemStack item : inventory.getContents()) {
            if (item != null && !item.getType().isAir()) {
                at.getWorld().dropItemNaturally(at, item);
            }
        }
        inventory.clear();
    }

    private record WallView(World world, Set<BlockVector> blocks) {
    }

    public WarManager(PClans plugin) {
        this.plugin = plugin;
        reload();
        loadPending();
        this.task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    public void reload() {
        String type = cfg().getString("war.particles.type", "END_ROD").toUpperCase(Locale.ROOT);
        Particle chosen;
        try {
            chosen = Particle.valueOf(type);
        } catch (IllegalArgumentException ex) {
            chosen = Particle.FLAME;
        }
        Object data = null;
        if (chosen.getDataType() == Particle.DustOptions.class) {
            Color color = Color.RED;
            try {
                color = Color.fromRGB(Integer.parseInt(cfg().getString("war.particles.color", "#ff5555").replace("#", ""), 16));
            } catch (IllegalArgumentException ignored) {
            }
            data = new Particle.DustOptions(color, (float) cfg().getDouble("war.particles.size", 2.0));
        } else if (chosen.getDataType() != Void.class) {
            chosen = Particle.FLAME;
        }
        particle = chosen;
        particleData = data;
        Material material = Material.matchMaterial(cfg().getString("war.wall.material", "RED_STAINED_GLASS"));
        wallMaterial = material == null || !material.isBlock() ? Material.RED_STAINED_GLASS : material;
    }

    public void shutdown() {
        task.cancel();
        cancelAll();
    }

                                                                                     
    public void cancelAll() {
        for (War war : new LinkedHashSet<>(byClan.values())) {
            if (war.ended) {
                completeEnd(war);
            } else {
                cancel(war, "war.cancelled-shutdown");
            }
        }
        requests.clear();
        rematch.clear();
        pending.clear();
        savePending();
    }

    private World world() {
        String name = cfg().getString("war.world", "");
        return name.isBlank() ? null : Bukkit.getWorld(name);
    }

    public boolean isInWar(UUID player) {
        return byPlayer.containsKey(player);
    }

    public boolean isBusy(Clan clan) {
        return byClan.containsKey(clan.id);
    }

    public War warOf(Clan clan) {
        return byClan.get(clan.id);
    }

    public List<WarRequest> incoming(Clan clan) {
        long now = System.currentTimeMillis();
        List<WarRequest> list = new ArrayList<>();
        for (WarRequest request : requests) {
            if (request.to() == clan && request.expires() > now) {
                list.add(request);
            }
        }
        return list;
    }

    public boolean sendRequest(Player player, Clan target, int size) {
        Clan own = plugin.clans().view(player.getUniqueId());
        if (own == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        if (!allowed(player, own, ClanPerm.WAR)) {
            plugin.messages().send(player, "err.no-perm");
            return false;
        }
        int min = cfg().getInt("war.min-size", 2);
        int max = cfg().getInt("war.max-size", 10);
        if (size < min || size > max) {
            plugin.messages().send(player, "war.err-size", "min", min, "max", max);
            return false;
        }
        if (target == own) {
            plugin.messages().send(player, "war.err-self");
            return false;
        }
        if (plugin.alliances().areAllies(own, target)) {
            plugin.messages().send(player, "war.err-ally");
            return false;
        }
        if (world() == null) {
            plugin.messages().send(player, "war.err-world");
            return false;
        }
        if (isBusy(own) || isBusy(target)) {
            plugin.messages().send(player, "war.err-busy");
            return false;
        }
        long wait = rematchLeft(own, target);
        if (wait > 0) {
            plugin.messages().send(player, "war.err-rematch", "time", Text.clock(wait));
            return false;
        }
        if (own.members.size() < size || target.members.size() < size) {
            plugin.messages().send(player, "war.err-members", "size", size);
            return false;
        }
        requests.removeIf(r -> r.from() == own);
        int seconds = cfg().getInt("war.request-expire-seconds", 60);
        requests.add(new WarRequest(own, target, size, System.currentTimeMillis() + seconds * 1000L));
        plugin.messages().send(player, "war.request-sent", ClanActions.concat(plugin.actions().pairs(target), "size", size));
        for (UUID id : target.members.keySet()) {
            Player online = Bukkit.getPlayer(id);
            if (online != null && plugin.roles().has(target, id, ClanPerm.WAR)) {
                plugin.messages().send(online, "war.request-received", ClanActions.concat(plugin.actions().pairs(own),
                        "size", size, "seconds", seconds, "tag_plain_from", own.tag));
            }
        }
        return true;
    }

    public boolean decline(Player player, Clan challenger) {
        Clan own = plugin.clans().view(player.getUniqueId());
        if (own == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        if (!allowed(player, own, ClanPerm.WAR)) {
            plugin.messages().send(player, "err.no-perm");
            return false;
        }
        long now = System.currentTimeMillis();
        boolean found = requests.removeIf(r -> r.from() == challenger && r.to() == own && r.expires() > now);
        if (!found) {
            plugin.messages().send(player, "war.err-no-request");
            return false;
        }
        plugin.messages().send(player, "war.declined-self", plugin.actions().pairs(challenger));
        plugin.actions().broadcast(challenger, "war.declined", plugin.actions().pairs(own));
        return true;
    }

    public boolean accept(Player player, Clan challenger) {
        Clan own = plugin.clans().view(player.getUniqueId());
        if (own == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        if (!allowed(player, own, ClanPerm.WAR)) {
            plugin.messages().send(player, "err.no-perm");
            return false;
        }
        long now = System.currentTimeMillis();
        WarRequest found = null;
        for (WarRequest request : requests) {
            if (request.from() == challenger && request.to() == own && request.expires() > now) {
                found = request;
            }
        }
        if (found == null) {
            plugin.messages().send(player, "war.err-no-request");
            return false;
        }
        if (isBusy(own) || isBusy(challenger)) {
            plugin.messages().send(player, "war.err-busy");
            return false;
        }
        if (world() == null) {
            plugin.messages().send(player, "war.err-world");
            return false;
        }
        final WarRequest chosen = found;
        requests.removeIf(r -> r.from() == chosen.from() || r.to() == chosen.from()
                || r.from() == chosen.to() || r.to() == chosen.to());
        long deadline = now + cfg().getInt("war.selection-seconds", 90) * 1000L;
        War war = new War(chosen.from(), chosen.to(), chosen.size(), deadline);
        byClan.put(war.a.id, war);
        byClan.put(war.b.id, war);
        plugin.actions().broadcast(war.a, "war.selection-start", ClanActions.concat(plugin.actions().pairs(war.b),
                "size", war.size, "seconds", cfg().getInt("war.selection-seconds", 90)));
        plugin.actions().broadcast(war.b, "war.selection-start", ClanActions.concat(plugin.actions().pairs(war.a),
                "size", war.size, "seconds", cfg().getInt("war.selection-seconds", 90)));
        for (Clan clan : new Clan[]{war.a, war.b}) {
            Player leader = clan.leader == null ? null : Bukkit.getPlayer(clan.leader);
            if (leader != null) {
                new WarSelectMenu(plugin, leader, war).open();
            }
        }
        return true;
    }

    public boolean toggle(Player player, UUID member) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        War war = clan == null ? null : byClan.get(clan.id);
        if (war == null || war.state != War.State.SELECTING) {
            plugin.messages().send(player, "war.err-not-selecting");
            return false;
        }
        if (!plugin.clans().isOwner(player.getUniqueId(), clan)) {
            plugin.messages().send(player, "err.leader-only");
            return false;
        }
        if (war.confirmed(clan)) {
            plugin.messages().send(player, "war.err-locked");
            return false;
        }
        Set<UUID> selection = war.selection(clan);
        if (selection.remove(member)) {
            return true;
        }
        if (!clan.isMember(member) || Bukkit.getPlayer(member) == null) {
            plugin.messages().send(player, "war.err-offline-member");
            return false;
        }
        if (selection.size() >= war.size) {
            plugin.messages().send(player, "war.err-full", "size", war.size);
            return false;
        }
        selection.add(member);
        return true;
    }

    public boolean confirm(Player player) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        War war = clan == null ? null : byClan.get(clan.id);
        if (war == null || war.state != War.State.SELECTING) {
            plugin.messages().send(player, "war.err-not-selecting");
            return false;
        }
        if (!plugin.clans().isOwner(player.getUniqueId(), clan)) {
            plugin.messages().send(player, "err.leader-only");
            return false;
        }
        Set<UUID> selection = war.selection(clan);
        if (selection.size() != war.size) {
            plugin.messages().send(player, "war.err-need", "size", war.size, "count", selection.size());
            return false;
        }
        for (UUID id : selection) {
            if (Bukkit.getPlayer(id) == null) {
                plugin.messages().send(player, "war.err-offline-member");
                return false;
            }
        }
        war.confirm(clan);
        plugin.actions().broadcast(clan, "war.confirmed");
        if (war.confirmedA && war.confirmedB) {
            start(war);
        }
        return true;
    }

    private File pendingFile() {
        return new File(plugin.getDataFolder(), "pending.yml");
    }

    private void loadPending() {
        File file = pendingFile();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            try {
                String[] parts = yaml.getString(key, "").split("\\|", 2);
                Home home = Home.parse(parts[1]);
                Location location = home == null ? null : home.toLocation();
                if (location != null) {
                    pending.put(UUID.fromString(key), new War.Snapshot(location, GameMode.valueOf(parts[0])));
                }
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void savePending() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, War.Snapshot> entry : pending.entrySet()) {
            War.Snapshot snapshot = entry.getValue();
            yaml.set(entry.getKey().toString(), snapshot.mode().name() + "|" + Home.of(snapshot.location()).serialize());
        }
        try {
            File file = pendingFile();
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nao foi possivel guardar pending.yml: " + ex.getMessage());
        }
    }

    private void addPending(UUID id, War.Snapshot snapshot) {
        addPending(id, snapshot);
        savePending();
    }

    private War.Snapshot takePending(UUID id) {
        War.Snapshot snapshot = pending.remove(id);
        if (snapshot != null) {
            savePending();
        }
        return snapshot;
    }

    private Location surface(World world, double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int y = world.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Block ground = world.getBlockAt(bx, y, bz);
        if (ground.isLiquid() || ground.getType().isAir()) {
            return null;
        }
        Block first = world.getBlockAt(bx, y + 1, bz);
        Block second = world.getBlockAt(bx, y + 2, bz);
        if (!first.isPassable() || !second.isPassable() || first.isLiquid()) {
            return null;
        }
        return new Location(world, bx + 0.5, y + 1.0, bz + 0.5);
    }

    private boolean prepareArena(War war, World world) {
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return false;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double half = Math.max(10, cfg().getDouble("war.arena.size", 120)) / 2.0;
        double margin = Math.max(2, Math.min(cfg().getDouble("war.arena.spawn-margin", 15), half - 2));
        double radius = Math.max(0, cfg().getDouble("war.random-location.radius", 2000));
        double baseX = cfg().getDouble("war.random-location.center-x", 0);
        double baseZ = cfg().getDouble("war.random-location.center-z", 0);
        double minimum = 0;
        boolean circle = false;
        if (cfg().getBoolean("war.random-location.better-rtp", true) && BetterRtp.present(plugin)) {
            BetterRtp.Bounds bounds = BetterRtp.bounds(plugin, world);
            if (bounds != null) {
                baseX = bounds.centerX();
                baseZ = bounds.centerZ();
                radius = Math.max(0, bounds.max() - half);
                minimum = Math.min(bounds.min(), radius);
                circle = bounds.circle();
            }
        }
        int attempts = Math.max(1, cfg().getInt("war.random-location.attempts", 15));
        for (int i = 0; i < attempts; i++) {
            double cx;
            double cz;
            if (circle) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = minimum + random.nextDouble() * (radius - minimum);
                cx = baseX + Math.cos(angle) * distance;
                cz = baseZ + Math.sin(angle) * distance;
            } else {
                cx = baseX + (random.nextDouble() * 2 - 1) * radius;
                cz = baseZ + (random.nextDouble() * 2 - 1) * radius;
                if (minimum > 0 && Math.max(Math.abs(cx - baseX), Math.abs(cz - baseZ)) < minimum) {
                    continue;
                }
            }
            if (!world.getWorldBorder().isInside(new Location(world, cx + half, 64, cz + half))
                    || !world.getWorldBorder().isInside(new Location(world, cx - half, 64, cz - half))) {
                continue;
            }
            Location a = surface(world, cx - (half - margin), cz);
            Location b = surface(world, cx + (half - margin), cz);
            if (a == null || b == null || surface(world, cx, cz) == null) {
                continue;
            }
            a.setYaw(-90f);
            b.setYaw(90f);
            war.world = world;
            war.cx = cx;
            war.cz = cz;
            war.half = half;
            war.spawnA = a;
            war.spawnB = b;
            return true;
        }
        return false;
    }

    private Location scatter(World world, Location base) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 6; i++) {
            Location found = surface(world, base.getX() + (random.nextDouble() - 0.5) * 6,
                    base.getZ() + (random.nextDouble() - 0.5) * 6);
            if (found != null) {
                found.setYaw(base.getYaw());
                return found;
            }
        }
        return base.clone();
    }

    private void start(War war) {
        World world = world();
        if (world == null) {
            cancel(war, "war.err-world");
            return;
        }
        List<Player> players = new ArrayList<>();
        for (UUID id : war.participants()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                cancel(war, "war.err-offline");
                return;
            }
            players.add(player);
        }
        if (!prepareArena(war, world)) {
            cancel(war, "war.err-location");
            return;
        }
        for (Player player : players) {
            UUID id = player.getUniqueId();
            war.snapshots.put(id, new War.Snapshot(player.getLocation().clone(), player.getGameMode()));
            byPlayer.put(id, war);
            boolean teamA = war.selA.contains(id);
            (teamA ? war.aliveA : war.aliveB).add(id);
            Location at = scatter(world, teamA ? war.spawnA : war.spawnB);
            player.closeInventory();
            player.setGameMode(GameMode.SURVIVAL);
            Text.heal(player);
            player.setFoodLevel(20);
            player.setFireTicks(0);
            player.setFallDistance(0f);
            player.teleport(at);
        }
        BossBar.Color color;
        BossBar.Overlay overlay;
        try {
            color = BossBar.Color.valueOf(cfg().getString("war.bossbar.color", "RED").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            color = BossBar.Color.RED;
        }
        try {
            overlay = BossBar.Overlay.valueOf(cfg().getString("war.bossbar.overlay", "PROGRESS").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            overlay = BossBar.Overlay.PROGRESS;
        }
        war.bar = BossBar.bossBar(Component.empty(), 1f, color, overlay);
        for (Player player : players) {
            player.showBossBar(war.bar);
        }
        war.state = War.State.COUNTDOWN;
        war.pvpAt = System.currentTimeMillis() + cfg().getInt("war.countdown-seconds", 5) * 1000L;
        notifyWar(war, "war.started", ClanActions.concat(plugin.actions().pairs(war.a), "enemy", war.b.tagMini(),
                "size", war.size));
    }

    private void tick() {
        long now = System.currentTimeMillis();
        requests.removeIf(request -> request.expires() < now);
        for (War war : new LinkedHashSet<>(byClan.values())) {
            if (war.ended) {
                continue;
            }
            try {
                tickWar(war, now);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Erro na guerra, a cancelar", ex);
                try {
                    cancel(war, "war.cancelled-error");
                } catch (RuntimeException second) {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "Erro ao cancelar guerra", second);
                    war.ended = true;
                    release(war);
                }
            }
        }
    }

    private void tickWar(War war, long now) {
        {
            war.ticks++;
            switch (war.state) {
                case SELECTING -> {
                    if (now > war.selectionDeadline) {
                        cancel(war, "war.selection-timeout");
                    }
                }
                case COUNTDOWN -> tickCountdown(war, now);
                case RUNNING -> tickRunning(war, now);
            }
            if (!war.ended && war.state != War.State.SELECTING) {
                int every = Math.max(1, cfg().getInt("war.particles.interval-ticks", 10) / 10);
                if (war.ticks % every == 0) {
                    drawArena(war);
                }
                if (cfg().getBoolean("war.wall.enabled", true)) {
                    drawWalls(war);
                }
            }
        }
    }

    private void warSound(Player player, String name, float pitch) {
        if (!cfg().getBoolean("sounds.enabled", true)) {
            return;
        }
        Text.sound(player, cfg().getString("war.sounds." + name, ""), (float) cfg().getDouble("sounds.volume", 1.0), pitch);
    }

    private void tickCountdown(War war, long now) {
        long left = (long) Math.ceil((war.pvpAt - now) / 1000.0);
        if (now >= war.pvpAt) {
            war.state = War.State.RUNNING;
            for (UUID id : war.participants()) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    warSound(player, "go", 1f);
                }
            }
            war.endAt = now + cfg().getInt("war.duration-seconds", 600) * 1000L;
            for (UUID id : war.participants()) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    player.showTitle(Title.title(plugin.messages().get("war.fight-title"), plugin.messages().get("war.fight-subtitle")));
                }
            }
            return;
        }
        war.bar.name(plugin.messages().get("war.bossbar-countdown", "seconds", left));
        war.bar.progress(1f);
        if (war.ticks % 2 == 0) {
            for (UUID id : war.participants()) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    warSound(player, "countdown", 0.8f + (5 - Math.min(5, left)) * 0.15f);
                    player.showTitle(Title.title(plugin.messages().get("war.countdown-title", "seconds", left),
                            plugin.messages().get("war.countdown-subtitle")));
                }
            }
        }
    }

    private void tickRunning(War war, long now) {
        if (now >= war.endAt) {
            int a = war.aliveA.size();
            int b = war.aliveB.size();
            Clan winner;
            if (a != b) {
                winner = a > b ? war.a : war.b;
            } else if (war.killsA != war.killsB) {
                winner = war.killsA > war.killsB ? war.a : war.b;
            } else {
                winner = null;
            }
            end(war, winner);
            return;
        }
        long total = cfg().getInt("war.duration-seconds", 600) * 1000L;
        long left = war.endAt - now;
        war.bar.name(plugin.messages().get("war.bossbar", "a", war.a.tagMini(), "b", war.b.tagMini(),
                "alive_a", war.aliveA.size(), "alive_b", war.aliveB.size(), "time", Text.clock((left + 999) / 1000)));
        war.bar.progress(Math.max(0f, Math.min(1f, left / (float) Math.max(1, total))));
        checkArea(war, now);
    }

    private boolean inside(Location location, War war) {
        if (location.getWorld() != war.world) {
            return false;
        }
        return Math.abs(location.getX() - war.cx) <= war.half && Math.abs(location.getZ() - war.cz) <= war.half;
    }

    private void checkArea(War war, long now) {
        long grace = cfg().getInt("war.out-of-area-seconds", 5) * 1000L;
        List<UUID> alive = new ArrayList<>(war.aliveA);
        alive.addAll(war.aliveB);
        for (UUID id : alive) {
            if (war.ended) {
                return;
            }
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                eliminate(war, id, null, "war.left");
                continue;
            }
            if (inside(player.getLocation(), war)) {
                if (war.outside.remove(id) != null) {
                    hideWarn(war, player);
                }
                continue;
            }
            long since = war.outside.computeIfAbsent(id, key -> now);
            long left = grace - (now - since);
            if (left <= 0) {
                eliminate(war, id, null, "war.out-of-area");
                continue;
            }
            BossBar warn = war.warnBars.computeIfAbsent(id, key -> {
                BossBar created = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
                player.showBossBar(created);
                return created;
            });
            warn.name(plugin.messages().get("war.warn-bossbar", "seconds", (left + 999) / 1000));
            warn.progress(Math.max(0f, Math.min(1f, left / (float) Math.max(1, grace))));
        }
    }

    private void drawWalls(War war) {
        World world = war.world;
        if (world == null) {
            return;
        }
        int distance = Math.max(2, cfg().getInt("war.wall.distance", 6));
        int height = Math.max(2, cfg().getInt("war.wall.height", 8));
        int minX = (int) Math.floor(war.cx - war.half);
        int maxX = (int) Math.floor(war.cx + war.half);
        int minZ = (int) Math.floor(war.cz - war.half);
        int maxZ = (int) Math.floor(war.cz + war.half);
        for (UUID id : war.participants()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                continue;
            }
            if (player.getWorld() != world || byPlayer.get(id) != war || !war.isAlive(id)) {
                clearWall(player);
                continue;
            }
            Location at = player.getLocation();
            int px = at.getBlockX();
            int py = at.getBlockY();
            int pz = at.getBlockZ();
            Set<BlockVector> wanted = new HashSet<>();
            for (int y = py - 2; y <= py + height; y++) {
                for (int d = -distance; d <= distance; d++) {
                    if (Math.abs(px - minX) <= distance) {
                        wanted.add(new BlockVector(minX, y, pz + d));
                    }
                    if (Math.abs(px - maxX) <= distance) {
                        wanted.add(new BlockVector(maxX, y, pz + d));
                    }
                    if (Math.abs(pz - minZ) <= distance) {
                        wanted.add(new BlockVector(px + d, y, minZ));
                    }
                    if (Math.abs(pz - maxZ) <= distance) {
                        wanted.add(new BlockVector(px + d, y, maxZ));
                    }
                }
            }
            WallView old = walls.get(id);
            Set<BlockVector> shown = new HashSet<>();
            BlockData data = wallMaterial.createBlockData();
            for (BlockVector vector : wanted) {
                if (vector.getBlockX() < minX || vector.getBlockX() > maxX
                        || vector.getBlockZ() < minZ || vector.getBlockZ() > maxZ) {
                    continue;
                }
                if (!world.isChunkLoaded(vector.getBlockX() >> 4, vector.getBlockZ() >> 4)) {
                    continue;
                }
                Block block = world.getBlockAt(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
                if (!block.getType().isAir()) {
                    continue;
                }
                shown.add(vector);
                if (old == null || !old.blocks().contains(vector)) {
                    player.sendBlockChange(block.getLocation(), data);
                }
            }
            if (old != null) {
                for (BlockVector vector : old.blocks()) {
                    if (!shown.contains(vector)) {
                        Block block = world.getBlockAt(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
                        player.sendBlockChange(block.getLocation(), block.getBlockData());
                    }
                }
            }
            walls.put(id, new WallView(world, shown));
        }
    }

    private void clearWall(Player player) {
        WallView view = walls.remove(player.getUniqueId());
        if (view == null) {
            return;
        }
        for (BlockVector vector : view.blocks()) {
            Block block = view.world().getBlockAt(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
            player.sendBlockChange(block.getLocation(), block.getBlockData());
        }
    }

    private void hideWarn(War war, Player player) {
        BossBar warn = war.warnBars.remove(player.getUniqueId());
        if (warn != null) {
            player.hideBossBar(warn);
        }
    }

    private void drawArena(War war) {
        World world = war.world;
        if (world == null) {
            return;
        }
        double half = war.half;
        double cx = war.cx;
        double cz = war.cz;
        double spacing = Math.max(0.5, cfg().getDouble("war.particles.spacing", 2.5));
        double below = cfg().getDouble("war.particles.height-below", 4);
        double above = cfg().getDouble("war.particles.height-above", 10);
        double range = cfg().getDouble("war.particles.render-distance", 32);
        double minX = cx - half;
        double maxX = cx + half;
        double minZ = cz - half;
        double maxZ = cz + half;
        for (UUID id : war.participants()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || player.getWorld() != world || byPlayer.get(id) != war || !war.isAlive(id)) {
                continue;
            }
            Location at = player.getLocation();
            double px = at.getX();
            double pz = at.getZ();
            double y0 = Math.ceil((at.getY() - below) / spacing) * spacing;
            double y1 = at.getY() + above;
            double zFrom = Math.ceil(Math.max(minZ, pz - range) / spacing) * spacing;
            double zTo = Math.min(maxZ, pz + range);
            double xFrom = Math.ceil(Math.max(minX, px - range) / spacing) * spacing;
            double xTo = Math.min(maxX, px + range);
            for (double wallX : new double[]{minX, maxX}) {
                if (Math.abs(px - wallX) > range) {
                    continue;
                }
                for (double z = zFrom; z <= zTo; z += spacing) {
                    for (double y = y0; y <= y1; y += spacing) {
                        player.spawnParticle(particle, wallX, y, z, 1, 0, 0, 0, 0, particleData);
                    }
                }
            }
            for (double wallZ : new double[]{minZ, maxZ}) {
                if (Math.abs(pz - wallZ) > range) {
                    continue;
                }
                for (double x = xFrom; x <= xTo; x += spacing) {
                    for (double y = y0; y <= y1; y += spacing) {
                        player.spawnParticle(particle, x, y, wallZ, 1, 0, 0, 0, 0, particleData);
                    }
                }
            }
        }
    }

    private void notifyWar(War war, String key, Object... pairs) {
        Component component = plugin.messages().get(key, pairs);
        for (UUID id : war.participants()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.sendMessage(component);
            }
        }
    }

    private void returnPlayer(War war, UUID id, Player player) {
        War.Snapshot snapshot = war.snapshots.remove(id);
        if (war.bar != null) {
            player.hideBossBar(war.bar);
        }
        if (player.isDead()) {
            if (snapshot != null) {
                respawn.put(id, snapshot);
            }
            return;
        }
        byPlayer.remove(id, war);
        if (snapshot != null) {
            takePending(id);
            player.setGameMode(snapshot.mode());
            Text.heal(player);
            player.setFireTicks(0);
            player.teleport(snapshot.location());
        }
    }

    private void eliminate(War war, UUID id, UUID killer, String reasonKey) {
        boolean wasAlive = war.aliveA.remove(id) | war.aliveB.remove(id);
        if (!wasAlive || war.ended) {
            return;
        }
        Clan victimClan = war.selA.contains(id) ? war.a : war.b;
        Clan killerClan = victimClan == war.a ? war.b : war.a;
        Player victim = Bukkit.getPlayer(id);
        war.outside.remove(id);
        if (victim != null) {
            try {
                hideWarn(war, victim);
                clearWall(victim);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao limpar jogador da guerra", ex);
            }
            try {
                if ("war.died".equals(reasonKey) && cfg().getBoolean("war.drop-items-on-death", true) && !victim.isDead()) {
                    dropItems(victim);
                }
                if (cfg().getBoolean("war.return-on-death", true) && !"war.left".equals(reasonKey)) {
                    returnPlayer(war, id, victim);
                } else if (!victim.isDead()) {
                    victim.setGameMode(GameMode.SPECTATOR);
                    Text.heal(victim);
                    victim.setFireTicks(0);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao devolver jogador da guerra", ex);
            }
        }
        try {
            announceElimination(war, id, killer, reasonKey, victimClan, killerClan);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao anunciar eliminacao", ex);
        }
        if (war.aliveA.isEmpty() && war.aliveB.isEmpty()) {
            end(war, null);
        } else if (war.aliveA.isEmpty()) {
            end(war, war.b);
        } else if (war.aliveB.isEmpty()) {
            end(war, war.a);
        }
    }

    private void announceElimination(War war, UUID id, UUID killer, String reasonKey, Clan victimClan, Clan killerClan) {
        String victimName = plugin.actions().nameOf(id);
        if (killer != null) {
            killerClan.kills++;
            victimClan.deaths++;
            killerClan.points += cfg().getInt("war.rewards.points-per-kill", 5);
            if (killerClan == war.a) {
                war.killsA++;
            } else {
                war.killsB++;
            }
            plugin.clans().markDirty();
            notifyWar(war, "war.kill", "killer", plugin.actions().nameOf(killer), "victim", victimName,
                    "killer_tag", killerClan.tagMini(), "victim_tag", victimClan.tagMini());
        } else {
            notifyWar(war, reasonKey, "player", victimName, "tag", victimClan.tagMini());
        }
    }

    private void end(War war, Clan winner) {
        try {
            finish(war, winner);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Erro ao terminar a guerra", ex);
            war.ended = true;
            try {
                completeEnd(war);
            } catch (RuntimeException second) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Erro ao restaurar jogadores", second);
            }
        }
    }

    private void finish(War war, Clan winner) {
        if (war.ended) {
            return;
        }
        war.ended = true;
        Clan loser = winner == null ? null : (winner == war.a ? war.b : war.a);
        int winPoints = cfg().getInt("war.rewards.win-points", 50)
                + cfg().getInt("war.rewards.bonus-points-per-player", 5) * war.size;
        int losePoints = cfg().getInt("war.rewards.lose-points", 0);
        int drawPoints = cfg().getInt("war.rewards.draw-points", 10);
        double money = cfg().getDouble("war.rewards.money-per-winner", 0);
        double bankMoney = cfg().getDouble("war.rewards.bank-money", 0);
        List<String> commands = cfg().getStringList("war.rewards.commands");
        if (winner != null) {
            winner.points += winPoints;
            winner.wins++;
            winner.bank += bankMoney;
            if (bankMoney > 0) {
                plugin.logs().add("war", winner, "Sistema", bankMoney, winner.bank);
            }
            loser.points = Math.max(0, loser.points + losePoints);
            loser.losses++;
            for (UUID id : war.selection(winner)) {
                try {
                    OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
                    if (money > 0 && plugin.bank().available()) {
                        plugin.bank().give(offline, money);
                    }
                    String name = plugin.actions().nameOf(id);
                    for (String command : commands) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                                command.replace("%player%", name).replace("%clan%", winner.name));
                    }
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao dar recompensa", ex);
                }
            }
        } else {
            war.a.points += drawPoints;
            war.b.points += drawPoints;
        }
        long cooldown = cfg().getLong("war.rematch-cooldown-minutes", 15) * 60_000L;
        if (cooldown > 0) {
            rematch.put(pairKey(war.a, war.b), System.currentTimeMillis() + cooldown);
        }
        plugin.clans().markDirty();
        if (winner != null) {
            Menu.refreshBank(winner.id);
        }
        Object[] winPairs = {"points", winPoints, "money", Text.money(money), "bank", Text.money(bankMoney),
                "lose_points", losePoints, "draw_points", drawPoints,
                "a", war.a.tagMini(), "b", war.b.tagMini(),
                "winner", winner == null ? "" : winner.tagMini(), "loser", loser == null ? "" : loser.tagMini()};
        for (UUID id : war.participants()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                continue;
            }
            String key = winner == null ? "war.end-draw" : (war.teamOf(id) == winner ? "war.end-win" : "war.end-lose");
            try {
                plugin.messages().send(player, key, winPairs);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Erro ao enviar resultado da guerra", ex);
            }
        }
        scheduleReturn(war);
    }

    public void cancel(War war, String key) {
        if (war.ended) {
            return;
        }
        war.ended = true;
        plugin.actions().broadcast(war.a, key);
        plugin.actions().broadcast(war.b, key);
        completeEnd(war);
    }

    private void restore(War war) {
        for (UUID id : war.participants()) {
            War.Snapshot snapshot = war.snapshots.get(id);
            Player player = Bukkit.getPlayer(id);
            if (player == null) {
                walls.remove(id);
                if (snapshot != null) {
                    addPending(id, snapshot);
                }
                continue;
            }
            clearWall(player);
            if (war.bar != null) {
                player.hideBossBar(war.bar);
            }
            hideWarn(war, player);
            if (snapshot != null) {
                takePending(id);
                player.setGameMode(snapshot.mode());
                Text.heal(player);
                player.setFireTicks(0);
                player.teleport(snapshot.location());
            }
        }
    }

    private void release(War war) {
        for (UUID id : war.participants()) {
            byPlayer.remove(id, war);
        }
        byClan.remove(war.a.id, war);
        byClan.remove(war.b.id, war);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        War war = byPlayer.get(player.getUniqueId());
        if (war == null || war.ended) {
            Player outsider = attackerOf(event);
            if (outsider != null && byPlayer.containsKey(outsider.getUniqueId())) {
                event.setCancelled(true);
            }
            return;
        }
        if (war.state != War.State.RUNNING || !war.isAlive(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Player attacker = null;
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
                attacker = shooter;
            } else if (damager instanceof Player direct) {
                attacker = direct;
            }
        }
        if (attacker != null) {
            UUID attackerId = attacker.getUniqueId();
            if (byPlayer.get(attackerId) != war || !war.isAlive(attackerId) || war.sameTeam(player.getUniqueId(), attackerId)) {
                event.setCancelled(true);
                return;
            }
        }
        if (player.getHealth() - event.getFinalDamage() <= 0) {
            event.setCancelled(true);
            eliminate(war, player.getUniqueId(), attacker == null ? null : attacker.getUniqueId(), "war.died");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID id = player.getUniqueId();
        War war = byPlayer.get(id);
        if (war == null) {
            return;
        }
        if (!cfg().getBoolean("war.drop-items-on-death", true)) {
            event.setKeepInventory(true);
            event.setKeepLevel(true);
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
        event.deathMessage(null);
        if (!war.ended && war.isAlive(id)) {
            Player killer = player.getKiller();
            eliminate(war, id, killer == null ? null : killer.getUniqueId(), "war.died");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        War.Snapshot snapshot = respawn.remove(id);
        if (snapshot == null) {
            return;
        }
        War war = byPlayer.remove(id);
        event.setRespawnLocation(snapshot.location());
        takePending(id);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            player.setGameMode(snapshot.mode());
            Text.heal(player);
            player.setFireTicks(0);
            if (war != null) {
                hideWarn(war, player);
            }
        });
    }

    private Player attackerOf(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
                return shooter;
            }
            if (damager instanceof Player direct) {
                return direct;
            }
        }
        return null;
    }

    private War blockWar(Player player, Block block) {
        War war = byPlayer.get(player.getUniqueId());
        if (war == null) {
            return null;
        }
        if (!cfg().getBoolean("war.block-changes", true) || war.ended || war.state != War.State.RUNNING
                || !inside(block.getLocation(), war)) {
            return null;
        }
        return war;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!byPlayer.containsKey(player.getUniqueId())) {
            return;
        }
        War war = blockWar(player, event.getBlock());
        if (war == null) {
            event.setCancelled(true);
            return;
        }
        recordAround(war, event.getBlock());
        event.setDropItems(false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!byPlayer.containsKey(player.getUniqueId())) {
            return;
        }
        War war = blockWar(player, event.getBlock());
        if (war == null) {
            event.setCancelled(true);
            return;
        }
        BlockVector origin = new BlockVector(event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ());
        war.changes.putIfAbsent(origin, event.getBlockReplacedState());
        recordAround(war, event.getBlock());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent event) {
        if (byPlayer.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (byPlayer.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        for (War war : new LinkedHashSet<>(byClan.values())) {
            if (war.ended || war.state != War.State.RUNNING || !inside(event.getLocation(), war)) {
                continue;
            }
            for (Block block : event.blockList()) {
                record(war, block);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        War.Snapshot waiting = respawn.remove(id);
        if (waiting != null) {
            addPending(id, waiting);
            byPlayer.remove(id);
            return;
        }
        War war = byPlayer.get(id);
        if (war == null) {
            return;
        }
        eliminate(war, id, null, "war.left");
        if (byPlayer.get(id) == war) {
            War.Snapshot snapshot = war.snapshots.get(id);
            if (snapshot != null) {
                addPending(id, snapshot);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (byPlayer.containsKey(id)) {
            return;
        }
        War.Snapshot snapshot = takePending(id);
        if (snapshot == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || byPlayer.containsKey(id)) {
                return;
            }
            player.setGameMode(snapshot.mode());
            player.teleport(snapshot.location());
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!byPlayer.containsKey(player.getUniqueId()) || !cfg().getBoolean("war.block-commands", true)
                || player.hasPermission("pclans.admin")) {
            return;
        }
        String first = event.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        int colon = first.indexOf(':');
        if (colon >= 0) {
            first = first.substring(colon + 1);
        }
        for (String allowed : cfg().getStringList("war.allowed-commands")) {
            if (allowed.equalsIgnoreCase(first)) {
                return;
            }
        }
        event.setCancelled(true);
        plugin.messages().send(player, "war.blocked-command");
    }
}
