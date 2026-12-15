package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
















public final class Stage3Sequence {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    public static final int OFF = 0;
    public static final int COUNTDOWN = 1;
    public static final int BURNING = 2;

    
    public static final int COUNTDOWN_TICKS = 60;
    



    public static final int BOOM_TICKS = 20;
    
    public static final int WIND_TICKS = 445;
    



    public static final int STAGE2_LAYER_TICKS = 40;

    private static int state = OFF;
    private static int ticks;
    private static SoundInstance countdownSound;
    private static SoundInstance crackleSound;
    private static SoundInstance chargeSound;
    private static SoundInstance windSound;
    private static boolean windStarted;
    private static WindLoopSound stage2Wind;
    private static boolean stage2WindStarted;

    private Stage3Sequence() {
    }

    public static int getState() {
        return state;
    }

    
    public static boolean isBurning() {
        return state == BURNING;
    }

    
    public static int burnTicks() {
        return state == BURNING ? ticks : -1;
    }

    public static void begin() {
        stopSounds();
        state = COUNTDOWN;
        ticks = 0;
        windStarted = false;
        
        
        crackleSound = play(ElytraFlightFx.COUNTDOWN_CRACKLE.get(), 1.7F, 1.0F, 0.0D);
        
        chargeSound = play(ElytraFlightFx.COUNTDOWN_CHARGE.get(), 1.2F, 1.0F, 0.0D);
        LOG.info("[projectmach] stage 3 countdown started ({} ticks)", COUNTDOWN_TICKS);
    }

    
    public static int countdownSecondsLeft() {
        if (state != COUNTDOWN) {
            return 0;
        }
        int left = COUNTDOWN_TICKS - ticks;
        return Math.max(1, (int) Math.ceil(left / 20.0D));
    }

    






    public static final int MODEL_WIRE_START_TICKS = 50;
    public static final int MODEL_WIRE_END_TICKS = 60;

    


    public static float modelWireProgress(float partialTick) {
        if (state != COUNTDOWN) {
            return -1.0F;
        }
        float elapsed = ticks + partialTick;
        if (elapsed < MODEL_WIRE_START_TICKS || elapsed >= MODEL_WIRE_END_TICKS) {
            return -1.0F;
        }
        return (elapsed - MODEL_WIRE_START_TICKS)
                / (float) (MODEL_WIRE_END_TICKS - MODEL_WIRE_START_TICKS);
    }

    
    public static boolean modelHidden(float partialTick) {
        if (state == BURNING) {
            return true;
        }
        return state == COUNTDOWN && ticks + partialTick >= MODEL_WIRE_END_TICKS;
    }

    




    public static float modelWireKeep(float partialTick) {
        if (state == BURNING) {
            return 0.0F;
        }
        if (state != COUNTDOWN) {
            return 1.0F;
        }
        float elapsed = ticks + partialTick;
        if (elapsed < MODEL_WIRE_START_TICKS) {
            return 1.0F;
        }
        if (elapsed >= MODEL_WIRE_END_TICKS) {
            return 0.0F;
        }
        return 1.0F - (elapsed - MODEL_WIRE_START_TICKS)
                / (float) (MODEL_WIRE_END_TICKS - MODEL_WIRE_START_TICKS);
    }

    
    public static int countdownTicksLeft() {
        return state == COUNTDOWN ? Math.max(0, COUNTDOWN_TICKS - ticks) : 0;
    }

    public static int totalCountdownTicks() {
        return COUNTDOWN_TICKS;
    }

    
    public static void tick() {
        if (state == OFF) {
            return;
        }
        ticks++;
        if (state == COUNTDOWN && ticks >= COUNTDOWN_TICKS) {
            state = BURNING;
            ticks = 0;
            ignite();
        } else if (state == BURNING && !windStarted && ticks >= BOOM_TICKS) {
            startWind();
        }
    }

    





    public static void maybeLayerStage2Wind(int stage3TicksLeft) {
        if (state != BURNING || stage2WindStarted || stage3TicksLeft > STAGE2_LAYER_TICKS) {
            return;
        }
        startStage2WindOverTail();
    }

