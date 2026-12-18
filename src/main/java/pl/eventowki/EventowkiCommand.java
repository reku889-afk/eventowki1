package pl.eventowki;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EventowkiCommand implements CommandExecutor, TabCompleter {
    private final EventowkiPlugin plugin;

    public EventowkiCommand(EventowkiPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("eventowki.admin")) {
            plugin.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.send(sender, "usage");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadConfig();
                plugin.send(sender, "reloaded");
            }
            case "list" -> sender.sendMessage("§6Eventówki: §f" + String.join("§7, §f", ItemManager.ALL));
            case "give" -> give(sender, args);
            default -> plugin.send(sender, "usage");
        }
        return true;
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.send(sender, "usage-give");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.send(sender, "player-not-found", "%player%", args[1]);
            return;
        }
        String id = args[2].toLowerCase(Locale.ROOT);
        if (!ItemManager.ALL.contains(id)) {
            plugin.send(sender, "unknown-item", "%id%", args[2]);
            return;
        }
        int amount = 1;
        if (args.length > 3) {
            try {
                amount = Math.max(1, Math.min(576, Integer.parseInt(args[3])));
            } catch (NumberFormatException ex) {
                plugin.send(sender, "usage-give");
                return;
            }
        }

        ItemStack probe = plugin.items().create(id, 1);
        if (probe == null) {
            plugin.send(sender, "unknown-item", "%id%", id);
            return;
        }
        int left = amount;
        while (left > 0) {
            int n = Math.min(left, probe.getMaxStackSize());
            ItemStack stack = plugin.items().create(id, n);
            for (ItemStack over : target.getInventory().addItem(stack).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), over);
            }
            left -= n;
        }
        String itemName = probe.getItemMeta() != null ? probe.getItemMeta().getDisplayName() : id;
        plugin.send(sender, "given", "%amount%", String.valueOf(amount), "%item%", itemName, "%player%", target.getName());
        plugin.send(target, "received", "%amount%", String.valueOf(amount), "%item%", itemName);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("eventowki.admin")) return out;
        if (args.length == 1) {
            for (String s : List.of("give", "list", "reload")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(p.getName());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (String id : ItemManager.ALL) {
                if (id.startsWith(args[2].toLowerCase(Locale.ROOT))) out.add(id);
            }
        }
        return out;
    }
}
