package pl.eventowki.listeners;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import pl.eventowki.EventowkiPlugin;
import pl.eventowki.ItemManager;

import java.util.UUID;

/** Wejście/wyjście/śmierć: oddawanie zbroi, czyszczenie efektów. */
public final class SessionListener implements Listener {
    private final EventowkiPlugin plugin;

    public SessionListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.hearts().clear(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        plugin.spikesUntil.remove(id);
        plugin.hearts().clear(p);

        ConfigurationSection s = plugin.items().section(ItemManager.TRIDENT);
        boolean restore = s == null || s.getBoolean("restore-on-quit", true);
        if (restore && plugin.disarm().isDisarmed(id)) {
            plugin.disarm().restore(p);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        UUID id = p.getUniqueId();
        plugin.spikesUntil.remove(id);
        plugin.hearts().clear(p);

        if (!plugin.disarm().isDisarmed(id)) return;
        if (e.getKeepInventory()) return; // oddamy po odrodzeniu
        for (ItemStack piece : plugin.disarm().take(id)) {
            if (piece != null) e.getDrops().add(piece);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (plugin.disarm().isDisarmed(p.getUniqueId())) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.disarm().restore(p));
        }
    }
}
