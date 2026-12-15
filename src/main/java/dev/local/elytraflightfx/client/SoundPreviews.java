package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;










public final class SoundPreviews {

    
    private static final int LOOP_PREVIEW_TICKS = 34;
    
    private static final int STAGED_TICKS = 18;

    private static WindLoopSound loop;
    private static int loopTicks;
    private static Runnable staged;
    private static int stagedLeft;

    public SoundPreviews() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (loop != null) {
            loopTicks--;
            if (loopTicks <= 0) {
                loop.fadeOutQuick();
                loop = null;
            }
        }
        if (staged != null) {
            stagedLeft--;
            if (stagedLeft <= 0) {
                Runnable action = staged;
                staged = null;
                action.run();
            }
        }
    }

    

    
    public static void master() {
        oneShot(ElytraFlightFx.CRUISE_ENTER.get(), 0.85F * masterGain());
    }

    
    public static void remoteMaster() {
        oneShot(ElytraFlightFx.FLIGHT_SUPER_NEAR.get(),
                0.80F * masterGain() * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    public static void windPush() {
        wind(ElytraFlightFx.WIND_STAGE1.get(), 0.55F * masterGain() * gain(FxConfig.WIND_PUSH_VOLUME, 1.0D));
    }

    public static void windMax() {
        wind(ElytraFlightFx.WIND_STAGE2.get(), 0.55F * masterGain() * gain(FxConfig.WIND_MAX_VOLUME_MULT, 1.0D));
    }

    public static void windOverdrive() {
        wind(ElytraFlightFx.WIND_STAGE3.get(), 0.55F * masterGain() * gain(FxConfig.WIND_OD_VOLUME_MULT, 1.0D));
    }

    
    public static void remoteBoomPass() {
        oneShot(ElytraFlightFx.BOOM_PASS_NEAR.get(), 0.90F * masterGain() * gain(FxConfig.REMOTE_BOOM_VOLUME, 1.0D) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    
    public static void remoteOdPass() {
        oneShot(ElytraFlightFx.FLIGHT_OD_NEAR.get(), 0.90F * masterGain() * gain(FxConfig.REMOTE_OD_VOLUME, 1.0D) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    
    public static void remoteAir() {
        oneShot(ElytraFlightFx.FLIGHT_AIR_NEAR.get(), 0.80F * masterGain() * gain(FxConfig.REMOTE_AIR_VOLUME, 1.0D) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    
    public static void remoteSuper() {
        oneShot(ElytraFlightFx.FLIGHT_SUPER_NEAR.get(), 0.80F * masterGain()
                * gain(FxConfig.REMOTE_SUPER_VOLUME, 1.0D) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    
    public static void flightLoop() {
        oneShot(ElytraFlightFx.FLIGHT_SUPER_NEAR.get(), 0.80F * masterGain()
                * gain(FxConfig.REMOTE_FLIGHT_VOLUME, 1.0D) * gain(FxConfig.REMOTE_MASTER_VOLUME, 1.0D));
    }

    public static void boostBoom() {
        oneShot(ElytraFlightFx.BOOM_STAGE2.get(),
                0.45F * masterGain() * gain(FxConfig.BOOST_BOOM_VOLUME, 1.0D));
    }

    public static void crossingBoom() {
        oneShot(ElytraFlightFx.BOOM_CROSSING.get(),
                0.45F * masterGain() * gain(FxConfig.CROSSING_BOOM_VOLUME, 1.0D));
    }

    
    public static void cruiseEdge() {
        oneShot(ElytraFlightFx.CRUISE_ENTER.get(),
                0.85F * masterGain() * gain(FxConfig.CRUISE_EDGE_VOLUME, 1.0D));
        staged = () -> oneShot(ElytraFlightFx.CRUISE_EXIT.get(),
                0.85F * masterGain() * gain(FxConfig.CRUISE_EDGE_VOLUME, 1.0D));
        stagedLeft = STAGED_TICKS;
    }

    public static void overdriveBoom() {
        oneShot(ElytraFlightFx.BOOM_STAGE3.get(),
                0.45F * masterGain() * gain(FxConfig.OD_IGNITION_VOLUME, 1.0D));
    }

    
    public static void engine() {
        wind(ElytraFlightFx.THRUSTER_ENGINE_CRUISE.get(),
                0.60F * masterGain() * gain(FxConfig.ENGINE_VOLUME, 1.0D));
    }

    
    public static void jetpackBuild() {
        oneShot(ElytraFlightFx.THRUSTER_DEPLOY.get(),
                0.90F * masterGain() * gain(FxConfig.JETPACK_BUILD_VOLUME, 1.0D));
    }

    public static void cooldown() {
        if (!muted()) {
            ClientFxHandler.playCooldownReady();
        }
    }

    public static void panel() {
        if (!muted()) {
            PanelSounds.click();
        }
    }

    

    private static void oneShot(SoundEvent sound, float volume) {
        if (sound == null || muted()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) {
            return;
        }
        mc.getSoundManager().play(new SimpleSoundInstance(
                sound.getLocation(),
                SoundSource.MASTER,
                Math.max(0.02F, Math.min(1.0F, volume)), 1.0F,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D,
                true));
    }

    private static void wind(SoundEvent sound, float volume) {
        if (sound == null || muted()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) {
            return;
        }
        if (loop != null) {
            loop.fadeOutQuick();
        }
        WindLoopSound preview = new WindLoopSound(sound);
        preview.setTarget(Math.max(0.02F, Math.min(1.0F, volume)), 1.0F);
        mc.getSoundManager().play(preview);
        loop = preview;
        loopTicks = LOOP_PREVIEW_TICKS;
    }

    private static float masterGain() {
        return gain(FxConfig.MASTER_VOLUME, 1.0D);
    }

    private static float gain(ForgeConfigSpec.DoubleValue value, double fallback) {
        if (!FxConfig.SPEC.isLoaded()) {
            return (float) fallback;
        }
        return (float) value.get().doubleValue();
    }

    private static boolean muted() {
        return FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get();
    }
}
