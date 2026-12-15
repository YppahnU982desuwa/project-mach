package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;











public final class BorderDash {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    public static boolean enabled() {
        return FxConfig.SPEC.isLoaded() && FxConfig.BORDER_DASH.get();
    }

    
    private static final double BORDER_MARGIN = 2000.0D;

    
    private static final double ACCEL_MARGIN = 1.45D;

    
    private static final double BORDER_HIT_RANGE = 64.0D;

    private static boolean active;
    
    private static boolean armed;
    private static float lockedYaw;
    private static double lockedY;
    private static double startX;
    private static double startZ;
    private static double dirX;
    private static double dirZ;
    private static double runLength;
    private static double accelPerTick;

    public BorderDash() {
    }

    public static boolean isActive() {
        return active;
    }

    
    public static float lockedYaw() {
        return lockedYaw;
    }

    
    public static double lockedY() {
        return lockedY;
    }

    
    public static double remainingBlocks() {
        if (!active) {
            return 0.0D;
        }
        return Math.max(0.0D, runLength - travelledBlocks());
    }

    
    public static double progress01() {
        if (!active || runLength <= 1.0E-4D) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, travelledBlocks() / runLength));
    }

    
    public static double etaSeconds() {
        if (!active) {
            return -1.0D;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return -1.0D;
        }
        Vec3 motion = player.getDeltaMovement();
        double horizontalPerSecond = Math.sqrt(motion.x * motion.x + motion.z * motion.z) * 20.0D;
        if (horizontalPerSecond < 1.0D) {
            return -1.0D;
        }
        return remainingBlocks() / horizontalPerSecond;
    }

    private static double travelledBlocks() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return 0.0D;
        }
        return Math.hypot(player.getX() - startX, player.getZ() - startZ);
    }

    
    public static double accelOverride() {
        return active ? accelPerTick : -1.0D;
    }

    



    public static boolean isLocked() {
        return armed || active;
    }

    
    private static int leapStarts;

    
    public static int leapStarts() {
        return leapStarts;
    }

    




    public static void arm(LocalPlayer player) {
        armed = false;
        
        if (!enabled() || !SurvivalGate.jumpAllowed() || player == null || !player.isFallFlying()) {
            return;
        }
        float yaw = player.getYRot();
        double distance = distanceToBorder(player, yaw);
        if (!Double.isFinite(distance) || distance < BORDER_MARGIN * 2.0D) {
            LOG.info("[borderdash] charge is a normal overdrive: border only {} blocks away",
                    String.format("%.0f", distance));
            return;
        }
        lockedYaw = yaw;
        lockedY = player.getY();
        armed = true;
        LOG.info("[borderdash] armed during charge: yaw {} y {} border {} blocks away",
                String.format("%.1f", lockedYaw), String.format("%.1f", lockedY),
                String.format("%.0f", distance));
    }

    
    private static void disarm(String reason) {
        if (!armed) {
            return;
        }
        armed = false;
        LOG.info("[borderdash] charge lock released: {}", reason);
        MachProbe.event("borderdash", "disarm " + reason);
    }

    
    private static double distanceToBorder(LocalPlayer player, float yaw) {
        double yawRad = Math.toRadians(yaw);
        double dx = -Math.sin(yawRad);
        double dz = Math.cos(yawRad);
        WorldBorder border = player.level().getWorldBorder();
        double toX = dx > 1.0E-6D ? (border.getMaxX() - player.getX()) / dx
                : dx < -1.0E-6D ? (border.getMinX() - player.getX()) / dx : Double.MAX_VALUE;
        double toZ = dz > 1.0E-6D ? (border.getMaxZ() - player.getZ()) / dz
                : dz < -1.0E-6D ? (border.getMinZ() - player.getZ()) / dz : Double.MAX_VALUE;
        return Math.min(toX, toZ);
    }

    



    public static void begin(LocalPlayer player, int burnTicksLeft) {
        if (!enabled() || !SurvivalGate.jumpAllowed() || player == null || burnTicksLeft <= 0) {
            armed = false;
            return;
        }
        if (!armed) {
            
            lockedYaw = player.getYRot();
        }
        armed = false;
        lockedY = player.getY();
        startX = player.getX();
        startZ = player.getZ();

        double yawRad = Math.toRadians(lockedYaw);
        dirX = -Math.sin(yawRad);
        dirZ = Math.cos(yawRad);

        double distance = distanceToBorder(player, lockedYaw);
        if (!Double.isFinite(distance) || distance < BORDER_MARGIN * 2.0D) {
            LOG.info("[borderdash] not started: border is only {} blocks away", String.format("%.0f", distance));
            return;
        }
        runLength = distance - BORDER_MARGIN;

        double seconds = burnTicksLeft / 20.0D;
        double v0 = player.getDeltaMovement().length() * 20.0D;              
        
        
        double solveLength = runLength * ACCEL_MARGIN;
        double accelPerSecond = 2.0D * (solveLength - v0 * seconds) / (seconds * seconds);
        if (!(accelPerSecond > 0.0D)) {
            LOG.info("[borderdash] not started: the burn is already long enough");
            return;
        }
        accelPerTick = accelPerSecond / 400.0D;                              
        double finalSpeed = v0 + accelPerSecond * seconds;
        active = true;
        ++leapStarts;
        LOG.info("[borderdash] start: yaw {} y {} distance {} blocks in {} s (margin x{}) -> accel {} km/h per s,"
                        + " final {} blocks/tick",
                String.format("%.1f", lockedYaw), String.format("%.1f", lockedY),
                String.format("%.0f", runLength), String.format("%.1f", seconds),
                String.format("%.2f", ACCEL_MARGIN),
                String.format("%.0f", accelPerSecond * 3.6D), String.format("%.0f", finalSpeed / 20.0D));
        MachProbe.event("borderdash", "start distance=" + String.format("%.0f", runLength));
        VoiceCallout.warpJump();
    }

    




    private static void tickChargeLock() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isFallFlying() || DabrBoost.getStage() != DabrBoost.STAGE3
                || Stage3Sequence.getState() != Stage3Sequence.COUNTDOWN) {
            disarm("charge ended");
            return;
        }
        player.setYRot(lockedYaw);
        player.setXRot(0.0F);
        player.setYHeadRot(lockedYaw);
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, 0.0D, motion.z);
        if (Math.abs(player.getY() - lockedY) > 0.01D) {
            player.setPos(player.getX(), lockedY, player.getZ());
        }
    }

    




    private static void applyFirstCreativeDefault() {
        if (!FxConfig.SPEC.isLoaded() || FxConfig.WARP_CREATIVE_DEFAULTED.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc == null ? null : mc.player;
        if (player == null || mc.level == null || !player.isCreative()) {
            return;
        }
        FxConfig.setValue(FxConfig.WARP_CREATIVE_DEFAULTED, true);
        if (FxConfig.BORDER_DASH.get()) {
            FxConfig.setValue(FxConfig.BORDER_DASH, false);
            LOG.info("[borderdash] first creative session: WARP defaulted off");
            MachProbe.event("borderdash", "creative default off");
        }
        FxConfig.saveClient();
    }

    
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        applyFirstCreativeDefault();
        if (!active) {
            if (armed) {
                tickChargeLock();
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isFallFlying() || DabrBoost.getStage() != DabrBoost.STAGE3) {
            finish("stage ended", false);
            return;
        }
        double speed = player.getDeltaMovement().length();
        if (speed < 1.0E-3D) {
            return;
        }
        
        
        player.setYRot(lockedYaw);
        player.setXRot(0.0F);
        player.setYHeadRot(lockedYaw);
        player.setDeltaMovement(dirX * speed, 0.0D, dirZ * speed);
        if (Math.abs(player.getY() - lockedY) > 0.05D) {
            player.setPos(player.getX(), lockedY, player.getZ());
        }
        WorldBorder border = player.level().getWorldBorder();
        double x = player.getX();
        double z = player.getZ();
        boolean atBorder = x <= border.getMinX() + BORDER_HIT_RANGE || x >= border.getMaxX() - BORDER_HIT_RANGE
                || z <= border.getMinZ() + BORDER_HIT_RANGE || z >= border.getMaxZ() - BORDER_HIT_RANGE;
        if (atBorder) {
            
            
            double cx = Math.min(border.getMaxX() - 8.0D, Math.max(border.getMinX() + 8.0D, x));
            double cz = Math.min(border.getMaxZ() - 8.0D, Math.max(border.getMinZ() + 8.0D, z));
            player.setPos(cx, lockedY, cz);
            player.setDeltaMovement(Vec3.ZERO);
            ElytraPhysics.stopGlideBilateral(player);
            ElytraPhysics.requestHover();
            finish("border reached - hover", false);
            VoiceCallout.boundaryReached();
            return;
        }
        double travelled = Math.hypot(player.getX() - startX, player.getZ() - startZ);
        if (travelled >= runLength) {
            finish("reached " + String.format("%.0f", travelled) + " blocks", true);
        }
    }

    



    public static void finish(String reason, boolean clampSpeed) {
        if (!active) {
            armed = false;
            return;
        }
        active = false;
        armed = false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double travelled = player == null ? 0.0D
                : Math.hypot(player.getX() - startX, player.getZ() - startZ);
        if (clampSpeed && player != null) {
            double ceiling = DabrBoost.getStageCeiling(DabrBoost.STAGE2);
            double speed = player.getDeltaMovement().length();
            if (speed > ceiling && speed > 1.0E-3D) {
                player.setDeltaMovement(dirX * ceiling, 0.0D, dirZ * ceiling);
            }
        }
        LOG.info("[borderdash] stop: {} (travelled {} blocks)", reason, String.format("%.0f", travelled));
        MachProbe.event("borderdash", "stop " + reason + " travelled=" + String.format("%.0f", travelled));
    }
}
