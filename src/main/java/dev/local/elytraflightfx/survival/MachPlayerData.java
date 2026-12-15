package dev.local.elytraflightfx.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;








public final class MachPlayerData {

    private static final String ROOT = "ProjectMachPilot";
    private static final String MK = "Mk";
    private static final String TRACKS = "Tracks";
    private static final String MILEAGE = "MileageKm";
    private static final String LAST_X = "LastX";
    private static final String LAST_Z = "LastZ";
    private static final String LAST_DIM = "LastDim";
    private static final String FLIGHT_TICKS = "FlightTicks";
    private static final String DISTANCE = "DistanceKm";
    private static final String MAX_SPEED = "MaxSpeedKmh";
    private static final String MAX_ALTITUDE = "MaxAltitude";
    private static final String OVERDRIVE_BURNS = "OverdriveBurns";
    private static final String BORDER_JUMPS = "BorderJumps";
    private static final String OVERHEATS = "Overheats";
    private static final String CRASHES = "Crashes";
    private static final String CHARGES = "Charges";
    private static final String UPGRADES = "Upgrades";
    private static final String CORES_LOST = "CoresLost";
    private static final String FUEL_CHARGED = "FuelCharged";
    private static final String FIRST_FLIGHT_DAY = "FirstFlightDay";
    private static final String STAGE_TICKS = "StageTicks";
    private static final String SESSION_TICKS = "SessionTicks";
    private static final String MAX_SESSION_TICKS = "MaxSessionTicks";
    private static final String FUEL_BURNED = "FuelBurned";

    private MachPlayerData() {
    }