    private static void ignite() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            stop();
            return;
        }

        double volume = cfgDouble(FxConfig.STAGE3_BOOM_VOLUME, 12.0D)
                * cfgDouble(FxConfig.OD_IGNITION_VOLUME, 1.0D);
        play(ElytraFlightFx.BOOM_STAGE3.get(), (float) volume, 1.0F, 0.0D);

        
        DabrBoost.kickStage3();
        ClientFxHandler.onStage3Ignition();
        LOG.info("[projectmach] stage 3 ignited - boom first, wind follows in {} ticks", BOOM_TICKS);
    }

    private static void startWind() {
        
        double volume = cfgDouble(FxConfig.STAGE3_WIND_VOLUME, 1.6D);
        windSound = play(ElytraFlightFx.WIND_STAGE3.get(), (float) volume, 1.0F, 0.0D);
        windStarted = true;
        LOG.info("[projectmach] stage 3 wind started (volume {})", volume);
    }

    



    public static WindLoopSound revertToStage2() {
        state = OFF;
        ticks = 0;
        windStarted = false;
        if (countdownSound != null) {
            Minecraft.getInstance().getSoundManager().stop(countdownSound);
            countdownSound = null;
        }
        if (crackleSound != null) {
            Minecraft.getInstance().getSoundManager().stop(crackleSound);
            crackleSound = null;
        }
        if (chargeSound != null) {
            Minecraft.getInstance().getSoundManager().stop(chargeSound);
            chargeSound = null;
        }
        
        windSound = null;
        WindLoopSound carried = stage2Wind;
        stage2Wind = null;
        stage2WindStarted = false;
        return carried;
    }

    



    private static void startStage2WindOverTail() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            stage2WindStarted = true;
            return;
        }
        stage2Wind = new WindLoopSound(ElytraFlightFx.WIND_STAGE2.get());
        EffectEditMode.playSound(mc.getSoundManager(), stage2Wind);
        
        float tailGain = (float) (cfgDouble(FxConfig.MASTER_VOLUME, 1.0D)
                * cfgDouble(FxConfig.WIND_MAX_VOLUME_MULT, 1.0D));
        stage2Wind.setTarget(0.85F * tailGain, 1.0F);
        stage2WindStarted = true;
        LOG.info("[projectmach] stage 2 wind layered over the stage 3 tail");
    }

    
    public static void stop() {
        state = OFF;
        ticks = 0;
        windStarted = false;
        stage2WindStarted = false;
        if (stage2Wind != null) {
            stage2Wind.fadeOut();
            stage2Wind = null;
        }
        stopSounds();
    }

    private static void stopSounds() {
        Minecraft mc = Minecraft.getInstance();
        if (countdownSound != null) {
            mc.getSoundManager().stop(countdownSound);
            countdownSound = null;
        }
        if (crackleSound != null) {
            mc.getSoundManager().stop(crackleSound);
            crackleSound = null;
        }
        if (chargeSound != null) {
            mc.getSoundManager().stop(chargeSound);
            chargeSound = null;
        }
        if (windSound != null) {
            mc.getSoundManager().stop(windSound);
            windSound = null;
        }
    }

    



    private static SoundInstance play(SoundEvent event, float volume, float pitch, double offset) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            return null;
        }
        Vec3 position = mc.player == null ? Vec3.ZERO : mc.player.position();
        ResourceLocation location = event.getLocation();
        
        float gain = volume;
        if (FxConfig.SPEC.isLoaded()) {
            gain *= (float) FxConfig.MASTER_VOLUME.get().doubleValue();
        }
        SoundInstance instance = new SimpleSoundInstance(
                location,
                SoundSource.PLAYERS,
                gain, pitch,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                position.x + offset, position.y, position.z + offset,
                true);
        mc.getSoundManager().play(instance);
        return instance;
    }

    private static double cfgDouble(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, double fallback) {
        return value == null || !FxConfig.SPEC.isLoaded() ? fallback : value.get();
    }
}
