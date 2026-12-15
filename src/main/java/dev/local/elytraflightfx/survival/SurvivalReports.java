package dev.local.elytraflightfx.survival;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;







public final class SurvivalReports {

    public record Report(int stage, boolean flying, boolean hover, double speed, double altitude, boolean thrust,
                         long tick, boolean overdriveIgnition, boolean jumpIgnition) {
    }

    private static final Map<UUID, Report> REPORTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> PREVIOUS_STAGE = new ConcurrentHashMap<>();
    
    private static final Map<UUID, Boolean> PENDING_IGNITION = new ConcurrentHashMap<>();
    
    private static final Map<UUID, Boolean> PENDING_JUMP = new ConcurrentHashMap<>();
    
    private static final Map<UUID, Boolean> PENDING_BOOST = new ConcurrentHashMap<>();

    private SurvivalReports() {
    }

    public static void update(ServerPlayer player, int stage, boolean flying, boolean hover, double speed,
                              double altitude, boolean thrust, boolean jumpIgnition, boolean boostIgnition) {
        UUID id = player.getUUID();
        int previous = PREVIOUS_STAGE.getOrDefault(id, 0);
        PREVIOUS_STAGE.put(id, stage);
        long now = player.server.overworld().getGameTime();
        boolean ignition = stage == 3 && previous != 3;
        if (ignition) {
            PENDING_IGNITION.put(id, Boolean.TRUE);
        }
        if (jumpIgnition) {
            PENDING_JUMP.put(id, Boolean.TRUE);
        }
        if (boostIgnition) {
            PENDING_BOOST.put(id, Boolean.TRUE);
        }
        REPORTS.put(id, new Report(stage, flying, hover, speed, altitude, thrust, now, ignition, jumpIgnition));
    }

    
    public static Report get(ServerPlayer player) {
        Report report = REPORTS.get(player.getUUID());
        if (report == null) {
            return null;
        }
        long now = player.server.overworld().getGameTime();
        return now - report.tick() > 40L ? null : report;
    }

    





    public static boolean consumeIgnition(ServerPlayer player) {
        return Boolean.TRUE.equals(PENDING_IGNITION.remove(player.getUUID()));
    }

    
    public static boolean consumeJump(ServerPlayer player) {
        return Boolean.TRUE.equals(PENDING_JUMP.remove(player.getUUID()));
    }

    
    public static boolean consumeBoost(ServerPlayer player) {
        return Boolean.TRUE.equals(PENDING_BOOST.remove(player.getUUID()));
    }

    public static void clear(ServerPlayer player) {
        UUID id = player.getUUID();
        REPORTS.remove(id);
        PREVIOUS_STAGE.remove(id);
        PENDING_IGNITION.remove(id);
        PENDING_JUMP.remove(id);
        PENDING_BOOST.remove(id);
    }
}
