package dev.local.elytraflightfx.client;

import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;






public final class RemoteHeadSync {

    
    private static final long FRESH_MS = 3000L;

    private static final Map<Integer, Long> LAST = new HashMap<>();

    public static void mark(int entityId) {
        LAST.put(entityId, System.currentTimeMillis());
    }

    public static boolean shouldIgnore(Entity entity) {
        if (entity == null) {
            return false;
        }
        Long last = LAST.get(entity.getId());
        return last != null && System.currentTimeMillis() - last <= FRESH_MS;
    }

    public static boolean isFresh(int entityId) {
        Long last = LAST.get(entityId);
        return last != null && System.currentTimeMillis() - last <= FRESH_MS;
    }

    public static void clear() {
        LAST.clear();
    }

    private RemoteHeadSync() {
    }
}
