package dev.vexline.crafttotems.command;

import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TotemCommand implements CommandExecutor, TabCompleter {
    private final CraftTotemsPlugin plugin;

    public TotemCommand(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("crafttotems.use")) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.messages().send(sender, "player-only");
                return true;
            }
            plugin.menu().open(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "ult" -> {
                if (sender instanceof Player player) plugin.ultimates().tryCast(player);
                else plugin.messages().send(sender, "player-only");
            }
            case "givebook" -> {
                if (!admin(sender)) return true;
                Player target = onlineTarget(sender, args.length > 1 ? args[1] : null);
                if (target == null) return true;
                giveItem(target, plugin.items().createRebirthBook(1));
                plugin.messages().send(sender, "book-given", Placeholder.unparsed("player", target.getName()));
            }
            case "give" -> {
                if (!admin(sender)) return true;
                Player target = onlineTarget(sender, args.length > 1 ? args[1] : null);
                if (target == null) return true;
                TotemType type = args.length > 2 ? TotemType.fromString(args[2]) : null;
                if (type == null) {
                    plugin.messages().send(sender, "unknown-argument");
                    return true;
                }
                if (plugin.totems().adminGive(target, type) && sender != target) {
                    plugin.messages().send(sender, "give-success",
                            Placeholder.unparsed("type", type.name()),
                            Placeholder.unparsed("player", target.getName()));
                }
            }
            case "shard" -> {
                if (!admin(sender)) return true;
                Player target = onlineTarget(sender, args.length > 1 ? args[1] : null);
                if (target == null) return true;
                int amount = 1;
                if (args.length > 2) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
                    } catch (NumberFormatException exception) {
                        plugin.messages().send(sender, "unknown-argument");
                        return true;
                    }
                }
                giveItem(target, plugin.items().createSoulShard(amount));
                plugin.messages().send(sender, "shard-given",
                        Placeholder.unparsed("amount", String.valueOf(amount)),
                        Placeholder.unparsed("player", target.getName()));
            }
            case "bloodfrost" -> {
                if (!admin(sender)) return true;
                String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (action.equals("start")) {
                    double minutes = plugin.getConfig().getDouble("bloodfrost.duration-minutes", 60.0);
                    if (args.length > 2) {
                        try {
                            minutes = Math.max(0.5, Double.parseDouble(args[2]));
                        } catch (NumberFormatException exception) {
                            plugin.messages().send(sender, "unknown-argument");
                            return true;
                        }
                    }
                    plugin.bloodFrost().startMinutes(minutes);
                    plugin.messages().send(sender, "bloodfrost.status-start",
                            Placeholder.unparsed("minutes", plugin.cooldowns().formatSeconds(minutes)));
                } else if (action.equals("stop")) {
                    plugin.bloodFrost().stop(true);
                } else {
                    plugin.messages().send(sender, "unknown-argument");
                }
            }
            case "event" -> {
                if (!admin(sender)) return true;
                String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (action.equals("start") && !plugin.events().isActive()) {
                    double minutes = plugin.getConfig().getDouble("events.duration-minutes", 20.0);
                    if (args.length > 2) {
                        try {
                            minutes = Math.max(0.5, Double.parseDouble(args[2]));
                        } catch (NumberFormatException exception) {
                            plugin.messages().send(sender, "unknown-argument");
                            return true;
                        }
                    }
                    plugin.events().start(minutes);
                } else if (action.equals("stop") && plugin.events().isActive()) {
                    plugin.events().finish();
                } else {
                    plugin.messages().send(sender, "unknown-argument");
                }
            }
            case "reload" -> {
                if (!admin(sender)) return true;
                plugin.reloadPluginConfig();
                plugin.messages().send(sender, "reload-success");
            }
            default -> plugin.messages().send(sender, "unknown-argument");
        }
        return true;
    }

    private boolean admin(CommandSender sender) {
        if (!sender.hasPermission("crafttotems.admin")) {
            plugin.messages().send(sender, "no-permission");
            return false;
        }
        return true;
    }

    private Player onlineTarget(CommandSender sender, String name) {
        Player target = name == null ? null : Bukkit.getPlayerExact(name);
        if (target == null || !target.isOnline()) {
            plugin.messages().send(sender, "unknown-player", Placeholder.unparsed("name", name == null ? "?" : name));
            return null;
        }
        return target;
    }

    private void giveItem(Player player, ItemStack item) {
        var leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("ult", "event", "bloodfrost", "give", "givebook", "reload", "shard"));
            return filter(options, args[0]);
        }
        if (args.length == 2 && sender.hasPermission("crafttotems.admin")) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "give", "givebook", "shard" -> Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
                case "bloodfrost", "event" -> options.addAll(List.of("start", "stop"));
                default -> {
                }
            }
            return filter(options, args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("crafttotems.admin")) {
            for (TotemType type : TotemType.values()) options.add(type.name().toLowerCase(Locale.ROOT));
            return filter(options, args[2]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
