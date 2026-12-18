package pl.eventowki;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Przechowuje zbroje graczy rozbrojonych Tridentem Rozbrojenia (zapisuje do disarmed.yml). */
public final class DisarmManager {
    private final EventowkiPlugin plugin;
    private final File file;
    private final Map<UUID, ItemStack[]> stored = new HashMap<>();
    private final Map<UUID, UUID> wielders = new HashMap<>();

    public DisarmManager(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "disarmed.yml");
    }

    public void load() {
        stored.clear();
        wielders.clear();
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String key : cfg.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                List<?> list = cfg.getList(key + ".armor");
                ItemStack[] armor = new ItemStack[4];
                if (list != null) {
                    for (int i = 0; i < 4 && i < list.size(); i++) {
                        if (list.get(i) instanceof ItemStack is) armor[i] = is;
                    }
                }
                stored.put(id, armor);
                String w = cfg.getString(key + ".wielder");
                if (w != null) wielders.put(id, UUID.fromString(w));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, ItemStack[]> en : stored.entrySet()) {
            String k = en.getKey().toString();
            cfg.set(k + ".armor", Arrays.asList(en.getValue()));
            UUID w = wielders.get(en.getKey());
            if (w != null) cfg.set(k + ".wielder", w.toString());
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Nie udało się zapisać disarmed.yml: " + ex.getMessage());
        }
    }

    public boolean isDisarmed(UUID id) {
        return stored.containsKey(id);
    }

    public UUID wielder(UUID victim) {
        return wielders.get(victim);
    }

    public void disarm(Player victim, Player wielder) {
        PlayerInventory inv = victim.getInventory();
        ItemStack[] armor = inv.getArmorContents().clone();
        inv.setArmorContents(new ItemStack[4]);
        stored.put(victim.getUniqueId(), armor);
        wielders.put(victim.getUniqueId(), wielder.getUniqueId());
        save();
    }

    /** Oddaje zbroję graczowi (jeśli slot zajęty - do ekwipunku lub na ziemię). */
    public boolean restore(Player p) {
        ItemStack[] armor = stored.remove(p.getUniqueId());
        wielders.remove(p.getUniqueId());
        if (armor == null) return false;
        PlayerInventory inv = p.getInventory();
        ItemStack[] cur = inv.getArmorContents();
        for (int i = 0; i < 4; i++) {
            ItemStack piece = armor[i];
            if (piece == null) continue;
            if (cur[i] == null || cur[i].getType().isAir()) {
                cur[i] = piece;
            } else {
                for (ItemStack left : inv.addItem(piece).values()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), left);
                }
            }
        }
        inv.setArmorContents(cur);
        save();
        return true;
    }

    /** Zabiera zapisaną zbroję bez oddawania (np. do dropu po śmierci). */
    public ItemStack[] take(UUID id) {
        ItemStack[] armor = stored.remove(id);
        wielders.remove(id);
        save();
        return armor == null ? new ItemStack[4] : armor;
    }
}
