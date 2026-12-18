package pl.eventowki;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemManager {
    public static final String TRIDENT = "trident_rozbrojenia";
    public static final String CLOCK = "zegarek";
    public static final String FANG = "kiel_rybki";
    public static final String SPIKES = "kolce_cienia";
    public static final String BALL = "babelkowa_pilka";
    public static final String PUFFER = "rozdymka";
    public static final String SNOWBALL = "babelkowa_sniezka";
    public static final String HOOK = "hak_pirata";
    public static final String COBWEB = "usuwacz_pajeczyn";

    public static final List<String> ALL = List.of(TRIDENT, CLOCK, FANG, SPIKES, BALL, PUFFER, SNOWBALL, HOOK, COBWEB);

    private final EventowkiPlugin plugin;
    private final NamespacedKey idKey;
    private final NamespacedKey projKey;

    public ItemManager(EventowkiPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "item_id");
        this.projKey = new NamespacedKey(plugin, "projectile_tag");
    }

    public ConfigurationSection section(String id) {
        return plugin.getConfig().getConfigurationSection("items." + id);
    }

    public boolean enabled(String id) {
        ConfigurationSection s = section(id);
        return s != null && s.getBoolean("enabled", true);
    }

    public String getId(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    public boolean holds(Player p, String id) {
        return id.equals(getId(p.getInventory().getItemInMainHand()))
                || id.equals(getId(p.getInventory().getItemInOffHand()));
    }

    public void tag(Entity e, String value) {
        e.getPersistentDataContainer().set(projKey, PersistentDataType.STRING, value);
    }

    public String tagOf(Entity e) {
        return e.getPersistentDataContainer().get(projKey, PersistentDataType.STRING);
    }

    public ItemStack create(String id, int amount) {
        ConfigurationSection s = section(id);
        if (s == null) return null;

        Material mat = Material.matchMaterial(s.getString("material", "STONE"));
        if (mat == null || mat.isAir() || !mat.isItem()) {
            plugin.getLogger().warning("Zły materiał w items." + id + ".material - używam STONE");
            mat = Material.STONE;
        }
        ItemStack item = new ItemStack(mat, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        Map<String, String> ph = placeholders(s);

        meta.setDisplayName("§r" + Text.color(apply(s.getString("name", id), ph)));

        List<String> lore = new ArrayList<>();
        for (String line : s.getStringList("lore")) {
            if (line.trim().equals("{footer}")) {
                for (String f : plugin.getConfig().getStringList("footer")) {
                    lore.add("§r" + Text.color(apply(f, ph)));
                }
            } else {
                lore.add("§r" + Text.color(apply(line, ph)));
            }
        }
        meta.setLore(lore);

        int cmd = s.getInt("custom-model-data", 0);
        if (cmd > 0) meta.setCustomModelData(cmd);

        boolean hasEnchants = false;
        ConfigurationSection ench = s.getConfigurationSection("enchantments");
        if (ench != null) {
            for (String key : ench.getKeys(false)) {
                Enchantment en = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key.toLowerCase(Locale.ROOT)));
                if (en == null) {
                    plugin.getLogger().warning("Nieznany enchant '" + key + "' w items." + id);
                    continue;
                }
                meta.addEnchant(en, Math.max(1, ench.getInt(key, 1)), true);
                hasEnchants = true;
            }
        }
        if (s.getBoolean("glow", false) && !hasEnchants) {
            Enchantment g = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("unbreaking"));
            if (g != null) {
                meta.addEnchant(g, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        }

        meta.setUnbreakable(s.getBoolean("unbreakable", false));

        for (String f : s.getStringList("hide-flags")) {
            try {
                meta.addItemFlags(ItemFlag.valueOf(f.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Nieznany hide-flag '" + f + "' w items." + id);
            }
        }

        // Widoczne wartości (jak w grze: 9 Attack Damage, 1.1 Attack Speed).
        // Gracz ma bazowo 1 obrażeń i 4 szybkości ataku, stąd odejmowanie.
        if (s.contains("attack-damage") && s.contains("attack-speed")) {
            double dmg = s.getDouble("attack-damage") - 1.0;
            double spd = s.getDouble("attack-speed") - 4.0;
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                    NamespacedKey.minecraft("base_attack_damage"), dmg,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                    NamespacedKey.minecraft("base_attack_speed"), spd,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }

        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    private Map<String, String> placeholders(ConfigurationSection s) {
        Map<String, String> ph = new LinkedHashMap<>();
        for (String key : s.getKeys(false)) {
            Object v = s.get(key);
            if (v instanceof Number || v instanceof String || v instanceof Boolean) {
                ph.put("%" + key + "%", Text.fmt(v));
            }
        }
        ph.put("%chance%", String.format(Locale.US, "%.1f", s.getDouble("chance", 0)));
        return ph;
    }

    private String apply(String text, Map<String, String> ph) {
        for (Map.Entry<String, String> e : ph.entrySet()) {
            text = text.replace(e.getKey(), e.getValue());
        }
        return text;
    }
}
