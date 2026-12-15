package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;













public final class CameraController {

    




    private static final int FLYBY_REARM_KEY = GLFW.GLFW_KEY_X;
    private static boolean flybyRearmWasDown;

    public static final int OFF = 0;
    public static final int SHOULDER = 1;
    public static final int CHASE = 2;
    public static final int FLYBY = 3;

    private static final String[] NAMES = {"\u5173\u95ED", "\u8D8A\u80A9\u89C6\u89D2", "\u8FFD\u9010\u89C6\u89D2",
            "\u98DE\u8DC3\u89C6\u89D2"};

    private static int mode = OFF;

    
    private static boolean freeLook;
    private static float freeYaw;
    private static float freePitch;

    private static Vec3 flybyPrevPos;
    private static Vec3 flybyPos;
    private static Vec3 flybyAxis = new Vec3(0.0D, 0.0D, 1.0D);
    private static int flybyTicks;
    private static int flybyMaxTicks = 400;
    private static boolean flybyPassed;
    private static boolean flybyWasBoosting;
    private static int flybyPostBoostTicks;

    private static Vec3 chaseSmoothPos;
    private static Vec3 chaseSmoothLook;
    private static long lastFrameNanos;

    private static float fovSmooth = Float.NaN;
    private static float fovLastApplied = Float.NaN;
    private static long fovLastNanos;

    
    private static double distanceZoom = 1.0D;
    
    private static double distanceZoomTarget = 1.0D;
    private static long zoomSmoothLastNanos;
    
    private static double lastFov = 70.0D;
    
    private static final org.joml.Matrix4f CROSSHAIR_VIEW = new org.joml.Matrix4f();
    private static final org.joml.Matrix4f CROSSHAIR_PROJ = new org.joml.Matrix4f();
    private static boolean crosshairMatricesReady;
    
    private static Vec3 aimPointCur;
    private static Vec3 aimPointPrev;
    private static boolean aimPointValid;
    private static long zoomHudLastChangeMs;
    
    private static final long ZOOM_HUD_LINGER_MS = 3000L;
    
    private static boolean zoomLevelLoaded;
    private static boolean zoomLevelDirty;
    private static int zoomLevelIdleTicks;
    private static final double ZOOM_DEFAULT = 1.0D;
    
    private static final double AIM_REACH = 5.0D;
    
    private static final double AIM_FAR = 64.0D;
    private static final double ZOOM_HARD_MAX = 12.0D;
    private static int noticeTicks;
    private static String noticeText = "";

    public CameraController() {
    }

    
    public static double distanceZoom() {
        return distanceZoom;
    }

    
    public static double zoomTarget() {
        return distanceZoomTarget;
    }

    
    public static boolean zoomIsDefault() {
        return Math.abs(distanceZoomTarget - 1.0D) <= 0.001D;
    }

    
    public static boolean zoomHudVisible() {
        
        return System.currentTimeMillis() - zoomHudLastChangeMs < ZOOM_HUD_LINGER_MS;
    }

    private static double zoomStep() {
        
        return Math.max(0.1D, config(FxConfig.CAMERA_ZOOM_STEP, 0.5D));
    }

    private static double zoomMax() {
        return Math.min(ZOOM_HARD_MAX, Math.max(1.0D, config(FxConfig.CAMERA_ZOOM_MAX, 6.0D)));
    }

    private static double clampZoom(double value) {
        return Math.max(ZOOM_DEFAULT, Math.min(zoomMax(), value));
    }

    
    private static void ensureZoomLevel() {
        if (zoomLevelLoaded) {
            return;
        }
        zoomLevelLoaded = true;
        if (FxConfig.SPEC.isLoaded() && Math.abs(zoomStep() - 1.12D) < 0.001D) {
            
            FxConfig.setValue(FxConfig.CAMERA_ZOOM_STEP, 0.5D);
            FxConfig.saveClient();
        }
        distanceZoomTarget = clampZoom(FxConfig.SPEC.isLoaded() ? FxConfig.camZoomLevel() : ZOOM_DEFAULT);
        distanceZoom = distanceZoomTarget;
    }

    



    private static void cycleDistance() {
        ensureZoomLevel();
        double next = distanceZoomTarget + zoomStep();
        if (next > zoomMax() + 1.0E-4D) {
            next = ZOOM_DEFAULT;
        }
        distanceZoomTarget = clampZoom(next);
        zoomHudLastChangeMs = System.currentTimeMillis();
        zoomLevelDirty = true;
        zoomLevelIdleTicks = 0;
    }

    private static void resetZoom() {
        ensureZoomLevel();
        distanceZoomTarget = ZOOM_DEFAULT;
        zoomHudLastChangeMs = System.currentTimeMillis();
        zoomLevelDirty = true;
        zoomLevelIdleTicks = 0;
        showNotice(PanelText.t("\u76f8\u673a\u8ddd\u79bb \u00d71.00 \u9ed8\u8ba4", "CAMERA \u00d71.00 DEFAULT"));
    }

    
    private static void flushZoomLevelIfIdle(boolean anyHeld) {
        if (!zoomLevelDirty) {
            return;
        }
        if (anyHeld) {
            zoomLevelIdleTicks = 0;
            return;
        }
        zoomLevelIdleTicks++;
        if (zoomLevelIdleTicks < 20) {
            return;
        }
        zoomLevelDirty = false;
        zoomLevelIdleTicks = 0;
        if (FxConfig.SPEC.isLoaded()) {
            FxConfig.setValue(FxConfig.CAMERA_ZOOM_LEVEL, distanceZoomTarget);
            FxConfig.saveClient();
        }
    }

    




