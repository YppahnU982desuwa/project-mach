

































package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;
import dev.local.elytraflightfx.client.DabrBoost;
import dev.local.elytraflightfx.client.EffectAnchor;
import dev.local.elytraflightfx.client.EffectProbe;
import dev.local.elytraflightfx.client.EffectSpace;
import dev.local.elytraflightfx.client.Stage3Sequence;
import java.nio.ByteBuffer;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RawMeteorRenderer {
    private static final Logger LOG = LoggerFactory.getLogger((String)"ProjectMach");
    private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
    private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform float uTime;\nuniform float uIntensity;\nuniform float uFlow;\nuniform float uWhiten;\nuniform vec3  uFlameTint;\nuniform float uCone;\nuniform float uDensityMul;\nuniform float uDisk;\nuniform float uSeed;\nuniform float uTailSharpness;\nuniform float uHoleRadius;\nuniform float uHoleFeather;\nuniform float uHoleMin;\nuniform float uFirstPerson;\nuniform vec3  uSphereCentre;\nuniform float uSphereRadius;\nuniform float uSphereFeather;\nuniform float uSphereMin;\nuniform float uSphereStrength;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform vec3  uHead;\nuniform vec3  uAxis;\nuniform float uLength;\nuniform float uRadius;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash(vec3 p) {\n    p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));\n    p *= 17.0;\n    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));\n}\n\nfloat vnoise(vec3 x) {\n    vec3 i = floor(x);\n    vec3 f = fract(x);\n    f = f * f * (3.0 - 2.0 * f);\n    return mix(mix(mix(hash(i + vec3(0, 0, 0)), hash(i + vec3(1, 0, 0)), f.x),\n                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),\n               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),\n                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);\n}\n\nfloat fbm(vec3 p) {\n    float total = 0.0;\n    float amp = 0.55;\n    for (int i = 0; i < 3; i++) {\n        total += vnoise(p) * amp;\n        p *= 2.03;\n        amp *= 0.5;\n    }\n    return total;\n}\n\n// Teardrop for the meteor, straight cone for the condensation cloud.\nfloat envelope(float axial, float cone) {\n    if (axial < 0.0 || axial > 1.0) return 0.0;\n    float head = smoothstep(0.0, 0.05, axial);\n    // The tail exponent is the shape of the needle: a low value bulges the trail out and ends\n    // in a blunt stub, a high value keeps the body fat and then collapses into a point.\n    float teardrop = head * pow(1.0 - axial, uTailSharpness);\n    float conical = smoothstep(0.0, 0.03, axial) * pow(axial, 0.85);\n    return mix(teardrop, conical, cone);\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 centre = uHead - uAxis * (uLength * 0.45);\n    float bound = uLength * 0.55 + uRadius * 2.0;\n    vec3 toCentre = centre - uCamPos;\n    float tMid = dot(toCentre, rayDir);\n    float d2 = dot(toCentre, toCentre) - tMid * tMid;\n    if (d2 > bound * bound) {\n        fragColor = vec4(0.0);\n        return;\n    }\n    float halfSpan = sqrt(max(bound * bound - d2, 0.0));\n    float tStart = max(tMid - halfSpan, 0.0);\n    float tEnd = tMid + halfSpan;\n\n    vec3 helper = abs(uAxis.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);\n    vec3 b1 = normalize(cross(uAxis, helper));\n    vec3 b2 = cross(uAxis, b1);\n\n    const int STEPS = 56;\n    float stepLen = (tEnd - tStart) / float(STEPS);\n    float flow = uTime * uFlow;\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < STEPS; i++) {\n        float t = tStart + stepLen * (float(i) + 0.5);\n        vec3 p = uCamPos + rayDir * t;\n\n        vec3 rel = p - uHead;\n        float along = dot(rel, uAxis);\n        float lateral = length(rel - uAxis * along);\n        float axial = -along / uLength;\n\n        float density;\n\n        if (uDisk > 1.5) {\n            // Condensation cone. The old shape was a slab 5.4 blocks across and 2.4 thick, which\n            // reads as a sticker pasted on the aircraft: edge on there is nothing to see and\n            // face on it is a perfect disc. This is a shell that opens backwards from the nose,\n            // so the side view shows a cone with depth and the rear view shows a ring.\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float coneR = uRadius * pow(axial, 0.55);\n            if (coneR <= 0.001) continue;\n\n            float shellThick = max(coneR * 0.75, 0.36);\n            float shell = 1.0 - smoothstep(0.0, shellThick, abs(lateral - coneR));\n            // Hollow the axis out so the aircraft is framed, not buried.\n            shell *= smoothstep(0.02, 0.32, lateral / max(coneR, 1e-4));\n            if (shell <= 0.001) continue;\n\n            // Thin at the nose, then full almost all the way back and cut off at the tail, so the\n            // funnel stays wide enough to swallow the wings instead of pinching into a spike.\n            float taper = smoothstep(0.0, 0.08, axial) * (1.0 - smoothstep(0.72, 1.0, axial));\n\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n            float phase = axial * 2.6 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 2.4 + uSeed, sin(ang) * 2.4, phase))\n                         * fbm(vec3(cos(ang) * 5.2, sin(ang) * 5.2 + uSeed, phase * 2.1));\n\n            density = shell * taper * (0.50 + 1.05 * streak) * uDensityMul;\n            density = smoothstep(0.02, 0.46, density);\n        } else if (uDisk > 0.5) {\n            // Condensation disk: a slab perpendicular to the flight direction whose contents\n            // stream outwards from the centre; the rim is angle modulated so it is never a\n            // perfect circle.\n            float halfThick = uLength * 0.5;\n            if (abs(along) > halfThick) continue;\n            if (lateral > uRadius) continue;\n\n            float r01 = lateral / max(uRadius, 1e-4);\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n\n            float rimNoise = fbm(vec3(cos(ang) * 1.7 + uSeed, sin(ang) * 1.7, uSeed * 0.7));\n            float rimScale = 0.80 + 0.34 * rimNoise;\n            float rim = 1.0 - smoothstep(0.42 * rimScale, 1.02 * rimScale, r01);\n            if (rim <= 0.001) continue;\n\n            float slab = 1.0 - smoothstep(0.22, 1.0, abs(along) / max(halfThick, 1e-4));\n\n            float phase = r01 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 3.0 + uSeed, sin(ang) * 3.0, phase * 2.4))\n                         * fbm(vec3(cos(ang) * 6.5, sin(ang) * 6.5 + uSeed, phase * 5.0));\n\n            density = rim * rim * slab * (0.55 + 1.15 * streak) * uDensityMul;\n            density = smoothstep(0.03, 0.52, density);\n        } else {\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float radius = uRadius * envelope(axial, uCone);\n            if (radius <= 0.001) continue;\n            if (lateral > radius) continue;\n\n            float radial = 1.0 - lateral / radius;\n\n            vec3 lc = vec3(dot(rel, b1), dot(rel, b2), along);\n            vec3 q = vec3(lc.x * 2.6, lc.y * 2.6, lc.z * 0.55 + flow);\n            float warp = fbm(q * 0.7);\n            vec3 warped = q + vec3(warp * 1.3);\n            float streak = fbm(warped * 1.25) * fbm(warped * vec3(2.6, 2.6, 5.0));\n\n            density = radial * radial * streak * 2.4 * uDensityMul;\n            density *= smoothstep(0.0, 0.05, axial) * pow(1.0 - axial, 1.35);\n            density = smoothstep(0.04, 0.52, density);\n        }\n\n        // Stage 3 only: a spherical window around the pilot's body. A screen space hole cannot do\n        // this in third person - it would cut a disc out of whatever depth happened to sit behind\n        // it, not out of the fire wrapped around the body. This tests the world position of the\n        // sample instead, so the window is a real ball inside the volume and holds up from any\n        // camera angle.\n        if (uSphereStrength > 0.001) {\n            float sd = length(p - uSphereCentre);\n            float sph = smoothstep(uSphereRadius, uSphereRadius + uSphereFeather, sd);\n            density *= mix(1.0, mix(uSphereMin, 1.0, sph), uSphereStrength);\n        }\n\n        // Cockpit window. In first person this volume wraps around the camera, so the densest\n        // part of it sits exactly where the crosshair is. Instead of thinning the whole volume\n        // (which throws away the tension) this carves one feathered hole out of the centre of\n        // the screen: the fog still frames the view, it just stops covering it.\n        float screenR = length((vUv - 0.5) * vec2(uAspect, 1.0)) * 2.0;\n        float hole = smoothstep(uHoleRadius, uHoleRadius + uHoleFeather, screenR);\n        density *= mix(1.0, mix(uHoleMin, 1.0, hole), uFirstPerson);\n\n        if (density <= 0.002) continue;\n\n        float heat = clamp(density * 1.7, 0.0, 1.0);\n        // Everything from the theme colour: dark rim, saturated body, then a hot core pulled\n        // most of the way to white. Keeping that three step relationship is what lets an\n        // arbitrary pick still read as fire.\n        vec3 tint = uFlameTint;\n        vec3 colour = mix(tint * 0.30, tint * 1.05, smoothstep(0.10, 0.55, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.62), smoothstep(0.55, 0.86, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.93), smoothstep(0.86, 1.0, heat));\n\n        colour = mix(colour, vec3(0.88, 0.90, 0.94), uWhiten);\n\n        accum += colour * density * stepLen;\n    }\n\n    accum *= uIntensity;\n    fragColor = vec4(accum, 1.0);\n}\n";
    private static final String ABERRATION_FRAGMENT_SOURCE = "#version 150\n\nuniform sampler2D uScene;\nuniform float uAberration;\nuniform float uGrain;\nuniform float uSeed;\nuniform vec2  uRes;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash12(vec2 p) {\n    vec3 p3 = fract(vec3(p.xyx) * 0.1031);\n    p3 += dot(p3, p3.yzx + 33.33);\n    return fract((p3.x + p3.y) * p3.z);\n}\n\nvoid main() {\n    vec2 dir = vUv - 0.5;\n    float r = length(dir);\n    float k = uAberration * (0.22 + r * 1.9) * 0.020;\n    vec2 off = dir * k;\n    vec3 c;\n    c.r = texture(uScene, vUv + off).r;\n    c.g = texture(uScene, vUv).g;\n    c.b = texture(uScene, vUv - off).b;\n    // Film grain, reseeded once per frame. It rides the aberration pass so the stage 3 look\n    // still costs a single full screen draw instead of two.\n    if (uGrain > 0.0) {\n        float n = hash12(vUv * uRes + uSeed) - 0.5;\n        c += n * uGrain;\n    }\n    fragColor = vec4(c, 1.0);\n}\n";
    private static int program = -1;
    private static int vao = -1;
    private static int uTime = -1;
    private static int uIntensity = -1;
    private static int uFlow = -1;
    private static int uWhiten = -1;
    private static int uFlameTint = -1;
    private static int uCone = -1;
    private static int uDensityMul = -1;
    private static int uDisk = -1;
    private static int uSeed = -1;
    private static int uTailSharpness = -1;
    private static int uHoleRadius = -1;
    private static int uHoleFeather = -1;
    private static int uHoleMin = -1;
    private static int uFirstPerson = -1;
    private static int uSphereCentre = -1;
    private static int uSphereRadius = -1;
    private static int uSphereFeather = -1;
    private static int uSphereMin = -1;
    private static int uSphereStrength = -1;
    private static int uCamPos = -1;
    private static int uCamRight = -1;
    private static int uCamUp = -1;
    private static int uCamForward = -1;
    private static int uTanHalfFov = -1;
    private static int uAspect = -1;
    private static int uHead = -1;
    private static int uAxis = -1;
    private static int uLength = -1;
    private static int uRadius = -1;
    private static int aberrationProgram = -1;
    private static int uScene = -1;
    private static int uAberration = -1;
    private static int uGrain = -1;
    private static int uGrainSeed = -1;
    private static int uAberrationRes = -1;
    private static int aberrationTexture = -1;
    private static int aberrationWidth;
    private static int aberrationHeight;
    private static boolean failed;
    private static float fxRamp;
    private static final int FX_HOLD_FRAMES = 5;
    
    
    
    private static final int HANDOVER_START_TICKS = 297;
    private static float burnoutHandover;
    
    private static float airflowTint;
    
    private static float airflowWhiten = 1.0F;

    
    private static float stageTanHalf = 0.0F;
    private static float stage3Ramp;
    



    private static final boolean OD_METEOR_ARCHIVED = false;
    
    private static float odRamp;

    
    public static boolean odMeteorActive() {
        return odRamp > 0.004f;
    }


    
    private static float odExit = -1.0f;
    
    private static float odDim;
    
    private static float odTimeBase;
    private static boolean odWasBurning;
    private static final float OD_EXIT_SECONDS = 0.55f;
    
    private static final boolean OD_EXIT_ANIMATION = false;
    private static final float OD_FADE_IN_SECONDS = 0.7f;
    private static final float OD_FADE_OUT_SECONDS = 0.9f;
    private float fade;
    private float scale = 1.0f;
    private float whiten;
    private Vec3 smoothAxis;
    private static Vec3 lastFlameHead;
    private static Vec3 lastFlameAxis;
    private static final double AXIS_SMOOTHING = 0.45;
    private static final float[] KEY_T;
    private static final float[] KEY_SIZE;
    private static final float[] KEY_ALPHA;
    private static float vapourPeak;
    private static float vapourSize;
    private static float vapourAge;
    private static float vapourDuration;
    private static float vapourSeed;
    private static int vapourDelay;
    private static float vapourDelayPeak;
    private static float vapourDelayDuration;
    private static float vapourDelaySize;
    private static Vec3 vapourOffset;
    private static long lastFrameNanos;
    private static final Random RANDOM;
    private static RawMeteorRenderer INSTANCE;
    private static int previousProgram;
    private static boolean depthWasEnabled;
    private static boolean blendWasEnabled;
    private static boolean cullWasEnabled;

    public static Vec3 getFlameHead() {
        return lastFlameHead;
    }

    public static Vec3 getFlameAxis() {
        return lastFlameAxis;
    }

    

    public static float getStage3Ramp() {
        return stage3Ramp;
    }

    public RawMeteorRenderer() {
        INSTANCE = this;
    }

    public static void triggerVapour(float peak, float durationSeconds, float size) {
        vapourPeak = peak;
        vapourDuration = Math.max(0.05f, durationSeconds);
        vapourSize = size;
        vapourAge = 0.0f;
        vapourSeed = RANDOM.nextFloat() * 40.0f;
        vapourOffset = Vec3.ZERO;
        sendVapourToOtherPlayers(peak, durationSeconds, size);
    }

    




    private static void sendVapourToOtherPlayers(float peak, float durationSeconds, float size) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.getConnection() == null
                || mc.getConnection().getOnlinePlayers().size() <= 1) {
            return;
        }
        try {
            Vec3 motion = player.getDeltaMovement();
            Vec3 axis = motion.lengthSqr() > 1.0E-4D
                    ? motion.normalize() : player.getLookAngle().normalize();
            dev.local.elytraflightfx.network.ContrailNetwork.sendFxEvent(
                    dev.local.elytraflightfx.network.ContrailNetwork.FXE_VAPOUR,
                    player.getX(), player.getY() + 0.6D, player.getZ(),
                    (float) axis.x, (float) axis.y, (float) axis.z,
                    peak, durationSeconds, size);
        } catch (Throwable ignored) {
            
        }
    }

    public static void triggerVapourAround(float peak, float durationSeconds, float size, double radius) {
        RawMeteorRenderer.triggerVapour(peak, durationSeconds, size);
        vapourOffset = new Vec3((RANDOM.nextDouble() - 0.5) * 2.0 * radius, (RANDOM.nextDouble() - 0.5) * 2.0 * radius, (RANDOM.nextDouble() - 0.5) * 2.0 * radius);
    }

    public static void triggerVapourDelayed(int ticks, float peak, float durationSeconds, float size) {
        vapourDelay = Math.max(1, ticks);
        vapourDelayPeak = peak;
        vapourDelayDuration = Math.max(0.05f, durationSeconds);
        vapourDelaySize = size;
    }

    private static float sampleCurve(float[] values, float t) {
        if (t <= KEY_T[0]) {
            return values[0];
        }
        for (int i = 1; i < KEY_T.length; ++i) {
            if (!(t <= KEY_T[i])) continue;
            float span = KEY_T[i] - KEY_T[i - 1];
            float k = span <= 1.0E-5f ? 1.0f : (t - KEY_T[i - 1]) / span;
            return values[i - 1] + (values[i] - values[i - 1]) * k;
        }
        return values[values.length - 1];
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        boolean flameOn;
        Vec3 head;
        float targetScale;
        float targetIntensity;
        float whitenTarget;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!EffectOffsets.visible("odmeteor")
                && !(EffectEditMode.isActive() && EffectEditMode.isEditing("airflow"))) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || (mc.screen != null && !EffectEditMode.isActive()) || mc.isPaused()) {
            return;
        }
        stageTanHalf = 1.0F / Math.max(RenderSystem.getProjectionMatrix().m11(), 1.0E-4F);
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.0f : (float)(now - lastFrameNanos) / 1.0E9f;
        lastFrameNanos = now;
        dt = Math.min(Math.max(dt, 0.0f), 0.1f);
        boolean airflowEdit = EffectEditMode.isActive() && EffectEditMode.isEditing("airflow")
                && EffectEditMode.previewActive();
        boolean burning = Stage3Sequence.isBurning() || airflowEdit;
        boolean stage3 = DabrBoost.getStage() == 3;
        double speedNow = mc.player.getDeltaMovement().length();
        float time = (float)((double)((float)mc.level.getGameTime() + event.getPartialTick()) * 0.0166);
        float f = whitenTarget = burning ? 0.0f : 1.0f;
        
        
        
        
        if (!OD_METEOR_ARCHIVED) {
            if (burning) {
                if (!odWasBurning) {
                    odTimeBase = time;
                }
                odExit = -1.0f;
                odRamp = Math.min(1.0f, odRamp + dt / OD_FADE_IN_SECONDS);
            } else if (odRamp > 0.004f) {
                if (OD_EXIT_ANIMATION) {
                    if (odExit < 0.0f) {
                        odExit = 0.0f;
                    }
                    odExit += dt;
                    odRamp = 1.0f;
                    if (odExit >= OD_EXIT_SECONDS) {
                        odExit = -1.0f;
                        odRamp = 0.0f;
                    }
                } else {
                    
                    
                    
                    odExit = -1.0f;
                    odRamp = Math.max(0.0f, odRamp - dt / 0.60f);
                }
            } else {
                odExit = -1.0f;
                odRamp = Math.max(0.0f, odRamp - dt / OD_FADE_OUT_SECONDS);
            }
            updateOdDim(dt, burning);
            OdDimFilter.render(mc, odDim * OdDimFilter.brightnessScale(mc));
        }
        odWasBurning = burning;
        
        
        
        boolean firstPersonView = mc.options != null && mc.options.getCameraType().isFirstPerson();
        boolean meteorOn = !OD_METEOR_ARCHIVED && odRamp > 0.004f && !firstPersonView;
        if (meteorOn) {
            targetIntensity = 0.0f;
            targetScale = 1.0f;
        } else if (burning) {
            
            float mach = (float)(speedNow / 17.15);
            if (mach <= 2.5f) {
                float t = Math.min(1.0f, Math.max(0.0f, (mach - 2.0f) / 0.5f));
                targetIntensity = 0.16f + 0.12f * t;
                targetScale = 0.55f + 0.14f * t;
                whitenTarget = 1.0f;
            } else {
                float t = Math.min(1.0f, Math.max(0.0f, (mach - 2.5f) / 0.5f));
                targetIntensity = 0.28f + 0.72f * t;
                targetScale = 0.69f + 0.31f * t;
                whitenTarget = 1.0f - t;
            }
        } else if (DabrBoost.getStage() == 2) {
            float ramp = (float)Math.min(1.0, Math.max(0.0, (speedNow - 17.0) / 2.5));
            targetIntensity = 0.17f * ramp;
            targetScale = 0.32f;
        } else {
            targetIntensity = 0.0f;
            targetScale = 0.32f;
        }
        float fadeRate = targetIntensity > this.fade ? 0.06f : Math.min(1.0f, dt * 0.55f);
        this.fade += (targetIntensity - this.fade) * fadeRate;
        float scaleRate = targetScale > this.scale ? 0.03f : Math.min(1.0f, dt * 0.55f);
        this.scale += (targetScale - this.scale) * scaleRate;
        this.whiten += (whitenTarget - this.whiten) * 0.05f;
        if (burning) {
            stage3Ramp = Math.max(0.0f, Math.min(1.0f, this.fade));
        } else if ((stage3Ramp += (0.0f - stage3Ramp) * Math.min(1.0f, dt * 0.55f)) < 0.004f) {
            stage3Ramp = 0.0f;
        }
        
        if (burning) {
            fxRamp = Math.max(0.0f, Math.min(1.0f, this.fade));
        } else {
            fxRamp = Math.max(0.0f, fxRamp - dt * 4.5f);
        }
        if (vapourDelay > 0 && --vapourDelay == 0) {
            RawMeteorRenderer.triggerVapour(vapourDelayPeak, vapourDelayDuration, vapourDelaySize);
        }
        if (vapourPeak > 0.0f && (vapourAge += dt) >= vapourDuration) {
            vapourAge = 0.0f;
            vapourPeak = 0.0f;
        }
        if (airflowEdit) {
            
            float pulse = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(EffectEditMode.previewPhase("airflow")
                    * Math.PI * 2.0D));
            this.fade = Math.max(this.fade, 0.25f + 0.75f * pulse);
            this.scale = 0.85f;
            stage3Ramp = 0.6f;
        }
        if (this.fade <= 0.01f && vapourPeak <= 0.0f && odRamp <= 0.004f) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        if (!RawMeteorRenderer.ensureInitialized()) {
            return;
        }
        Vec3 velocity = mc.player.getDeltaMovement();
        if (velocity.length() < 0.5) {
            return;
        }
        Vec3 rawAxis = EffectAnchor.axis((LocalPlayer)mc.player, (Vec3)velocity);
        if (EffectAnchor.bodyFrame((LocalPlayer)mc.player)) {
            this.smoothAxis = rawAxis;
        } else if (this.smoothAxis == null) {
            this.smoothAxis = rawAxis;
        } else {
            this.smoothAxis = this.smoothAxis.scale(0.55).add(rawAxis.scale(0.45));
            this.smoothAxis = this.smoothAxis.length() < 1.0E-4 ? rawAxis : this.smoothAxis.normalize();
        }
        Vec3 axis = this.smoothAxis;
        lastFlameHead = head = EffectAnchor.origin((LocalPlayer)mc.player, (float)event.getPartialTick(), (double)0.35)
                .add(axis.scale(1.2)).add(EffectOffsets.worldOffset(mc.player, "airflow"));
        lastFlameAxis = axis;
        EffectProbe.recordWorld((String)"\u6c14\u6d41", (Vec3)head, (Vec3)axis);
        RawMeteorRenderer.beginPass();
        boolean stage3Flame = stage3 || airflowEdit;
        
        
        
        
        
        
        
        
        float handover = 0.0F;
        if (burning) {
            
            
            handover = Stage3Sequence.burnTicks() >= HANDOVER_START_TICKS ? 1.0F : 0.0F;
        } else if (DabrBoost.getStage() == DabrBoost.STAGE2) {
            handover = Math.max(0.0F, 1.0F - DabrBoost.burnoutDecelProgress());
        }
        burnoutHandover = handover;
        if (meteorOn) {
            
            OdMeteorFx.render(mc, event, head, axis, time - odTimeBase, odRamp, odExit);
        }
        boolean bl = flameOn = airflowEdit
                || (stage3Flame ? RawMeteorRenderer.effectEnabled(FxConfig.ENABLE_FIRE, true)
                        : RawMeteorRenderer.effectEnabled(FxConfig.ENABLE_AURA, true));
        if ((this.fade > 0.01f || burnoutHandover > 0.01f) && flameOn) {
            float auraScale = stage3Flame ? 1.0f : RawMeteorRenderer.auraSize();
            float auraOpacity = stage3Flame ? 1.0f : RawMeteorRenderer.auraDensity();
            float airflowLength = 19.0f * this.scale * auraScale
                    * (1.0f + (RawMeteorRenderer.trailLength() - 1.0f) * stage3Ramp)
                    * (1.0f + 0.50f * handover);                
            float airflowRadius = 3.2f * this.scale * auraScale * (1.0f + 0.08f * handover);
            
            
            float airflowIntensity = this.fade * (2.5f + 1.0f * stage3Ramp) * auraOpacity
                    + 1.30f * handover;
            airflowWhiten = this.whiten * (1.0f - 0.70f * handover);
            airflowTint = handover;
            this.drawVolume(mc, event, head, axis, time, airflowLength, airflowRadius, 48.0f, airflowWhiten,
                    airflowIntensity, 0.0f, 1.0f, 0.0f, 0.0f,
                    stage3Ramp * RawMeteorRenderer.sphereAmount());
            airflowWhiten = this.whiten;
            airflowTint = 0.0f;
        }
        if (vapourPeak > 0.0f && RawMeteorRenderer.effectEnabled(FxConfig.ENABLE_VAPOUR, true)) {
            float t = Math.min(1.0f, vapourAge / vapourDuration);
            float curveSize = RawMeteorRenderer.sampleCurve(KEY_SIZE, t);
            float curveAlpha = RawMeteorRenderer.sampleCurve(KEY_ALPHA, t);
            float intensity = vapourPeak * curveAlpha * 0.34f;
            if (intensity > 0.004f) {
                float size = vapourSize * curveSize;
                this.drawVolume(mc, event, head.add(vapourOffset), axis, time, 5.4f * size, 4.0f * size, 1.7f, 1.0f, intensity, 0.0f, 1.15f, 2.0f, vapourSeed, 0.0f);
            }
        }
        RawMeteorRenderer.endPass();
        this.drawAberration(mc);
    }

    private void drawVolume(Minecraft mc, RenderLevelStageEvent event, Vec3 head, Vec3 axis, float time, float length, float radius, float flow, float whitenAmount, float intensity, float coneShape, float densityMul, float disk, float seed, float sphereStrength) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        double camDist = camPos.distanceTo(head);
        float firstPerson = (float)Math.max(0.0, Math.min(1.0, (3.0 - camDist) / 1.5));
        Quaternionf localRotation = null;
        
        
        
        Vec3 localCamPos = Vec3.ZERO;
        Vec3 localHead = head;
        Vec3 localAxis = axis;
        Vec3 localBodyCentre = null;
        Vec3 bodyCentre = mc.player == null
                ? head
                : EffectAnchor.origin(mc.player, event.getPartialTick(), 0.9D);
        if (mc.player != null && EffectSpace.active((LocalPlayer)mc.player)) {
            localRotation = EffectSpace.rotation();
            Vec3 playerPos = mc.player.getPosition(event.getPartialTick());
            localCamPos = EffectSpace.toLocal((Quaternionf)localRotation, (Vec3)camPos.subtract(playerPos));
            localHead = EffectSpace.toLocal((Quaternionf)localRotation, (Vec3)head.subtract(playerPos));
            localAxis = EffectSpace.toLocal((Quaternionf)localRotation, (Vec3)axis);
            localBodyCentre = EffectSpace.toLocal((Quaternionf)localRotation, (Vec3)bodyCentre.subtract(playerPos));
            Vec3 localUp = EffectSpace.up();
            localHead = localUp.scale(0.35).add(localAxis.scale(1.2)).add(EffectOffsets.raw("airflow"));
            if (mc.options.getCameraType().isFirstPerson()) {
                localHead = localCamPos.add(localAxis.scale(2.0));
                localBodyCentre = localCamPos;
            }
        } else {
            localHead = head.subtract(camPos);
            localBodyCentre = bodyCentre.subtract(camPos);
        }
        GL20.glUseProgram((int)program);
        GL30.glBindVertexArray((int)vao);
        GL20.glUniform1f((int)uTime, (float)time);
        GL20.glUniform1f((int)uIntensity, (float)intensity);
        GL20.glUniform1f((int)uFlow, (float)flow);
        GL20.glUniform1f((int)uWhiten, (float)whitenAmount);
        float tintMix = airflowTint;
        GL20.glUniform3f((int)uFlameTint,
                (float) (RawMeteorRenderer.blueFlameR() + (1.00D - RawMeteorRenderer.blueFlameR()) * tintMix),
                (float) (RawMeteorRenderer.blueFlameG() + (0.55D - RawMeteorRenderer.blueFlameG()) * tintMix),
                (float) (RawMeteorRenderer.blueFlameB() + (0.18D - RawMeteorRenderer.blueFlameB()) * tintMix));
        GL20.glUniform1f((int)uCone, (float)coneShape);
        GL20.glUniform1f((int)uDensityMul, (float)densityMul);
        GL20.glUniform1f((int)uDisk, (float)disk);
        GL20.glUniform1f((int)uSeed, (float)seed);
        float sharpness = 2.35f + (RawMeteorRenderer.tailSharpness() - 2.35f) * stage3Ramp;
        GL20.glUniform1f((int)uTailSharpness, (float)sharpness);
        GL20.glUniform1f((int)uFirstPerson, (float)firstPerson);
        GL20.glUniform1f((int)uHoleRadius, (float)RawMeteorRenderer.holeRadius());
        GL20.glUniform1f((int)uHoleFeather, (float)RawMeteorRenderer.holeFeather());
        GL20.glUniform1f((int)uHoleMin, (float)RawMeteorRenderer.holeMin());
        GL20.glUniform1f((int)uSphereStrength, (float)(sphereStrength * (1.0f - firstPerson)));
        GL20.glUniform3f((int)uSphereCentre, (float)((float)localBodyCentre.x), (float)((float)localBodyCentre.y), (float)((float)localBodyCentre.z));
        GL20.glUniform1f((int)uSphereRadius, (float)RawMeteorRenderer.sphereRadius());
        GL20.glUniform1f((int)uSphereFeather, (float)RawMeteorRenderer.sphereFeather());
        GL20.glUniform1f((int)uSphereMin, (float)RawMeteorRenderer.sphereMin());
        GL20.glUniform3f((int)uCamPos, (float)((float)localCamPos.x), (float)((float)localCamPos.y), (float)((float)localCamPos.z));
        GL20.glUniform3f((int)uHead, (float)((float)localHead.x), (float)((float)localHead.y), (float)((float)localHead.z));
        GL20.glUniform3f((int)uAxis, (float)((float)localAxis.x), (float)((float)localAxis.y), (float)((float)localAxis.z));
        GL20.glUniform1f((int)uLength, (float)length);
        GL20.glUniform1f((int)uRadius, (float)radius);
        Matrix3f inverseViewRotation = new Matrix3f((Matrix3fc)RenderSystem.getInverseViewRotationMatrix());
        Vector3f camForward = inverseViewRotation.transform(new Vector3f(0.0f, 0.0f, -1.0f)).normalize();
        Vector3f camUp = inverseViewRotation.transform(new Vector3f(0.0f, 1.0f, 0.0f)).normalize();
        Vector3f camRight = inverseViewRotation.transform(new Vector3f(1.0f, 0.0f, 0.0f)).normalize();
        if (camForward.lengthSquared() < 0.5f) {
            camForward = new Vector3f((Vector3fc)camera.getLookVector());
            camUp = new Vector3f((Vector3fc)camera.getUpVector());
            camRight = new Vector3f((Vector3fc)camera.getLeftVector()).negate();
        }
        if (localRotation != null) {
            camForward = RawMeteorRenderer.localVector(localRotation, camForward);
            camUp = RawMeteorRenderer.localVector(localRotation, camUp);
            camRight = RawMeteorRenderer.localVector(localRotation, camRight);
        }
        RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect, mc);
        GL11.glDrawArrays((int)4, (int)0, (int)3);
    }

    private static boolean effectEnabled(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return !FxConfig.SPEC.isLoaded() || (Boolean)value.get() != false;
    }

    static float holeRadius() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_RADIUS.get()).floatValue() : 0.34f;
    }

    static float holeFeather() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_FEATHER.get()).floatValue() : 0.36f;
    }

    static float holeMin() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_MIN.get()).floatValue() : 0.15f;
    }

    private static float sphereRadius() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_RADIUS.get()).floatValue() : 1.45f;
    }

    private static float sphereFeather() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_FEATHER.get()).floatValue() : 0.25f;
    }

    private static float sphereMin() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_MIN.get()).floatValue() : 0.3f;
    }

    private static float sphereAmount() {
        if (!FxConfig.SPEC.isLoaded()) {
            return 1.0f;
        }
        return (Boolean)FxConfig.HOLE_SPHERE_ENABLED.get() != false ? 1.0f : 0.0f;
    }

    private static float auraSize() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.AURA_SIZE.get()).floatValue() : 1.0f;
    }

    private static float auraDensity() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.AURA_DENSITY.get()).floatValue() : 1.0f;
    }

    private static float tailSharpness() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.TAIL_SHARPNESS.get()).floatValue() : 4.2f;
    }

    private static float trailLength() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.TAIL_LENGTH.get()).floatValue() : 1.15f;
    }

    private static float aberration() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.ABERRATION.get()).floatValue() : 1.0f;
    }

    private static float grain() {
        return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.GRAIN.get()).floatValue() : 0.05f;
    }

    private static float blueFlame() {
        return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.BLUE_FLAME.get() != false ? 1.0f : 0.0f;
    }

    private static float blueFlameR() {
        return FxTheme.r();
    }

    private static float blueFlameG() {
        return FxTheme.g();
    }

    private static float blueFlameB() {
        return FxTheme.b();
    }

    private void drawAberration(Minecraft mc) {
        float amount = RawMeteorRenderer.aberration();
        if (amount <= 0.0f || fxRamp <= 0.02f || !RawMeteorRenderer.ensureAberrationTexture(mc)) {
            return;
        }
        int previous = GL11.glGetInteger((int)35725);
        boolean depthOn = GL11.glIsEnabled((int)2929);
        boolean blendOn = GL11.glIsEnabled((int)3042);
        GL11.glDisable((int)2929);
        GL11.glDisable((int)3042);
        GL20.glUseProgram((int)aberrationProgram);
        GL11.glBindTexture((int)3553, (int)aberrationTexture);
        GL11.glCopyTexSubImage2D((int)3553, (int)0, (int)0, (int)0, (int)0, (int)0, (int)aberrationWidth, (int)aberrationHeight);
        GL30.glBindVertexArray((int)vao);
        GL20.glUniform1i((int)uScene, (int)0);
        GL20.glUniform1f((int)uAberration, (float)(amount * fxRamp));
        GL20.glUniform1f((int)uGrain, (float)(RawMeteorRenderer.grain() * fxRamp));
        GL20.glUniform1f((int)uGrainSeed, (float)((float)(System.nanoTime() & 0xFFFFL) / 65535.0f));
        GL20.glUniform2f((int)uAberrationRes, (float)aberrationWidth, (float)aberrationHeight);
        GL11.glDrawArrays((int)4, (int)0, (int)3);
        GL30.glBindVertexArray((int)0);
        GL11.glBindTexture((int)3553, (int)0);
        GL20.glUseProgram((int)previous);
        if (blendOn) {
            GL11.glEnable((int)3042);
        }
        if (depthOn) {
            GL11.glEnable((int)2929);
        }
    }

    private static boolean ensureAberrationTexture(Minecraft mc) {
        RenderTarget target = mc.getMainRenderTarget();
        int w = target.width;
        int h = target.height;
        if (w <= 0 || h <= 0) {
            return false;
        }
        if (aberrationTexture >= 0 && w == aberrationWidth && h == aberrationHeight) {
            return true;
        }
        if (aberrationTexture >= 0) {
            GL11.glDeleteTextures((int)aberrationTexture);
        }
        aberrationTexture = GL11.glGenTextures();
        GL11.glBindTexture((int)3553, (int)aberrationTexture);
        GL11.glTexParameteri((int)3553, (int)10241, (int)9729);
        GL11.glTexParameteri((int)3553, (int)10240, (int)9729);
        GL11.glTexParameteri((int)3553, (int)10242, (int)33071);
        GL11.glTexParameteri((int)3553, (int)10243, (int)33071);
        GL11.glTexImage2D((int)3553, (int)0, (int)32856, (int)w, (int)h, (int)0, (int)6408, (int)5121, (ByteBuffer)null);
        GL11.glBindTexture((int)3553, (int)0);
        aberrationWidth = w;
        aberrationHeight = h;
        return true;
    }


    




    private static void updateOdDim(float dt, boolean burning) {
        if (burning) {
            odDim = Math.min(1.0f, odDim + dt / 0.30f);
        } else {
            odDim += (0.0f - odDim) * Math.min(1.0f, dt * 3.5f);
            if (odDim < 0.004f) {
                odDim = 0.0f;
            }
        }
    }
    private static void beginPass() {
        previousProgram = GL11.glGetInteger((int)35725);
        depthWasEnabled = GL11.glIsEnabled((int)2929);
        blendWasEnabled = GL11.glIsEnabled((int)3042);
        cullWasEnabled = GL11.glIsEnabled((int)2884);
        GL11.glDisable((int)2929);
        GL11.glDisable((int)2884);
        GL11.glEnable((int)3042);
        GL11.glBlendFunc((int)1, (int)1);
    }

    private static void endPass() {
        GL30.glBindVertexArray((int)0);
        GL20.glUseProgram((int)previousProgram);
        if (!blendWasEnabled) {
            GL11.glDisable((int)3042);
        }
        if (depthWasEnabled) {
            GL11.glEnable((int)2929);
        }
        if (cullWasEnabled) {
            GL11.glEnable((int)2884);
        }
        RenderSystem.setShader(() -> null);
    }

    static void uploadCameraBasis(Camera camera, Minecraft mc, int rightLoc, int upLoc, int forwardLoc, int tanLoc, int aspectLoc) {
        
        
        
        
        
        
        Vector3f realForward = new Vector3f();
        Vector3f realUp = new Vector3f();
        Vector3f realRight = new Vector3f();
        stageCameraBasis(realForward, realUp, realRight);
        RawMeteorRenderer.uploadCameraBasis(realForward, realUp, realRight, rightLoc, upLoc, forwardLoc, tanLoc, aspectLoc, mc);
    }

    
    static void stageCameraBasis(Vector3f forward, Vector3f up, Vector3f right) {
        Matrix3f inverseView = new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        forward.set(0.0F, 0.0F, -1.0F);
        up.set(0.0F, 1.0F, 0.0F);
        right.set(1.0F, 0.0F, 0.0F);
        inverseView.transform(forward);
        inverseView.transform(up);
        inverseView.transform(right);
        if (forward.lengthSquared() < 1.0E-6F || up.lengthSquared() < 1.0E-6F || right.lengthSquared() < 1.0E-6F) {
            forward.set(0.0F, 0.0F, -1.0F);
            up.set(0.0F, 1.0F, 0.0F);
            right.set(1.0F, 0.0F, 0.0F);
            return;
        }
        forward.normalize();
        up.normalize();
        right.normalize();
    }

    
    static float stageTanHalfFov() {
        return stageTanHalf;
    }

    static void uploadCameraBasis(Vector3f forward, Vector3f up, Vector3f right, int rightLoc, int upLoc, int forwardLoc, int tanLoc, int aspectLoc, Minecraft mc) {
        Matrix4f projection = new Matrix4f((Matrix4fc)RenderSystem.getProjectionMatrix());
        float tanHalfFov = 1.0f / Math.max(projection.m11(), 1.0E-4f);
        int width = Math.max(mc.getWindow().getWidth(), 1);
        int height = Math.max(mc.getWindow().getHeight(), 1);
        float aspect = (float)width / (float)height;
        GL20.glUniform3f((int)rightLoc, (float)right.x, (float)right.y, (float)right.z);
        GL20.glUniform3f((int)upLoc, (float)up.x, (float)up.y, (float)up.z);
        GL20.glUniform3f((int)forwardLoc, (float)forward.x, (float)forward.y, (float)forward.z);
        GL20.glUniform1f((int)tanLoc, (float)tanHalfFov);
        GL20.glUniform1f((int)aspectLoc, (float)aspect);
    }

    private static Vector3f localVector(Quaternionf rotation, Vector3f world) {
        Vec3 local = EffectSpace.toLocal((Quaternionf)rotation, (Vec3)new Vec3((double)world.x, (double)world.y, (double)world.z));
        return new Vector3f((float)local.x, (float)local.y, (float)local.z);
    }

    private static boolean ensureInitialized() {
        if (program != -1) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            int vertex = RawMeteorRenderer.compile(35633, VERTEX_SOURCE);
            int fragment = RawMeteorRenderer.compile(35632, FRAGMENT_SOURCE);
            program = GL20.glCreateProgram();
            GL20.glAttachShader((int)program, (int)vertex);
            GL20.glAttachShader((int)program, (int)fragment);
            GL20.glLinkProgram((int)program);
            if (GL20.glGetProgrami((int)program, (int)35714) == 0) {
                throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog((int)program));
            }
            GL20.glDeleteShader((int)vertex);
            GL20.glDeleteShader((int)fragment);
            uTime = GL20.glGetUniformLocation((int)program, (CharSequence)"uTime");
            uIntensity = GL20.glGetUniformLocation((int)program, (CharSequence)"uIntensity");
            uFlow = GL20.glGetUniformLocation((int)program, (CharSequence)"uFlow");
            uWhiten = GL20.glGetUniformLocation((int)program, (CharSequence)"uWhiten");
            uFlameTint = GL20.glGetUniformLocation((int)program, (CharSequence)"uFlameTint");
            uCone = GL20.glGetUniformLocation((int)program, (CharSequence)"uCone");
            uDensityMul = GL20.glGetUniformLocation((int)program, (CharSequence)"uDensityMul");
            uDisk = GL20.glGetUniformLocation((int)program, (CharSequence)"uDisk");
            uSeed = GL20.glGetUniformLocation((int)program, (CharSequence)"uSeed");
            uTailSharpness = GL20.glGetUniformLocation((int)program, (CharSequence)"uTailSharpness");
            uHoleRadius = GL20.glGetUniformLocation((int)program, (CharSequence)"uHoleRadius");
            uHoleFeather = GL20.glGetUniformLocation((int)program, (CharSequence)"uHoleFeather");
            uHoleMin = GL20.glGetUniformLocation((int)program, (CharSequence)"uHoleMin");
            uSphereCentre = GL20.glGetUniformLocation((int)program, (CharSequence)"uSphereCentre");
            uSphereRadius = GL20.glGetUniformLocation((int)program, (CharSequence)"uSphereRadius");
            uSphereFeather = GL20.glGetUniformLocation((int)program, (CharSequence)"uSphereFeather");
            uSphereMin = GL20.glGetUniformLocation((int)program, (CharSequence)"uSphereMin");
            uSphereStrength = GL20.glGetUniformLocation((int)program, (CharSequence)"uSphereStrength");
            uFirstPerson = GL20.glGetUniformLocation((int)program, (CharSequence)"uFirstPerson");
            uCamPos = GL20.glGetUniformLocation((int)program, (CharSequence)"uCamPos");
            uCamRight = GL20.glGetUniformLocation((int)program, (CharSequence)"uCamRight");
            uCamUp = GL20.glGetUniformLocation((int)program, (CharSequence)"uCamUp");
            uCamForward = GL20.glGetUniformLocation((int)program, (CharSequence)"uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation((int)program, (CharSequence)"uTanHalfFov");
            uAspect = GL20.glGetUniformLocation((int)program, (CharSequence)"uAspect");
            uHead = GL20.glGetUniformLocation((int)program, (CharSequence)"uHead");
            uAxis = GL20.glGetUniformLocation((int)program, (CharSequence)"uAxis");
            uLength = GL20.glGetUniformLocation((int)program, (CharSequence)"uLength");
            uRadius = GL20.glGetUniformLocation((int)program, (CharSequence)"uRadius");
            int aberrationVertex = RawMeteorRenderer.compile(35633, VERTEX_SOURCE);
            int aberrationFragment = RawMeteorRenderer.compile(35632, ABERRATION_FRAGMENT_SOURCE);
            aberrationProgram = GL20.glCreateProgram();
            GL20.glAttachShader((int)aberrationProgram, (int)aberrationVertex);
            GL20.glAttachShader((int)aberrationProgram, (int)aberrationFragment);
            GL20.glLinkProgram((int)aberrationProgram);
            if (GL20.glGetProgrami((int)aberrationProgram, (int)35714) == 0) {
                throw new IllegalStateException("aberration link failed: " + GL20.glGetProgramInfoLog((int)aberrationProgram));
            }
            GL20.glDeleteShader((int)aberrationVertex);
            GL20.glDeleteShader((int)aberrationFragment);
            uScene = GL20.glGetUniformLocation((int)aberrationProgram, (CharSequence)"uScene");
            uAberration = GL20.glGetUniformLocation((int)aberrationProgram, (CharSequence)"uAberration");
            uGrain = GL20.glGetUniformLocation((int)aberrationProgram, (CharSequence)"uGrain");
            uGrainSeed = GL20.glGetUniformLocation((int)aberrationProgram, (CharSequence)"uSeed");
            uAberrationRes = GL20.glGetUniformLocation((int)aberrationProgram, (CharSequence)"uRes");
            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray((int)vao);
            GL30.glBindVertexArray((int)0);
            LOG.info("[projectmach] volumetric shader compiled (program {})", (Object)program);
            return true;
        }
        catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] volumetric shader failed", t);
            return false;
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader((int)type);
        GL20.glShaderSource((int)shader, (CharSequence)source);
        GL20.glCompileShader((int)shader);
        if (GL20.glGetShaderi((int)shader, (int)35713) == 0) {
            throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog((int)shader));
        }
        return shader;
    }

    static {
        lastFlameHead = Vec3.ZERO;
        lastFlameAxis = new Vec3(0.0, 0.0, 1.0);
        KEY_T = new float[]{0.0f, 0.06f, 0.17f, 0.38f, 0.66f, 1.0f};
        KEY_SIZE = new float[]{0.16f, 0.6f, 1.0f, 0.7f, 0.36f, 0.12f};
        KEY_ALPHA = new float[]{0.0f, 0.66f, 1.0f, 0.55f, 0.2f, 0.0f};
        vapourSize = 1.0f;
        vapourDuration = 0.32f;
        vapourDelayDuration = 0.32f;
        vapourDelaySize = 0.62f;
        vapourOffset = Vec3.ZERO;
        RANDOM = new Random();
    }
}

