package pclans.util;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class Text {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();
    private static final Sound CLICK = Sound.sound(Key.key("ui.button.click"), Sound.Source.MASTER, 0.6f, 1f);

    private Text() {
    }

    public static Component mini(String text) {
        return MM.deserialize(text);
    }

    public static String legacy(String mini) {
        return LEGACY.serialize(MM.deserialize(mini));
    }

    public static String plain(String mini) {
        return PlainTextComponentSerializer.plainText().serialize(MM.deserialize(mini));
    }

    public static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    public static String money(double value) {
        return String.format(Locale.US, "%,.2f", value);
    }

    public static String ratio(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    public static String clock(long seconds) {
        long s = Math.max(0, seconds);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    public static double parseAmount(String input) {
        if (input == null) {
            return -1;
        }
        String s = input.trim().toLowerCase(Locale.ROOT).replace(",", ".");
        double multiplier = 1;
        if (s.endsWith("k")) {
            multiplier = 1_000;
            s = s.substring(0, s.length() - 1);
        } else if (s.endsWith("m")) {
            multiplier = 1_000_000;
            s = s.substring(0, s.length() - 1);
        } else if (s.endsWith("b")) {
            multiplier = 1_000_000_000;
            s = s.substring(0, s.length() - 1);
        }
        try {
            double value = Double.parseDouble(s) * multiplier;
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return -1;
            }
            return Math.floor(value * 100) / 100;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static void click(Player player) {
        player.playSound(CLICK);
    }

    public static void sound(Player player, String key, float volume, float pitch) {
        if (key == null || key.isBlank()) {
            return;
        }
        try {
            player.playSound(Sound.sound(Key.key(key.trim().toLowerCase(Locale.ROOT)), Sound.Source.MASTER, volume, pitch));
        } catch (RuntimeException ignored) {
        }
    }

    public static void heal(Player player) {
        try {
            player.setHealth(player.getMaxHealth());
        } catch (Throwable first) {
            try {
                player.setHealth(20.0);
            } catch (Throwable ignored) {
            }
        }
    }
}
