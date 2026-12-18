package pl.eventowki;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Dodatkowe serca z Rozdymki (ABSORPTION lub MAX_HEALTH). */
public final class HeartsManager {
    private static final String KEY_PREFIX = "rozdymka_";

    private final EventowkiPlugin plugin;
    private final Map<UUID, List<NamespacedKey>> active = new HashMap<>();

    public HeartsManager(EventowkiPlugin plugin) {
        this.plugin = plugin;
    }

    public void grant(Player p, double hearts, String mode, double seconds, boolean heal) {
        double hp = hearts * 2.0;
        UUID uuid = p.getUniqueId();
        long ticks = (long) (seconds * 20);

        if ("MAX_HEALTH".equalsIgnoreCase(mode)) {
            AttributeInstance inst = p.getAttribute(Attribute.MAX_HEALTH);
            if (inst == null) return;
            NamespacedKey key = new NamespacedKey(plugin, KEY_PREFIX + UUID.randomUUID().toString().replace("-", ""));
            inst.addModifier(new AttributeModifier(key, hp, AttributeModifier.Operation.ADD_NUMBER));
            if (heal) p.setHealth(Math.min(inst.getValue(), p.getHealth() + hp));
            active.computeIfAbsent(uuid, k -> new ArrayList<>()).add(key);
            if (ticks > 0) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> removeOne(uuid, key), ticks);
            }
        } else {
            p.setAbsorptionAmount(p.getAbsorptionAmount() + hp);
            if (ticks > 0) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    Player on = Bukkit.getPlayer(uuid);
                    if (on != null) on.setAbsorptionAmount(Math.max(0, on.getAbsorptionAmount() - hp));
                }, ticks);
            }
        }
    }

    private void removeOne(UUID uuid, NamespacedKey key) {
        List<NamespacedKey> list = active.get(uuid);
        if (list != null) list.remove(key);
        Player p = Bukkit.getPlayer(uuid);
        if (p == null) return;
        AttributeInstance inst = p.getAttribute(Attribute.MAX_HEALTH);
        if (inst != null) inst.removeModifier(key);
    }

    /** Usuwa wszystkie modyfikatory Rozdymki gracza (także te zapisane po crashu). */
    public void clear(Player p) {
        active.remove(p.getUniqueId());
        AttributeInstance inst = p.getAttribute(Attribute.MAX_HEALTH);
        if (inst == null) return;
        for (AttributeModifier m : new ArrayList<>(inst.getModifiers())) {
            NamespacedKey k = m.getKey();
            if (k.getNamespace().equalsIgnoreCase(plugin.getName())
                    && k.getKey().startsWith(KEY_PREFIX)) {
                inst.removeModifier(m);
            }
        }
    }

    public void clearAll() {
        for (Player p : Bukkit.getOnlinePlayers()) clear(p);
    }
}
