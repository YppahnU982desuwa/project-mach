package dev.local.elytraflightfx.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;




















public final class ShoulderAim {

    
    private static final long FRESH_NANOS = 1_000_000_000L;
    
    private static final double CAMERA_REACH = 128.0D;
    
    private static final double CAMERA_ENTITY_REACH = 64.0D;

    private static volatile Vec3 shotDirection;
    private static volatile UUID shotPlayer;
    private static volatile long shotNanos;
    
    private static boolean aimUsedLogged;

    
    public static boolean inShoulder(Minecraft mc) {
        return mc != null && mc.player != null
                && CameraController.getMode() == CameraController.SHOULDER
                && !CameraController.isOrbitActive()
                && !mc.options.getCameraType().isFirstPerson();
    }

    



    public static void tick(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || !inShoulder(mc)) {
            shotDirection = null;
            return;
        }
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem)) {
            
            return;
        }
        Vec3 direction = aimDirection(mc, player);
        if (direction == null) {
            return;
        }
        shotDirection = direction;
        shotPlayer = player.getUUID();
        shotNanos = System.nanoTime();
    }

    
    private static Vec3 aimDirection(Minecraft mc, LocalPlayer player) {
        
        Vec3 look = player.getViewVector(1.0F);
        return look.lengthSqr() < 1.0E-6D ? null : look.normalize();
    }

    



    public static Vec3 takeShotDirection(Entity shooter) {
        Vec3 direction = shotDirection;
        if (direction == null || shooter == null || shotPlayer == null) {
            return null;
        }
        if (!shotPlayer.equals(shooter.getUUID()) || System.nanoTime() - shotNanos > FRESH_NANOS) {
            return null;
        }
        if (!aimUsedLogged) {
            aimUsedLogged = true;
            org.slf4j.LoggerFactory.getLogger("ProjectMach")
                    .info("[projectmach] shoulder aim: arrow fired at the camera crosshair");
        }
        return direction;
    }

    
    public static void clearShotDirection() {
        shotDirection = null;
    }

    











    public static void pickFromCamera(Minecraft mc, float partialTicks) {
        
        
        
        
        
    }

    private ShoulderAim() {
    }
}
