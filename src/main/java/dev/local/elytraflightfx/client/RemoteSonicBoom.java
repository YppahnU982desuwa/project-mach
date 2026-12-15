package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;















public final class RemoteSonicBoom {

    




    private static final double SOUND_SPEED = 2500.0D;
    
    private static final double MAX_DISTANCE = 30000.0D;
    
    private static final double MAX_DELAY_SECONDS = 4.0D;
    
    private static final double EDGE_VOLUME = 0.10D;
    
    private static long lastLogMs;

    private static long lastBoomMs;

    
    public static boolean recentlyScheduled(long windowMs) {
        return System.currentTimeMillis() - lastBoomMs < windowMs;
    }

    public static void accept(int senderId, double x, double y, double z, float speed) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (FxConfig.SPEC.isLoaded()
                && (!FxConfig.ENABLE_SOUND.get() || !FxConfig.ENABLE_SONIC_BOOM.get())) {
            return;
        }
        Vec3 origin = new Vec3(x, y, z);
        double distance = mc.player.position().distanceTo(origin);
        if (distance > MAX_DISTANCE) {
            return;
        }
        double delaySeconds = Math.min(MAX_DELAY_SECONDS, distance / SOUND_SPEED);
        int delayTicks = (int) Math.min(6000L, Math.round(delaySeconds * 20.0D));

        float base = FxConfig.SPEC.isLoaded()
                ? (float) FxConfig.BOOM_VOLUME_CROSSING.get().doubleValue() : 2.2F;
        
        double reference = 800.0D;
        double spread = reference / Math.max(reference, distance);
        double nearness = Math.max(0.0D, 1.0D - distance / MAX_DISTANCE);
        double edge = Math.max(0.0D, Math.min(1.0D, nearness / 0.10D));
        edge = edge * edge * (3.0D - 2.0D * edge);
        float volume = (float) (base * Math.sqrt(spread) * edge);
        
        float pitch = (float) (1.0D - 0.30D * Math.min(1.0D, distance / MAX_DISTANCE));
        RandomSource random = RandomSource.create();
        pitch *= 1.0F + (random.nextFloat() - 0.5F) * 0.03F;

        SimpleSoundInstance instance = new SimpleSoundInstance(
                ElytraFlightFx.BOOM_CROSSING.get().getLocation(),
                SoundSource.PLAYERS,
                volume, pitch,
                random,
                false, delayTicks,
                SoundInstance.Attenuation.NONE,
                x, y, z,
                false);
        EffectEditMode.playSound(mc.getSoundManager(), instance);
        lastBoomMs = System.currentTimeMillis();

        long now = System.currentTimeMillis();
        if (now - lastLogMs > 1000L) {
            lastLogMs = now;
            String text = "remote_sonic sender=" + senderId
                    + " d=" + String.format(java.util.Locale.ROOT, "%.1f", distance)
                    + " delay=" + String.format(java.util.Locale.ROOT, "%.1f", delaySeconds) + "s"
                    + " vol=" + String.format(java.util.Locale.ROOT, "%.2f", volume)
                    + " pitch=" + String.format(java.util.Locale.ROOT, "%.2f", pitch)
                    + " kind=" + (speed > 0.0F ? "mach-crossing" : "event");
            MachProbe.event("remote_sonic", text);
        }
    }

    private RemoteSonicBoom() {
    }
}
