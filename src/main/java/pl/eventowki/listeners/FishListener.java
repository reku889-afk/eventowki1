package pl.eventowki.listeners;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.util.Vector;
import pl.eventowki.EventowkiPlugin;
import pl.eventowki.ItemManager;

/** Hak Pirata z Bikini Dolnego - przyciąga gracza do haczyka. */
public final class FishListener implements Listener {
    private final EventowkiPlugin plugin;
    private final ItemManager items;

    public FishListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.items = plugin.items();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();
        if (!items.enabled(ItemManager.HOOK) || !items.holds(p, ItemManager.HOOK)) return;

        ConfigurationSection s = items.section(ItemManager.HOOK);
        if (!s.getStringList("triggers").contains(e.getState().name())) return;

        if (plugin.onCooldown(p, ItemManager.HOOK)) return;

        FishHook hook = e.getHook();
        Vector v = hook.getLocation().toVector().subtract(p.getLocation().toVector());
        if (v.lengthSquared() < 1.0) return;

        v.normalize().multiply(s.getDouble("strength", 1.6));
        v.setY(v.getY() + s.getDouble("y-boost", 0.3));
        p.setVelocity(v);
        p.setFallDistance(0f);

        plugin.startCooldown(p, ItemManager.HOOK);
        plugin.playSound(p.getLocation(), s.getString("sound", ""));

        if (s.getBoolean("remove-hook", true)) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (hook.isValid()) hook.remove();
            });
        }
    }
}
