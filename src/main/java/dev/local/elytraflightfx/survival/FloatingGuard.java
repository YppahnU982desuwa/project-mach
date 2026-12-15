package dev.local.elytraflightfx.survival;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;













public final class FloatingGuard {

    private static final String[] PLAYER_NAMES = {"f_9743_", "player"};
    private static final String[] FLOATING_NAMES = {"f_9736_", "clientIsFloating"};
    private static final String[] TICK_NAMES = {"f_9737_", "aboveGroundTickCount"};

    private static Class<?> resolvedFor;
    private static Field playerField;
    private static Field floatingField;
    private static Field aboveGroundTickField;
    private static boolean broken;

    
    public static void resetIfWearingCore(Object listener) {
        if (listener == null || broken) {
            return;
        }
        try {
            if (resolvedFor != listener.getClass()) {
                resolve(listener.getClass());
            }
            if (playerField == null || floatingField == null || aboveGroundTickField == null) {
                return;
            }
            Object player = playerField.get(listener);
            if (!(player instanceof ServerPlayer serverPlayer) || !MachCoreData.hasCore(serverPlayer)) {
                return;
            }
            floatingField.setBoolean(listener, false);
            aboveGroundTickField.setInt(listener, 0);
        } catch (Throwable ignored) {
            
        }
    }

    private static void resolve(Class<?> type) {
        resolvedFor = type;
        playerField = find(type, PLAYER_NAMES);
        floatingField = find(type, FLOATING_NAMES);
        aboveGroundTickField = find(type, TICK_NAMES);
        broken = playerField == null || floatingField == null || aboveGroundTickField == null;
    }

    private static Field find(Class<?> type, String[] names) {
        for (String name : names) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (Throwable ignored) {
                
            }
        }
        return null;
    }

    private FloatingGuard() {
    }
}
