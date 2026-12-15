package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.network.ContrailNetwork;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

















public final class RemoteFxRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final double MAX_EFFECT_DISTANCE = 500000.0D;
    
    private static final double NEAR_EFFECT_DISTANCE = 320.0D;
    
    private static final double REAL_DISTANCE = 320.0D;
    
    private static final int MAX_REMOTES = 8;
    
    private static final int MAX_VAPOURS = 12;

    private static final String VERTEX_SOURCE = """
            #version 150

            out vec2 vUv;

            void main() {
                vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
                vUv = corner;
                gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String FRAGMENT_SOURCE = """
            #version 150

            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform float uTanHalfFov;
            uniform float uAspect;
            uniform float uTime;
            uniform int   uCount;
            uniform vec3  uOrigin[8];
            uniform vec3  uAxis[8];
            uniform vec3  uCenter[8];
            uniform float uLen[8];
            uniform float uRadius[8];
            uniform float uIntensity[8];
            uniform float uBurn[8];
            uniform int   uVapCount;
            uniform vec3  uVapPos[8];
            uniform float uVapRadius[8];
            uniform float uVapAlpha[8];
            uniform int   uStarCount;
            uniform vec2  uStarPos[8];
            uniform float uStarSize[8];
            uniform float uStarAlpha[8];
            uniform float uStarDepth[8];

            
            uniform sampler2D uDepthTex;
            uniform int   uUseDepth;
            uniform vec2  uScreen;
            uniform float uProj22;
            uniform float uProj32;

            in vec2 vUv;
            out vec4 fragColor;

            
            
            float sceneViewDepth() {
                if (uUseDepth == 0) return 1.0e30;
                float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;
                if (sampleD >= 0.99999) return 1.0e30;
                float zNdc = sampleD * 2.0 - 1.0;
                float denom = zNdc + uProj22;
                if (abs(denom) < 1.0e-5) return 1.0e30;
                return uProj32 / denom;
            }

            
            
            bool hiddenBehindScene(float rayDistance, vec3 rd) {
                float scene = sceneViewDepth();
                if (scene >= 1.0e29) return false;
                float viewDepth = rayDistance * max(dot(rd, uCamForward), 1.0e-3);
                return viewDepth > scene + 0.30 + 0.0020 * scene;
            }

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 rd = normalize(uCamForward
                        + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                        + uCamUp * (ndc.y * uTanHalfFov));

                vec3 accum = vec3(0.0);

                for (int i = 0; i < 8; i++) {
                    if (i >= uCount) break;
                    float len = max(uLen[i], 0.5);
                    float rad = max(uRadius[i], 0.05);
                    vec3 o = uOrigin[i];
                    vec3 a = uAxis[i];

                    
                    
                    float dOD = dot(o, rd);
                    float dOA = dot(o, a);
                    float bb = dot(rd, a);
                    float ee = 1.0 - bb * bb;
                    float s = ee > 1.0e-4 ? (dOD * bb - dOA) / ee : 0.0;
                    s = clamp(s, 0.0, len);
                    float t = dOD + s * bb;
                    if (t > 0.05 && !hiddenBehindScene(t, rd)) {
                        float x = s / len;
                        vec3 hit = rd * t;
                        vec3 axisPoint = o + a * s;
                        float d = length(hit - axisPoint);
                        float r = rad * (0.85 + 2.1 * x) * (1.0 - 0.30 * x * x);
                        
                        float rp = max(r, t * 0.0016);
                        float core = exp(-(d * d) / (rp * rp) * 2.4);
                        float env = pow(1.0 - x, 1.35);
                        
                        env *= 0.80 + 0.20 * sin(x * 22.0 - uTime * 14.0);
                        vec3 cold = vec3(0.40, 0.66, 1.0);
                        vec3 hot = vec3(1.0, 0.97, 0.92);
                        vec3 col = mix(hot, cold, pow(x, 0.55));
                        col = mix(col, vec3(1.0, 0.48, 0.14), uBurn[i] * 0.75);
                        accum += col * core * env * uIntensity[i];
                    }

                    
                    
                    if (uBurn[i] > 0.01) {
                        vec3 c = uCenter[i];
                        float tc = max(dot(c, rd), 0.0);
                        if (tc > 0.0 && !hiddenBehindScene(tc, rd)) {
                        float d = length(rd * tc - c);
                        float rr = max(2.4, tc * 0.0028);
                        float glow = exp(-(d * d) / (rr * rr) * 2.2)
                                + 0.55 * exp(-(d * d) / (rr * rr * 9.0) * 2.2);
                        float flicker = 0.85 + 0.15 * sin(uTime * 37.0 + float(i) * 1.7);
                        accum += vec3(1.0, 0.94, 0.84) * glow * uBurn[i] * uIntensity[i] * 1.6 * flicker;
                        accum += vec3(1.0, 0.55, 0.22) * glow * 0.35 * uBurn[i];
                        }
                    }
                }

                
                for (int i = 0; i < 8; i++) {
                    if (i >= uVapCount) break;
                    vec3 c = uVapPos[i];
                    float tc = max(dot(c, rd), 0.0);
                    if (tc <= 0.0 || hiddenBehindScene(tc, rd)) continue;
                    float d = length(rd * tc - c);
                    float rr = max(uVapRadius[i], tc * 0.0022);
                    float glow = exp(-(d * d) / (rr * rr) * 1.8);
                    accum += vec3(0.82, 0.90, 1.0) * glow * uVapAlpha[i];
                }

                
                
                
                for (int i = 0; i < 8; i++) {
                    if (i >= uStarCount) break;
                    
                    float scene = sceneViewDepth();
                    if (scene < 1.0e29 && uStarDepth[i] > scene + 0.35 + 0.0020 * scene) continue;
                    vec2 d = (vUv - uStarPos[i]) * vec2(uAspect, 1.0) * uStarSize[i];
                    float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);
                    float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);
                    float core = exp(-dot(d, d) * 2000.0);
                    accum += vec3(0.74, 0.88, 1.0) * (core * 2.6 + ax + ay) * uStarAlpha[i];
                }

                fragColor = vec4(accum, 1.0);
            }
            """;

    private static int program = -1;
    private static int vao = -1;
    private static int uCamRight = -1;
    private static int uCamUp = -1;
    private static int uCamForward = -1;
    private static int uTanHalfFov = -1;
    private static int uAspect = -1;
    private static int uTime = -1;
    private static int uCount = -1;
    private static int uOrigin = -1;
    private static int uAxis = -1;
    private static int uCenter = -1;
    private static int uLen = -1;
    private static int uRadius = -1;
    private static int uIntensity = -1;
    private static int uBurn = -1;
    private static int uVapCount = -1;
    private static int uVapPos = -1;
    private static int uVapRadius = -1;
    private static int uVapAlpha = -1;
    private static int uStarCount = -1;
    private static int uStarPos = -1;
    private static int uStarSizeLoc = -1;
    private static int uStarAlpha = -1;
    private static int uStarDepth = -1;
    private static int uDepthTex = -1;
    private static int uUseDepth = -1;
    private static int uScreen = -1;
    private static int uProj22 = -1;
    private static int uProj32 = -1;
    private static boolean failed;

    private static final List<ContrailRenderer.RemoteFxState> STATES = new ArrayList<>();
    private static long lastFrameNanos;
    





    private static volatile long lastEffectMs;

    
    public static boolean remoteEffectsRecent() {
        return System.currentTimeMillis() - lastEffectMs < 150L;
    }
    
    private static final java.util.Map<Integer, OdSmooth> OD_SMOOTH = new java.util.HashMap<>();
    
    private static final java.util.Map<Integer, Boolean> OD_EXIT_SOUNDED = new java.util.HashMap<>();

    private static final class OdSmooth {
        net.minecraft.world.phys.Vec3 head;
        final Vector3f axis = new Vector3f(0.0F, 0.0F, 1.0F);
        float localElapsed;
        boolean init;
    }
    private static final List<ContrailRenderer.RemoteFxState> NEAR = new ArrayList<>();

    private static final float[] ORIGINS = new float[MAX_REMOTES * 3];
    private static final float[] AXES = new float[MAX_REMOTES * 3];
    private static final float[] CENTERS = new float[MAX_REMOTES * 3];
    private static final float[] LENS = new float[MAX_REMOTES];
    private static final float[] RADII = new float[MAX_REMOTES];
    private static final float[] INTENSITIES = new float[MAX_REMOTES];
    private static final float[] BURNS = new float[MAX_REMOTES];
    private static final float[] STAR_POS = new float[MAX_REMOTES * 2];
    private static final float[] STAR_SIZES = new float[MAX_REMOTES];
    private static final float[] STAR_ALPHAS = new float[MAX_REMOTES];
    
    private static final float[] STAR_DEPTH = new float[MAX_REMOTES];
    
    private static int sceneDepthTexture = -1;
    private static int sceneDepthWidth = 1;
    private static int sceneDepthHeight = 1;

    
    private static final class Vapour {
        final double x;
        final double y;
        final double z;
        final long bornMs;
        final float peak;
        final float durationMs;
        final float size;

        Vapour(double x, double y, double z, long bornMs, float peak, float durationMs, float size) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.bornMs = bornMs;
            this.peak = peak;
            this.durationMs = durationMs;
            this.size = size;
        }
    }

    private static final List<Vapour> VAPOURS = new ArrayList<>();

    public RemoteFxRenderer() {
    }

    
    public static void acceptFxEvent(int senderId, int type, double x, double y, double z,
                                     float ax, float ay, float az, float a, float b, float c) {
        if (type != ContrailNetwork.FXE_VAPOUR) {
            return;
        }
        
        VAPOURS.add(new Vapour(x, y, z, System.currentTimeMillis(), a,
                Math.max(0.05F, b) * 1000.0F, Math.max(0.05F, c)));
        while (VAPOURS.size() > MAX_VAPOURS) {
            VAPOURS.remove(0);
        }
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options == null) {
            VAPOURS.clear();
            return;
        }
        long nowMs = System.currentTimeMillis();
        VAPOURS.removeIf(vapour -> nowMs - vapour.bornMs > vapour.durationMs);
        long frameNanos = System.nanoTime();
        float frameDt = lastFrameNanos == 0L ? 0.016F
                : Math.min(0.12F, Math.max(0.001F, (frameNanos - lastFrameNanos) / 1.0E9F));
        lastFrameNanos = frameNanos;
        ContrailRenderer.collectRemoteFx(STATES, frameDt);
        if (STATES.isEmpty() && VAPOURS.isEmpty()) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        if (!ensureInitialized()) {
            return;
        }

        
        
        
        sceneDepthTexture = ContrailRenderer.requestEffectSceneDepth(mc);
        sceneDepthWidth = ContrailRenderer.effectDepthWidth();
        sceneDepthHeight = ContrailRenderer.effectDepthHeight();
        AfterburnerFx.setRemoteSceneDepth(sceneDepthTexture, sceneDepthWidth, sceneDepthHeight);

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        double time = mc.level.getGameTime() + event.getPartialTick();

        NEAR.clear();
        for (ContrailRenderer.RemoteFxState state : STATES) {
            if (NEAR.size() >= MAX_REMOTES) {
                break;
            }
            double dx = state.x - camPos.x;
            double dy = state.y - camPos.y;
            double dz = state.z - camPos.z;
            if (dx * dx + dy * dy + dz * dz <= REAL_DISTANCE * REAL_DISTANCE) {
                NEAR.add(state);
            }
        }

        
        if (!NEAR.isEmpty() && AfterburnerFx.beginRemotePass()) {
            Vector3f worldForward = new Vector3f(camera.getLookVector());
            Vector3f worldUp = new Vector3f(camera.getUpVector());
            Vector3f worldRight = new Vector3f(camera.getLeftVector()).negate();
            try {
                for (ContrailRenderer.RemoteFxState state : NEAR) {
                    if ((state.fxFlags & ContrailNetwork.FX_UNIT) == 0 || !state.hasAttitude) {
                        continue;
                    }
                    boolean overdrive = (state.fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0;
                    float plume = Math.max(0.0F, Math.min(1.0F, state.plume));
                    float reveal = Math.max(0.0F, Math.min(1.0F, state.reveal));
                    if (overdrive || (plume < 0.01F && reveal < 0.01F)) {
                        
                        continue;
                    }
                    
                    
                    if (ContrailRenderer.lineOfSightBlocked(mc, camPos,
                            new Vec3(state.x, state.y, state.z))) {
                        continue;
                    }
                    AfterburnerFx.drawRemoteFx(mc, camPos, state.x, state.y, state.z,
                            new Quaternionf(state.attitude), plume, reveal, 1.5F, false,
                            worldForward, worldUp, worldRight, time);
                }
            } finally {
                AfterburnerFx.endRemotePass();
            }
        }

        
        
        
        
        
        java.util.Set<Integer> activeOd = new java.util.HashSet<>();
        for (ContrailRenderer.RemoteFxState state : STATES) {
            if (state.odRamp <= 0.004F) {
                continue;
            }
            OdSmooth smooth = OD_SMOOTH.get(state.entityId);
            if (state.odElapsed < 0.0F && smooth == null) {
                continue;
            }
            Vector3f forward;
            Vector3f up;
            if (state.hasAttitude) {
                Quaternionf attitude = new Quaternionf(state.attitude);
                forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
                up = attitude.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
            } else {
                float yawRad = (float) Math.toRadians(state.yaw);
                forward = new Vector3f((float) -Math.sin(yawRad), 0.0F, (float) Math.cos(yawRad));
                up = new Vector3f(0.0F, 1.0F, 0.0F);
            }
            
            
            Vec3 axis = new Vec3(forward.x, forward.y, forward.z);
            if (state.odPath != null && state.odPath.size() >= 2) {
                Vec3 a = state.odPath.get(state.odPath.size() - 2);
                Vec3 b = state.odPath.get(state.odPath.size() - 1);
                Vec3 delta = b.subtract(a);
                if (delta.lengthSqr() > 1.0E-6D) {
                    axis = delta.normalize();
                }
            }
            Vec3 head = new Vec3(state.x + axis.x * 1.2D + up.x * 0.35D,
                    state.y + axis.y * 1.2D + up.y * 0.35D,
                    state.z + axis.z * 1.2D + up.z * 0.35D);
            double odDistance = Math.sqrt((state.x - camPos.x) * (state.x - camPos.x)
                    + (state.y - camPos.y) * (state.y - camPos.y)
                    + (state.z - camPos.z) * (state.z - camPos.z));
            if (odDistance > MAX_EFFECT_DISTANCE) {
                continue;
            }
            float scale = state.odScale > 1.0E-4F ? state.odScale : OdMeteorFx.currentScale();
            
            
            double odReference = Math.max(2.0D, state.odCamDist);
            float odGain = (float) Math.max(1.0D, Math.min(10.0D, odDistance / odReference));
            if (smooth == null) {
                smooth = new OdSmooth();
                OD_SMOOTH.put(state.entityId, smooth);
            }
            if (!smooth.init) {
                smooth.head = head;
                smooth.axis.set(axis.x, axis.y, axis.z);
                smooth.localElapsed = Math.max(0.0F, state.odElapsed);
                smooth.init = true;
            } else {
                float alpha = 1.0F - (float) Math.exp(-Math.max(0.001F, frameDt) * 18.0F);
                smooth.head = new Vec3(smooth.head.x + (head.x - smooth.head.x) * alpha,
                        smooth.head.y + (head.y - smooth.head.y) * alpha,
                        smooth.head.z + (head.z - smooth.head.z) * alpha);
                smooth.axis.lerp(new Vector3f((float) axis.x, (float) axis.y, (float) axis.z), alpha);
                if (smooth.axis.lengthSquared() < 1.0E-6F) {
                    smooth.axis.set((float) axis.x, (float) axis.y, (float) axis.z);
                } else {
                    smooth.axis.normalize();
                }
                smooth.localElapsed += Math.max(0.0F, frameDt);
                if (state.odElapsed >= 0.0F) {
                    float diff = state.odElapsed - smooth.localElapsed;
                    if (Math.abs(diff) > 0.30F) {
                        smooth.localElapsed = state.odElapsed;
                    } else {
                        smooth.localElapsed += diff * Math.min(1.0F, frameDt * 8.0F);
                    }
                }
            }
            float elapsed = Math.max(0.0F, smooth.localElapsed);
            float meteorTime = Math.max(0.0F, elapsed - 3.0F);
            Vec3 smoothAxis = new Vec3(smooth.axis.x, smooth.axis.y, smooth.axis.z);
            activeOd.add(state.entityId);
            
            
            if (elapsed >= OdMeteorFx.flashSeconds()) {
                if (OD_EXIT_SOUNDED.put(state.entityId, Boolean.TRUE) == null) {
                    RemoteAudioCue.playOdExit(smooth.head.x, smooth.head.y, smooth.head.z);
                    ContrailRenderer.logRemoteFx("remote_od_exit d=" + fmt(odDistance)
                            + " gain=" + fmt(odGain) + " elapsed=" + fmt(elapsed));
                }
            } else {
                OD_EXIT_SOUNDED.remove(state.entityId);
            }
            
            
            if (ContrailRenderer.lineOfSightBlocked(mc, camPos, smooth.head)) {
                continue;
            }
            ContrailRenderer.logRemoteFx("remote_od_meteor d=" + fmt(odDistance) + " gain=" + fmt(odGain)
                    + " ramp=" + fmt(state.odRamp) + " elapsed=" + fmt(elapsed)
                    + " trail=" + (state.odPath == null ? 0 : state.odPath.size())
                    + " occ=" + sceneDepthTexture + (ContrailRenderer.effectDepthActive() ? " on" : " off")
                    + " size=" + sceneDepthWidth + "x" + sceneDepthHeight);
            OdMeteorFx.setRemoteSceneDepth(sceneDepthTexture, sceneDepthWidth, sceneDepthHeight);
            
            
            
            
            
            float flashAge = elapsed - OdMeteorFx.flashSeconds();
            float flashGrowth = 1.0F;
            if (flashAge >= 0.0F && flashAge < 1.2F) {
                flashGrowth = (float) Math.max(1.0D, Math.min(60.0D, odDistance / 2000.0D));
            }
            float renderGain = odGain * flashGrowth;
            
            
            
            
            float rayScale = (float) Math.max(1.0D, Math.min(40000.0D, odDistance / 6000.0D * flashGrowth));
            OdMeteorFx.renderRemote(mc, smooth.head, smoothAxis, meteorTime, state.odRamp, elapsed, scale,
                    renderGain, 0.0F, state.hasAttitude ? new Quaternionf(state.attitude) : null, rayScale);
        }
        if (!OD_SMOOTH.isEmpty()) {
            OD_SMOOTH.keySet().removeIf(id -> !activeOd.contains(id));
        }
        if (!OD_EXIT_SOUNDED.isEmpty()) {
            OD_EXIT_SOUNDED.keySet().removeIf(id -> !activeOd.contains(id));
        }        
        
        
        int count = 0;
        int starCount = 0;
        StringBuilder probe = new StringBuilder();
        Vector3f starForward = new Vector3f(camera.getLookVector());
        Vector3f starUp = new Vector3f(camera.getUpVector());
        Vector3f starRight = new Vector3f(camera.getLeftVector()).negate();
        float starTanHalf = 1.0F / Math.max(RenderSystem.getProjectionMatrix().m11(), 1.0E-4F);
        float starAspect = mc.getWindow().getWidth()
                / (float) Math.max(1, mc.getWindow().getHeight());
        for (ContrailRenderer.RemoteFxState state : STATES) {
            if (starCount >= MAX_REMOTES) {
                break;
            }
            float progress = state.countdownProgress;
            if (progress < 0.0F || progress >= 1.0F) {
                continue;
            }
            Vec3 anchor = ContrailRenderer.remoteChargeAnchor(state.entityId, event.getPartialTick());
            if (anchor == null) {
                continue;
            }
            if (ContrailRenderer.lineOfSightBlocked(mc, camPos, anchor)) {
                continue;
            }
            double rx = anchor.x - camPos.x;
            double ry = anchor.y - camPos.y;
            double rz = anchor.z - camPos.z;
            double starDistance = Math.sqrt(rx * rx + ry * ry + rz * rz);
            if (starDistance > MAX_EFFECT_DISTANCE) {
                continue;
            }
            float z = (float) (rx * starForward.x + ry * starForward.y + rz * starForward.z);
            if (z <= 0.1F) {
                continue;
            }
            float nx = (float) (rx * starRight.x + ry * starRight.y + rz * starRight.z)
                    / (z * starTanHalf * starAspect);
            float ny = (float) (rx * starUp.x + ry * starUp.y + rz * starUp.z) / (z * starTanHalf);
            float u = nx * 0.5F + 0.5F;
            float v = ny * 0.5F + 0.5F;
            if (u < -0.5F || u > 1.5F || v < -0.5F || v > 1.5F) {
                continue;
            }
            
            
            
            double reference = Math.max(2.0D, state.odCamDist);
            float starGain = (float) Math.max(1.0D, Math.min(10.0D, starDistance / reference));
            float screenScale = starGain * (float) reference / (float) Math.max(starDistance, 0.001D);
            float starConfigSize = FxConfig.SPEC.isLoaded()
                    ? FxConfig.FOCUS_STAR_SIZE.get().floatValue() : 1.15F;
            STAR_POS[starCount * 2] = u;
            STAR_POS[starCount * 2 + 1] = v;
            STAR_SIZES[starCount] = starConfigSize / Math.max(screenScale, 0.001F);
            float starAnim = 0.70F + 0.30F * Math.min(1.0F, progress / 0.85F);
            float twinkle = 0.5F + 0.5F * (float) Math.sin((mc.level.getGameTime()
                    + event.getPartialTick()) * 0.9F);
            starAnim *= 0.50F + 0.50F * twinkle;
            STAR_ALPHAS[starCount] = 1.75F * starAnim * (1.0F + progress * 1.8F);
            STAR_DEPTH[starCount] = z;
            if (probe.length() < 140) {
                if (probe.length() > 0) {
                    probe.append(" | ");
                }
                probe.append("cd=").append(fmt(progress))
                        .append(" d=").append(fmt(starDistance))
                        .append(" gain=").append(fmt(starGain));
            }
            ++starCount;
        }
        float[] vapPos = new float[MAX_VAPOURS * 3];
        float[] vapRadius = new float[MAX_VAPOURS];
        float[] vapAlpha = new float[MAX_VAPOURS];
        int vapCount = 0;
        for (Vapour vapour : VAPOURS) {
            if (vapCount >= MAX_VAPOURS) {
                break;
            }
            float age = (nowMs - vapour.bornMs) / vapour.durationMs;
            if (age < 0.0F || age > 1.0F) {
                continue;
            }
            double vapourDistance = Math.sqrt((vapour.x - camPos.x) * (vapour.x - camPos.x)
                    + (vapour.y - camPos.y) * (vapour.y - camPos.y)
                    + (vapour.z - camPos.z) * (vapour.z - camPos.z));
            
            
            if (vapourDistance > 20000.0D) {
                continue;
            }
            if (ContrailRenderer.lineOfSightBlocked(mc, camPos,
                    new Vec3(vapour.x, vapour.y, vapour.z))) {
                continue;
            }
            float vapourGain = (float) Math.max(1.0D, Math.min(5.0D, vapourDistance / 24.0D));
            float envelope = (1.0F - age) * (1.0F - age);
            vapPos[vapCount * 3] = (float) (vapour.x - camPos.x);
            vapPos[vapCount * 3 + 1] = (float) (vapour.y - camPos.y);
            vapPos[vapCount * 3 + 2] = (float) (vapour.z - camPos.z);
            vapRadius[vapCount] = vapour.size * (1.2F + 7.0F * age) * vapourGain;
            vapAlpha[vapCount] = vapour.peak * envelope * 0.75F;
            ++vapCount;
        }

        if (count == 0 && vapCount == 0 && starCount == 0) {
            return;
        }
        lastEffectMs = nowMs;
        ContrailRenderer.logRemoteFx("remote_fx stars=" + starCount + " vapours=" + vapCount + " " + probe);

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int previousTexture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(previousActiveTexture);

        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);

            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao);
            GL20.glUniform1i(uCount, count);
            GL20.glUniform1f(uTime, (float) (time * 0.05D));
            GL20.glUniform3fv(uOrigin, ORIGINS);
            GL20.glUniform3fv(uAxis, AXES);
            GL20.glUniform3fv(uCenter, CENTERS);
            GL20.glUniform1fv(uLen, LENS);
            GL20.glUniform1fv(uRadius, RADII);
            GL20.glUniform1fv(uIntensity, INTENSITIES);
            GL20.glUniform1fv(uBurn, BURNS);
            GL20.glUniform1i(uVapCount, vapCount);
            GL20.glUniform1i(uStarCount, starCount);
            if (starCount > 0) {
                GL20.glUniform2fv(uStarPos, STAR_POS);
                GL20.glUniform1fv(uStarSizeLoc, STAR_SIZES);
                GL20.glUniform1fv(uStarAlpha, STAR_ALPHAS);
                GL20.glUniform1fv(uStarDepth, STAR_DEPTH);
            }
            if (vapCount > 0) {
                GL20.glUniform3fv(uVapPos, vapPos);
                GL20.glUniform1fv(uVapRadius, vapRadius);
                GL20.glUniform1fv(uVapAlpha, vapAlpha);
            }
            RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward,
                    uTanHalfFov, uAspect);
            
            
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, sceneDepthTexture > 0 ? sceneDepthTexture : 0);
            GL20.glUniform1i(uDepthTex, 1);
            GL20.glUniform1i(uUseDepth, sceneDepthTexture > 0 ? 1 : 0);
            GL20.glUniform2f(uScreen, (float) sceneDepthWidth, (float) sceneDepthHeight);
            org.joml.Matrix4f projection = RenderSystem.getProjectionMatrix();
            GL20.glUniform1f(uProj22, projection.m22());
            GL20.glUniform1f(uProj32, projection.m32());

            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

            GL30.glBindVertexArray(0);
            GL20.glUseProgram(previousProgram);
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] remote fx draw failed", t);
        } finally {
            GL11.glDepthMask(depthMask);
            if (!blendWasEnabled) {
                GL11.glDisable(GL11.GL_BLEND);
            }
            if (depthWasEnabled) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            }
            if (cullWasEnabled) {
                GL11.glEnable(GL11.GL_CULL_FACE);
            }
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture1);
            GL13.glActiveTexture(previousActiveTexture);
            RenderSystem.setShader(() -> (ShaderInstance) null);
        }
    }

    private static String fmt(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private static boolean ensureInitialized() {
        if (program != -1) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SOURCE);
            int fragment = compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SOURCE);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
            }
            GL20.glDeleteShader(vertex);
            GL20.glDeleteShader(fragment);

            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            uTime = GL20.glGetUniformLocation(program, "uTime");
            uCount = GL20.glGetUniformLocation(program, "uCount");
            uOrigin = GL20.glGetUniformLocation(program, "uOrigin");
            uAxis = GL20.glGetUniformLocation(program, "uAxis");
            uCenter = GL20.glGetUniformLocation(program, "uCenter");
            uLen = GL20.glGetUniformLocation(program, "uLen");
            uRadius = GL20.glGetUniformLocation(program, "uRadius");
            uIntensity = GL20.glGetUniformLocation(program, "uIntensity");
            uBurn = GL20.glGetUniformLocation(program, "uBurn");
            uVapCount = GL20.glGetUniformLocation(program, "uVapCount");
            uVapPos = GL20.glGetUniformLocation(program, "uVapPos");
            uVapRadius = GL20.glGetUniformLocation(program, "uVapRadius");
            uVapAlpha = GL20.glGetUniformLocation(program, "uVapAlpha");
            uStarCount = GL20.glGetUniformLocation(program, "uStarCount");
            uStarPos = GL20.glGetUniformLocation(program, "uStarPos");
            uStarSizeLoc = GL20.glGetUniformLocation(program, "uStarSize");
            uStarAlpha = GL20.glGetUniformLocation(program, "uStarAlpha");
            uStarDepth = GL20.glGetUniformLocation(program, "uStarDepth");
            uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
            uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
            uScreen = GL20.glGetUniformLocation(program, "uScreen");
            uProj22 = GL20.glGetUniformLocation(program, "uProj22");
            uProj32 = GL20.glGetUniformLocation(program, "uProj32");

            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            GL30.glBindVertexArray(0);

            LOG.info("[projectmach] remote fx shader compiled (program {})", program);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] remote fx shader failed", t);
            return false;
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }
}
