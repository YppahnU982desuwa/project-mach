package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.mixin.EntitySharedFlagInvoker;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;














public final class EffectEditMode {

    private static final double FAKE_SPEED = 1.6D;


    private static boolean active;
    private static Vec3 anchor = Vec3.ZERO;
    private static Vec3 savedPos = Vec3.ZERO;
    private static Vec3 savedMotion = Vec3.ZERO;
    private static boolean savedNoGravity;
    private static CameraType savedCamera = CameraType.FIRST_PERSON;
    private static int savedMode;
    private static String effectId = "afterburner";
    
    private static long previewBaseNanos = System.nanoTime();
    private static boolean previewPaused;
    private static int previewOrbTicks;
    private static int previewVapourTicks;

    public EffectEditMode() {
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isEditing(String id) {
        return active && id != null && id.equals(effectId);
    }

    public static String effectId() {
        return effectId;
    }

    public static void setEffect(String id) {
        effectId = id;
        previewBaseNanos = System.nanoTime();
        previewOrbTicks = 0;
        previewVapourTicks = 0;
        ChargeOrbRenderer.reset();
    }

    
    public static boolean previewActive() {
        return active && !previewPaused;
    }

    public static boolean previewPaused() {
        return previewPaused;
    }

    public static void setPreviewPaused(boolean paused) {
        previewPaused = paused;
        previewBaseNanos = System.nanoTime();
    }

    
    public static double previewLoopSeconds(String id) {
        return switch (id) {
            case "vapour" -> 3.0D;
            case "contrail" -> 4.0D;
            case "odmeteor" -> 9.0D;
            case "orb" -> 2.5D;
            default -> 2.0D;
        };
    }

    
    public static float previewPhase(String id) {
        double seconds = previewLoopSeconds(id);
        double elapsed = (System.nanoTime() - previewBaseNanos) / 1.0E9D;
        double phase = (elapsed / seconds) % 1.0D;
        return (float) phase;
    }

    



    public static void playSound(net.minecraft.client.sounds.SoundManager manager,
                                 net.minecraft.client.resources.sounds.SoundInstance instance) {
        if (manager == null || instance == null || active) {
            return;
        }
        manager.play(instance);
    }

    public static void enter(String id) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        if (active) {
            exit();
        }
        active = true;
        effectId = id;
        previewPaused = false;
        previewBaseNanos = System.nanoTime();
        previewOrbTicks = 0;
        previewVapourTicks = 0;
        ContrailRenderer.reset();
        savedPos = player.position();
        savedMotion = player.getDeltaMovement();
        savedNoGravity = player.isNoGravity();
        savedCamera = mc.options.getCameraType();
        savedMode = CameraController.getMode();
        anchor = savedPos.add(0.0D, 2.2D, 0.0D);
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ((EntitySharedFlagInvoker) player).projectmach$setSharedFlag(7, true);
        CameraController.setMode(CameraController.SHOULDER);
        CameraController.setEditOrbit(true, 0.0F, -12.0F);
        
        ContrailRenderer.reset();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    public static void exit() {
        if (!active) {
            return;
        }
        active = false;
        previewPaused = false;
        ChargeOrbRenderer.reset();
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            ((EntitySharedFlagInvoker) player).projectmach$setSharedFlag(7, false);
            player.setNoGravity(savedNoGravity);
            player.setDeltaMovement(savedMotion);
            player.setPos(savedPos.x, savedPos.y, savedPos.z);
            player.fallDistance = 0.0F;
        }
        CameraController.setEditOrbit(false, 0.0F, 0.0F);
        CameraController.setMode(savedMode);
        if (mc.options != null) {
            mc.options.setCameraType(savedCamera);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            exit();
            return;
        }
        ((EntitySharedFlagInvoker) player).projectmach$setSharedFlag(7, true);
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        player.setDeltaMovement(0.0D, 0.0D, FAKE_SPEED);
        player.setPos(anchor.x, anchor.y, anchor.z);
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        
        if (previewActive() && "orb".equals(effectId)) {
            if (previewOrbTicks <= 0) {
                
                previewOrbTicks = 4;
                float scale = (float) EffectOffsets.scale("orb");
                ChargeOrbRenderer.spawn(Vec3.ZERO, 1.8F, 1.0F * scale, 1.0F);
            } else {
                previewOrbTicks--;
            }
        }
        
        if (previewActive() && "contrail".equals(effectId)) {
            double nowTicks = (double) (mc.level.getGameTime() & 0xFFFFFF) + 1.0D;
            ContrailRenderer.previewTick(mc.player, nowTicks);
        }
        
        if (previewActive() && "vapour".equals(effectId)) {
            if (previewVapourTicks <= 0) {
                previewVapourTicks = (int) Math.max(1.0D, previewLoopSeconds("vapour") * 20.0D);
                RawMeteorRenderer.triggerVapour(1.0F,
                        (float) (previewLoopSeconds("vapour") * 0.82D),
                        (float) EffectOffsets.scale("vapour"));
            } else {
                previewVapourTicks--;
            }
        }
    }

    
    public static boolean hasRealVisual(String id) {
        return "afterburner".equals(id) || "thruster".equals(id)
                || "airflow".equals(id) || "vapour".equals(id) || "orb".equals(id);
    }

    
    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (!active || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        
        
        if (!"odmeteor".equals(effectId)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        Vec3 right = EffectAnchor.right(player);
        Vec3 up = EffectAnchor.up(player);
        Vec3 forward = EffectAnchor.axis(player, player.getDeltaMovement());
        Vec3 back = forward.scale(-1.0D);
        float partial = (float) event.getPartialTick();
        
        
        Vec3 centre;
        switch (effectId) {
            case "afterburner" -> centre = EffectAnchor.origin(player, partial, 0.35D)
                    .subtract(forward.scale(0.8D)).add(EffectOffsets.worldOffset(player, "afterburner"));
            case "thruster" -> centre = EffectAnchor.origin(player, partial, 0.35D)
                    .add(EffectOffsets.worldOffset(player, "thruster"));
            case "vapour" -> centre = EffectAnchor.origin(player, partial, 0.35D)
                    .add(forward.scale(1.2D)).add(EffectOffsets.worldOffset(player, "vapour"));
            case "contrail" -> centre = player.getPosition(partial).add(up.scale(0.45D))
                    .add(EffectOffsets.worldOffset(player, "contrail"));
            case "orb" -> centre = EffectAnchor.chargeAnchor(player, partial);
            case "airflow" -> centre = EffectAnchor.origin(player, partial, 0.35D)
                    .add(forward.scale(1.2D)).add(EffectOffsets.worldOffset(player, "airflow"));
            case "odmeteor" -> centre = EffectAnchor.origin(player, partial, 0.35D)
                    .add(forward.scale(1.2D)).add(EffectOffsets.worldOffset(player, "airflow"))
                    .add(EffectOffsets.worldOffset(player, "odmeteor"));
            default -> centre = player.getPosition(partial).add(up.scale(1.0D))
                    .add(EffectOffsets.worldOffset(player, effectId));
        }
        double size = EffectOffsets.scalable(effectId)
                ? Math.abs(EffectOffsets.component(effectId, 3)) : 1.0D;
        
        
        double width = Math.max(0.1D, size);
        double height = Math.max(0.1D, size);
        double length = EffectOffsets.lengthAdjustable(effectId)
                ? Math.max(0.1D, size * Math.abs(EffectOffsets.component(effectId, 4)))
                : Math.max(0.1D, size);
        Vec3 hx = right.scale(width * 0.5D);
        Vec3 hy = up.scale(height * 0.5D);
        Vec3 hz = back.scale(length * 0.5D);
        Vec3[] corners = new Vec3[] {
                centre.add(hx).add(hy).add(hz),
                centre.add(hx).add(hy).subtract(hz),
                centre.add(hx).subtract(hy).add(hz),
                centre.add(hx).subtract(hy).subtract(hz),
                centre.subtract(hx).add(hy).add(hz),
                centre.subtract(hx).add(hy).subtract(hz),
                centre.subtract(hx).subtract(hy).add(hz),
                centre.subtract(hx).subtract(hy).subtract(hz)
        };
        int[][] edges = new int[][] {
                {0, 1}, {0, 2}, {0, 4}, {1, 3}, {1, 5}, {2, 3},
                {2, 6}, {3, 7}, {4, 5}, {4, 6}, {5, 7}, {6, 7}
        };
        Vec3 crossR0 = centre.subtract(hx.scale(1.35D));
        Vec3 crossR1 = centre.add(hx.scale(1.35D));
        Vec3 crossU0 = centre.subtract(hy.scale(1.35D));
        Vec3 crossU1 = centre.add(hy.scale(1.35D));
        Vec3 crossF0 = centre.subtract(hz.scale(1.35D));
        Vec3 crossF1 = centre.add(hz.scale(1.35D));
        Vec3 cam = event.getCamera().getPosition();
        
        
        
        Matrix4f matrix = markerViewMatrix(mc);
        
        
        org.lwjgl.opengl.GL11.glClear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
        org.joml.Vector3f lookV = mc.gameRenderer.getMainCamera().getLookVector();
        Vec3 camLook = new Vec3(lookV.x, lookV.y, lookV.z).normalize();
        double camDist = cam.distanceTo(centre);
        float thickness = (float) Math.max(0.02D, Math.min(0.22D, camDist * 0.010D));
        float r = 0.25F;
        float g = 0.92F;
        float bl = 1.0F;
        float alpha = 0.95F;
        VertexConsumer buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.debugQuads());
        for (int[] edge : edges) {
            ribbon(buffer, matrix, corners[edge[0]], corners[edge[1]], camLook, thickness, r, g, bl, alpha);
        }
        ribbon(buffer, matrix, crossR0, crossR1, camLook, thickness, r, g, bl, alpha);
        ribbon(buffer, matrix, crossU0, crossU1, camLook, thickness, r, g, bl, alpha);
        ribbon(buffer, matrix, crossF0, crossF1, camLook, thickness, r, g, bl, alpha);
        mc.renderBuffers().bufferSource().endBatch(RenderType.debugQuads());
    }

    




    private static Matrix4f markerViewMatrix(Minecraft mc) {
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        org.joml.Matrix3f viewRotation = new org.joml.Matrix3f(
                RenderSystem.getInverseViewRotationMatrix()).invert();
        Matrix4f view = new Matrix4f().set(viewRotation);
        view.translate((float) -camPos.x, (float) -camPos.y, (float) -camPos.z);
        return view;
    }

    
    private static void ribbon(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 camLook,
                               float thickness, float r, float g, float b, float a) {
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0E-8D) {
            return;
        }
        Vec3 side = dir.cross(camLook);
        if (side.lengthSqr() < 1.0E-8D) {
            return;
        }
        side = side.normalize().scale(thickness * 0.5D);
        quad(consumer, matrix, from.subtract(side), from.add(side), to.add(side), to.subtract(side),
                r, g, b, a);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                             float r, float g, float b, float a) {
        vertex(consumer, matrix, p0, r, g, b, a);
        vertex(consumer, matrix, p1, r, g, b, a);
        vertex(consumer, matrix, p2, r, g, b, a);
        vertex(consumer, matrix, p3, r, g, b, a);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 pos,
                               float r, float g, float b, float a) {
        consumer.vertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z)
                .color(r, g, b, a).endVertex();
    }

}