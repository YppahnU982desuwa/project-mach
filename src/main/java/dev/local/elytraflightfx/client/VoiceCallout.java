package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;









public final class VoiceCallout {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final long CRITICAL_GAP_MS = 4000L;
    
    private static final long OD_READY_GAP_MS = 5000L;

    private static boolean bingoFired;
    private static boolean lowFired;
    
    private static boolean refuelLatch = true;
    private static boolean lockWasActive;
    private static boolean overdriveWasStage3;
    private static boolean odReadyWasArmed;
    
    private static boolean heatWarnWasActive;
    private static boolean heatCritWasActive;
    private static int heatVoiceDelay = -1;
    private static long nextCriticalMs;
    private static long nextOdReadyMs;

    public VoiceCallout() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            bingoFired = false;
            lowFired = false;
            refuelLatch = true;
            lockWasActive = false;
            overdriveWasStage3 = false;
            odReadyWasArmed = false;
            heatWarnWasActive = false;
            heatCritWasActive = false;
            heatVoiceDelay = -1;
            return;
        }
        long now = System.currentTimeMillis();
        boolean flying = mc.player.isFallFlying();
        double percent = FuelGauge.percent();

        
        
        if (percent > 55.0D) {
            bingoFired = false;
        }
        if (percent > 15.0D) {
            lowFired = false;
        }
        if (flying && !bingoFired && percent <= 50.0D) {
            bingoFired = true;
            call(ElytraFlightFx.VOICE_BINGO_FUEL.get());
        }
        if (flying && !lowFired && percent <= 10.0D) {
            lowFired = true;
            call(ElytraFlightFx.VOICE_FUEL_LOW.get());
        }
        if (flying && percent <= 1.0D && percent > 0.0D && now >= nextCriticalMs) {
            nextCriticalMs = now + CRITICAL_GAP_MS;
            call(ElytraFlightFx.VOICE_FUEL_CRITICAL.get());
        }
        if (percent <= 99.5D) {
            refuelLatch = false;
        } else if (!refuelLatch) {
            refuelLatch = true;
            if (!flying) {
                call(ElytraFlightFx.VOICE_REFUEL_COMPLETE.get());
            }
        }

        
        
        int stage = DabrBoost.getStage();
        if (stage == DabrBoost.STAGE3 && !overdriveWasStage3) {
            call(ElytraFlightFx.VOICE_INITIATING_OVERDRIVE.get());
        }
        overdriveWasStage3 = stage == DabrBoost.STAGE3;
        
        
        
        boolean armed = flying && stage == DabrBoost.STAGE2
                && mc.player.getDeltaMovement().length() >= DabrBoost.overdriveArmSpeed()
                && DabrBoost.overdriveAvailable();
        if (armed && !odReadyWasArmed && now >= nextOdReadyMs) {
            nextOdReadyMs = now + OD_READY_GAP_MS;
            call(ElytraFlightFx.VOICE_OD_READY.get());
        }
        odReadyWasArmed = armed;

        boolean locked = SpeedLock.isLocked();
        if (locked && !lockWasActive) {
            call(ElytraFlightFx.VOICE_SPEED_LOCK.get());
        }
        lockWasActive = locked;

        
        
        
        boolean heatWarn = HeatAlarm.active();
        boolean heatCrit = HeatAlarm.critical();
        if (heatCrit && !heatCritWasActive) {
            heatVoiceDelay = -1;
            LOG.info("[projectmach] voice callout: overheat land ({} % of cap)",
                    Math.round(HeatAlarm.ratio() * 100.0D));
            call(ElytraFlightFx.VOICE_OVERHEAT_LAND.get());
        } else if (heatWarn && !heatWarnWasActive && !heatCrit) {
            
            heatVoiceDelay = 30;
        }
        if (heatVoiceDelay > 0) {
            heatVoiceDelay--;
            if (heatVoiceDelay == 0 && HeatAlarm.active() && !HeatAlarm.critical()) {
                LOG.info("[projectmach] voice callout: overheat warning ({} % of cap)",
                        Math.round(HeatAlarm.ratio() * 100.0D));
                call(ElytraFlightFx.VOICE_OVERHEAT_WARNING.get());
            }
        }
        heatWarnWasActive = heatWarn;
        heatCritWasActive = heatCrit;
    }

    
    private static final float VOICE_VOLUME_FALLBACK = 1.0F;

    private static float voiceVolume() {
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()) {
            return VOICE_VOLUME_FALLBACK;
        }
        return (float) (dev.local.elytraflightfx.FxConfig.VOICE_VOLUME.get().doubleValue()
                * dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue());
    }

    private static void call(SoundEvent sound) {
        if (sound == null) {
            return;
        }
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_VOICE_CALLOUTS.get()) {
            return;
        }
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_VOICE_CALLOUTS.get()) {
            return;
        }
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                float gain = voiceVolume();
                LOG.debug("[projectmach] voice callout gain={}", gain);
                EffectEditMode.playSound(mc.getSoundManager(), SimpleSoundInstance.forUI(sound, 1.0F, gain));
            }
        } catch (Throwable t) {
            LOG.warn("[projectmach] voice callout failed: {}", t.getMessage());
        }
    }

    
    public static void previewVoice() {
        call(ElytraFlightFx.VOICE_BINGO_FUEL.get());
    }

    

    
    public static void overdriveCancelled() {
        call(ElytraFlightFx.VOICE_OVERDRIVE_CANCELLED.get());
    }

    
    public static void warpJump() {
        call(ElytraFlightFx.VOICE_WARP_JUMP.get());
    }

    
    public static void boundaryReached() {
        call(ElytraFlightFx.VOICE_BOUNDARY_REACHED.get());
    }

    
    public static void autopilotEngaged() {
        call(ElytraFlightFx.VOICE_AUTOPILOT_ENGAGED.get());
    }

    
    public static void autopilotWarning() {
        call(ElytraFlightFx.VOICE_AUTOPILOT_WARNING.get());
    }

    
    public static void pullUp() {
        call(ElytraFlightFx.VOICE_PULL_UP.get());
    }
}