    private static CompoundTag root(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(ROOT) || !(persistent.get(ROOT) instanceof CompoundTag)) {
            persistent.put(ROOT, new CompoundTag());
        }
        return persistent.getCompound(ROOT);
    }

    
    public static void copy(Player from, Player to) {
        CompoundTag source = from.getPersistentData();
        if (source.contains(ROOT) && source.get(ROOT) instanceof CompoundTag) {
            to.getPersistentData().put(ROOT, source.getCompound(ROOT).copy());
        }
    }

    




    public static boolean logEnabled(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            return server.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL;
        }
        return false;
    }

    
    public static CompoundTag snapshot(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (persistent.get(ROOT) instanceof CompoundTag tag) {
            return tag.copy();
        }
        return new CompoundTag();
    }

    
    public static void restore(Player player, CompoundTag root) {
        if (root != null && !root.isEmpty()) {
            player.getPersistentData().put(ROOT, root.copy());
        }
    }

    
    public static boolean hasLog(Player player) {
        if (player.getPersistentData().get(ROOT) instanceof CompoundTag tag) {
            return tag.contains(FLIGHT_TICKS) || tag.contains(DISTANCE);
        }
        return false;
    }

    
    public static int mk(Player player) {
        CompoundTag tag = root(player);
        if (!tag.contains(MK)) {
            return 1;
        }
        return Math.max(1, Math.min(SurvivalRules.MAX_MK, tag.getInt(MK)));
    }

    public static void setMk(Player player, int level) {
        root(player).putInt(MK, Math.max(1, Math.min(SurvivalRules.MAX_MK, level)));
    }

    public static int track(Player player, int track) {
        CompoundTag tracks = trackTag(root(player), false);
        if (tracks == null) {
            return 0;
        }
        return Math.max(0, Math.min(SurvivalRules.MAX_TRACK_LEVEL, tracks.getInt(key(track))));
    }

    public static void setTrack(Player player, int track, int level) {
        CompoundTag tracks = trackTag(root(player), true);
        tracks.putInt(key(track), Math.max(0, Math.min(SurvivalRules.MAX_TRACK_LEVEL, level)));
    }

    private static String key(int track) {
        return "t" + Math.max(0, Math.min(SurvivalRules.TRACK_COUNT - 1, track));
    }

    private static CompoundTag trackTag(CompoundTag root, boolean create) {
        if (root.get(TRACKS) instanceof CompoundTag existing) {
            return existing;
        }
        if (!create) {
            return null;
        }
        CompoundTag created = new CompoundTag();
        root.put(TRACKS, created);
        return created;
    }

    
    public static double mileageKm(Player player) {
        return root(player).getDouble(MILEAGE);
    }

    public static void addMileageKm(Player player, double km) {
        if (km <= 0.0D) {
            return;
        }
        CompoundTag tag = root(player);
        tag.putDouble(MILEAGE, tag.getDouble(MILEAGE) + km);
        tag.putDouble(DISTANCE, tag.getDouble(DISTANCE) + km);
        if (!tag.contains(FIRST_FLIGHT_DAY)) {
            tag.putLong(FIRST_FLIGHT_DAY, player.level().getGameTime());
        }
    }

    public static long flightTicks(Player player) {
        return root(player).getLong(FLIGHT_TICKS);
    }

    public static void addFlightTick(Player player) {
        CompoundTag tag = root(player);
        tag.putLong(FLIGHT_TICKS, tag.getLong(FLIGHT_TICKS) + 1L);
    }

    public static double distanceKm(Player player) {
        return root(player).getDouble(DISTANCE);
    }

    public static double maxSpeedKmh(Player player) {
        CompoundTag tag = root(player);
        double stored = tag.getDouble(MAX_SPEED);
        if (stored > PLAUSIBLE_TOP_KMH) {
            
            
            tag.putDouble(MAX_SPEED, 0.0D);
            return 0.0D;
        }
        return stored;
    }

    




    public static void recordSpeed(Player player, double kmh) {
        if (kmh <= 0.0D || kmh > PLAUSIBLE_TOP_KMH) {
            return;
        }
        CompoundTag tag = root(player);
        if (kmh > tag.getDouble(MAX_SPEED)) {
            tag.putDouble(MAX_SPEED, kmh);
        }
    }

    
    private static final double PLAUSIBLE_TOP_KMH = 200.0D * 20.0D * 3.6D * 1.05D;

    public static double maxAltitude(Player player) {
        return root(player).getDouble(MAX_ALTITUDE);
    }

    public static void recordAltitude(Player player, double altitude) {
        CompoundTag tag = root(player);
        if (altitude > tag.getDouble(MAX_ALTITUDE)) {
            tag.putDouble(MAX_ALTITUDE, altitude);
        }
    }

    
    
    
    public static long stageTicks(Player player, int stage) {
        CompoundTag root = root(player);
        if (!(root.get(STAGE_TICKS) instanceof CompoundTag stages)) {
            return 0L;
        }
        return stages.getLong("s" + Math.max(0, Math.min(5, stage)));
    }

    public static void addStageTick(Player player, int stage) {
        CompoundTag root = root(player);
        CompoundTag stages;
        if (root.get(STAGE_TICKS) instanceof CompoundTag existing) {
            stages = existing;
        } else {
            stages = new CompoundTag();
            root.put(STAGE_TICKS, stages);
        }
        String key = "s" + Math.max(0, Math.min(5, stage));
        stages.putLong(key, stages.getLong(key) + 1L);
    }

    
    
    public static long sessionTicks(Player player) {
        return root(player).getLong(SESSION_TICKS);
    }

    public static void addSessionTick(Player player) {
        CompoundTag root = root(player);
        long session = root.getLong(SESSION_TICKS) + 1L;
        root.putLong(SESSION_TICKS, session);
        if (session > root.getLong(MAX_SESSION_TICKS)) {
            root.putLong(MAX_SESSION_TICKS, session);
        }
    }

    public static void resetSession(Player player) {
        root(player).putLong(SESSION_TICKS, 0L);
    }

    public static long maxSessionTicks(Player player) {
        return root(player).getLong(MAX_SESSION_TICKS);
    }

    
    public static double fuelBurned(Player player) {
        return root(player).getDouble(FUEL_BURNED);
    }

    public static void addFuelBurned(Player player, double endurance) {
        if (endurance <= 0.0D) {
            return;
        }
        CompoundTag root = root(player);
        root.putDouble(FUEL_BURNED, root.getDouble(FUEL_BURNED) + endurance);
    }

    public static boolean hasLastPos(Player player) {
        return root(player).contains(LAST_X);
    }

    public static double lastX(Player player) {
        return root(player).getDouble(LAST_X);
    }

    public static double lastZ(Player player) {
        return root(player).getDouble(LAST_Z);
    }

    public static String lastDimension(Player player) {
        return root(player).getString(LAST_DIM);
    }

    public static void setLastPos(Player player, double x, double z, String dimension) {
        CompoundTag tag = root(player);
        tag.putDouble(LAST_X, x);
        tag.putDouble(LAST_Z, z);
        tag.putString(LAST_DIM, dimension);
    }

    public static void clearLastPos(Player player) {
        CompoundTag tag = root(player);
        tag.remove(LAST_X);
        tag.remove(LAST_Z);
        tag.remove(LAST_DIM);
    }

    
    public static void count(Player player, Counter counter) {
        CompoundTag tag = root(player);
        String key = counter.key;
        tag.putLong(key, tag.getLong(key) + 1L);
    }

    public static long counter(Player player, Counter counter) {
        return root(player).getLong(counter.key);
    }

    public static double fuelCharged(Player player) {
        return root(player).getDouble(FUEL_CHARGED);
    }

    public static void addFuelCharged(Player player, double endurance) {
        CompoundTag tag = root(player);
        tag.putDouble(FUEL_CHARGED, tag.getDouble(FUEL_CHARGED) + Math.max(0.0D, endurance));
        tag.putLong(CHARGES, tag.getLong(CHARGES) + 1L);
    }

    public static long firstFlightDay(Player player) {
        return root(player).contains(FIRST_FLIGHT_DAY) ? root(player).getLong(FIRST_FLIGHT_DAY) : -1L;
    }

    
    public enum Counter {
        OVERDRIVE("OverdriveBurns"),
        BORDER_JUMP("BorderJumps"),
        OVERHEAT("Overheats"),
        CRASH("Crashes"),
        UPGRADE("Upgrades"),
        CORE_LOST("CoresLost"),
        CHARGE("Charges"),
        FLIGHT("Flights");

        private final String key;

        Counter(String key) {
            this.key = key;
        }
    }
}
