package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;









public final class RemotePassSound {

    private static final double MACH_ONE = 343.0D;
    private static final double MAX_DISTANCE = 30000.0D;
    private static final double IMMEDIATE_DISTANCE = 4000.0D;
    private static final float SONIC_BASE_VOLUME = 0.85F;
    private static final double BAND_NEAR = 3000.0D;
    private static final double BAND_MID = 10000.0D;
    private static final double BAND_FAR = 20000.0D;

    private RemotePassSound() {
    }

    
    public static void playPass(double x, double y, double z, double distance) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        double clamped = Math.max(6.0D, Math.min(MAX_DISTANCE, distance));
        
        
        double reference = 800.0D;
        double spread = reference / Math.max(reference, clamped);
        double nearness = Math.max(0.0D, Math.min(1.0D, 1.0D - clamped / MAX_DISTANCE));
        double edge = smoothstep(0.0D, 0.10D, nearness);
        float volume = (float) (SONIC_BASE_VOLUME * Math.sqrt(spread) * edge);
        volume *= userVolume(FxConfig.REMOTE_BOOM_VOLUME, 1.0D);
        String band = band(distance);
        SimpleSoundInstance instance = new SimpleSoundInstance(
                event(band).get().getLocation(),
                SoundSource.PLAYERS,
                volume, 1.0F,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                x, y, z,
                false);
        EffectEditMode.playSound(mc.getSoundManager(), instance);
        MachProbe.event("remote_boom",
                "band=" + band + " d=" + String.format(java.util.Locale.ROOT, "%.0f", distance)
                        + " vol=" + String.format(java.util.Locale.ROOT, "%.2f", volume));
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double x = Math.max(0.0D, Math.min(1.0D, (value - edge0) / (edge1 - edge0)));
        return x * x * (3.0D - 2.0D * x);
    }

    
    public static boolean isImmediate(double distance, double closing) {
        return distance <= IMMEDIATE_DISTANCE || closing <= 0.0D;
    }

    private static float userVolume(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, double fallback) {
        double gain = FxConfig.SPEC.isLoaded() ? value.get() : fallback;
        return (float) Math.max(0.0D, Math.min(4.0D, gain));
    }

    private static String band(double distance) {
        if (distance <= BAND_NEAR) {
            return "near";
        }
        if (distance <= BAND_MID) {
            return "mid";
        }
        if (distance <= BAND_FAR) {
            return "far";
        }
        return "vfar";
    }

    private static net.minecraftforge.registries.RegistryObject<net.minecraft.sounds.SoundEvent> event(
            String band) {
        return switch (band) {
            case "near" -> ElytraFlightFx.BOOM_PASS_NEAR;
            case "mid" -> ElytraFlightFx.BOOM_PASS_MID;
            case "far" -> ElytraFlightFx.BOOM_PASS_FAR;
            default -> ElytraFlightFx.BOOM_PASS_VFAR;
        };
    }
}
