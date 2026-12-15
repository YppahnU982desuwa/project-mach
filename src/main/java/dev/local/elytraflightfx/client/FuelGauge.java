package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalClientState;
import dev.local.elytraflightfx.survival.SurvivalConfig;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;








public final class FuelGauge {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    
    public static final double TANK_SECONDS = 3600.0D;
    private static final double LIMIT_RATE = 1.0D;              
    private static final double PUSH_FACTOR = 0.25D;             
    private static final double CRUISE_FACTOR = 0.10D;           
    
    private static final double HOVER_FACTOR = 0.10D;
    private static final double OVERDRIVE_FACTOR = 40.0D;        
    
    private static final double GROUND_REFUEL_TANK_PER_SECOND = 1.0D / 300.0D;
    
    private static final double LOW_FUEL_SECONDS = 5.0D;
    




    private static final double EMPTY_THRESHOLD = 0.1D;
    



    private static final double MIN_ENGAGE_SECONDS = 10.0D;
    private static final double TICKS_PER_SECOND = 20.0D;

    private static double fuelSeconds = TANK_SECONDS;
    private static double distanceBlocks;
    private static boolean wasFlying;
    private static boolean hadPlayer;
    private static double lastX;
    private static double lastZ;
    private static double lastRate;
    
    private static boolean emptyAnnounced;

