package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;












public final class CruiseEdgeAudio {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final int STABLE_TICKS = 3;
    
    private static final long RATE_MS = 1500L;
    private static final int NONE = Integer.MIN_VALUE;

    private static int committedTarget = NONE;
    private static int pendingTarget = NONE;
    private static int pendingTicks;
    private static long lastEnterMillis;
    private static long lastExitMillis;

    public CruiseEdgeAudio() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) {
            committedTarget = NONE;
            pendingTarget = NONE;
            pendingTicks = 0;
            return;
        }
        int target = UiSpecRenderer.stageTarget();
        if (target == committedTarget) {
            pendingTarget = NONE;
            pendingTicks = 0;
            return;
        }
        if (target != pendingTarget) {
            pendingTarget = target;
            pendingTicks = 1;
            return;
        }
        pendingTicks++;
        if (pendingTicks < STABLE_TICKS) {
            return;
        }
        long now = System.currentTimeMillis();
        if (target == 1 && committedTarget < 1) {
            if (now - lastEnterMillis >= RATE_MS) {
                lastEnterMillis = now;
                play(true);
            }
        } else if (target < 1 && committedTarget >= 1) {
            if (now - lastExitMillis >= RATE_MS) {
                lastExitMillis = now;
                play(false);
            }
        }
        committedTarget = target;
        pendingTarget = NONE;
        pendingTicks = 0;
    }

    private static void play(boolean enter) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null || !FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        float gain = (float) FxConfig.MASTER_VOLUME.get().doubleValue()
                * (float) FxConfig.CRUISE_EDGE_VOLUME.get().doubleValue();
        
        
        EffectEditMode.playSound(mc.getSoundManager(), new SimpleSoundInstance(
                (enter ? ElytraFlightFx.CRUISE_ENTER.get() : ElytraFlightFx.CRUISE_EXIT.get()).getLocation(),
                SoundSource.MASTER,
                Math.max(0.05F, 0.85F * gain), 1.0F,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D,
                true));
        LOG.info("[projectmach] cruise edge {} cue (gain {})", enter ? "enter" : "exit",
                String.format("%.2f", 0.85F * gain));
    }
}
