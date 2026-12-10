package pclans.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

public final class ItemBuilder {

    private final ItemStack item;
    private final ItemMeta meta;

    public ItemBuilder(Material material) {
        this.item = new ItemStack(material);
        this.meta = item.getItemMeta();
    }

    private static Component plainStyle(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public ItemBuilder amount(int amount) {
        item.setAmount(Math.max(1, Math.min(64, amount)));
        return this;
    }

    public ItemBuilder name(String mini) {
        meta.displayName(plainStyle(Text.mini(mini)));
        return this;
    }

    public ItemBuilder lore(List<String> lines) {
        List<Component> out = new ArrayList<>();
        for (String line : lines) {
            out.add(plainStyle(Text.mini(line)));
        }
        meta.lore(out);
        return this;
    }

    public ItemBuilder glow(boolean enabled) {
        if (enabled) {
            Enchantment enchantment = Enchantment.getByKey(NamespacedKey.minecraft("unbreaking"));
            if (enchantment != null) {
                meta.addEnchant(enchantment, 1, true);
            }
        }
        return this;
    }

    public ItemBuilder owner(OfflinePlayer player) {
        if (meta instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
        }
        return this;
    }

    public ItemStack build() {
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}
