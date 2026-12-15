package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.util.Random;



















public class CountdownOverlay {

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("ProjectMach");

    private static final String VERTEX_SOURCE = """
            #version 150

            in vec2 aPos;
            out vec2 vUv;

            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
            """;

    private static final String FRAGMENT_SOURCE = """
            #version 150

            uniform vec2  uRes;
            uniform float uVignette;
            uniform float uFlash;
            uniform float uHalo;
            uniform float uStarStrength;
            uniform vec3  uStarA;
            uniform vec3  uStarB;
            uniform float uStarSize;
            uniform vec3  uFocus;
            uniform int   uMode;
            uniform sampler2D uScene;
            uniform float uMono;
            uniform float uSeed;
            uniform float uInkThreshold;
            uniform float uInkSoftness;
            uniform float uInkSmear;
            uniform float uInkContrast;
            uniform float uInkEdge;
            uniform float uInkEmit;
            uniform float uAlphaMask;
            uniform vec2  uModelCenter;
            uniform float uModelScale;            uniform float uInvert;
            uniform float uRayWidth;
            uniform float uRayRough;
            uniform float uFlare;
            uniform float uBodyMask;
            uniform float uSpin;
            uniform vec3  uTint;
            uniform float uStarFrame;
            uniform float uBodyYaw;

            in vec2 vUv;
            out vec4 fragColor;

            float L(vec2 uv) {
                return dot(texture(uScene, uv).rgb, vec3(0.299, 0.587, 0.114));
            }

            float sdSeg(vec2 p, vec2 a, vec2 b, float r) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0E-5), 0.0, 1.0);
                return length(pa - ba * h) - r;
            }

            
            float sdHumanoid(vec2 p) {
                vec2 d = abs(p - vec2(0.0, 0.10)) - vec2(0.115, 0.19);
                float body = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - 0.03;
                float head = length(p - vec2(0.0, 0.44)) - 0.105;
                float armL = sdSeg(p, vec2(-0.14, 0.26), vec2(-0.19, -0.02), 0.050);
                float armR = sdSeg(p, vec2(0.14, 0.26), vec2(0.19, -0.02), 0.050);
                float legL = sdSeg(p, vec2(-0.065, -0.10), vec2(-0.095, -0.46), 0.055);
                float legR = sdSeg(p, vec2(0.065, -0.10), vec2(0.095, -0.46), 0.055);
                return min(min(body, head), min(min(armL, armR), min(legL, legR)));
            }

            



            float M(vec2 uv) {
                if (uBodyMask > 0.5) {
                    vec2 p = (uv - uModelCenter) / max(uModelScale, 0.001);
                    p.y = -p.y;
                    float cs = cos(uBodyYaw), sn = sin(uBodyYaw);
                    p = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);
                    p.x *= uRes.x / max(uRes.y, 1.0);
                    float d = sdHumanoid(p);
                    return 1.0 - smoothstep(-0.006, 0.006, d);
                }
                vec2 probe = (1.0 / uRes) * 20.0;
                float la = 0.25 * (L(uv + vec2(probe.x, 0.0)) + L(uv - vec2(probe.x, 0.0))
                        + L(uv + vec2(0.0, probe.y)) + L(uv - vec2(0.0, probe.y)));
                float band = mix(0.006, 0.10, clamp(uInkThreshold, 0.0, 1.0));
                return 1.0 - smoothstep(la - band, la + band, L(uv));
            }

            float crossStar(vec2 d) {
                float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);
                float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);
                float core = exp(-dot(d, d) * 2000.0);
                return core * 2.6 + ax + ay;
            }

            float hash11(float p) {
                p = fract(p * 0.1031);
                p *= p + 33.33;
                p *= p + p;
                return fract(p);
            }

            vec3 starAt(vec3 p, float aspect) {
                if (p.z <= 0.0) {
                    return vec3(0.0);
                }
                vec2 d = (vUv - p.xy) * vec2(aspect, 1.0) * uStarSize;
                return vec3(0.74, 0.88, 1.0) * crossStar(d);
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);

                
                
                vec2 centre = uFocus.z > 0.0 ? uFocus.xy : vec2(0.5);
                vec2 d = (vUv - centre) * vec2(aspect, 1.0);
                float r = length(d) * 2.0;

                if (uMode == 0) {
                    
                    float a = uVignette * smoothstep(0.30, 1.25, r);
                    fragColor = vec4(0.0, 0.0, 0.0, a);
                } else if (uMode == 1) {
                    
                    fragColor = vec4(1.0, 1.0, 1.0, uFlash);
                } else if (uMode == 5) {
                    
                    fragColor = vec4(vec3(uInvert), uMono);
                } else if (uMode == 7) {
                    
                    
                    
                    vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);
                    float acc = 0.0;
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        vec2 c = i == 0
                                ? (uModelCenter - 0.5) * vec2(aspect, 1.0)
                                : vec2((hash11(fi * 3.17 + 1.7) - 0.5) * aspect * 1.25,
                                       (hash11(fi * 7.31 + 4.1) - 0.5) * 1.05);
                        float core = mix(60.0, 260.0, hash11(fi * 2.23 + 9.1));
                        float hLen = i == 0 ? 0.90 : mix(0.12, 0.48, hash11(fi * 5.51 + 2.4));
                        float vLen = i == 0 ? 0.34 : mix(0.05, 0.20, hash11(fi * 8.83 + 6.2));
                        float thick = mix(90.0, 210.0, hash11(fi * 4.41 + 3.3));
                        float ang = hash11(fi * 6.61 + 5.5) * 0.6 - 0.3;
                        float cs = cos(ang), sn = sin(ang);
                        vec2 p = (vUv - c - 0.5) * vec2(aspect, 1.0);
                        vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);
                        float corePart = exp(-dot(pr, pr) * core);
                        float hh = exp(-abs(pr.y) * thick) * exp(-abs(pr.x) / hLen);
                        float vv = exp(-abs(pr.x) * thick) * exp(-abs(pr.y) / vLen);
                        acc += corePart * 1.9 + hh * 1.15 + vv * 0.60;
                    }
                    fragColor = vec4(vec3(0.93, 0.96, 1.0) * acc * uFlare * uMono, 1.0);
                } else if (uMode == 8) {
                    
                    
                    
                    vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);
                    float side = uStarFrame < 0.5 ? -0.29 : (uStarFrame < 1.5 ? 0.29 : 0.0);
                    vec2 bigCentre = vec2(side * aspect, 0.05);
                    vec2 smallCentre = bigCentre + vec2(-0.16 * aspect, -0.26);

                    float acc = 0.0;
                    for (int s = 0; s < 2; s++) {
                        vec2 c = s == 0 ? bigCentre : smallCentre;
                        float sz = s == 0 ? 0.42 : 0.16;
                        vec2 p = (q - c) / sz;
                        float rot = uSpin * 0.12 + (s == 0 ? 0.0 : 0.6);
                        float cs = cos(rot), sn = sin(rot);
                        vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);

                        float r = length(pr);
                        float a4 = atan(pr.y, pr.x);
                        
                        
                        float lobe = pow(abs(cos(a4 * 2.0)), 20.0);
                        float radius = 0.015 + 0.985 * lobe;
                        float qq = r / max(radius, 0.001);
                        float body = 1.0 - smoothstep(0.94, 1.0, qq);
                        float coreDisc = 1.0 - smoothstep(0.14, 0.24, r);
                        float glow = exp(-qq * 2.0) * 0.16 * (0.35 + 0.65 * lobe);
                        acc += body + coreDisc * 0.9 + glow;
                    }
                    fragColor = vec4(vec3(1.0) * clamp(acc, 0.0, 1.0) * uMono, 1.0);
                } else if (uMode == 6) {
                    
                    
                    
                    vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);
                    float acc = 0.0;

                    for (int i = 0; i < 11; i++) {
                        float fi = float(i);
                        float sx = hash11(fi * 12.7 + 0.3 + uSeed * 3.0);
                        float sy = hash11(fi * 5.13 + 7.7 + uSeed * 2.0);
                        
                        vec2 c = i == 0
                                ? (uFocus.xy - 0.5) * vec2(aspect, 1.0)
                                : vec2((sx - 0.5) * aspect * 1.30, (sy - 0.5) * 1.10);
                        float sz = i == 0
                                ? 0.34
                                : mix(0.045, 0.26, pow(hash11(fi * 3.31 + 1.9), 2.2));
                        
                        float soft = mix(0.15, 1.0, hash11(fi * 8.83 + 2.2));

                        vec2 p = q - c;
                        float rr = length(p) / sz;
                        float ang = atan(p.y, p.x);
                        float spikes = 5.0 + floor(hash11(fi * 6.17 + 4.4) * 9.0);
                        
                        float thin = pow(abs(cos(ang * spikes * 0.5)),
                                110.0 - 70.0 * soft);
                        float rays = thin * exp(-rr * (3.2 + 5.5 * soft));
                        float core = exp(-rr * rr * (140.0 - 100.0 * soft));
                        float halo = exp(-rr * rr * 10.0) * 0.22;
                        acc += core * 2.3 + rays * 1.7 + halo;
                    }

                    
                    for (int i = 0; i < 5; i++) {
                        float fi = float(20 + i);
                        float rot = hash11(fi * 9.1 + 3.3) * 6.2831853;
                        float offs = (hash11(fi * 4.7 + 8.1) - 0.5) * 1.0;
                        float thick = mix(0.004, 0.014, hash11(fi * 2.9 + 5.5));
                        float c = cos(rot), s = sin(rot);
                        vec2 p = vec2(q.x * c - q.y * s, q.x * s + q.y * c);
                        p.y -= offs;
                        float bar = exp(-abs(p.y) / thick) * (1.0 - smoothstep(0.15, 0.75, abs(p.x)));
                        acc += bar * 0.75;
                    }

                    
                    fragColor = vec4(vec3(1.0 - uInvert), clamp(acc, 0.0, 1.0) * uMono);
                } else if (uMode == 3) {
                    
                    
                    vec3 c = texture(uScene, vUv).rgb;
                    fragColor = vec4(vec3(1.0) - c, 1.0);
                } else if (uMode == 4) {
                    
                    
                    
                    
                    
                    const float TAU = 6.2831853;
                    
                    
                    float seed = uSeed * 137.0;
                    vec2 d = (vUv - centre) * vec2(aspect, 1.0);
                    float rr = length(d);
                    float ang = atan(d.y, d.x);
                    float a01 = fract(ang / TAU + 0.5 + uSpin);

                    
                    
                    float lines = 0.0;
                    {
                        float sectors = 52.0;
                        float u = a01 * sectors;
                        float ui = floor(u);
                        float uf = fract(u);
                        float rndW = hash11(ui * 7.73 + 1.31 + seed);
                        
                        
                        float halfW = (0.010 + 0.16 * pow(rndW, 3.0)) * uRayWidth;
                        
                        float taper = mix(1.0, 0.15, smoothstep(0.12, 0.90, rr));
                        
                        float jag = mix(1.0, 0.62 + 0.38 * hash11(floor(rr * 30.0) * 3.11 + ui + seed),
                                uRayRough);
                        float w = max(halfW * taper * jag, 0.002);
                        
                        float aa = max(fwidth(uf) * 1.5, 0.0008);
                        float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));
                        float reach = 0.62 + 0.38 * hash11(ui * 5.17 + 9.0 + seed);
                        float present = step(0.10, hash11(ui * 2.31 + 4.1 + seed * 0.7));
                        lines = body * present * step(0.135, rr) * step(rr, reach);
                    }

                    
                    
                    float spikes = 0.0;
                    {
                        float wedges = 46.0;
                        float u = (a01 + 0.013) * wedges;
                        float ui = floor(u);
                        float uf = fract(u);
                        float rndW = hash11(ui * 4.19 + 6.7 + seed * 0.9);
                        float halfW = (0.006 + 0.034 * pow(rndW, 1.6)) * uRayWidth;
                        float taper = mix(0.85, 0.30, smoothstep(0.16, 0.8, rr));
                        float jag = mix(1.0, 0.55 + 0.45 * hash11(floor(rr * 26.0) * 5.7 + ui + seed),
                                uRayRough);
                        float w = max(halfW * taper * jag, 0.002);
                        float aa = max(fwidth(uf) * 1.5, 0.0008);
                        float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));
                        float start = 0.15;
                        float end = start + 0.18 + 0.62 * hash11(ui * 3.71 + 1.7 + seed * 1.3);
                        float present = step(0.55, hash11(ui * 8.13 + 2.9 + seed));
                        spikes = body * present * step(start, rr) * step(rr, end);
                    }

                    
                    
                    float mask = clamp(lines * 0.95 + spikes, 0.0, 1.0);
                    fragColor = vec4(vec3(1.0 - uInvert) * uTint, mask * uMono);
                } else {
                    
                    float halo = exp(-r * r * 3.4) * uHalo;
                    vec3 glow = vec3(0.55, 0.72, 1.0) * halo
                              + (starAt(uStarA, aspect) + starAt(uStarB, aspect)) * uStarStrength;
                    fragColor = vec4(glow, 1.0);
                }
            }
            """;