    private FuelGauge() {
    }

    
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            fuelSeconds = TANK_SECONDS;
            distanceBlocks = 0.0D;
            wasFlying = false;
            hadPlayer = false;
            lastRate = 0.0D;
            return;
        }
        boolean flying = player.isFallFlying();
        boolean hovering = ElytraPhysics.isHovering(player);
        
        
        if (player.isCreative()) {
            fuelSeconds = TANK_SECONDS;
            lastRate = 0.0D;
            distanceBlocks = 0.0D;
            wasFlying = flying;
            hadPlayer = false;
            emptyAnnounced = false;
            return;
        }
        Vec3 pos = player.position();
        if (flying) {
            if (!wasFlying) {
                distanceBlocks = 0.0D;
            }
            if (hadPlayer) {
                double dx = pos.x - lastX;
                double dz = pos.z - lastZ;
                distanceBlocks += Math.sqrt(dx * dx + dz * dz);
            }
        } else if (player.onGround()) {
            fuelSeconds = Math.min(TANK_SECONDS,
                    fuelSeconds + TANK_SECONDS * GROUND_REFUEL_TANK_PER_SECOND / TICKS_PER_SECOND);
        }
        double rate = burnRatePerSecond(flying, hovering);
        lastRate = rate;
        if (rate > 0.0D) {
            fuelSeconds = Math.max(0.0D, fuelSeconds - rate / TICKS_PER_SECOND);
        }
        lastX = pos.x;
        lastZ = pos.z;
        wasFlying = flying;
        hadPlayer = true;
        if (fuelSeconds <= 0.0D) {
            if (!emptyAnnounced && rate > 0.0D) {
                emptyAnnounced = true;
                LOG.info("[projectmach] fuel tank empty - thrust cut, glide only");
            }
        } else {
            emptyAnnounced = false;
        }
    }

    
    public static double burnRatePerSecond(boolean flying) {
        return burnRatePerSecond(flying, false);
    }

    
    public static double burnRatePerSecond(boolean flying, boolean hovering) {
        if (Stage3Sequence.getState() == Stage3Sequence.BURNING) {
            return LIMIT_RATE * OVERDRIVE_FACTOR;
        }
        int stage = DabrBoost.getStage();
        if (stage == DabrBoost.STAGE3 || stage == DabrBoost.STAGE2) {
            return LIMIT_RATE;
        }
        if (stage == DabrBoost.STAGE1) {
            return LIMIT_RATE * PUSH_FACTOR;
        }
        if (flying) {
            return LIMIT_RATE * CRUISE_FACTOR;
        }
        if (hovering) {
            return LIMIT_RATE * HOVER_FACTOR;
        }
        return 0.0D;
    }

    public static double percent() {
        if (serverDriven()) {
            return SurvivalClientState.fuelPercent();
        }
        return fuelSeconds / TANK_SECONDS * 100.0D;
    }

    public static double distanceKm() {
        return distanceBlocks / 1000.0D;
    }

    public static boolean empty() {
        if (serverDriven()) {
            return SurvivalClientState.fuel() <= EMPTY_THRESHOLD || SurvivalClientState.offline();
        }
        return fuelSeconds <= EMPTY_THRESHOLD;
    }

    



    private static boolean serverDriven() {
        return SurvivalClientState.survivalActive() && SurvivalClientState.hasCore();
    }

    






    public static double refuelSecondsToFull() {
        if (serverDriven()) {
            
            
            if (!SurvivalConfig.naturalRefuelEnabled()) {
                return 0.0D;
            }
            double missing = SurvivalClientState.tank() - SurvivalClientState.fuel();
            if (missing <= 0.05D) {
                return 0.0D;
            }
            double perSecond = SurvivalRules.NATURAL_REFUEL_PER_MINUTE / 60.0D;
            return perSecond <= 0.0D ? 0.0D : missing / perSecond;
        }
        if (fuelSeconds >= TANK_SECONDS - 0.5D) {
            return 0.0D;
        }
        return (TANK_SECONDS - fuelSeconds) / (TANK_SECONDS * GROUND_REFUEL_TANK_PER_SECOND);
    }

    
    public static boolean canEngage() {
        if (serverDriven()) {
            return SurvivalClientState.fuel() >= 0.5D && !SurvivalClientState.offline();
        }
        return fuelSeconds >= MIN_ENGAGE_SECONDS;
    }

    



    public static boolean low() {
        if (serverDriven()) {
            double percent = SurvivalClientState.fuelPercent();
            return percent > 0.0D && percent <= 5.0D;
        }
        return fuelSeconds > 0.0D && remainingSeconds() <= LOW_FUEL_SECONDS;
    }

    
    public static double remainingSeconds() {
        if (serverDriven()) {
            
            
            LocalPlayer player = Minecraft.getInstance().player;
            double speed = player == null ? 0.0D : player.getDeltaMovement().length();
            boolean hover = player != null && ElytraPhysics.isHovering(player);
            int stage = DabrBoost.getStage();
            double costPerMinute = SurvivalRules.fuelPerMinute(speed, hover, stage);
            if (costPerMinute <= 0.0D) {
                
                costPerMinute = Math.max(SurvivalRules.stageFloor(DabrBoost.STAGE2),
                        speed / SurvivalRules.MACH1_SPEED);
            }
            return SurvivalClientState.fuel() / costPerMinute * 60.0D;
        }
        double rate = lastRate;
        if (rate <= 0.0D) {
            rate = LIMIT_RATE * CRUISE_FACTOR;
        }
        return fuelSeconds / rate;
    }

    
    public static double heatPercent() {
        if (serverDriven()) {
            return SurvivalClientState.heatPercent();
        }
        return 0.0D;
    }

    
    public static boolean heatCritical() {
        return serverDriven()
                && (SurvivalClientState.offline() || SurvivalClientState.heatPercent() >= 90.0D);
    }

    
    public static boolean heatWarn() {
        return serverDriven() && SurvivalClientState.heatPercent() >= 70.0D;
    }

    public static String heatText() {
        return String.format("%.0f%%", heatPercent());
    }

    public static String percentText() {
        double percent = percent();
        if (percent <= 0.0D) {
            return "0%";
        }
        if (percent < 1.0D) {
            
            return "<1%";
        }
        return String.format("%.0f%%", percent);
    }

    public static String timeText() {
        long minutes = (long) (remainingSeconds() / 60.0D);
        if (minutes >= 60L) {
            return String.format("%dh%02dm", minutes / 60L, minutes % 60L);
        }
        return minutes + "m";
    }

    public static String distanceText() {
        double km = distanceKm();
        if (km < 10.0D) {
            return String.format("%.1fkm", km);
        }
        return Math.round(km) + "km";
    }
}
