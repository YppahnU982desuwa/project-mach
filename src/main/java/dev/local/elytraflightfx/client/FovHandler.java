package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class FovHandler {

    












    





    private static final double MAX_PROJECTED_FOV = 150.0D;
    
    private static final double REFERENCE_FOV = 70.0D;
    





    private static final double FOV_SMOOTH_SECONDS = 0.09D;
    private static float displayed = 1.0F;
    private static long lastNanos;

    
    private static float lastAppliedFov = Float.NaN;
    private static long lastFovJumpNanos;


    @SubscribeEvent
    public void onComputeFov(ViewportEvent.ComputeFov event) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_FOV.get()
                || CameraController.isFlybyActive()
                || mc.player == null
                || (!FxConfig.FOV_IN_FIRST_PERSON.get() && mc.options.getCameraType().isFirstPerson())) {
            lastNanos = 0L;
            return;
        }
        
        if (mc.isPaused() || mc.screen != null) {
            lastNanos = 0L;
            return;
        }

        
        
        
        float target = ClientFxHandler.getFovMultiplier();
        long now = System.nanoTime();
        double dt = lastNanos == 0L ? 0.0D : (now - lastNanos) / 1.0E9D;
        lastNanos = now;
        if (dt <= 0.0D || dt > 0.25D) {
            displayed = target;
        } else {
            double alpha = 1.0D - Math.exp(-dt / FOV_SMOOTH_SECONDS);
            displayed += (target - displayed) * (float) alpha;
            if (Math.abs(target - displayed) < 0.0005F) {
                displayed = target;
            }
        }
        float multiplier = displayed;

        if (multiplier <= 1.0001F) {
            return;
        }

        
        
        
        double base = event.getFOV();
        double allowed = MAX_PROJECTED_FOV / base;
        if (multiplier > allowed) {
            multiplier = Math.max(1.0F, (float) allowed);
        }

        if (multiplier > 1.0001F) {
            event.setFOV(base * multiplier);
        }
        
        
        
        float applied = (float) (base * multiplier);
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && dev.local.elytraflightfx.FxConfig.ENABLE_DEBUG.get()
                && !Float.isNaN(lastAppliedFov) && Math.abs(applied - lastAppliedFov) > 3.0F
                && System.nanoTime() - lastFovJumpNanos > 30_000_000L) {
            lastFovJumpNanos = System.nanoTime();
            org.slf4j.LoggerFactory.getLogger("ProjectMach").info(
                    "[projectmach] fov_jump applied={} prev={} base={} mult={} target={} dt={}ms stage={}",
                    String.format(java.util.Locale.ROOT, "%.2f", applied),
                    String.format(java.util.Locale.ROOT, "%.2f", lastAppliedFov),
                    String.format(java.util.Locale.ROOT, "%.2f", base),
                    String.format(java.util.Locale.ROOT, "%.3f", multiplier),
                    String.format(java.util.Locale.ROOT, "%.3f", target),
                    String.format(java.util.Locale.ROOT, "%.1f", dt * 1000.0D),
                    dev.local.elytraflightfx.client.DabrBoost.getStage());
        }
        lastAppliedFov = applied;
    }
}