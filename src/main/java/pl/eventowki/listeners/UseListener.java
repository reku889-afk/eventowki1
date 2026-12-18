package pl.eventowki.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.GameMode;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import pl.eventowki.EventowkiPlugin;
import pl.eventowki.ItemManager;
import pl.eventowki.Text;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Przedmioty używane prawym kliknięciem + blokada rzucania Tridentem Rozbrojenia. */
public final class UseListener implements Listener {
    private final EventowkiPlugin plugin;
    private final ItemManager items;

    public UseListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.items = plugin.items();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        EquipmentSlot hand = e.getHand();
        if (hand == null) return;
        String id = items.getId(e.getItem());
        if (id == null || !items.enabled(id)) return;

        Player p = e.getPlayer();
        ConfigurationSection s = items.section(id);

        if (id.equals(ItemManager.TRIDENT)) {
            if (!s.getBoolean("allow-throw", false)) {
                e.setCancelled(true);
                e.setUseItemInHand(Event.Result.DENY);
            }
            return;
        }
        if (id.equals(ItemManager.HOOK)) return; // obsługa w FishListener

        if (a == Action.RIGHT_CLICK_BLOCK && !p.isSneaking()) {
            Block b = e.getClickedBlock();
            if (b != null && b.getType().isInteractable()) return;
        }

        if (id.equals(ItemManager.SNOWBALL)) {
            if (plugin.onCooldown(p, id)) e.setCancelled(true);
            else plugin.startCooldown(p, id);
            return;
        }

        e.setCancelled(true);
        if (plugin.onCooldown(p, id)) return;

        boolean used = switch (id) {
            case ItemManager.CLOCK -> useClock(p, s);
            case ItemManager.SPIKES -> useSpikes(p, s);
            case ItemManager.PUFFER -> usePuffer(p, s);
            case ItemManager.BALL -> useBall(p, s);
            case ItemManager.COBWEB -> useCobweb(p, s);
            default -> false;
        };
        if (!used) return;

        plugin.startCooldown(p, id);
        if (s.getBoolean("consume", true) && p.getGameMode() != GameMode.CREATIVE) {
            ItemStack cur = p.getInventory().getItem(hand);
            if (cur != null && !cur.getType().isAir()) {
                ItemStack n = cur.clone();
                n.setAmount(cur.getAmount() - 1);
                p.getInventory().setItem(hand, n.getAmount() <= 0 ? null : n);
            }
        }
    }

    private boolean useClock(Player p, ConfigurationSection s) {
        plugin.cooldowns().clear(p.getUniqueId());
        plugin.send(p, "clock-used");
        plugin.playSound(p.getLocation(), s.getString("sound", ""));
        return true;
    }

    private boolean useSpikes(Player p, ConfigurationSection s) {
        double sec = s.getDouble("duration", 10);
        plugin.spikesUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000));
        plugin.send(p, "spikes-used", "%time%", Text.fmt(sec));
        Particle part = plugin.particle(s.getString("particle", "SQUID_INK"), "SQUID_INK");
        if (part != null) {
            p.getWorld().spawnParticle(part, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
        }
        plugin.playSound(p.getLocation(), s.getString("sound", ""));
        return true;
    }

    private boolean usePuffer(Player p, ConfigurationSection s) {
        double hearts = s.getDouble("hearts", 20);
        plugin.hearts().grant(p, hearts, s.getString("mode", "ABSORPTION"),
                s.getDouble("duration", 60), s.getBoolean("heal", true));
        plugin.send(p, "hearts-used", "%hearts%", Text.fmt(hearts));
        plugin.playSound(p.getLocation(), s.getString("sound", ""));
        return true;
    }

    private boolean useBall(Player p, ConfigurationSection s) {
        double speed = s.getDouble("arrow-speed", 3.0);
        Arrow arrow = p.launchProjectile(Arrow.class, p.getEyeLocation().getDirection().multiply(speed));
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setGravity(s.getBoolean("arrow-gravity", true));
        arrow.setDamage(Math.max(0, s.getDouble("arrow-damage", 0)));
        items.tag(arrow, "pull");
        plugin.playSound(p.getLocation(), s.getString("sound", ""));
        return true;
    }

    private boolean useCobweb(Player p, ConfigurationSection s) {
        int r = Math.max(1, Math.min(25, s.getInt("radius", 5)));
        boolean sphere = s.getBoolean("spherical", true);
        boolean protect = s.getBoolean("respect-protection", true);

        Set<Material> mats = new HashSet<>();
        for (String m : s.getStringList("materials")) {
            Material mat = Material.matchMaterial(m.toUpperCase(Locale.ROOT));
            if (mat != null) mats.add(mat);
        }
        if (mats.isEmpty()) mats.add(Material.COBWEB);

        Location c = p.getLocation();
        int removed = 0;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (sphere && x * x + y * y + z * z > r * r) continue;
                    Block b = c.getWorld().getBlockAt(c.getBlockX() + x, c.getBlockY() + y, c.getBlockZ() + z);
                    if (!mats.contains(b.getType())) continue;
                    if (protect) {
                        BlockBreakEvent be = new BlockBreakEvent(b, p);
                        Bukkit.getPluginManager().callEvent(be);
                        if (be.isCancelled()) continue;
                    }
                    b.setType(Material.AIR, false);
                    removed++;
                }
            }
        }
        if (removed == 0) {
            plugin.send(p, "cobweb-none");
            return false;
        }
        plugin.send(p, "cobweb-removed", "%count%", String.valueOf(removed));
        plugin.playSound(p.getLocation(), s.getString("sound", ""));
        return true;
    }
}
