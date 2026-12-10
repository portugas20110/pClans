package pclans.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import pclans.PClans;

import java.util.List;

public abstract class PagedMenu<T> extends Menu {

    private static final int COLUMNS = 7;
    private static final int ROWS = 4;
    private static final int PER_PAGE = COLUMNS * ROWS;
    protected int page;

    protected PagedMenu(PClans plugin, Player viewer) {
        super(plugin, viewer);
    }

    protected abstract List<T> items();

    protected abstract ItemStack icon(T item, int index);

    protected void click(T item, InventoryClickEvent event) {
    }

    protected void extra() {
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected void build() {
        fill();
        List<T> list = items();
        int pages = Math.max(1, (int) Math.ceil(list.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));
        int from = page * PER_PAGE;
        int count = Math.min(PER_PAGE, Math.max(0, list.size() - from));
        int fullRows = count / COLUMNS;
        int remaining = count % COLUMNS;
        int[] slots = new int[count];
        int index = 0;
        for (int r = 0; r < fullRows; r++) {
            for (int c = 0; c < COLUMNS; c++) {
                slots[index++] = (1 + r) * 9 + 1 + c;
            }
        }
        if (remaining > 0) {
            for (int slot : row(1 + fullRows, remaining)) {
                slots[index++] = slot;
            }
        }
        for (int i = 0; i < count; i++) {
            T item = list.get(from + i);
            set(slots[i], icon(item, from + i), event -> click(item, event));
        }
        if (page > 0) {
            set(45, icon(Material.ARROW, "menu.common.previous", "page", page, "pages", pages), event -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(53, icon(Material.ARROW, "menu.common.next", "page", page + 2, "pages", pages), event -> {
                page++;
                refresh();
            });
        }
        extra();
    }
}