    private int program = -1;
    private int vao = -1;
    private int vbo = -1;
    private int uRes = -1;
    private int uVignette = -1;
    private int uFlash = -1;
    private int uHalo = -1;
    private int uStarStrength = -1;
    private int uStarA = -1;
    private int uStarB = -1;
    private int uStarSize = -1;
    private int uFocus = -1;
    private int uMode = -1;
    private int uScene = -1;
    private int uMono = -1;
    private int uSeed = -1;
    private int uInkThreshold = -1;
    private int uInkSoftness = -1;
    private int uInkSmear = -1;
    private int uInkContrast = -1;
    private int uInkEdge = -1;
    private int uInkEmit = -1;
    private int uAlphaMask = -1;
    private int uModelCenter = -1;
    private int uModelScale = -1;
    private int uFlare = -1;
    private int uBodyMask = -1;
    private int uSpin = -1;
    private int uTint = -1;
    private int uStarFrame = -1;
    private int impactFrames;
    private float burstSpin;
    private boolean drawProbed;
    private long lastGateLog;
    private int uBodyYaw = -1;
    private int uInvert = -1;
    private int uRayWidth = -1;
    private int uRayRough = -1;
    
    private int frameCounter;
    private boolean invertProbed;
    private boolean captureProbed;
    
    private boolean frameCopied;
    private int monoTexture = -1;
    private int monoWidth;
    private int monoHeight;
    private boolean failed;
    private boolean ready;

    
    private int flashTicks;
    