    private static void tickZoomSmoothing() {
        ensureZoomLevel();
        long now = System.nanoTime();
        double dt = zoomSmoothLastNanos == 0L ? 0.016D : (now - zoomSmoothLastNanos) / 1.0E9D;
        zoomSmoothLastNanos = now;
        dt = Math.max(0.001D, Math.min(0.25D, dt));
        double seconds = config(FxConfig.CAMERA_ZOOM_SMOOTH_SECONDS, 0.22D);
        if (seconds <= 0.001D) {
            distanceZoom = distanceZoomTarget;
            return;
        }
        
        double alpha = 1.0D - Math.exp(-dt / (seconds / 3.0D));
        distanceZoom += (distanceZoomTarget - distanceZoom) * alpha;
        if (Math.abs(distanceZoomTarget - distanceZoom) < 0.0005D) {
            distanceZoom = distanceZoomTarget;
        }
    }

    public static int getMode() {
        return mode;
    }

    public static boolean isActive() {
        return mode != OFF && cameraOverridesEnabled();
    }

    
    public static boolean cameraOverridesEnabled() {
        return !dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                || dev.local.elytraflightfx.FxConfig.ENABLE_CAMERA_OVERRIDES.get();
    }

    public static boolean isFlybyActive() {
        return mode == FLYBY;
    }

    
    public static String modeName() {
        if (mode != OFF) {
            return NAMES[Math.max(0, Math.min(NAMES.length - 1, mode))];
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return "\u7B2C\u4E00\u4EBA\u79F0";
        }
        return switch (mc.options.getCameraType()) {
            case FIRST_PERSON -> "\u7B2C\u4E00\u4EBA\u79F0";
            case THIRD_PERSON_BACK -> "\u7B2C\u4E09\u4EBA\u79F0\u80CC\u9762";
            case THIRD_PERSON_FRONT -> "\u7B2C\u4E09\u4EBA\u79F0\u6B63\u9762";
        };
    }

    
    public static String modeHint() {
        return switch (mode) {
            case SHOULDER, CHASE -> "\u6309 V \u5207\u6362\u89C6\u89D2 \u00B7 \u6309\u4F4F Alt \u81EA\u7531\u89C2\u770B";
            case FLYBY -> "\u6309 V \u5207\u6362\u89C6\u89D2 \u00B7 X \u91CD\u65B0\u67B6\u8BBE\u955C\u5934";
            default -> "\u6309 V \u5207\u6362\u89C6\u89D2";
        };
    }

    
    public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
        Minecraft mc = Minecraft.getInstance();
        if (mode != SHOULDER && mode != CHASE) {
            return false;
        }
        
