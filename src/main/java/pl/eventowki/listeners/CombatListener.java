package pl.eventowki.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import pl.eventowki.EventowkiPlugin;
import pl.eventowki.ItemManager;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Trident Rozbrojenia, Kieł Rybki z Głębin, Kolce Skalmarowego Cienia, obrażenia strzały z Piłki. */
public final class CombatListener implements Listener {
    private final EventowkiPlugin plugin;
    private final ItemManager items;
    /** Gracze, których właśnie "uderza" wybuch Kła - żeby nie wpaść w pętlę zdarzeń. */
    private final Set<UUID> internal = new HashSet<>();

    public CombatListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.items = plugin.items();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();

        // --- strzała Bąbelkowej Piłki
        if (damager instanceof Projectile pr && "pull".equals(items.tagOf(pr))) {
            ConfigurationSection bs = items.section(ItemManager.BALL);
            double dmg = bs == null ? 0 : bs.getDouble("arrow-damage", 0);
            if (dmg <= 0) {
                e.setCancelled(true);
                return;
            }
            e.setDamage(dmg);
        }

        // --- Kolce Skalmarowego Cienia: mniej obrażeń dla osoby z aktywnym efektem
        if (e.getEntity() instanceof Player victim) {
            Long until = plugin.spikesUntil.get(victim.getUniqueId());
            if (until != null) {
                if (until > System.currentTimeMillis()) {
                    ConfigurationSection ks = items.section(ItemManager.SPIKES);
                    double pct = ks == null ? 75 : ks.getDouble("percent", 75);
                    pct = Math.max(0, Math.min(100, pct));
                    e.setDamage(e.getDamage() * (1.0 - pct / 100.0));
                } else {
                    plugin.spikesUntil.remove(victim.getUniqueId());
                }
            }
        }

        // --- bronie w ręku
        if (!(damager instanceof Player att)) return;
        if (internal.contains(att.getUniqueId())) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;

        ItemStack hand = att.getInventory().getItemInMainHand();
        String id = items.getId(hand);
        if (id == null || !items.enabled(id)) return;

        if (id.equals(ItemManager.TRIDENT)) {
            if (e.getEntity() instanceof Player victim) handleTrident(att, victim);
        } else if (id.equals(ItemManager.FANG)) {
            if (e.getEntity() instanceof LivingEntity victim) handleFang(att, victim);
        }
    }

    // ----------------------------------------------------------------- Trident Rozbrojenia

    private void handleTrident(Player att, Player victim) {
        if (victim.equals(att)) return;
        ConfigurationSection s = items.section(ItemManager.TRIDENT);
        UUID vid = victim.getUniqueId();

        if (plugin.disarm().isDisarmed(vid)) {
            boolean sameOnly = s.getBoolean("same-wielder-only", false);
            if (sameOnly && !att.getUniqueId().equals(plugin.disarm().wielder(vid))) return;
            if (plugin.disarm().restore(victim)) {
                plugin.send(att, "restored-attacker", "%player%", victim.getName());
                plugin.send(victim, "restored-victim");
                plugin.playSound(victim.getLocation(), s.getString("sound", ""));
            }
            return;
        }

        if (plugin.onCooldown(att, ItemManager.TRIDENT)) return;
        plugin.disarm().disarm(victim, att);
        plugin.startCooldown(att, ItemManager.TRIDENT);
        plugin.send(att, "disarmed-attacker", "%player%", victim.getName());
        plugin.send(victim, "disarmed-victim");
        plugin.playSound(victim.getLocation(), s.getString("sound", ""));
    }

    // ----------------------------------------------------------------- Kieł Rybki z Głębin

    private void handleFang(Player att, LivingEntity victim) {
        if (victim.equals(att)) return;
        ConfigurationSection s = items.section(ItemManager.FANG);
        if (s.getBoolean("only-players", false) && !(victim instanceof Player)) return;
        if (plugin.onCooldown(att, ItemManager.FANG)) return;
        plugin.startCooldown(att, ItemManager.FANG);

        double percent = s.getDouble("percent", 33);
        boolean current = "CURRENT_HEALTH".equalsIgnoreCase(s.getString("health-basis", "MAX_HEALTH"));
        boolean trueDamage = s.getBoolean("true-damage", true);

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!victim.isValid() || victim.isDead()) return;

            Location loc = victim.getLocation().add(0, 1, 0);
            Particle part = plugin.particle(s.getString("particle", "EXPLOSION_EMITTER"),
                    "EXPLOSION_EMITTER", "EXPLOSION_HUGE");
            if (part != null) victim.getWorld().spawnParticle(part, loc, 1);
            plugin.playSound(loc, s.getString("sound", ""));

            double base;
            if (current) {
                base = victim.getHealth();
            } else {
                AttributeInstance max = victim.getAttribute(Attribute.MAX_HEALTH);
                base = max == null ? victim.getHealth() : max.getValue();
            }
            double amount = base * percent / 100.0;

            if (trueDamage) {
                double nh = victim.getHealth() - amount;
                if (nh > 0) {
                    victim.setHealth(nh);
                } else {
                    internal.add(att.getUniqueId());
                    try {
                        victim.damage(Math.max(1.0, victim.getHealth() * 1000.0), att);
                    } finally {
                        internal.remove(att.getUniqueId());
                    }
                }
            } else {
                internal.add(att.getUniqueId());
                try {
                    victim.damage(amount, att);
                } finally {
                    internal.remove(att.getUniqueId());
                }
            }
        });
    }
}
