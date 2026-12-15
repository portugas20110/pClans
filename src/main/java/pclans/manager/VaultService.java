package pclans.manager;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.Material;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.format.TextDecoration;
import pclans.menu.MainMenu;
import pclans.menu.Menu;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.model.Clan;
import pclans.model.ClanPerm;
import pclans.util.Text;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class VaultService implements Listener {

    private final PClans plugin;
    private final File file;
    private final Object fileLock = new Object();
    private final Map<String, Inventory> cache = new HashMap<>();
    private YamlConfiguration data = new YamlConfiguration();
    private boolean dirty;

    public VaultService(PClans plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "vaults.yml");
    }

    public void load() {
        if (file.exists()) {
            data = YamlConfiguration.loadConfiguration(file);
        }
    }

    private static final int BACK = 53;

    private ItemStack backItem() {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plugin.messages().get("menu.common.back.name").decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private String key(UUID clanId, int index) {
        return clanId + "." + index;
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("chest.enabled", true);
    }

    public int initial() {
        return Math.max(1, plugin.getConfig().getInt("chest.initial", 1));
    }

    public int max() {
        return Math.max(initial(), plugin.getConfig().getInt("chest.max", 6));
    }

    private boolean hasPerm(Player player, Clan clan, ClanPerm perm) {
        return plugin.clans().isAdminViewing(player.getUniqueId())
                || plugin.roles().has(clan, player.getUniqueId(), perm);
    }

    public boolean payFromPlayer() {
        return plugin.getConfig().getString("chest.pay-from", "CLAN_BANK").equalsIgnoreCase("PLAYER");
    }

    public double priceFor(int number) {
        List<Double> prices = plugin.getConfig().getDoubleList("chest.prices");
        if (prices.isEmpty()) {
            return 10000.0 * number;
        }
        int index = number - initial() - 1;
        return prices.get(Math.max(0, Math.min(index, prices.size() - 1)));
    }

    public Inventory inventory(Clan clan, int index) {
        String key = key(clan.id, index);
        Inventory cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        VaultHolder holder = new VaultHolder(clan.id, index);
        Inventory inventory = Bukkit.createInventory(holder, 54, plugin.messages().get("chest.title", "number", index));
        holder.setInventory(inventory);
        ConfigurationSection section = data.getConfigurationSection(key);
        if (section != null) {
            List<ItemStack> overflow = new ArrayList<>();
            for (String slot : section.getKeys(false)) {
                try {
                    byte[] bytes = Base64.getDecoder().decode(section.getString(slot, ""));
                    ItemStack item = ItemStack.deserializeBytes(bytes);
                    int position = Integer.parseInt(slot);
                    if (position == BACK) {
                        overflow.add(item);
                    } else {
                        inventory.setItem(position, item);
                    }
                } catch (RuntimeException ignored) {
                }
            }
            for (ItemStack item : overflow) {
                int free = inventory.firstEmpty();
                if (free >= 0 && free != BACK) {
                    inventory.setItem(free, item);
                }
            }
        }
        inventory.setItem(BACK, backItem());
        cache.put(key, inventory);
        return inventory;
    }

    public int items(Clan clan, int index) {
        int count = 0;
        ItemStack[] contents = inventory(clan, index).getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (slot != BACK && item != null && !item.getType().isAir()) {
                count++;
            }
        }
        return count;
    }

    public boolean open(Player player, int index) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        if (!enabled()) {
            plugin.messages().send(player, "chest.err-disabled");
            return false;
        }
        if (!hasPerm(player, clan, ClanPerm.CHEST)) {
            plugin.messages().send(player, "err.no-perm");
            return false;
        }
        if (index < 1 || index > clan.chests) {
            plugin.messages().send(player, "chest.err-locked", "number", index);
            return false;
        }
        player.openInventory(inventory(clan, index));
        return true;
    }

    public boolean buy(Player player) {
        Clan clan = plugin.clans().view(player.getUniqueId());
        if (clan == null) {
            plugin.messages().send(player, "err.no-clan");
            return false;
        }
        if (!enabled()) {
            plugin.messages().send(player, "chest.err-disabled");
            return false;
        }
        if (!hasPerm(player, clan, ClanPerm.CHEST_BUY)) {
            plugin.messages().send(player, "err.no-perm");
            return false;
        }
        if (clan.chests >= max()) {
            plugin.messages().send(player, "chest.err-max", "max", max());
            return false;
        }
        int number = clan.chests + 1;
        double price = priceFor(number);
        boolean admin = plugin.clans().isAdminViewing(player.getUniqueId());
        if (admin) {
                                                                        
        } else if (payFromPlayer()) {
            if (!plugin.bank().available()) {
                plugin.messages().send(player, "err.no-economy");
                return false;
            }
            if (!plugin.bank().take(player, price)) {
                plugin.messages().send(player, "err.no-money", "amount", Text.money(price));
                return false;
            }
        } else {
            if (clan.bank < price) {
                plugin.messages().send(player, "chest.err-bank", "price", Text.money(price), "balance", Text.money(clan.bank));
                return false;
            }
            clan.bank -= price;
            plugin.logs().add("chest", clan, player.getName(), price, clan.bank);
        }
        clan.chests = number;
        plugin.clans().markDirty();
        Menu.refreshBank(clan.id);
        plugin.actions().broadcast(clan, "chest.bought", "number", number, "price", Text.money(price), "player", player.getName());
        return true;
    }

    public void purge(Clan clan) {
        String prefix = clan.id + ".";
        for (String key : new ArrayList<>(cache.keySet())) {
            if (key.startsWith(prefix)) {
                cache.remove(key);
            }
        }
        data.set(clan.id.toString(), null);
        markDirty();
    }

    public void purgeAll() {
        cache.clear();
        data = new YamlConfiguration();
        saveNow();
    }

    private String snapshot() {
        for (Map.Entry<String, Inventory> entry : cache.entrySet()) {
            data.set(entry.getKey(), null);
            Inventory inventory = entry.getValue();
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                ItemStack item = inventory.getItem(slot);
                if (slot == BACK || item == null || item.getType().isAir()) {
                    continue;
                }
                data.set(entry.getKey() + "." + slot, Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            }
        }
        return data.saveToString();
    }

    private void write(String content) {
        synchronized (fileLock) {
            try {
                File parent = file.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                plugin.getLogger().warning("Nao foi possivel guardar vaults.yml: " + ex.getMessage());
            }
        }
    }

    public void markDirty() {
        if (dirty) {
            return;
        }
        dirty = true;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            dirty = false;
            String content = snapshot();
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> write(content));
        }, 40L);
    }

    public void saveNow() {
        write(snapshot());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGuard(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof VaultHolder)) {
            return;
        }
        boolean top = event.getClickedInventory() != null && event.getClickedInventory().equals(event.getInventory());
        ItemStack cursor = event.getCursor();
        boolean arrowOnCursor = cursor != null && cursor.getType() == Material.ARROW && cursor.hasItemMeta()
                && cursor.getItemMeta().hasDisplayName();
        if (top && event.getSlot() == BACK) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                Text.click(player);
                plugin.getServer().getScheduler().runTask(plugin, () -> new MainMenu(plugin, player).open());
            }
            return;
        }
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR && arrowOnCursor) {
            event.setCancelled(true);
            return;
        }
        if (event.getClick() == ClickType.NUMBER_KEY && top && event.getSlot() == BACK) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof VaultHolder && event.getRawSlots().contains(BACK)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof VaultHolder) {
            markDirty();
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof VaultHolder) {
            markDirty();
        }
    }
}
