package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;










public final class Throttle {

    
    private static final double RISE_SECONDS = 0.35D;
    private static final double FALL_SECONDS = 0.60D;
    private static final double RISE_PER_TICK = 1.0D / (RISE_SECONDS * 20.0D);
    private static final double FALL_PER_TICK = 1.0D / (FALL_SECONDS * 20.0D);

    private static double value;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        tick();
    }

    
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options == null || player.isSpectator()) {
            value = 0.0D;
            FlightBinds.discardThrottleNudge();
            return;
        }
        if (!player.isFallFlying()) {
            value = 0.0D;
            FlightBinds.discardThrottleNudge();
            return;
        }
        
        
        
        if (Stage3Sequence.isBurning()) {
            value = Math.max(0.0D, value - FALL_PER_TICK * 5.0D);
            FlightBinds.discardThrottleNudge();
            return;
        }
        boolean up = FlightBinds.throttleUp();
        if (up) {
            value = Math.min(1.0D, value + RISE_PER_TICK);
        } else {
            value = Math.max(0.0D, value - FALL_PER_TICK);
        }
        
        double nudge = FlightBinds.takeThrottleNudge();
        if (nudge != 0.0D) {
            value = Math.max(0.0D, Math.min(1.0D, value + nudge));
        }
    }

    
    public static double value() {
        return value;
    }

    
    public static boolean engaged() {
        return value > 0.005D;
    }

    
    public static boolean atZero() {
        return value <= 0.005D;
    }

    public Throttle() {
    }
}
