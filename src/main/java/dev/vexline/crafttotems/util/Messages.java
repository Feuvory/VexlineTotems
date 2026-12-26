package dev.vexline.crafttotems.util;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class Messages {
    private final CraftTotemsPlugin plugin;
    private FileConfiguration config;
    private File file;

    public Messages(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                new InputStreamReader(plugin.getResource("messages.yml"), StandardCharsets.UTF_8)
        );
        this.config = YamlConfiguration.loadConfiguration(file);
        this.config.setDefaults(defaults);
    }

    public String raw(String path) {
        return config.getString(path, "<red>Missing message: " + path + "</red>");
    }

    public List<String> list(String path) {
        return new ArrayList<>(config.getStringList(path));
    }

    public Component component(String path, TagResolver... resolvers) {
        return Text.parse(raw(path), resolvers);
    }

    public Component prefixed(String path, TagResolver... resolvers) {
        return Text.parse(raw("prefix")).append(component(path, resolvers));
    }

    public void send(CommandSender sender, String path, TagResolver... resolvers) {
        sender.sendMessage(prefixed(path, resolvers));
    }

    public void broadcast(String path, TagResolver... resolvers) {
        Component message = prefixed(path, resolvers);
        for (CommandSender recipient : plugin.getServer().getOnlinePlayers()) {
            recipient.sendMessage(message);
        }
        plugin.getLogger().info(Text.plain(message));
    }
}
