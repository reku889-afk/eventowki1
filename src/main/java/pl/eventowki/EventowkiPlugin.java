package pl.eventowki;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pl.eventowki.listeners.CombatListener;
import pl.eventowki.listeners.DisarmListener;
import pl.eventowki.listeners.FishListener;
import pl.eventowki.listeners.ProjectileListener;
import pl.eventowki.listeners.SessionListener;
import pl.eventowki.listeners.UseListener;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EventowkiPlugin extends JavaPlugin {
    /** Kolce Skalmarowego Cienia: do kiedy gracz ma redukcję obrażeń. */
    public final Map<UUID, Long> spikesUntil = new ConcurrentHashMap<>();

    private ItemManager items;
    private CooldownManager cooldowns;
    private DisarmManager disarm;
    private HeartsManager hearts;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        items = new ItemManager(this);
        cooldowns = new CooldownManager();
        disarm = new DisarmManager(this);
        hearts = new HeartsManager(this);
        disarm.load();

        getServer().getPluginManager().registerEvents(new UseListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new ProjectileListener(this), this);
        getServer().getPluginManager().registerEvents(new FishListener(this), this);
        getServer().getPluginManager().registerEvents(new DisarmListener(this), this);
        getServer().getPluginManager().registerEvents(new SessionListener(this), this);

        PluginCommand cmd = getCommand("eventowki");
        if (cmd != null) {
            EventowkiCommand ec = new EventowkiCommand(this);
            cmd.setExecutor(ec);
            cmd.setTabCompleter(ec);
        }
        hearts.clearAll();
    }

    @Override
    public void onDisable() {
        if (hearts != null) hearts.clearAll();
        if (disarm != null) disarm.save();
    }

    public ItemManager items() {
        return items;
    }

    public CooldownManager cooldowns() {
        return cooldowns;
    }

    public DisarmManager disarm() {
        return disarm;
    }

    public HeartsManager hearts() {
        return hearts;
    }

    // ------------------------------------------------------------ wiadomości

    public String msg(String key, String... kv) {
        String raw = getConfig().getString("messages." + key, "&c[brak wiadomości: " + key + "]");
        for (int i = 0; i + 1 < kv.length; i += 2) raw = raw.replace(kv[i], kv[i + 1]);
        return Text.color(raw);
    }

    public void send(CommandSender to, String key, String... kv) {
        String m = msg(key, kv);
        if (m.isEmpty()) return;
        to.sendMessage(Text.color(getConfig().getString("messages.prefix", "")) + m);
    }

    public void actionBar(Player p, String key, String... kv) {
        String m = msg(key, kv);
        if (m.isEmpty()) return;
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(m));
    }

    // ------------------------------------------------------------ cooldowny

    public boolean onCooldown(Player p, String id) {
        long left = cooldowns.remainingMs(p.getUniqueId(), id);
        if (left > 0) {
            actionBar(p, "cooldown", "%time%", String.format(Locale.US, "%.1f", left / 1000.0));
            return true;
        }
        return false;
    }

    public void startCooldown(Player p, String id) {
        ConfigurationSection s = items.section(id);
        if (s == null) return;
        double sec = s.getDouble("cooldown", 0);
        if (sec > 0) cooldowns.set(p.getUniqueId(), id, (long) (sec * 1000));
    }

    // ------------------------------------------------------------ efekty

    /** Format: "klucz.dzwieku,glosnosc,wysokosc" (glosnosc i wysokosc opcjonalne). */
    public void playSound(Location loc, String spec) {
        if (spec == null || spec.isBlank() || loc.getWorld() == null) return;
        String[] p = spec.split(",");
        float vol = 1f;
        float pitch = 1f;
        try {
            if (p.length > 1) vol = Float.parseFloat(p[1].trim());
            if (p.length > 2) pitch = Float.parseFloat(p[2].trim());
        } catch (NumberFormatException ignored) {
        }
        loc.getWorld().playSound(loc, p[0].trim(), vol, pitch);
    }

    public Particle particle(String configured, String... fallbacks) {
        java.util.List<String> names = new java.util.ArrayList<>();
        if (configured != null && !configured.isBlank()) names.add(configured);
        names.addAll(java.util.Arrays.asList(fallbacks));
        for (String n : names) {
            try {
                return Particle.valueOf(n.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }
}
