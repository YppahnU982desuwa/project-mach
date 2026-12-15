package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
















public final class HeatAlarm {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    public static final double ON_RATIO = 0.70D;
    
    public static final double OFF_RATIO = 0.66D;
    
    public static final double WARM_RATIO = 0.70D;
    
    public static final double WARM_OFF_RATIO = 0.66D;
    
    public static final double CRITICAL_RATIO = 0.90D;
    
    public static final double CRITICAL_OFF_RATIO = 0.87D;
    
    private static final int REPEAT_TICKS = 20;
    
    private static final float BEEP_VOLUME = 0.5F;

    private static boolean active;
    
    private static boolean warm;
    
    private static boolean critical;
    private static int repeatTicks;
    private static SoundInstance beep;

    
    public HeatAlarm() {
    }

    
    public static boolean active() {
        return active;
    }

    
    public static boolean warm() {
        return warm;
    }

    
    public static boolean critical() {
        return critical;
    }

    
    public static double ratio() {
        return SurvivalClientState.heatPercent() / 100.0D;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            clear();
            return;
        }
        boolean live = SurvivalClientState.survivalActive() && SurvivalClientState.hasCore()
                && !SurvivalClientState.offline() && !SurvivalClientState.creative() && !mc.player.isSpectator()
                && !mc.player.isCreative();
        double ratio = live ? ratio() : 0.0D;

        if (!active && ratio >= ON_RATIO) {
            active = true;
            warm = false;
            critical = false;
            repeatTicks = 0;
            
            
            playBeep();
            LOG.info("[projectmach] core overheat alarm: {} % of cap ({} / {})",
                    Math.round(ratio * 100.0D), String.format("%.1f", SurvivalClientState.heat()),
                    String.format("%.1f", SurvivalClientState.cap()));
        } else if (active && (!live || ratio <= OFF_RATIO)) {
            active = false;
            warm = false;
            critical = false;
            repeatTicks = 0;
            stopBeep();
            LOG.info("[projectmach] core overheat alarm cleared at {} % of cap",
                    Math.round(ratio * 100.0D));
        }

        if (!active) {
            return;
        }
        
        
        if (!warm && ratio >= WARM_RATIO) {
            warm = true;
            LOG.info("[projectmach] core heat warning: {} % of cap", Math.round(ratio * 100.0D));
        } else if (warm && ratio <= WARM_OFF_RATIO) {
            warm = false;
        }
        if (!critical && ratio >= CRITICAL_RATIO) {
            critical = true;
            
            
            
            playBeep();
            repeatTicks = REPEAT_TICKS;
            LOG.info("[projectmach] core heat critical: {} % of cap, OFFLINE at 100 %",
                    Math.round(ratio * 100.0D));
        } else if (critical && ratio <= CRITICAL_OFF_RATIO) {
            critical = false;
            repeatTicks = 0;
        }
        if (!critical) {
            return;
        }
        
        
        boolean airborne = mc.player.isFallFlying() || ElytraPhysics.isHovering(mc.player);
        if (airborne) {
            if (repeatTicks <= 0) {
                playBeep();
                repeatTicks = REPEAT_TICKS;
            } else {
                repeatTicks--;
            }
        } else {
            repeatTicks = 0;
        }
    }

    private static void clear() {
        active = false;
        warm = false;
        critical = false;
        repeatTicks = 0;
        stopBeep();
    }

    
    private static float alarmGain() {
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()) {
            return 1.0F;
        }
        return (float) (dev.local.elytraflightfx.FxConfig.ALARM_VOLUME.get().doubleValue()
                * dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue());
    }

    
    public static void previewAlarm() {
        playBeep();
    }

    
    private static void playBeep() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        Vec3 position = mc.player == null ? Vec3.ZERO : mc.player.position();
        ResourceLocation location = ElytraFlightFx.OVERHEAT_ALARM.get().getLocation();
        beep = new SimpleSoundInstance(
                location,
                SoundSource.PLAYERS,
                BEEP_VOLUME * alarmGain(), 1.0F,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                position.x, position.y, position.z,
                true);
        EffectEditMode.playSound(mc.getSoundManager(), beep);
    }

    private static void stopBeep() {
        Minecraft mc = Minecraft.getInstance();
        if (beep != null) {
            mc.getSoundManager().stop(beep);
            beep = null;
        }
    }
}
