package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;





















public final class FlightLimbAnim {

    
    private static final float SWING_MAX = 0.65F;
    
    private static final float SLEW = 0.06F;

    
    private static float current = -1.0F;

    public FlightLimbAnim() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            current = -1.0F;
            return;
        }
        if (!ElytraPhysics.ownsLimbAnimation(player) || RealisticFlight.isYsmModelHandled()) {
            
            current = -1.0F;
            return;
        }
        if (current < 0.0F) {
            
            
            current = Math.min(1.0F, player.walkAnimation.speed());
        }
        Vec3 motion = player.getDeltaMovement();
        float horizontal = (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        float target = Math.min(1.0F, horizontal * 4.0F) * SWING_MAX;
        
        
        current = Mth.approach(current, target, SLEW);
        
        
        player.walkAnimation.update(current, 1.0F);
    }
}