        if (BorderDash.isLocked()) {
            return false;
        }
        if (entity != mc.player || !altDown()) {
            return false;
        }
        freeLook = true;
        freeYaw += (float) (yawDelta * 0.15D);
        freePitch = (float) Math.max(-89.0D, Math.min(89.0D, freePitch + (float) (pitchDelta * 0.15D)));
        return true;
    }

    




    public static boolean isOrbitActive() {
        return editOrbit || ((mode == SHOULDER || mode == CHASE) && freeLook && altDown()
                && !BorderDash.isLocked());
    }

    
    private static boolean editOrbit;

    public static void setEditOrbit(boolean on, float yaw, float pitch) {
        editOrbit = on;
        freeLook = on;
        freeYaw = yaw;
        freePitch = pitch;
    }

    public static void nudgeEditOrbit(float dYaw, float dPitch) {
        freeYaw += dYaw;
        freePitch = (float) Math.max(-89.0D, Math.min(89.0D, freePitch + dPitch));
    }


    
    public static boolean isFreeLooking() {
        return isOrbitActive();
    }

    private static boolean altDown() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) {
            return false;
        }
        long window = mc.getWindow().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_ALT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_ALT);
    }

    private static boolean wearingUnit() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && ElytraPhysics.wearingUnit(mc.player);
    }

    




    private static boolean cinematicAllowed() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.isFallFlying();
    }

    
    private static void fallBackFromCinematic() {
        if (mode == CHASE || mode == FLYBY) {
            setMode(SHOULDER);
        }
    }

    
    private static double lastCameraDistance;

    
    public static double[] computeCamera(Camera camera, Entity entity, float partialTicks) {
        if (!cameraOverridesEnabled()) {
            return null;
        }
        double[] pose = computeRawCamera(camera, entity, partialTicks);
        if (pose == null) {
            return null;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            Vec3 eye = player.getEyePosition(partialTicks);
            clipToLineOfSight(pose, eye);
            lastCameraDistance = eye.distanceTo(new Vec3(pose[0], pose[1], pose[2]));
        }
        return pose;
    }

    




    private static void clipToLineOfSight(double[] pose, Vec3 eye) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Vec3 target = new Vec3(pose[0], pose[1], pose[2]);
        Vec3 delta = target.subtract(eye);
        double length = delta.length();
        if (length < 1.0D) {
            return;
        }
        net.minecraft.world.phys.BlockHitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(
                eye, target, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            return;
        }
        Vec3 safe = hit.getLocation().subtract(delta.scale(0.15D / length));
        if (safe.subtract(eye).length() < 0.4D) {
            return;
        }
        pose[0] = safe.x;
        pose[1] = safe.y;
        pose[2] = safe.z;
    }

    
    public static boolean farCameraActive() {
        return lastCameraDistance > 8.0D && (mode == SHOULDER || mode == CHASE);
    }

    private static double[] computeRawCamera(Camera camera, Entity entity, float partialTicks) {
        if (!(entity instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return null;
        }
        boolean realistic = RealisticFlight.isRealisticFlying(player);
        if (mode == OFF && !realistic) {
            return null;
        }
        if (realistic) {
            
            
            
            RealisticFlight.ensureRenderAttitude();
        }
        if (!wearingUnit()) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        if (mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        Vec3 eye = player.getEyePosition(partialTicks);
        float frameYaw = player.getViewYRot(partialTicks);
        float framePitch = player.getViewXRot(partialTicks);
        Vec3 forward = new Vec3(-Math.sin(Math.toRadians(frameYaw)), 0.0D,
                Math.cos(Math.toRadians(frameYaw)));
        Vec3 right = new Vec3(Math.cos(Math.toRadians(frameYaw)), 0.0D,
                Math.sin(Math.toRadians(frameYaw)));
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        
        
        
        Vec3 viewBasis = realistic ? RealisticFlight.getAircraftForward() : viewDirection(player, framePitch);
        Vec3 rightBasis = realistic ? RealisticFlight.getAircraftRight() : right;
        
        double zoomScale = (mode == SHOULDER || mode == CHASE) ? distanceZoom : 1.0D;

        switch (mode) {
            case OFF: {
                if (!realistic) {
                    return null;
                }
                
                
                
                boolean frontView = mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
                Vec3 pos = frontView
                        ? eye.add(RealisticFlight.getAircraftForward().scale(4.0D))
                        : eye.subtract(RealisticFlight.getAircraftForward().scale(4.0D));
                return lookAngles(pos, eye);
            }
            case SHOULDER: {
                double distance = config(FxConfig.CAMERA_SHOULDER_DISTANCE, 4.0D) * distanceZoom;
                
                
                
                double side = config(FxConfig.CAMERA_SHOULDER_SIDE, 1.1D) * distanceZoom;
                double height = config(FxConfig.CAMERA_SHOULDER_HEIGHT, 0.7D) * distanceZoom;
                if (isOrbitActive()) {
                    Vec3 dir = freeDirection(player.getYRot(), player.getXRot(), freeYaw, freePitch);
                    Vec3 pos = eye.subtract(dir.scale(distance)).add(up.scale(height));
                    return lookAngles(pos, eye);
                }
                
                
                Vec3 view = viewBasis;
                Vec3 pos = eye.subtract(view.scale(distance)).add(rightBasis.scale(side)).add(up.scale(height));
                
                
                
                return buzz(new double[] {pos.x, pos.y, pos.z, frameYaw, framePitch});
            }
            case CHASE: {
                if (onFoot(player)) {
                    
                    
                    
                    
                    chaseSmoothPos = null;
                    chaseSmoothLook = null;
                    double walkDistance = Math.max(2.0D,
                            config(FxConfig.CAMERA_CHASE_DISTANCE, 4.0D) * zoomScale);
                    return groundCamera(mc, eye, viewBasis, walkDistance, 0.0D, rightBasis);
                }
                Vec3 velocity = player.getDeltaMovement();
                Vec3 dir = velocity.lengthSqr() > 0.01D ? velocity.normalize() : forward;
                double distance = (Math.min(config(FxConfig.CAMERA_CHASE_DISTANCE, 4.0D), 4.5D)
                        + Math.min(1.5D, velocity.length() * 0.25D)) * zoomScale;
                double height = Math.min(config(FxConfig.CAMERA_CHASE_HEIGHT, 1.2D), 1.6D) * zoomScale;
                if (isOrbitActive()) {
                    Vec3 freeDir = freeDirection(player.getYRot(), player.getXRot(), freeYaw, freePitch);
                    Vec3 pos = eye.subtract(freeDir.scale(distance)).add(up.scale(height));
                    return lookAngles(pos, eye);
                }
                Vec3 targetPos = eye.subtract(dir.scale(distance)).add(up.scale(height));
                Vec3 targetLook = eye.add(dir.scale(6.0D)).add(up.scale(0.8D));
                double smooth = Math.max(0.0D, Math.min(1.0D, config(FxConfig.CAMERA_CHASE_SMOOTH, 0.45D)));
                double dt = frameDelta();
                double tau = 0.04D + smooth * 0.12D;
                double alpha = smooth >= 0.999D ? 1.0D : 1.0D - Math.exp(-dt / Math.max(0.01D, tau));
                
                
                Vec3 targetOffset = targetPos.subtract(eye);
                Vec3 targetLookOffset = targetLook.subtract(eye);
                if (chaseSmoothPos == null || chaseSmoothLook == null) {
                    chaseSmoothPos = targetOffset;
                    chaseSmoothLook = targetLookOffset;
                } else {
                    chaseSmoothPos = chaseSmoothPos.add(targetOffset.subtract(chaseSmoothPos).scale(alpha));
                    chaseSmoothLook = chaseSmoothLook.add(targetLookOffset.subtract(chaseSmoothLook).scale(alpha));
                }
                return lookAngles(eye.add(chaseSmoothPos), eye.add(chaseSmoothLook));
            }
            case FLYBY: {
                
                
                
                
                if (onFoot(player)) {
                    flybyPos = null;
                    flybyPrevPos = null;
                    double walkDistance = Math.max(2.0D, 4.2D * zoomScale);
                    return groundCamera(mc, eye, viewBasis, walkDistance, 0.9D * zoomScale, rightBasis);
                }
                if (flybyPos == null) {
                    beginFlybyFollow(eye, player.getDeltaMovement(), viewDirection(player), right, up);
                }
                Vec3 cameraPos = flybyPrevPos == null ? flybyPos
                        : flybyPrevPos.add(flybyPos.subtract(flybyPrevPos).scale(partialTicks));
                return lookAngles(flybyTerrainSafe(mc, cameraPos), eye);
            }
            default:
                return null;
        }
    }
    
    private static Vec3 freeDirection(float playerYaw, float basePitch, float yawOffset, float pitchOffset) {
        float yaw = (float) Math.toRadians(playerYaw + yawOffset);
        
        
        float pitchRad = (float) Math.toRadians(Math.max(-88.0F, Math.min(88.0F, basePitch + pitchOffset)));
        return new Vec3(-Math.sin(yaw) * Math.cos(pitchRad), -Math.sin(pitchRad),
                Math.cos(yaw) * Math.cos(pitchRad));
    }

    
    private static Vec3 viewDirection(LocalPlayer player) {
        return viewDirection(player, player.getXRot());
    }

    private static Vec3 viewDirection(LocalPlayer player, float pitchDeg) {
        float yaw = (float) Math.toRadians(player.getYRot());
        float pitch = (float) Math.toRadians(pitchDeg);
        return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    
    private static Vec3 flightAxis(Vec3 velocity, Vec3 fallbackForward) {
        return velocity.lengthSqr() > 0.25D ? velocity.normalize() : fallbackForward;
    }

    



    private static Vec3 flybyTerrainSafe(Minecraft mc, Vec3 cameraPos) {
        if (mc.level == null) {
            return cameraPos;
        }
        int bx = net.minecraft.util.Mth.floor(cameraPos.x);
        int bz = net.minecraft.util.Mth.floor(cameraPos.z);
        net.minecraft.core.BlockPos column = new net.minecraft.core.BlockPos(bx, 0, bz);
        if (!mc.level.hasChunkAt(column)) {
            return cameraPos;
        }
        
        
        double surface = isNether(mc)
                ? netherColumnTop(mc, bx, bz, cameraPos.y)
                : mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        bx, bz);
        if (Double.isNaN(surface)) {
            return cameraPos;
        }
        double y = cameraPos.y;
        double minY = surface + 1.25D;
        if (y < minY) {
            y = minY;
        }
        for (int i = 0; i < 8; i++) {
            net.minecraft.core.BlockPos probe = new net.minecraft.core.BlockPos(bx,
                    net.minecraft.util.Mth.floor(y + 0.2D), bz);
            if (!mc.level.getBlockState(probe).blocksMotion()) {
                break;
            }
            y += 0.5D;
        }
        return new Vec3(cameraPos.x, y, cameraPos.z);
    }

    
    private static boolean isNether(Minecraft mc) {
        return mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
    }

    
    private static double netherColumnTop(Minecraft mc, int bx, int bz, double fromY) {
        if (mc.level == null) {
            return Double.NaN;
        }
        int minY = mc.level.getMinBuildHeight();
        int maxY = mc.level.getMaxBuildHeight() - 1;
        int start = Math.max(minY, Math.min(maxY, net.minecraft.util.Mth.floor(fromY)));
        for (int y = start; y >= minY; y--) {
            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(bx, y, bz);
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                return y + 1.0D;
            }
        }
        return Double.NaN;
    }

    
    private static boolean onFoot(LocalPlayer player) {
        return player.onGround() && !player.isFallFlying();
    }

    








    private static double[] groundCamera(Minecraft mc, Vec3 eye, Vec3 view, double distance,
                                         double side, Vec3 right) {
        Vec3 pos = eye.subtract(view.scale(distance));
        if (side != 0.0D) {
            pos = pos.add(right.scale(side));
        }
        return lookAngles(flybyTerrainSafe(mc, pos), eye.add(view.scale(8.0D)));
    }

    private static void beginFlybyFollow(Vec3 eye, Vec3 velocity, Vec3 forward, Vec3 right, Vec3 up) {
        Vec3 axis = forward;
        Vec3 sideAxis = axis.cross(up);
        if (sideAxis.lengthSqr() < 1.0E-4D) {
            sideAxis = right;
        } else {
            sideAxis = sideAxis.normalize();
        }
        double distance = Math.max(16.0D, config(FxConfig.CAMERA_FLYBY_DISTANCE, 40.0D));
        double side = Math.max(6.0D, distance * 0.18D);
        double height = Math.max(3.0D, distance * 0.10D);
        flybyAxis = axis;
        flybyPrevPos = eye.add(axis.scale(distance)).add(sideAxis.scale(side)).add(up.scale(height));
        flybyPos = flybyPrevPos;
        flybyTicks = 0;
        flybyPassed = false;
        flybyWasBoosting = false;
        flybyPostBoostTicks = 0;
        fovSmooth = Float.NaN;
        fovLastNanos = 0L;
        double slow = Math.max(0.50D, Math.min(0.999D, config(FxConfig.CAMERA_FLYBY_SLOW, 0.97D)));
        computeFlybyLifetime(distance, slow);
        MachProbe.event("camera_flyby_follow", String.format("side=%.1f height=%.1f", side, height));
    }

    private static void computeFlybyLifetime(double distance, double slow) {
        double speed = playerSpeed();
        double relativeSpeed = Math.max(0.40D, speed * (1.0D - slow));
        double seconds = (distance + 160.0D) / (relativeSpeed * 20.0D);
        seconds = Math.max(6.0D, Math.min(12.0D, seconds));
        flybyMaxTicks = (int) (seconds * 20.0D);
    }

    private static double playerSpeed() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0.0D : player.getDeltaMovement().length();
    }

    





    
    @SubscribeEvent
    public void onCaptureCrosshairMatrices(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        CROSSHAIR_VIEW.set(event.getPoseStack().last().pose());
        CROSSHAIR_PROJ.set(RenderSystem.getProjectionMatrix());
        crosshairMatricesReady = true;
    }

    @SubscribeEvent
    public void onRenderFog(ViewportEvent.RenderFog event) {
        if (mode == OFF) {
            return;
        }
        double distance = lastCameraDistance;
        if (distance < 16.0D) {
            return;
        }
        float near = event.getNearPlaneDistance();
        float far = event.getFarPlaneDistance();
        float wantedNear = (float) Math.max(near, distance - 8.0D);
        float wantedFar = (float) Math.max(far, distance + 48.0D);
        if (wantedNear > near) {
            event.setNearPlaneDistance(wantedNear);
        }
        if (wantedFar > far) {
            event.setFarPlaneDistance(wantedFar);
        }
    }

    @SubscribeEvent
    public void onComputeFov(ViewportEvent.ComputeFov event) {
        
        tickZoomSmoothing();
        lastFov = event.getFOV();
        if (mode != FLYBY) {
            return;
        }
        Minecraft pausedCheck = Minecraft.getInstance();
        if (pausedCheck.isPaused() || pausedCheck.screen != null) {
            if (!Float.isNaN(fovLastApplied)) {
                event.setFOV(fovLastApplied);
            }
            return;
        }
        LocalPlayer player = pausedCheck.player;
        if (player == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        Vec3 eye = player.getEyePosition((float) event.getPartialTick());
        double distance = camera.distanceTo(eye);
        if (distance < 0.5D) {
            return;
        }
        if (player.onGround() && !player.isFallFlying()) {
            
            return;
        }
        Vec3 velocity = player.getDeltaMovement();
        Vec3 axis = flightAxis(velocity, flybyAxis);
        
        
        double axial = axis.dot(camera.subtract(eye));
        boolean zoomPhase = axial < 18.0D;
        
        
        double base = event.getFOV();
        double target = base;
        if (zoomPhase) {
            double fraction = 0.22D;
            double telephoto = Math.toDegrees(2.0D * Math.atan(1.8D / (2.0D * distance * fraction)));
            target = Math.max(12.0D, Math.min(base, telephoto));
        }
        long now = System.nanoTime();
        double dt = fovLastNanos == 0L ? 0.05D : (now - fovLastNanos) / 1.0E9D;
        fovLastNanos = now;
        dt = Math.max(0.001D, Math.min(0.2D, dt));
        if (Float.isNaN(fovSmooth)) {
            fovSmooth = (float) target;
        } else {
            double alpha = 1.0D - Math.exp(-dt / 0.45D);
            fovSmooth += (float) ((target - fovSmooth) * alpha);
        }
        float applied = (float) Math.max(12.0D, Math.min(base, fovSmooth));
        event.setFOV(applied);
        fovLastApplied = applied;
    }

    
    private static final float VANILLA_CHIP_TEXT_SCALE = 0.9F;

    
    private static final ResourceLocation GUI_ICONS = new ResourceLocation("textures/gui/icons.png");

    











    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        drawNoticeChip(event);
        drawZoomChip(event);
        if (mode != SHOULDER) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null || mc.options.hideGui || mc.screen != null) {
            return;
        }
        if (mc.player.isFallFlying()) {
            boolean hideInFlight = !FxConfig.SPEC.isLoaded() || FxConfig.HIDE_CROSSHAIR_IN_FLIGHT.get();
            if (hideInFlight) {
                return;
            }
        }
        GuiGraphics hud = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        double[] aim = aimScreenPoint(mc, width, height);
        int aimX = (int) Math.round(Math.max(8.0D, Math.min(width - 9.0D, aim[0])));
        int aimY = (int) Math.round(Math.max(8.0D, Math.min(height - 9.0D, aim[1])));
        
        
        RenderSystem.enableBlend();
        if (UiSkin.vanilla()) {
            
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            drawAimCircle(hud, aimX, aimY, 3);
            RenderSystem.defaultBlendFunc();
        } else if (HudRing.available()) {
            
            int color = 0xFF000000 | (UiSkin.textRgb() & 0xFFFFFF);
            HudRing.draw(hud, aimX - 3.5F, aimY - 3.5F, 7.0F, 7.0F, 3.0F, 0.9F,
                    color, 1.0F, 0.0F, 0.0F, 0.0F);
        } else {
            drawAimCircle(hud, aimX, aimY, 3);
        }
        RenderSystem.disableBlend();
    }

    
    private static void drawAimCircle(GuiGraphics hud, int cx, int cy, int radius) {
        int segments = 20;
        for (int i = 0; i < segments; i++) {
            double angle = (Math.PI * 2.0D) * i / segments;
            int x = (int) Math.round(cx + Math.cos(angle) * radius);
            int y = (int) Math.round(cy + Math.sin(angle) * radius);
            hud.fill(x, y, x + 1, y + 1, 0xFFFFFFFF);
        }
    }

    
    private static void drawAimCross(GuiGraphics hud, int cx, int cy, int radius) {
        for (int i = -radius; i <= radius; i++) {
            hud.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, 0xFFFFFFFF);
            hud.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, 0xFFFFFFFF);
        }
    }

    





    private static double[] aimScreenPoint(Minecraft mc, int guiWidth, int guiHeight) {
        double cx = guiWidth / 2.0D;
        double cy = guiHeight / 2.0D;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return new double[] {cx, cy, 1.0D};
        }
        float partial = mc.getFrameTime();
        Vec3 eye = player.getEyePosition(partial);
        Vec3 look = player.getViewVector(partial);
        if (look.lengthSqr() < 1.0E-6D) {
            return new double[] {cx, cy, 1.0D};
        }
        look = look.normalize();
        
        
        Vec3 traceEnd = eye.add(look.scale(AIM_FAR));
        net.minecraft.world.phys.BlockHitResult blockHit = mc.level.clip(
                new net.minecraft.world.level.ClipContext(eye, traceEnd,
                        net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        Vec3 target = blockHit == null ? traceEnd : blockHit.getLocation();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        org.joml.Vector3f lookVector = camera.getLookVector();
        org.joml.Vector3f upVector = camera.getUpVector();
        org.joml.Vector3f leftVector = camera.getLeftVector();
        Vec3 forward = new Vec3(lookVector.x, lookVector.y, lookVector.z);
        Vec3 up = new Vec3(upVector.x, upVector.y, upVector.z);
        Vec3 right = new Vec3(-leftVector.x, -leftVector.y, -leftVector.z);
        Vec3 rel = target.subtract(camPos);
        double depth = rel.dot(forward);
        if (depth <= 0.05D) {
            return new double[] {cx, cy, 1.0D};
        }
        double xCam = rel.dot(right);
        double yCam = rel.dot(up);
        
        
        if (crosshairMatricesReady) {
            org.joml.Vector4f clip = new org.joml.Vector4f((float) xCam, (float) yCam, (float) -depth, 1.0F);
            CROSSHAIR_PROJ.transform(clip);
            if (clip.w > 1.0E-4F) {
                return new double[] {
                        (clip.x / clip.w * 0.5D + 0.5D) * guiWidth,
                        (1.0D - (clip.y / clip.w * 0.5D + 0.5D)) * guiHeight,
                        1.0D};
            }
        }
        double fov = Math.toRadians(Math.max(25.0D, Math.min(120.0D, lastFov)));
        double tanY = Math.tan(fov / 2.0D);
        double tanX = tanY * ((double) guiWidth / (double) guiHeight);
        double sx = cx + (xCam / depth) / tanX * (guiWidth / 2.0D);
        double sy = cy - (yCam / depth) / tanY * (guiHeight / 2.0D);
        return new double[] {sx, sy, 1.0D};
    }

    
    private static void updateAimPoint(Minecraft mc) {
        aimPointPrev = aimPointCur;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mode != SHOULDER) {
            aimPointCur = null;
            aimPointPrev = null;
            aimPointValid = false;
            return;
        }
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        if (look.lengthSqr() < 1.0E-6D) {
            aimPointValid = false;
            return;
        }
        look = look.normalize();
        Vec3 traceEnd = eye.add(look.scale(AIM_FAR));
        net.minecraft.world.phys.BlockHitResult blockHit = mc.level.clip(
                new net.minecraft.world.level.ClipContext(eye, traceEnd,
                        net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        
        
        
        aimPointCur = blockHit == null ? traceEnd : blockHit.getLocation();
        if (aimPointPrev == null) {
            aimPointPrev = aimPointCur;
        }
        aimPointValid = true;
    }

    




    



    private static void drawNoticeChip(RenderGuiEvent.Post event) {
        String notice = noticeText();
        Minecraft mc = Minecraft.getInstance();
        if (notice == null || mc.options == null || mc.player == null || mc.screen != null || mc.options.hideGui) {
            return;
        }
        boolean vanilla = UiSkin.vanilla();
        GuiGraphics hud = event.getGuiGraphics();
        int guiWidth = mc.getWindow().getGuiScaledWidth();
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        
        UiScale.pushHud(hud, guiWidth, guiHeight);
        float size = 8.0F;
        float textWidth = vanilla ? mc.font.width(notice) * VANILLA_CHIP_TEXT_SCALE
                : MsdfFont.width(notice, size);
        int x = (int) ((UiScale.HUD_STAGE_W - textWidth) / 2.0F);
        int y = (int) (UiScale.HUD_STAGE_H * 0.60F) - 15;
        hud.fill(x - 4, y - 2, (int) (x + textWidth + 4), y + 10, 0x90000000);
        if (vanilla) {
            hud.pose().pushPose();
            hud.pose().translate(x, y, 0.0F);
            hud.pose().scale(VANILLA_CHIP_TEXT_SCALE, VANILLA_CHIP_TEXT_SCALE, 1.0F);
            hud.drawString(mc.font, notice, 0, 0, 0xFFFFFFFF, true);
            hud.pose().popPose();
        } else {
            
            MsdfFont.drawPlain(hud, notice, x, y + 7.0F, size, 0xFFFFFFFF);
        }
        UiScale.popHud(hud);
    }

    private static void drawZoomChip(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mode != SHOULDER && mode != CHASE) {
            return;
        }
        if (mc.options == null || mc.player == null || mc.screen != null || mc.options.hideGui) {
            return;
        }
        if (!zoomHudVisible() || zoomIsDefault()) {
            return;
        }
        boolean vanilla = UiSkin.vanilla();
        String value = String.format(java.util.Locale.ROOT, "\u00d7%.2f", distanceZoomTarget);
        String label = PanelText.t("\u76f8\u673a\u8ddd\u79bb " + value, "CAMERA " + value);
        GuiGraphics hud = event.getGuiGraphics();
        int guiWidth = mc.getWindow().getGuiScaledWidth();
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        UiScale.pushHud(hud, guiWidth, guiHeight);
        float size = 8.0F;
        float textWidth = vanilla ? mc.font.width(label) * VANILLA_CHIP_TEXT_SCALE : MsdfFont.width(label, size);
        int x = (int) ((UiScale.HUD_STAGE_W - textWidth) / 2.0F);
        int y = (int) (UiScale.HUD_STAGE_H * 0.60F) - 37;
        int color = 0xFFFFFFFF;
        hud.fill(x - 4, y - 2, (int) (x + textWidth + 4), y + 10, 0x90000000);
        if (vanilla) {
            hud.pose().pushPose();
            hud.pose().translate(x, y, 0.0F);
            hud.pose().scale(VANILLA_CHIP_TEXT_SCALE, VANILLA_CHIP_TEXT_SCALE, 1.0F);
            hud.drawString(mc.font, label, 0, 0, color, true);
            hud.pose().popPose();
        } else {
            
            MsdfFont.drawPlain(hud, label, x, y + 7.0F, size, color);
        }
        UiScale.popHud(hud);
    }

    
    private static double buzzPhaseA;    private static double buzzPhaseB;
    private static double buzzPhaseC;
    private static long buzzLastNanos;

    private static double[] lookAngles(Vec3 pos, Vec3 look) {
        double dx = look.x - pos.x;
        double dy = look.y - pos.y;
        double dz = look.z - pos.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontal)));
        return buzz(new double[]{pos.x, pos.y, pos.z, yaw, pitch});
    }

    







    private static double[] buzz(double[] angles) {
        float amplitude = ClientFxHandler.getShakeAmplitude();
        if (amplitude <= 0.01F) {
            return angles;
        }
        long now = System.nanoTime();
        double dt = buzzLastNanos == 0L ? 0.016D : Math.min(0.1D, (now - buzzLastNanos) / 1.0E9D);
        buzzLastNanos = now;
        double tau = Math.PI * 2.0 * dt;
        buzzPhaseA += tau * 23.0D;
        buzzPhaseB += tau * 37.0D;
        buzzPhaseC += tau * 51.0D;
        angles[3] += (Math.sin(buzzPhaseA) * 0.55D + Math.sin(buzzPhaseB) * 0.30D
                + Math.sin(buzzPhaseC) * 0.15D) * amplitude;
        angles[4] += (Math.cos(buzzPhaseB) * 0.55D + Math.cos(buzzPhaseC) * 0.30D
                + Math.cos(buzzPhaseA * 1.3D) * 0.15D) * amplitude;
        return angles;
    }

    private static double frameDelta() {
        long now = System.nanoTime();
        double dt = lastFrameNanos == 0L ? 0.05D : (now - lastFrameNanos) / 1.0E9D;
        lastFrameNanos = now;
        return Math.max(0.001D, Math.min(0.2D, dt));
    }

    private static double config(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, double fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static void showNotice(String text) {
        noticeTicks = 60;
        noticeText = text;
        MachProbe.event("camera_mode", text);
    }

    public static void setMode(int newMode) {
        mode = newMode;
        chaseSmoothPos = null;
        chaseSmoothLook = null;
        flybyPrevPos = null;
        flybyPos = null;
        flybyTicks = 0;
        flybyPassed = false;
        flybyWasBoosting = false;
        flybyPostBoostTicks = 0;
        fovSmooth = Float.NaN;
        fovLastNanos = 0L;
        freeLook = false;
        freeYaw = 0.0F;
        freePitch = 0.0F;
        showNotice(mode == OFF ? "\u7B2C\u4E00\u4EBA\u79F0" : NAMES[mode]);
        Minecraft mc = Minecraft.getInstance();
        if (mode != OFF && mc.options != null && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    public static String noticeText() {
        return noticeTicks > 0 ? noticeText : null;
    }

    
    public static String wheelName() {
        Minecraft mc = Minecraft.getInstance();
        return switch (mode) {
            case SHOULDER -> "SHLD";
            case CHASE -> "CHASE";
            case FLYBY -> "FLYBY";
            default -> mc.options != null
                    && mc.options.getCameraType() == CameraType.FIRST_PERSON ? "1P" : "3P";
        };
    }

    
    public static String cycleFromWheel() {
        Minecraft mc = Minecraft.getInstance();
        if (wearingUnit() && mc.player != null && mc.level != null) {
            cycleView();
        }
        return wheelName();
    }

    
    private static void cycleView() {        Minecraft mc = Minecraft.getInstance();
        if (!wearingUnit()) {
            return;
        }
        
        
        boolean cinematic = cinematicAllowed();
        if (mode == SHOULDER) {
            if (cinematic) {
                setMode(CHASE);
            } else {
                setMode(OFF);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                showNotice(modeName());
            }
            return;
        }
        if (mode == CHASE) {
            if (cinematic) {
                setMode(FLYBY);
            } else {
                setMode(OFF);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                showNotice(modeName());
            }
            return;
        }
        if (mode == FLYBY) {
            setMode(OFF);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            showNotice(modeName());
            return;
        }
        switch (mc.options.getCameraType()) {
            case FIRST_PERSON -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                showNotice(modeName());
            }
            case THIRD_PERSON_BACK -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                showNotice(modeName());
            }
            case THIRD_PERSON_FRONT -> setMode(SHOULDER);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (mc.options == null) {
                return;
            }
            ElytraPhysics.tickUnitPresence(mc.player);
            boolean worn = wearingUnit();
            if (!worn) {
                
                
                if (mode != OFF) {
                    setMode(OFF);
                }
                
                return;
            }
            
            
            if (!cinematicAllowed()) {
                fallBackFromCinematic();
            }
            if (ClientKeys.pressed(mc.options.keyTogglePerspective)) {
                if (mc.player != null && mc.level != null) {
                    cycleView();
                }
            }
            if (MachBinds.pressed(MachBinds.CAM_DISTANCE)) {
                if (mode != SHOULDER && mode != CHASE) {
                    showNotice(PanelText.t("镜头缩放仅在越肩/追逐视角可用",
                            "CAMERA ZOOM WORKS IN THE SHOULDER / CHASE VIEWS ONLY"));
                } else {
                    cycleDistance();
                }
            }
            boolean flybyDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), FLYBY_REARM_KEY);
            if (flybyDown && !flybyRearmWasDown) {
                if (mc.player != null && mc.level != null && mode == FLYBY) {
                    flybyPos = null;
                    flybyPrevPos = null;
                    flybyTicks = 0;
                    fovSmooth = Float.NaN;
                    fovLastNanos = 0L;
                    MachProbe.event("camera_flyby_rearm", "key");
                }
            }
            flybyRearmWasDown = flybyDown;
            return;
        }
        if (mode != OFF && mc.player == null) {
            setMode(OFF);
        }
        if (noticeTicks > 0) {
            noticeTicks--;
        }
        flushZoomLevelIfIdle(MachBinds.held(MachBinds.CAM_DISTANCE));
        
        if (freeLook && !altDown() && !editOrbit) {
            freeLook = false;
            freeYaw = 0.0F;
            freePitch = 0.0F;
        }
        if (mode == FLYBY && mc.player != null && mc.level != null) {
            LocalPlayer player = mc.player;
            Vec3 eye = player.getEyePosition(1.0F);
            Vec3 forward = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0.0D,
                    Math.cos(Math.toRadians(player.getYRot())));
            Vec3 right = new Vec3(Math.cos(Math.toRadians(player.getYRot())), 0.0D,
                    Math.sin(Math.toRadians(player.getYRot())));
            Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
            boolean walking = player.onGround() && !player.isFallFlying();
            if (walking) {
                
                flybyPos = null;
                flybyPrevPos = null;
            } else if (flybyPos == null) {
                beginFlybyFollow(eye, player.getDeltaMovement(), viewDirection(player), right, up);
            } else {
                flybyPrevPos = flybyPos;
                Vec3 velocity = player.getDeltaMovement();
                double speed = velocity.length();
                double slow = Math.max(0.50D, Math.min(0.999D, config(FxConfig.CAMERA_FLYBY_SLOW, 0.97D)));
                double relative = speed * (1.0D - slow);
                double cruise = relative >= 0.40D || speed <= 0.40D ? slow : 1.0D - 0.40D / speed;
                boolean boosting = DabrBoost.getIgnitePulseTicks() > 0;
                if (flybyWasBoosting && !boosting) {
                    
                    flybyPostBoostTicks = 20;
                }
                flybyWasBoosting = boosting;
                double distanceBefore = flybyPos.distanceTo(eye);
                double cameraFactor;
                if (boosting) {
                    cameraFactor = distanceBefore > 80.0D ? 1.0D : 0.50D;
                } else {
                    cameraFactor = cruise;
                }
                flybyPos = flybyPos.add(velocity.scale(cameraFactor));
                
                Vec3 safePos = flybyTerrainSafe(mc, flybyPos);
                flybyPos = flybyPos.add(safePos.subtract(flybyPos).scale(0.6D));
                flybyTicks++;
                double flybyDistance = flybyPos.distanceTo(eye);
                Vec3 axis = flightAxis(velocity, flybyAxis);
                flybyPassed = axis.dot(eye.subtract(flybyPos)) > 0.0D;
                boolean expired = flybyTicks >= flybyMaxTicks;
                boolean receded = !boosting && flybyDistance > 70.0D && flybyTicks > 30;
                boolean emergency = flybyDistance > 400.0D;
                if (flybyPostBoostTicks > 0 && !boosting) {
                    flybyPostBoostTicks--;
                } else if (!boosting && (expired || receded || emergency)) {
                    MachProbe.event("camera_flyby_state",
                            String.format("ticks=%d max=%d dist=%.1f passed=%s boost=%s", flybyTicks, flybyMaxTicks,
                                    flybyDistance, flybyPassed, boosting));
                    beginFlybyFollow(eye, velocity, viewDirection(player), right, up);
                }
            }
        }
        if (mode != OFF && mc.options != null && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }
}