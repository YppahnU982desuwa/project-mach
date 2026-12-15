package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;














public final class Autopilot {


    
    private static final double ALT_KP = 0.14D;
    
    private static final double ALT_KD = 0.50D;
    
    private static final double ALT_MAX_RATE = 1.4D;

    private static boolean active;
    private static double targetY;
    private static float targetYaw;
    
    private static boolean bothStrafeDown;
    private static boolean leftWasDown;
    private static boolean rightWasDown;
    
    private static long gestureBlockUntil;
    
    private static long lastPilotInputMs;
    
    private static boolean pilotWarning;
    
    private static final long DRAG_RELEASE_MS = 350L;
    
    private static final long WARNING_VOICE_COOLDOWN_MS = 3000L;
    
    private static long lastWarningVoiceMs;

    private Autopilot() {
    }

    public static boolean isActive() {
        return active;
    }

    
    public static boolean pilotInputWarning() {
        return pilotWarning;
    }

    
    public static double targetAltitude() {
        return targetY;
    }

    
    public static float targetYaw() {
        return targetYaw;
    }

    
    public static void toggle(LocalPlayer player) {
        if (player == null || !player.isFallFlying()) {
            return;
        }
        if (active) {
            disengage("pilot");
            return;
        }
        active = true;
        targetY = player.getY();
        targetYaw = player.getYRot();
        pilotWarning = false;
        lastPilotInputMs = 0L;
        
        lastWarningVoiceMs = System.currentTimeMillis();
        VoiceCallout.autopilotEngaged();
        MachProbe.event("autopilot", String.format("on alt=%.1f hdg=%.0f", targetY, targetYaw));
    }

    public static void disengage(String reason) {
        if (!active) {
            return;
        }
        active = false;
        pilotWarning = false;
        MachProbe.event("autopilot", "off " + reason);
    }

    




    public static void notePilotInput(boolean moving) {
        if (!active) {
            return;
        }
        long now = System.currentTimeMillis();
        if (moving) {
            lastPilotInputMs = now;
            if (!pilotWarning) {
                pilotWarning = true;
                if (now - lastWarningVoiceMs >= WARNING_VOICE_COOLDOWN_MS) {
                    lastWarningVoiceMs = now;
                    VoiceCallout.autopilotWarning();
                }
                MachProbe.event("autopilot", "pilot override attempt");
            }
        } else if (now - lastPilotInputMs > DRAG_RELEASE_MS) {
            pilotWarning = false;
        }
    }

    




    public static void tickGesture(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.options == null) {
            return;
        }
        boolean usable = mc.screen == null && !BorderDash.isLocked()
                && ElytraPhysics.wearingUnit(player) && player.isFallFlying();
        
        
        
        if (MachBinds.pressed(MachBinds.AUTOPILOT) && usable) {
            toggle(player);
            MachProbe.event("gesture", "A/P key");
        }
    }

    
    public static void tick(LocalPlayer player) {
        if (!active) {
            return;
        }
        if (pilotWarning && System.currentTimeMillis() - lastPilotInputMs > DRAG_RELEASE_MS) {
            pilotWarning = false;
        }
        if (player == null || !player.isFallFlying() || !ElytraPhysics.wearingUnit(player)
                || player.onGround() || player.isInWater() || player.isInLava()
                || player.getAbilities().flying || BorderDash.isLocked()) {
            disengage("state");
        }
    }

    



    public static Vec3 apply(LocalPlayer player, Vec3 velocity) {
        if (!active || player == null || BorderDash.isLocked()) {
            return velocity;
        }
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        double yawRad = Math.toRadians(targetYaw);
        double dirX = -Math.sin(yawRad);
        double dirZ = Math.cos(yawRad);
        double error = targetY - player.getY();
        double vertical = Math.max(-ALT_MAX_RATE, Math.min(ALT_MAX_RATE,
                ALT_KP * error - ALT_KD * velocity.y));
        return new Vec3(dirX * horizontal, vertical, dirZ * horizontal);
    }
}
