package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalClientState;
import dev.local.elytraflightfx.survival.SurvivalNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;









public final class SurvivalReporter {

    
    private static boolean wasDashing;
    
    private static int lastSentStage = -1;
    
    private static boolean lastSentThrust;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !SurvivalClientState.survivalActive() || player.isSpectator()) {
            lastSentStage = -1;
            lastSentThrust = false;
            wasDashing = false;
            return;
        }
        SurvivalClientState.smoothTick();
        int stage = DabrBoost.getStage();
        
        
        
        
        boolean thrust = !SurvivalGate.offline() && !FuelGauge.empty()
                && (DabrBoost.isThrustHeld() || SpeedLock.isLocked() || Stage3Sequence.isBurning());
        boolean dashing = BorderDash.isActive();
        boolean jumpIgnition = dashing && !wasDashing;
        
        
        boolean urgent = stage != lastSentStage || jumpIgnition || DabrBoost.hasSupersonicBoost()
                || thrust != lastSentThrust;
        if (!urgent && player.tickCount % 10 != 0) {
            return;
        }
        boolean flying = player.isFallFlying();
        boolean hover = ElytraPhysics.isHovering(player);
        double speed = player.getDeltaMovement().length();
        
        boolean boostIgnition = DabrBoost.consumeSupersonicBoost();
        wasDashing = dashing;
        lastSentStage = stage;
        lastSentThrust = thrust;
        SurvivalNetwork.sendReport(stage, flying, hover, speed, player.getY(), thrust, jumpIgnition, boostIgnition);
    }
}
