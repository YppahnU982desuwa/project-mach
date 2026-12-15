package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;








public final class RemoteAudioCue {

    






    private static final double[] RANGE = {0.0D, 20000.0D, 20000.0D, 5000.0D, 150000.0D};

    private RemoteAudioCue() {
    }

    public static void play(int kind, double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        if (kind < 1 || kind >= RANGE.length) {
            return;
        }
        double dx = x - mc.player.getX();
        double dy = y - mc.player.getY();
        double dz = z - mc.player.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double range = RANGE[kind];
        if (distance > range) {
            return;
        }
        
        
        String band = kind == 4
                ? (distance <= 3000.0D ? "near" : distance <= 12000.0D ? "mid" : "far")
                : (distance <= 2000.0D ? "near" : distance <= 8000.0D ? "mid" : "far");
        SoundEvent event = event(kind, band);
        if (event == null) {
            return;
        }
        double reference = 800.0D;
        double spread = reference / Math.max(reference, distance);
        double nearness = Math.max(0.0D, 1.0D - distance / range);
        
        double edge = Math.max(0.0D, Math.min(1.0D, nearness / 0.25D));
        edge = edge * edge * (3.0D - 2.0D * edge);
        double gain = FxConfig.SPEC.isLoaded()
                ? Math.max(0.0D, Math.min(4.0D, FxConfig.REMOTE_BOOM_VOLUME.get())) : 1.0D;
        
        double kindGain = kind == 1 ? 1.8D : kind == 2 ? 1.4D : kind == 4 ? 1.6D : 1.0D;
        
        double master = FxConfig.SPEC.isLoaded()
                ? Math.max(0.0D, Math.min(4.0D, FxConfig.REMOTE_MASTER_VOLUME.get())) : 1.0D;
        
        
        
        
        
        
        double level = kind == 4 ? 1.0D : Math.sqrt(spread);
        
        float volume = (float) (gain * master * kindGain * ContrailRenderer.THIRD_PERSON_MASTER_VOLUME
                * level * edge);
        SimpleSoundInstance instance = new SimpleSoundInstance(
                event.getLocation(),
                SoundSource.PLAYERS,
                volume, 1.0F,
                RandomSource.create(),
                false, 0,
                SoundInstance.Attenuation.NONE,
                x, y, z,
                false);
        EffectEditMode.playSound(mc.getSoundManager(), instance);
        MachProbe.event("remote_cue",
                "kind=" + kind + " band=" + band
                        + " d=" + String.format(java.util.Locale.ROOT, "%.0f", distance)
                        + " vol=" + String.format(java.util.Locale.ROOT, "%.2f", volume));
    }

    
    public static void playOdExit(double x, double y, double z) {
        play(4, x, y, z);
    }

    private static SoundEvent event(int kind, String band) {
        if (kind == 1) {
            return switch (band) {
                case "near" -> ElytraFlightFx.CUE_BOOST1_NEAR.get();
                case "mid" -> ElytraFlightFx.CUE_BOOST1_MID.get();
                default -> ElytraFlightFx.CUE_BOOST1_FAR.get();
            };
        }
        if (kind == 2) {
            return switch (band) {
                case "near" -> ElytraFlightFx.CUE_BOOST2_NEAR.get();
                case "mid" -> ElytraFlightFx.CUE_BOOST2_MID.get();
                default -> ElytraFlightFx.CUE_BOOST2_FAR.get();
            };
        }
        if (kind == 4) {
            return switch (band) {
                case "near" -> ElytraFlightFx.CUE_OD_EXIT_NEAR.get();
                case "mid" -> ElytraFlightFx.CUE_OD_EXIT_MID.get();
                default -> ElytraFlightFx.CUE_OD_EXIT_FAR.get();
            };
        }
        return switch (band) {
            case "near" -> ElytraFlightFx.CUE_BOOM_NEAR.get();
            case "mid" -> ElytraFlightFx.CUE_BOOM_MID.get();
            default -> ElytraFlightFx.CUE_BOOM_FAR.get();
        };
    }
}
