package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

















public final class FlightFeel {

    private static final double ROLL_SIGN = 1.0D;
    private static final double PITCH_SIGN = 1.0D;
    private static final double YAW_SIGN = 1.0D;
    
    private static final double BANK_TURN_SIGN = 1.0D;

    private static final double MAX_PITCH_RATE = 2.4D;
    private static final double MAX_YAW_RATE = 2.2D;
    private static final double MAX_ROLL_RATE = 15.0D;
    private static final double RESPONSE = 0.32D;
    private static final double ROLL_GAIN = 1.35D;
    
    private static final double BANK_TURN_GAIN = 0.85D;
    private static final float MAX_PITCH = 85.0F;

    private static double pendingPitch;
    private static double pendingYaw;
    private static double appliedPitchRate;
    private static double appliedYawRate;
    private static float roll;
    private static float rollTarget;
    private static float prevRoll;

    
    public static volatile double probeLastYawStep;
    public static volatile double probeLastPitchStep;
    public static volatile double probeLastRollStep;
    public static volatile double probeYawRate;
    public static volatile double probePitchRate;

    public FlightFeel() {
    }

    private static boolean maneuverMode() {
        return !FxConfig.SPEC.isLoaded()
                || FxConfig.FLIGHT_CONTROL_MODE.get() == FxConfig.FlightControlMode.REALISTIC;
    }

    public static boolean isManeuverMode() {
        return maneuverMode();
    }

    public static String modeName() {
        return maneuverMode() ? "\u62DF\u771F" : "\u6307\u5411";
    }

    
    public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || entity != player) {
            return false;
        }
        
        
        if (maneuverMode() || !feelEnabled(player)) {
            pendingPitch = 0.0D;
            pendingYaw = 0.0D;
            return false;
        }
        pendingYaw += yawDelta * 0.15D * aimSensitivity();
        pendingPitch += pitchDelta * 0.15D * aimSensitivity();
        return true;
    }

    private static boolean feelEnabled(LocalPlayer player) {
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_FLIGHT_FEEL.get()) {
            return false;
        }
        if (!ElytraPhysics.wearingUnit(player)) {
            return false;
        }
        
        
        
        return player.isFallFlying();
    }

    
    public static boolean isManeuverFlying(Entity entity) {
        return maneuverMode() && entity instanceof LocalPlayer player && feelEnabled(player);
    }

    public static boolean isAimMode() {
        return !maneuverMode();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            reset();
            return;
        }
        prevRoll = roll;
        if (!feelEnabled(player)) {
            pendingPitch = 0.0D;
            pendingYaw = 0.0D;
            appliedPitchRate *= 0.6D;
            appliedYawRate *= 0.6D;
            rollTarget *= 0.85F;
            roll *= 0.85F;
            probeLastYawStep = 0.0D;
            probeLastPitchStep = 0.0D;
            probeLastRollStep = 0.0D;
            return;
        }
        if (!maneuverMode()) {
            
            
            tickAimIdle();
        }
        probeYawRate = appliedYawRate;
        probePitchRate = appliedPitchRate;
    }

    








    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        if (pendingYaw == 0.0D && pendingPitch == 0.0D) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || maneuverMode() || !feelEnabled(player)) {
            pendingYaw = 0.0D;
            pendingPitch = 0.0D;
            return;
        }
        applyAimStep(player);
    }

    private static void applyAimStep(LocalPlayer player) {
        float yawStep = (float) pendingYaw;
        float pitchStep = (float) pendingPitch;
        pendingYaw = 0.0D;
        pendingPitch = 0.0D;
        float newPitch = (float) Math.max(-MAX_PITCH, Math.min(MAX_PITCH, player.getXRot() + pitchStep));
        pitchStep = newPitch - player.getXRot();
        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(newPitch);
        player.yRotO += yawStep;
        player.xRotO += pitchStep;
        player.yHeadRot += yawStep;
        player.yHeadRotO += yawStep;
        probeLastYawStep = yawStep;
        probeLastPitchStep = pitchStep;
        probeLastRollStep = 0.0D;
        appliedYawRate = 0.0D;
        appliedPitchRate = 0.0D;
    }

    
    private static void tickAimIdle() {
        rollTarget *= 0.7F;
        roll *= 0.7F;
    }

    
    private static double aimSensitivity() {
        if (!FxConfig.SPEC.isLoaded()) {
            return 1.0D;
        }
        return FxConfig.AIM_TURN_SENSITIVITY.get();
    }

    
    private static void tickManeuver(LocalPlayer player) {
        
        float rollStep = (float) (pendingYaw * ROLL_GAIN * ROLL_SIGN);
        pendingYaw = 0.0D;
        if (rollStep > MAX_ROLL_RATE) {
            rollStep = (float) MAX_ROLL_RATE;
        } else if (rollStep < -MAX_ROLL_RATE) {
            rollStep = (float) -MAX_ROLL_RATE;
        }
        roll += rollStep;
        rollTarget = roll;
        probeLastRollStep = rollStep;

        
        double wantedPitchRate = Math.max(-MAX_PITCH_RATE, Math.min(MAX_PITCH_RATE, pendingPitch * RESPONSE * 2.0D));
        appliedPitchRate += (wantedPitchRate - appliedPitchRate) * RESPONSE;
        double pitchStep = Math.max(-Math.abs(pendingPitch), Math.min(Math.abs(pendingPitch), appliedPitchRate));
        pendingPitch -= pitchStep;
        if (Math.abs(pendingPitch) < 1.0E-4D) {
            pendingPitch = 0.0D;
        }

        
        double yawInput = 0.0D;
        if (player.input.leftImpulse > 0.0F) {
            yawInput += 1.0D;
        }
        if (player.input.leftImpulse < 0.0F) {
            yawInput -= 1.0D;
        }
        double wantedYawRate = yawInput * MAX_YAW_RATE;
        appliedYawRate += (wantedYawRate - appliedYawRate) * RESPONSE;
        double bankTurn = BANK_TURN_SIGN * BANK_TURN_GAIN * Math.sin(Math.toRadians(roll))
                * (pitchStep / MAX_PITCH_RATE);
        double yawStep = appliedYawRate + bankTurn;

        
        float newPitch = (float) (player.getXRot() + PITCH_SIGN * pitchStep);
        newPitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, newPitch));
        player.setXRot(newPitch);
        player.setYRot((float) (player.getYRot() + YAW_SIGN * yawStep));
        probeLastYawStep = yawStep;
        probeLastPitchStep = pitchStep;
    }

    public static float getCameraRoll() {
        return roll;
    }

    public static float getCameraRoll(float partialTicks) {
        if (!CameraController.cameraOverridesEnabled()) {
            return 0.0F;
        }
        return prevRoll + (roll - prevRoll) * Math.max(0.0F, Math.min(1.0F, partialTicks));
    }

    public static boolean isRolling() {
        
        return CameraController.cameraOverridesEnabled() && Math.abs(roll) > 0.01F;
    }

    public static double probeRoll() {
        return roll;
    }

    public static double probeRollTarget() {
        return rollTarget;
    }

    public static int probeMode() {
        return maneuverMode() ? 2 : 0;
    }

    private static void reset() {
        pendingPitch = 0.0D;
        pendingYaw = 0.0D;
        appliedPitchRate = 0.0D;
        appliedYawRate = 0.0D;
        roll = 0.0F;
        rollTarget = 0.0F;
        prevRoll = 0.0F;
        probeLastYawStep = 0.0D;
        probeLastPitchStep = 0.0D;
        probeLastRollStep = 0.0D;
    }
}
