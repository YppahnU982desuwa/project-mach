package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


















public final class RemoteFlightLoop extends AbstractTickableSoundInstance {

    
    public static final String[] BANDS = {"near", "low", "mid", "far", "vfar"};
    
    public static final String[] BANDS_OD = {"near", "low", "mid", "far", "vfar", "vfar2"};
    public static final String[] CLASSES = {"air", "super", "od"};

    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
    
    private static final Map<String, RemoteFlightLoop> ACTIVE = new ConcurrentHashMap<>();
    
    private static final long STALE_MS = 340L;
    
    private static final float EASE_IN = 0.45F;
    private static final float EASE_OUT = 0.15F;

    static {
        put("air", "near", ElytraFlightFx.FLIGHT_AIR_NEAR.get());
        put("air", "low", ElytraFlightFx.FLIGHT_AIR_LOW.get());
        put("air", "mid", ElytraFlightFx.FLIGHT_AIR_MID.get());
        put("super", "near", ElytraFlightFx.FLIGHT_SUPER_NEAR.get());
        put("super", "low", ElytraFlightFx.FLIGHT_SUPER_LOW.get());
        put("super", "mid", ElytraFlightFx.FLIGHT_SUPER_MID.get());
        put("super", "far", ElytraFlightFx.FLIGHT_SUPER_FAR.get());
        put("super", "vfar", ElytraFlightFx.FLIGHT_SUPER_VFAR.get());
        put("od", "near", ElytraFlightFx.FLIGHT_OD_NEAR.get());
        put("od", "low", ElytraFlightFx.FLIGHT_OD_LOW.get());
        put("od", "mid", ElytraFlightFx.FLIGHT_OD_MID.get());
        put("od", "far", ElytraFlightFx.FLIGHT_OD_FAR.get());
        put("od", "vfar", ElytraFlightFx.FLIGHT_OD_VFAR.get());
        put("od", "vfar2", ElytraFlightFx.FLIGHT_OD_VFAR2.get());
    }

    private static void put(String cls, String band, SoundEvent event) {
        EVENTS.put(cls + ":" + band, event);
    }

    private final String key;
    private long lastUpdateMs;
    private float targetVolume;
    private float targetPitch = 1.0F;
    private boolean fadingOut;

    private RemoteFlightLoop(String key, SoundEvent sound, double x, double y, double z) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.key = key;
        this.looping = true;
        this.delay = 0;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.relative = false;
        
        
        this.volume = 0.02F;
        this.pitch = 1.0F;
        this.x = x;
        this.y = y;
        this.z = z;
        this.targetVolume = 0.0F;
        this.lastUpdateMs = System.currentTimeMillis();
    }

    



    public static void apply(int ownerId, Map<String, Float> targets, double x, double y, double z,
                             float dopplerPitch) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        String prefix = ownerId + ":";
        for (Map.Entry<String, Float> entry : targets.entrySet()) {
            float gain = entry.getValue();
            if (gain <= 0.004F) {
                continue;
            }
            String key = prefix + entry.getKey();
            RemoteFlightLoop loop = ACTIVE.get(key);
            
            
            if (loop != null && !mc.getSoundManager().isActive(loop)) {
                ACTIVE.remove(key);
                loop = null;
            }
            if (loop == null) {
                SoundEvent sound = EVENTS.get(entry.getKey());
                if (sound == null) {
                    continue;
                }
                loop = new RemoteFlightLoop(key, sound, x, y, z);
                ACTIVE.put(key, loop);
                EffectEditMode.playSound(mc.getSoundManager(), loop);
            }
            loop.x = x;
            loop.y = y;
            loop.z = z;
            loop.targetVolume = gain;
            loop.targetPitch = dopplerPitch;
            loop.fadingOut = false;
            loop.lastUpdateMs = now;
        }
        for (Map.Entry<String, RemoteFlightLoop> entry : ACTIVE.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(prefix)) {
                continue;
            }
            if (!targets.containsKey(key.substring(prefix.length()))) {
                entry.getValue().fadeOut();
            }
        }
    }

    
    public static String debugSummary() {
        if (ACTIVE.isEmpty()) {
            return "loops=0";
        }
        StringBuilder out = new StringBuilder("loops=").append(ACTIVE.size()).append(' ');
        for (java.util.Map.Entry<String, RemoteFlightLoop> entry : ACTIVE.entrySet()) {
            RemoteFlightLoop loop = entry.getValue();
            out.append(entry.getKey()).append("(v").append(String.format(java.util.Locale.ROOT, "%.2f",
                    loop.volume)).append("/t").append(String.format(java.util.Locale.ROOT, "%.2f",
                    loop.targetVolume)).append(" p").append(String.format(java.util.Locale.ROOT, "%.2f",
                    loop.pitch)).append(") ");
        }
        return out.toString();
    }

    public static int activeCount() {
        return ACTIVE.size();
    }

    
    public static void prune(Set<Integer> liveOwners) {
        Minecraft mc = Minecraft.getInstance();
        for (Map.Entry<String, RemoteFlightLoop> entry : ACTIVE.entrySet()) {
            String key = entry.getKey();
            int cut = key.indexOf(':');
            int owner = cut < 0 ? -1 : parseOwner(key.substring(0, cut));
            if (!liveOwners.contains(owner) || !mc.getSoundManager().isActive(entry.getValue())) {
                if (!mc.getSoundManager().isActive(entry.getValue())) {
                    ACTIVE.remove(key);
                } else {
                    entry.getValue().fadeOut();
                }
            }
        }
    }

    private static int parseOwner(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static void stopAll() {
        for (RemoteFlightLoop loop : ACTIVE.values()) {
            loop.fadeOut();
        }
    }

    private void fadeOut() {
        this.targetVolume = 0.0F;
        this.fadingOut = true;
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        if (!fadingOut && now - lastUpdateMs > STALE_MS) {
            fadeOut();
        }
        float ease = (targetVolume < this.volume || fadingOut) ? EASE_OUT : EASE_IN;
        this.volume += (targetVolume - this.volume) * ease;
        if (this.volume < 0.0F) {
            this.volume = 0.0F;
        }
        
        this.pitch += (targetPitch - this.pitch) * EASE_OUT;
        if (fadingOut && this.volume < 0.0015F) {
            ACTIVE.remove(key, this);
            try {
                stop();
            } catch (Throwable ignored) {
                
            }
        }
    }
}
