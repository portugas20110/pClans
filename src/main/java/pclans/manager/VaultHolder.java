package pclans.manager;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class VaultHolder implements InventoryHolder {

    private final UUID clanId;
    private final int index;
    private Inventory inventory;

    public VaultHolder(UUID clanId, int index) {
        this.clanId = clanId;
        this.index = index;
    }

    public UUID clanId() {
        return clanId;
    }

    public int index() {
        return index;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
