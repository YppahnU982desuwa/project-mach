package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;









public final class SpeedLock {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");


    
    private static final long DOUBLE_TAP_MS = 280L;

    
    private static final double ACCEL_PER_TICK = 0.05D;
    
    private static final double OVERSHOOT_DECAY = 0.25D;

    private static boolean locked;
    private static double targetSpeed;
    private static boolean forwardWasDown;
    private static long lastTapMs;
    
    private static boolean committed;
    
    private static long lockTapMs;
    
    private static long commitAtMs;
    private static int ignitePulseTicks;

    public SpeedLock() {
    }

    public static boolean isLocked() {
        return locked && committed;
    }

    
    public static double lockedKmh() {
        return targetSpeed * 72.0D;
    }

    
    public static int ignitePulseTicks() {
        return ignitePulseTicks;
    }

    public static void reset() {
        locked = false;
        committed = false;
        targetSpeed = 0.0D;
        lockTapMs = 0L;
        commitAtMs = 0L;
    }

    



    public static boolean toggle(Player player) {
        if (locked) {
            reset();
            lastTapMs = 0L;
            LOG.info("[projectmach] speed lock released from the quick menu");
            return false;
        }
        if (player == null || !player.isFallFlying()) {
            return false;
        }
        locked = true;
        committed = true;
        targetSpeed = Math.min(player.getDeltaMovement().length(),
                DabrBoost.getStageCeiling(DabrBoost.STAGE2));
        ignitePulseTicks = 12;
        lastTapMs = 0L;
        lockTapMs = 0L;
        commitAtMs = 0L;
        LOG.info("[projectmach] speed lock engaged from the quick menu at {}/t ({} km/h)",
                String.format("%.2f", targetSpeed), String.format("%.0f", lockedKmh()));
        return true;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null) {
            reset();
            return;
        }
        if (ignitePulseTicks > 0) {
            ignitePulseTicks--;
        }
        
        
        
        if (MachBinds.pressed(MachBinds.SPEED_LOCK)) {
            toggle(mc.player);
        }
        if (!mc.player.isFallFlying()) {
            reset();
            return;
        }
        
        if (mc.player.onGround() || mc.player.isInWater()) {
            reset();
        }
        if (locked) {
            applyHold(mc.player);
        }
    }

    




    private static double maxAccelPerTick() {
        int stage = DabrBoost.getStage();
        if (stage == DabrBoost.STAGE3) {
            return DabrBoost.thrustAccelPerTickSq(DabrBoost.STAGE2);
        }
        if (stage != DabrBoost.OFF) {
            return DabrBoost.thrustAccelPerTickSq(stage);
        }
        return FxConfig.SPEC.isLoaded() ? FxConfig.CRUISE_ACCEL.get() : ACCEL_PER_TICK;
    }

    private static void applyHold(Player player) {
        if (FuelGauge.empty()) {
            
            reset();
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (speed < 0.05D || targetSpeed < 0.05D) {
            return;
        }
        double accel = maxAccelPerTick();
        double wanted = speed < targetSpeed
                ? Math.min(targetSpeed, speed + accel)
                : Math.max(targetSpeed, speed - accel * OVERSHOOT_DECAY);
        player.setDeltaMovement(motion.scale(wanted / speed));
    }
}
