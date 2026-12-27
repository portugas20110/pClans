package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;
import pclans.model.Clan;
import pclans.util.ItemBuilder;
import pclans.util.Messages;
import pclans.util.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.UUID;
import java.util.function.Consumer;

public abstract class Menu implements InventoryHolder {

                                                                                      
    private static final Set<Menu> OPEN = Collections.newSetFromMap(new WeakHashMap<>());

    protected final PClans plugin;
    protected final Player viewer;
    protected Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> handlers = new HashMap<>();

    protected Menu(PClans plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    protected abstract Component title();

    protected abstract int size();

    protected abstract void build();

    protected Messages msg() {
        return plugin.messages();
    }

    protected Clan clan() {
        return plugin.clans().view(viewer.getUniqueId());
    }

    public void open() {
        inventory = Bukkit.createInventory(this, size(), title());
        handlers.clear();
        build();
        OPEN.add(this);
        viewer.openInventory(inventory);
    }

    public void refresh() {
        if (inventory == null) {
            return;
        }
        inventory.clear();
        handlers.clear();
        build();
                                                                             
                                                                                               
        if (viewer.isOnline()) {
            viewer.updateInventory();
        }
    }

                                                                                          
    public static void refreshOpen(Class<? extends Menu> type, UUID clanId) {
        for (Menu menu : new ArrayList<>(OPEN)) {
            if (!type.isInstance(menu)) {
                continue;
            }
            Clan clan = menu.clan();
            if (clanId == null || (clan != null && clan.id.equals(clanId))) {
                menu.refresh();
            }
        }
    }

                                                                                    
    public static void refreshBank(UUID clanId) {
        refreshOpen(MainMenu.class, clanId);
        refreshOpen(BankMenu.class, clanId);
        refreshOpen(BankLogMenu.class, clanId);
    }

    protected void later(Runnable runnable) {
        plugin.getServer().getScheduler().runTask(plugin, runnable);
    }

    protected void go(Menu menu) {
        later(menu::open);
    }

    protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> handler) {
        inventory.setItem(slot, item);
        if (handler != null) {
            handlers.put(slot, handler);
        }
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    protected Material glass() {
        Material fallback = Material.matchMaterial(plugin.getConfig().getString("menus.default-glass",
                "BLACK_STAINED_GLASS_PANE"));
        if (fallback == null) {
            fallback = Material.BLACK_STAINED_GLASS_PANE;
        }
        if (!plugin.getConfig().getBoolean("menus.clan-themes", true)) {
            return fallback;
        }
        Clan clan = clan();
        if (clan == null) {
            return fallback;
        }
        Material themed = Material.matchMaterial(clan.style.glass());
        return themed == null ? fallback : themed;
    }

    protected void fill() {
        ItemStack filler = new ItemBuilder(glass()).name(" ").build();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
    }

    protected int[] row(int row, int count) {
        int[] out = new int[Math.max(0, count)];
        if (count <= 0) {
            return out;
        }
        int base = row * 9;
        if (count % 2 == 1) {
            int start = (9 - count) / 2;
            for (int i = 0; i < count; i++) {
                out[i] = base + start + i;
            }
        } else {
            int half = count / 2;
            for (int i = 0; i < half; i++) {
                out[i] = base + (4 - half) + i;
                out[half + i] = base + 5 + i;
            }
        }
        return out;
    }

    protected int[] grid(int firstRow, int count, int perRow) {
        int[] out = new int[Math.max(0, count)];
        if (count <= 0) {
            return out;
        }
        int rows = (count + perRow - 1) / perRow;
        int each = count / rows;
        int extra = count % rows;
        int index = 0;
        for (int r = 0; r < rows; r++) {
            int[] slots = row(firstRow + r, each + (r < extra ? 1 : 0));
            for (int slot : slots) {
                out[index++] = slot;
            }
        }
        return out;
    }

    protected ItemBuilder iconBuilder(Material material, String key, Object... pairs) {
        List<String> lore = new ArrayList<>();
        for (String line : msg().list(key + ".lore")) {
            lore.add(msg().apply(line, pairs));
        }
        return new ItemBuilder(material).name(msg().apply(msg().raw(key + ".name"), pairs)).lore(lore);
    }

    protected ItemStack icon(Material material, String key, Object... pairs) {
        return iconBuilder(material, key, pairs).build();
    }

    protected ItemStack backIcon() {
        return icon(Material.ARROW, "menu.common.back");
    }

    public void handle(InventoryClickEvent event) {
        Consumer<InventoryClickEvent> handler = handlers.get(event.getRawSlot());
        if (handler != null) {
            Text.click(viewer);
            handler.accept(event);
        }
    }

    public void onClose(InventoryCloseEvent event) {
        OPEN.remove(this);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
