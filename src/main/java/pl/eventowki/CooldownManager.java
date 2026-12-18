package pl.eventowki;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CooldownManager {
    private final Map<UUID, Map<String, Long>> map = new HashMap<>();

    public long remainingMs(UUID player, String id) {
        Map<String, Long> m = map.get(player);
        if (m == null) return 0;
        Long until = m.get(id);
        if (until == null) return 0;
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            m.remove(id);
            return 0;
        }
        return left;
    }

    public void set(UUID player, String id, long ms) {
        map.computeIfAbsent(player, k -> new HashMap<>()).put(id, System.currentTimeMillis() + ms);
    }

    /** Zegarek: kasuje wszystkie cooldowny gracza. */
    public void clear(UUID player) {
        map.remove(player);
    }
}
