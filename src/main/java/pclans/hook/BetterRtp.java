package pclans.hook;

import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import pclans.PClans;

import java.io.File;
import java.util.List;
import java.util.Map;

public final class BetterRtp {

    public record Bounds(double centerX, double centerZ, double min, double max, boolean circle) {
    }

    private BetterRtp() {
    }

    public static boolean present(PClans plugin) {
        Plugin other = plugin.getServer().getPluginManager().getPlugin("BetterRTP");
        return other != null && other.isEnabled();
    }

    private static Object read(Map<?, ?> custom, ConfigurationSection defaults, String key, Object fallback) {
        if (custom != null && custom.get(key) != null) {
            return custom.get(key);
        }
        if (defaults != null && defaults.get(key) != null) {
            return defaults.get(key);
        }
        return fallback;
    }

    private static double number(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(value.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    public static Bounds bounds(PClans plugin, World world) {
        Plugin other = plugin.getServer().getPluginManager().getPlugin("BetterRTP");
        if (other == null) {
            return null;
        }
        File file = new File(other.getDataFolder(), "config.yml");
        if (!file.exists()) {
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection defaults = yaml.getConfigurationSection("Default");
        Map<?, ?> custom = null;
        List<Map<?, ?>> list = yaml.getMapList("CustomWorlds");
        for (Map<?, ?> entry : list) {
            Object value = entry.get(world.getName());
            if (value instanceof Map<?, ?> map) {
                custom = map;
                break;
            }
        }
        boolean border = Boolean.parseBoolean(String.valueOf(read(custom, defaults, "UseWorldBorder", false)));
        boolean circle = !String.valueOf(read(custom, defaults, "Shape", "circle")).equalsIgnoreCase("square");
        double min = Math.max(0, number(read(custom, defaults, "MinRadius", 0), 0));
        if (border) {
            double half = world.getWorldBorder().getSize() / 2.0;
            return new Bounds(world.getWorldBorder().getCenter().getX(), world.getWorldBorder().getCenter().getZ(),
                    min, half, circle);
        }
        double max = number(read(custom, defaults, "MaxRadius", 1000), 1000);
        double cx = number(read(custom, defaults, "CenterX", 0), 0);
        double cz = number(read(custom, defaults, "CenterZ", 0), 0);
        return new Bounds(cx, cz, min, Math.max(min, max), circle);
    }
}
