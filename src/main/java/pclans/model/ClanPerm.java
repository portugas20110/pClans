package pclans.model;

import org.bukkit.Material;

import java.util.Locale;

public enum ClanPerm {
    INVITE(Material.WRITABLE_BOOK),
    KICK(Material.IRON_BOOTS),
    PROMOTE(Material.EMERALD),
    DEMOTE(Material.REDSTONE),
    BANK_DEPOSIT(Material.GOLD_INGOT),
    BANK_WITHDRAW(Material.GOLD_BLOCK),
    HOME_SET(Material.RED_BED),
    HOME_DELETE(Material.BARRIER),
    HOME_TELEPORT(Material.COMPASS),
    WAR(Material.DIAMOND_SWORD),
    TAG_CHANGE(Material.NAME_TAG),
    ALLIANCE(Material.SHIELD),
    FRIENDLY_FIRE(Material.IRON_SWORD),
    CHEST(Material.CHEST),
    CHEST_BUY(Material.ENDER_CHEST);

    private final Material icon;

    ClanPerm(Material icon) {
        this.icon = icon;
    }

    public Material icon() {
        return icon;
    }

    public static ClanPerm parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
