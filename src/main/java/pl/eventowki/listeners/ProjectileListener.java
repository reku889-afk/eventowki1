package pl.eventowki.listeners;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;
import pl.eventowki.EventowkiPlugin;
import pl.eventowki.ItemManager;

import java.util.concurrent.ThreadLocalRandom;

/** Bąbelkowa Piłka Przyciągająca (strzała), Bąbelkowa Śnieżka (zamiana), blokada rzutu Tridentem. */
public final class ProjectileListener implements Listener {
    private final EventowkiPlugin plugin;
    private final ItemManager items;

    public ProjectileListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.items = plugin.items();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        Projectile pr = e.getEntity();
        if (!(pr.getShooter() instanceof Player p)) return;

        if (pr instanceof Trident) {
            ConfigurationSection s = items.section(ItemManager.TRIDENT);
            if (s != null && s.getBoolean("enabled", true) && !s.getBoolean("allow-throw", false)
                    && items.holds(p, ItemManager.TRIDENT)) {
                e.setCancelled(true);
            }
            return;
        }

        if (pr instanceof Snowball sb) {
            String id = items.getId(sb.getItem());
            if (id == null && items.holds(p, ItemManager.SNOWBALL)) id = ItemManager.SNOWBALL;
            if (ItemManager.SNOWBALL.equals(id) && items.enabled(id)) {
                items.tag(sb, "swap");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        String tag = items.tagOf(pr);
        if (tag == null) return;

        Entity hit = e.getHitEntity();

        if (tag.equals("pull")) {
            ConfigurationSection s = items.section(ItemManager.BALL);
            if (s != null && hit instanceof Player target && pr.getShooter() instanceof Player shooter
                    && !target.equals(shooter)) {
                double chance = s.getDouble("pull-chance", 100);
                if (ThreadLocalRandom.current().nextDouble() * 100.0 < chance) {
                    pull(target, shooter, s);
                    plugin.send(shooter, "pull-hit-shooter", "%player%", target.getName());
                    plugin.send(target, "pull-hit-target", "%player%", shooter.getName());
                    plugin.playSound(target.getLocation(), s.getString("hit-sound", ""));
                }
            }
            pr.remove();
            return;
        }

        if (tag.equals("swap")) {
            if (hit instanceof Player target && pr.getShooter() instanceof Player shooter
                    && !target.equals(shooter) && target.getWorld().equals(shooter.getWorld())) {
                ConfigurationSection s = items.section(ItemManager.SNOWBALL);
                Location a = shooter.getLocation();
                Location b = target.getLocation();
                shooter.teleport(b);
                target.teleport(a);
                plugin.send(shooter, "swap-shooter", "%player%", target.getName());
                plugin.send(target, "swap-target", "%player%", shooter.getName());
                if (s != null) {
                    plugin.playSound(a, s.getString("sound", ""));
                    plugin.playSound(b, s.getString("sound", ""));
                }
            }
        }
    }

    private void pull(Player target, Player shooter, ConfigurationSection s) {
        String mode = s.getString("pull-mode", "VELOCITY");
        if ("TELEPORT".equalsIgnoreCase(mode)) {
            Location sl = shooter.getLocation();
            Vector dir = sl.getDirection().setY(0);
            if (dir.lengthSquared() > 0) dir.normalize();
            Location dest = sl.clone().add(dir.multiply(1.5));
            dest.setYaw(target.getLocation().getYaw());
            dest.setPitch(target.getLocation().getPitch());
            target.teleport(dest);
        } else {
            Vector v = shooter.getLocation().toVector().subtract(target.getLocation().toVector());
            if (v.lengthSquared() < 0.25) return;
            v.normalize().multiply(s.getDouble("pull-strength", 1.8));
            v.setY(v.getY() + s.getDouble("pull-y-boost", 0.25));
            target.setVelocity(v);
        }
    }
}
