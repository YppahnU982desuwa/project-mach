package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;




















public final class ThrusterEngineAudio {

    




    private static final float BED_VOLUME = 1.00F;
    
    private static final float BED_FLOOR = 0.35F;
    
    private static final float BED_TRACK = 0.25F;
    
    private static final float BED_FADE_IN = 0.45F;

    private static final float SMOOTH_VOLUME = 0.42F;
    private static final float BOOST_VOLUME = 0.50F;
    
    private static final float SMOOTH_DOWN_START = 0.08F;
    private static final float SMOOTH_DOWN_RAMP = 0.40F;
    
    private static final float SMOOTH_COOLDOWN = 0.50F;

    private static final float SHUTDOWN_BED_FADE = 0.30F;
    private static final float SHUTDOWN_SMOOTH_FADE = 0.12F;
    
    private static final float DECLICK_SECONDS = 0.008F;
    
    private static final float MOVE_EPSILON = 0.004F;

    
    private static float smoothSeconds = 2.60F;
    private static boolean timingLoaded;

    private static EngineClip bed;
    private static EngineClip smooth;
    
    private static volatile boolean deployedNow;

    
    public static boolean isDeployedAudio() {
        return deployedNow;
    }
    private static float smoothLeft = -1.0F;
    private static boolean smoothIsUp = true;
    private static float smoothCooldown;
    private static float lastPower = -1.0F;
    private static boolean wasRising;
    private static boolean wasBraking;
    private static boolean wasFalling;
    private static boolean running;

    
    public static void tick(boolean deployed, double power, boolean rising, boolean braking) {
        boolean soundOn = dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get();
        
        
        
        deployedNow = deployed && soundOn;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            resetAll();
            return;
        }
        if (!soundOn) {
            
            shutdown();
            return;
        }
        loadTiming();
        float dt = 0.05F;
        smoothCooldown = Math.max(0.0F, smoothCooldown - dt);
        if (smoothLeft > 0.0F) {
            smoothLeft -= dt;
            if (smoothLeft <= 0.0F) {
                smooth = null;
            }
        }
        if (!deployed) {
            shutdown();
            return;
        }

        float level = (float) Math.max(0.0D, Math.min(1.0D, power));
        float bedTarget = BED_VOLUME * (BED_FLOOR + (1.0F - BED_FLOOR) * level) * engineGain();

        if (bed == null) {
            
            bed = play(mc, cruiseEvent(), true, 0.06F);
            bed.setTarget(bedTarget, BED_FADE_IN);
            spawnSmooth(mc, true, SMOOTH_VOLUME * engineGain(), true);
            running = true;
        } else {
            bed.setTarget(bedTarget, BED_TRACK);
        }

        boolean falling = level < lastPower - MOVE_EPSILON && lastPower >= 0.0F;
        if (rising && !wasRising) {
            spawnSmooth(mc, true, SMOOTH_VOLUME * engineGain(), false);
        }
        if ((falling && !wasFalling) || (braking && !wasBraking)) {
            spawnSmooth(mc, false, SMOOTH_VOLUME * engineGain(), false);
        }

        lastPower = level;
        wasRising = rising;
        wasFalling = falling;
        wasBraking = braking;
    }

    
    public static void boostBurst() {
        if (!running || !dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                || !dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        spawnSmooth(mc, true, BOOST_VOLUME * engineGain(), true);
    }

    
    private static float engineGain() {
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()) {
            return 1.0F;
        }
        if (!dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return 0.0F;
        }
        return (float) (dev.local.elytraflightfx.FxConfig.ENGINE_VOLUME.get().doubleValue()
                * dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue());
    }

    private static void spawnSmooth(Minecraft mc, boolean up, float volume, boolean force) {
        if (!force && smoothCooldown > 0.0F && smoothIsUp == up) {
            return;
        }
        if (smooth != null) {
            smooth.setTarget(0.0F, 0.03F);
            smooth = null;
        }
        if (up) {
            
            smooth = play(mc, smoothUpEvent(), false, volume);
        } else {
            
            
            smooth = play(mc, smoothDownEvent(), false, SMOOTH_DOWN_START);
            smooth.setTarget(volume, SMOOTH_DOWN_RAMP);
        }
        smoothIsUp = up;
        smoothLeft = smoothSeconds;
        smoothCooldown = SMOOTH_COOLDOWN;
    }

    private static void shutdown() {
        if (!running && bed == null) {
            return;
        }
        if (bed != null) {
            bed.setTarget(0.0F, SHUTDOWN_BED_FADE);
            bed = null;
        }
        if (smooth != null) {
            smooth.setTarget(0.0F, SHUTDOWN_SMOOTH_FADE);
            smooth = null;
        }
        running = false;
        smoothLeft = -1.0F;
        lastPower = -1.0F;
        wasRising = false;
        wasFalling = false;
        wasBraking = false;
    }

    private static void resetAll() {
        if (bed != null) {
            bed.stopNow();
            bed = null;
        }
        if (smooth != null) {
            smooth.stopNow();
            smooth = null;
        }
        running = false;
        smoothLeft = -1.0F;
        lastPower = -1.0F;
        wasRising = false;
        wasFalling = false;
        wasBraking = false;
        smoothCooldown = 0.0F;
    }

    private static EngineClip play(Minecraft mc, net.minecraft.sounds.SoundEvent event, boolean looping,
                                   float volume) {
        EngineClip clip = new EngineClip(event, looping, volume, DECLICK_SECONDS);
        EffectEditMode.playSound(mc.getSoundManager(), clip);
        return clip;
    }

    private static net.minecraft.sounds.SoundEvent cruiseEvent() {
        return dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_ENGINE_CRUISE.get();
    }

    private static net.minecraft.sounds.SoundEvent smoothUpEvent() {
        return dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_ENGINE_SMOOTH_UP.get();
    }

    private static net.minecraft.sounds.SoundEvent smoothDownEvent() {
        return dev.local.elytraflightfx.ElytraFlightFx.THRUSTER_ENGINE_SMOOTH_DOWN.get();
    }

    private static void loadTiming() {
        if (timingLoaded) {
            return;
        }
        timingLoaded = true;
        try (InputStream in = ThrusterEngineAudio.class.getResourceAsStream(
                "/assets/projectmach/sounds/thruster_engine_timing.txt")) {
            if (in == null) {
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq).trim().toLowerCase();
                float value;
                try {
                    value = Float.parseFloat(line.substring(eq + 1).trim());
                } catch (NumberFormatException e) {
                    continue;
                }
                if (value > 0.0F && "smooth".equals(key)) {
                    smoothSeconds = value;
                }
            }
        } catch (Throwable ignored) {
            
        }
    }

    private ThrusterEngineAudio() {
    }
}