    private static final float IMPACT_VISUAL_TIME_SCALE = 0.5F;

    
    private int impactTicks;

    
    
    private static int chargeOrbCooldown;
    
    private static float chargeLevel;
    
    private static float chargePulse;
    private static final java.util.Random ORB_RANDOM = new java.util.Random();

    
    public static boolean impactActive() {
        return INSTANCE != null && INSTANCE.impactTicks > 0;
    }

    private static CountdownOverlay INSTANCE;

    public CountdownOverlay() {
        INSTANCE = this;
    }

    






    private final org.joml.Matrix4f levelProjection = new org.joml.Matrix4f();
    private final org.joml.Quaternionf levelRotation = new org.joml.Quaternionf();
    private Vec3 levelCamPos = Vec3.ZERO;
    private boolean levelCaptured;

    @SubscribeEvent
    public void onRenderLevelStage(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        
        
        
        if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            frameCopied = false;
            if (impactTicks > 0 && ensureMonoTexture(mc)) {
                org.lwjgl.opengl.GL13.glActiveTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, monoTexture);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, monoWidth, monoHeight);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
                frameCopied = GL11.glGetError() == GL11.GL_NO_ERROR;
                if (!captureProbed) {
                    captureProbed = true;
                    java.nio.ByteBuffer px = org.lwjgl.BufferUtils.createByteBuffer(4);
                    GL11.glReadPixels(monoWidth / 2, monoHeight / 2, 1, 1, GL11.GL_RGBA,
                            GL11.GL_UNSIGNED_BYTE, px);
                    LOG.debug("[projectmach] impact capture probe: captured={} centerRGBA={},{},{},{} "
                                    + "invert={} tex={}x{}",
                            frameCopied, px.get(0) & 0xFF, px.get(1) & 0xFF, px.get(2) & 0xFF,
                            px.get(3) & 0xFF, invertEnabled(), monoWidth, monoHeight);
                }
            }
            return;
        }
        if (event.getStage() != net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        levelProjection.set(RenderSystem.getProjectionMatrix());
        levelRotation.set(mc.gameRenderer.getMainCamera().rotation());
        levelCamPos = mc.gameRenderer.getMainCamera().getPosition();
        levelCaptured = true;
    }

    

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null) {
            return;
        }
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (impactTicks > 0) {
            impactTicks--;
        }
        int burn = Stage3Sequence.burnTicks();
        if (burn >= 0 && burn <= 4 && flashTicks == 0) {
            flashTicks = 6;
            
            
            int configured = FxConfig.SPEC.isLoaded() ? FxConfig.IMPACT_TICKS.get() : 14;
            impactTicks = Math.max(1, Math.round(configured * IMPACT_VISUAL_TIME_SCALE));
            impactFrames = 0;
        }

        tickChargeOrbs();
    }

    







    private static void tickChargeOrbs() {
        if (Stage3Sequence.getState() != Stage3Sequence.COUNTDOWN) {
            chargeOrbCooldown = 0;
            chargeLevel = 0.0F;
            ChargeOrbRenderer.reset();
            return;
        }

        int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
        int left = Math.max(0, Stage3Sequence.countdownTicksLeft());
        float progress = 1.0F - Math.min(1.0F, left / (float) total);
        chargeLevel = progress;

        if (chargeOrbCooldown > 0) {
            chargeOrbCooldown--;
        }
        if (chargeOrbCooldown <= 0) {
            float remaining = 1.0F - progress;
            
            int gap = Math.max(1, Math.round(14.0F * remaining * remaining * remaining + 1.0F));
            
            float duration = 0.10F + 0.42F * remaining;
            
            
            
            float baseRadius = FxConfig.SPEC.isLoaded()
                    ? (float) FxConfig.CHARGE_ORB_RADIUS.get().floatValue() : 9.0F;
            float variance = FxConfig.SPEC.isLoaded()
                    ? (float) FxConfig.CHARGE_ORB_VARIANCE.get().floatValue() : 4.5F;
            float radius = baseRadius + ORB_RANDOM.nextFloat() * variance;
            ChargeOrbRenderer.spawn(Vec3.ZERO, duration, radius, 0.55F + 0.35F * progress);
            chargeOrbCooldown = gap;
            chargePulse = Math.max(chargePulse, 0.65F + 0.35F * progress);

            
            
            if (ORB_RANDOM.nextFloat() < 0.30F) {
                boolean audible = !dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                        || dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get();
                float master = dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                        ? (float) dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue() : 1.0F;
                if (audible) {
                    EffectEditMode.playSound(Minecraft.getInstance().getSoundManager(), 
                            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                    dev.local.elytraflightfx.ElytraFlightFx.COUNTDOWN_CRACKLE.get(),
                                    0.95F + progress * 1.25F,
                                    (0.08F + 0.12F * progress) * master));
                }
            }
        }
    }

    

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        
        
        long gateNow = System.currentTimeMillis();
        if (gateNow - lastGateLog > 1000L) {
            lastGateLog = gateNow;
            LOG.debug("[projectmach] gate: state={} flashTicks={} impactTicks={}",
                    Stage3Sequence.getState(), flashTicks, impactTicks);
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null || mc.screen != null || mc.isPaused()) {
            return;
        }
        boolean counting = Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN;
        float flash = flashTicks / 6.0F;
        if (!counting && flash <= 0.01F && impactTicks <= 0) {
            return;
        }
        if (!ensure()) {
            return;
        }

        float charge = 0.0F;
        if (counting) {
            int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
            charge = 1.0F - Math.min(1.0F,
                    Stage3Sequence.countdownTicksLeft() / (float) total);
        }
        float ramp = charge * charge;
        
        
        boolean firstPerson = mc.options.getCameraType().isFirstPerson()
                && (!FxConfig.SPEC.isLoaded() || FxConfig.FIRST_PERSON_CLEAN.get());
        float closeUp = firstPerson ? 0.0F : ramp;
        float vignette = focusVignette() * closeUp + flash * 0.85F;

        int width = Math.max(mc.getWindow().getWidth(), 1);
        int height = Math.max(mc.getWindow().getHeight(), 1);

        
        
        
        float partial = mc.getFrameTime();
        Vec3 renderPos = player.getPosition(partial);

        
        float[] starA = new float[]{0.0F, 0.0F, 0.0F};
        float[] starB = new float[]{0.0F, 0.0F, 0.0F};
        
        
        
        
        boolean firstPersonView = mc.options.getCameraType().isFirstPerson();
        if (counting && starEnabled()) {
            starA = firstPersonView
                    ? new float[]{0.5F, 0.5F, 1.0F}
                    : project(mc, starAnchor(player, renderPos), width, height);
        }
        
        
        float starAnim = 0.70F + 0.30F * Math.min(1.0F, charge / 0.85F);
        if (counting && Stage3Sequence.countdownTicksLeft() <= 20) {
            long ticks = mc.level == null ? 0L : mc.level.getGameTime();
            float twinkle = (float) (Math.sin(ticks * 1.1D) * 0.5D + 0.5D);
            starAnim *= 0.50F + 0.50F * twinkle;
        }
        
        
        float starStrength = ramp * 1.75F * starAnim * (1.0F + chargeLevel * 1.8F);

        
        float[] raw = project(mc, renderPos.add(0.0D, 0.95D, 0.0D), width, height);
        if (raw[2] > 0.0F) {
            if (!focusInitialised) {
                smoothFocusU = raw[0];
                smoothFocusV = raw[1];
                focusInitialised = true;
            } else {
                smoothFocusU += (raw[0] - smoothFocusU) * 0.35F;
                smoothFocusV += (raw[1] - smoothFocusV) * 0.35F;
            }
        } else if (!focusInitialised) {
            smoothFocusU = 0.5F;
            smoothFocusV = 0.5F;
        }
        
        
        chargePulse *= 0.86F;
        if (chargePulse < 0.01F) {
            chargePulse = 0.0F;
        }
        float halo = focusHalo() * closeUp * (1.0F + chargePulse * 2.6F);

        boolean depthWas = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWas = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWas = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);
        if (!drawProbed) {
            drawProbed = true;
            LOG.debug("[projectmach] overlay draw probe: vao={} vaoBound={} prog={} counting={} charge={} "
                            + "starStrength={} impactTicks={} flash={}",
                    vao, GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING), program, counting, charge,
                    starStrength, impactTicks, flash);
        }

        GL20.glUniform2f(uRes, (float) width, (float) height);
        GL20.glUniform1f(uVignette, vignette);
        GL20.glUniform1f(uFlash, flash);
        GL20.glUniform1f(uHalo, halo);
        GL20.glUniform1f(uStarStrength, starStrength);
        GL20.glUniform3f(uStarA, starA[0], starA[1], starA[2]);
        GL20.glUniform3f(uStarB, starB[0], starB[1], starB[2]);
        
        GL20.glUniform1f(uStarSize, starSize());
        GL20.glUniform3f(uFocus, smoothFocusU, smoothFocusV, 1.0F);

        
        
        
        
        
        if (impactTicks > 0) {
            GL20.glUniform1f(uMono, 1.0F);
            GL20.glUniform1f(uSeed, (System.nanoTime() & 0xFFFF) / 65535.0F);
            
            
            float invert = invertEnabled() && (impactTicks & 1) == 0 ? 1.0F : 0.0F;
            GL20.glUniform1f(uInvert, invert);
            if (!invertProbed) {
                invertProbed = true;
                LOG.debug("[projectmach] impact invert: loc={} value={} enabled={}",
                        uInvert, invert, invertEnabled());
            }

            
            
            
            
            
            
            
            
            
            
            
            boolean negativePhase = (impactFrames & 1) == 1;
            if (negativePhase && ensureMonoTexture(mc)) {
                org.lwjgl.opengl.GL13.glActiveTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, monoTexture);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, monoWidth, monoHeight);
                GL20.glUniform1i(uScene, 0);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL20.glUniform1i(uMode, 3);
                GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            } else if (!negativePhase) {
                
                GL20.glUniform1i(uMode, 1);
                GL20.glUniform1f(uFlash, 0.62F);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
                GL20.glUniform1f(uFlash, flash);
            }
            impactFrames++;
        }
        frameCounter++;
        
        if (impactTicks <= 0) {
            GL20.glUniform1i(uMode, 0);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
        }
        
        if (flash > 0.01F && impactTicks <= 0) {
            GL20.glUniform1i(uMode, 1);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
        }
        if (halo > 0.01F || starStrength > 0.01F) {
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL20.glUniform1i(uMode, 2);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
        }

        GL30.glBindVertexArray(0);
        GL20.glUseProgram(previousProgram);
        if (!blendWas) {
            GL11.glDisable(GL11.GL_BLEND);
        }
        if (depthWas) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        if (cullWas) {
            GL11.glEnable(GL11.GL_CULL_FACE);
        }

        
        
    }

    







    private float[] project(Minecraft mc, Vec3 world, int width, int height) {
        net.minecraft.client.Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        Vec3 rel = world.subtract(camPos);

        
        
        
        org.joml.Vector3f basisForward = new org.joml.Vector3f();
        org.joml.Vector3f basisUp = new org.joml.Vector3f();
        org.joml.Vector3f basisRight = new org.joml.Vector3f();
        RawMeteorRenderer.stageCameraBasis(basisForward, basisUp, basisRight);
        Vec3 forward = new Vec3(basisForward.x, basisForward.y, basisForward.z);
        Vec3 up = new Vec3(basisUp.x, basisUp.y, basisUp.z);
        Vec3 right = new Vec3(basisRight.x, basisRight.y, basisRight.z);

        double depth = rel.dot(forward);
        if (depth <= 0.1D) {
            probeOnce(mc, camera, world, "behind", 0.0D, 0.0D);
            return new float[]{0.0F, 0.0F, 0.0F};
        }
        double tanHalf = tanHalfFov(mc);
        double aspect = (double) Math.max(width, 1) / Math.max(height, 1);
        double x = rel.dot(right) / (depth * tanHalf * aspect);
        double y = rel.dot(up) / (depth * tanHalf);
        float u = (float) (x * 0.5D + 0.5D);
        float v = (float) (y * 0.5D + 0.5D);
        probeOnce(mc, camera, world, "ok", u, v);
        return new float[]{u, v, 1.0F};
    }

    private boolean probed;
    private float smoothFocusU = 0.5F;
    private float smoothFocusV = 0.5F;
    private boolean focusInitialised;

    private void probeOnce(Minecraft mc, net.minecraft.client.Camera camera, Vec3 world,
                           String state, double u, double v) {
        if (probed) {
            return;
        }
        probed = true;
        LOG.debug("[projectmach] focus probe: state={} cam=({},{},{}) target=({},{},{}) uv=({},{}) "
                        + "tanHalf={} fovMult={}",
                state,
                fmt(camera.getPosition().x), fmt(camera.getPosition().y), fmt(camera.getPosition().z),
                fmt(world.x), fmt(world.y), fmt(world.z),
                fmt(u), fmt(v), fmt(tanHalfFov(mc)), fmt(ClientFxHandler.getFovMultiplier()));
    }

    private static String fmt(double value) {
        return String.format("%.3f", value);
    }

    



    private static float tanHalfFov(Minecraft mc) {
        float stage = RawMeteorRenderer.stageTanHalfFov();
        if (stage > 1.0E-4F) {
            return stage;
        }
        double base = mc.options.fov().get();
        
        
        
        
        
        float multiplier = ClientFxHandler.getFovMultiplier();
        if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                || (dev.local.elytraflightfx.FxConfig.FOV_IN_FIRST_PERSON.get()
                    || !mc.options.getCameraType().isFirstPerson())) {
            if (!CameraController.isFlybyActive()) {
                multiplier = Math.max(1.0F, multiplier);
            }
        }
        double effective = base * Math.max(0.2D, multiplier);
        effective = Math.min(effective, 178.0D);
        return (float) Math.tan(Math.toRadians(effective * 0.5D));
    }

    

    private boolean ensure() {
        if (ready) {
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
            GL20.glBindAttribLocation(program, 0, "aPos");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                throw new IllegalStateException("overlay link failed: "
                        + GL20.glGetProgramInfoLog(program));
            }
            GL20.glDeleteShader(vertex);
            GL20.glDeleteShader(fragment);

            uRes = GL20.glGetUniformLocation(program, "uRes");
            uVignette = GL20.glGetUniformLocation(program, "uVignette");
            uFlash = GL20.glGetUniformLocation(program, "uFlash");
            uStarStrength = GL20.glGetUniformLocation(program, "uStarStrength");
            uStarA = GL20.glGetUniformLocation(program, "uStarA");
            uStarB = GL20.glGetUniformLocation(program, "uStarB");
            uStarSize = GL20.glGetUniformLocation(program, "uStarSize");
            uHalo = GL20.glGetUniformLocation(program, "uHalo");
            uFocus = GL20.glGetUniformLocation(program, "uFocus");
            uMode = GL20.glGetUniformLocation(program, "uMode");
            uScene = GL20.glGetUniformLocation(program, "uScene");
            uMono = GL20.glGetUniformLocation(program, "uMono");
            uSeed = GL20.glGetUniformLocation(program, "uSeed");
            uInkThreshold = GL20.glGetUniformLocation(program, "uInkThreshold");
            uInkSoftness = GL20.glGetUniformLocation(program, "uInkSoftness");
            uInkSmear = GL20.glGetUniformLocation(program, "uInkSmear");
            uInkContrast = GL20.glGetUniformLocation(program, "uInkContrast");
            uInkEdge = GL20.glGetUniformLocation(program, "uInkEdge");
            uInkEmit = GL20.glGetUniformLocation(program, "uInkEmit");
            uAlphaMask = GL20.glGetUniformLocation(program, "uAlphaMask");
            uModelCenter = GL20.glGetUniformLocation(program, "uModelCenter");
            uModelScale = GL20.glGetUniformLocation(program, "uModelScale");
            uFlare = GL20.glGetUniformLocation(program, "uFlare");
            uBodyMask = GL20.glGetUniformLocation(program, "uBodyMask");
            uSpin = GL20.glGetUniformLocation(program, "uSpin");
            uTint = GL20.glGetUniformLocation(program, "uTint");
            uStarFrame = GL20.glGetUniformLocation(program, "uStarFrame");
            uBodyYaw = GL20.glGetUniformLocation(program, "uBodyYaw");
            uInvert = GL20.glGetUniformLocation(program, "uInvert");
            uRayWidth = GL20.glGetUniformLocation(program, "uRayWidth");
            uRayRough = GL20.glGetUniformLocation(program, "uRayRough");

            
            float[] quad = {
                    -1.0F, -1.0F,
                    1.0F, -1.0F,
                    1.0F, 1.0F,
                    -1.0F, -1.0F,
                    1.0F, 1.0F,
                    -1.0F, 1.0F
            };
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
                java.nio.FloatBuffer buffer = stack.mallocFloat(quad.length);
                buffer.put(quad).flip();
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);
            }
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 2 * Float.BYTES, 0L);
            GL30.glBindVertexArray(0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

            ready = true;
            return true;
        } catch (Throwable t) {
            failed = true;
            
            
            LOG.error("[projectmach] overlay setup failed", t);
            return false;
        }
    }

    
    private boolean ensureMonoTexture(Minecraft mc) {
        int w = mc.getMainRenderTarget().width;
        int h = mc.getMainRenderTarget().height;
        if (w <= 0 || h <= 0) {
            return false;
        }
        if (monoTexture >= 0 && w == monoWidth && h == monoHeight) {
            return true;
        }
        if (monoTexture >= 0) {
            GL11.glDeleteTextures(monoTexture);
        }
        monoTexture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, monoTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S,
                org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T,
                org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        monoWidth = w;
        monoHeight = h;
        LOG.info("[projectmach] monochrome hit texture ready ({}x{})", w, h);
        return true;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("overlay compile failed: " + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private static float arcIntensity() {
        return FxConfig.SPEC.isLoaded() ? (float) FxConfig.ARC_INTENSITY.get().floatValue() : 1.0F;
    }

    private static float focusVignette() {
        return FxConfig.SPEC.isLoaded() ? (float) FxConfig.FOCUS_VIGNETTE.get().floatValue() : 0.62F;
    }

    private static boolean arcsEnabled() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.ENABLE_ARCS.get();
    }

    
    private static boolean invertEnabled() {
        return FxConfig.SPEC.isLoaded() && FxConfig.IMPACT_INVERT.get();
    }

    
    private static float cfgFloat(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, float fallback) {
        return FxConfig.SPEC.isLoaded() ? (float) value.get().floatValue() : fallback;
    }

    private static float focusHalo() {
        return FxConfig.SPEC.isLoaded() ? (float) FxConfig.FOCUS_HALO.get().floatValue() : 0.55F;
    }

    
    private static float starSize() {
        return FxConfig.SPEC.isLoaded() ? (float) FxConfig.FOCUS_STAR_SIZE.get().floatValue() : 1.15F;
    }

    private static boolean starEnabled() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.FOCUS_STAR_ENABLED.get();
    }

    



    private static Vec3 starAnchor(LocalPlayer player, Vec3 renderPos) {
        
        
        double dx = FxConfig.SPEC.isLoaded() ? FxConfig.FOCUS_STAR_X.get() : 0.0D;
        double dy = (FxConfig.SPEC.isLoaded() ? FxConfig.FOCUS_STAR_Y.get() : 0.90D) - 0.90D;
        double dz = FxConfig.SPEC.isLoaded() ? FxConfig.FOCUS_STAR_Z.get() : 0.0D;
        Vec3 anchor = renderPos.add(EffectAnchor.modelLocal(player, 0.0D, 1.0D, 0.0D))
                .add(EffectOffsets.worldOffset(player, "orb"));
        return anchor.add(EffectAnchor.modelLocal(player, dx, dy, dz));
    }
}



