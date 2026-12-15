package dev.local.elytraflightfx.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;





public class WindLoopSound extends AbstractTickableSoundInstance {

    private static final float FADE_IN_STEP = 0.09F;
    private static final float FADE_OUT_STEP = 0.025F;
    private static final float SMOOTHING = 0.2F;

    private float fadeStep = FADE_OUT_STEP;

    private final SoundEvent event;
    private float targetVolume;
    private float targetPitch = 1.0F;
    private boolean stopping;

    public WindLoopSound(SoundEvent event) {
        super(event, SoundSource.PLAYERS, RandomSource.create());
        this.event = event;
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        
        
        this.volume = 0.02F;
        this.pitch = 0.9F;
    }

    public boolean matches(SoundEvent other) {
        return this.event == other;
    }

    @Override
    public void tick() {
        if (stopping) {
            this.volume -= fadeStep;
            if (this.volume <= 0.005F) {
                this.volume = 0.0F;
                this.stop();
            }
            return;
        }

        if (this.volume < targetVolume) {
            this.volume = Math.min(targetVolume, this.volume + FADE_IN_STEP);
        } else {
            this.volume += (targetVolume - this.volume) * SMOOTHING;
        }
        this.pitch += (targetPitch - this.pitch) * SMOOTHING;
    }

    public void setTarget(float volume, float pitch) {
        this.targetVolume = volume;
        this.targetPitch = pitch;
        this.stopping = false;
    }

    public void fadeOut() {
        this.stopping = true;
        this.targetVolume = 0.0F;
    }

    
    public void fadeOutQuick() {
        this.fadeStep = 0.14F;
        this.stopping = true;
        this.targetVolume = 0.0F;
    }
}
