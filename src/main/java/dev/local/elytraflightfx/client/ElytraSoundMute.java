package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;















public class ElytraSoundMute {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final List<SoundInstance> ACTIVE = new ArrayList<>();

    @SubscribeEvent
    public void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (!(sound instanceof ElytraOnPlayerSoundInstance vanillaWind)) {
            return;
        }
        
        stopAll();
        if (DabrBoost.isActive()) {
            
            event.setSound(null);
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_SOUND.get()) {
            
            event.setSound(null);
            return;
        }
        
        
        ScaledVanillaWindSound scaled = new ScaledVanillaWindSound(vanillaWind);
        event.setSound(scaled);
        ACTIVE.add(scaled);
    }

    
    static float windGain() {
        if (!FxConfig.SPEC.isLoaded()) {
            return 1.0F;
        }
        return (float) Math.max(0.0D, Math.min(2.0D, FxConfig.MASTER_VOLUME.get().doubleValue()));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        prune();
        if (DabrBoost.isActive()) {
            stopAll();
            return;
        }
        
        while (ACTIVE.size() > 1) {
            stop(ACTIVE.remove(0));
        }
    }

    
    public static void silenceCurrent() {
        stopAll();
    }

    private static void prune() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) {
            ACTIVE.clear();
            return;
        }
        Iterator<SoundInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            if (!mc.getSoundManager().isActive(it.next())) {
                it.remove();
            }
        }
    }

    private static void stopAll() {
        if (ACTIVE.isEmpty()) {
            return;
        }
        for (SoundInstance sound : ACTIVE) {
            stop(sound);
        }
        ACTIVE.clear();
    }

    private static void stop(SoundInstance sound) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null && mc.getSoundManager().isActive(sound)) {
                mc.getSoundManager().stop(sound);
                LOG.info("[projectmach] extra vanilla elytra wind stopped (double layer guard)");
            }
        } catch (Throwable ignored) {
            
        }
    }
}
