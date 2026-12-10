package pclans.util;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import pclans.PClans;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class Messages {

    private final PClans plugin;
    private YamlConfiguration config;

    public Messages(PClans plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
        InputStream stream = plugin.getResource("messages.yml");
        if (stream != null) {
            config.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8)));
        }
    }

    public String raw(String key) {
        String value = config.getString(key);
        return value == null ? key : value;
    }

    public List<String> list(String key) {
        return config.getStringList(key);
    }

    public String apply(String text, Object... pairs) {
        String out = text.replace("{prefix}", raw("prefix"));
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out = out.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return out;
    }

    public Component get(String key, Object... pairs) {
        return Text.mini(apply(raw(key), pairs));
    }

    public void send(CommandSender target, String key, Object... pairs) {
        target.sendMessage(get(key, pairs));
    }
}
