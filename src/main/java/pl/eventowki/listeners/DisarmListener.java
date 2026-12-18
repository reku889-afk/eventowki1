package pl.eventowki.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import pl.eventowki.EventowkiPlugin;

/** Blokuje zakładanie zbroi graczowi rozbrojonemu Tridentem Rozbrojenia. */
public final class DisarmListener implements Listener {
    private final EventowkiPlugin plugin;

    public DisarmListener(EventowkiPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean disarmed(Player p) {
        return plugin.disarm().isDisarmed(p.getUniqueId());
    }

    private static boolean isArmor(ItemStack item) {
        if (item == null) return false;
        Material m = item.getType();
        String n = m.name();
        return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS")
                || n.endsWith("_BOOTS") || m == Material.ELYTRA;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !disarmed(p)) return;

        if (e.getSlotType() == InventoryType.SlotType.ARMOR) {
            e.setCancelled(true);
            plugin.actionBar(p, "cannot-equip");
            return;
        }
        if (e.isShiftClick() && isArmor(e.getCurrentItem())) {
            e.setCancelled(true);
            plugin.actionBar(p, "cannot-equip");
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !disarmed(p)) return;
        for (int raw : e.getRawSlots()) {
            if (e.getView().getSlotType(raw) == InventoryType.SlotType.ARMOR) {
                e.setCancelled(true);
                plugin.actionBar(p, "cannot-equip");
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!disarmed(p) || !isArmor(e.getItem())) return;
        e.setCancelled(true);
        plugin.actionBar(p, "cannot-equip");
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseArmorEvent e) {
        if (e.getTargetEntity() instanceof Player p && disarmed(p)) {
            e.setCancelled(true);
        }
    }
}
