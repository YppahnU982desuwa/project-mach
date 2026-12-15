package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;








final class PanelSounds {

    private static final float VOLUME = 0.55F;
    private static final float HOVER_VOLUME = 0.22F;

    private PanelSounds() {
    }

    static void open() {
        play(ElytraFlightFx.PANEL_OPEN, VOLUME);
    }

    static void close() {
        play(ElytraFlightFx.PANEL_CLOSE, VOLUME);
    }

    static void hover() {
        play(ElytraFlightFx.UI_HOVER, HOVER_VOLUME);
    }

    static void click() {
        play(ElytraFlightFx.UI_CLICK, VOLUME);
    }

    static void switchValue() {
        play(ElytraFlightFx.UI_SWITCH, VOLUME * 0.8F);
    }

    static void ok() {
        play(ElytraFlightFx.UI_OK, VOLUME);
    }

    static void deny() {
        play(ElytraFlightFx.UI_DENY, VOLUME);
    }

    private static void play(RegistryObject<SoundEvent> event, float volume) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getSoundManager() == null) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            return;
        }
        SoundEvent sound = event.get();
        if (sound == null) {
            return;
        }
        
        float master = FxConfig.SPEC.isLoaded()
                ? (float) FxConfig.MASTER_VOLUME.get().doubleValue() : 1.0F;
        float panel = FxConfig.SPEC.isLoaded()
                ? (float) FxConfig.PANEL_VOLUME.get().doubleValue() : 1.0F;
        master *= panel;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume * master));
    }
}
