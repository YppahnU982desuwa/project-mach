package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;











public final class ChargeOrbRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final int MAX_ORBS = 12;
    
    private static final int MAX_TOTAL = 24;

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

            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform float uTanHalfFov;
            uniform float uAspect;
            uniform int   uCount;
            uniform vec4  uOrb[24];
            uniform float uAlpha[24];

            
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

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 rayDir = normalize(uCamForward
                        + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                        + uCamUp * (ndc.y * uTanHalfFov));

                vec3 accum = vec3(0.0);

                for (int i = 0; i < 24; i++) {
                    if (i >= uCount) break;

                    vec3 centre = uOrb[i].xyz;
                    float radius = uOrb[i].w;
                    if (radius <= 0.001) continue;

                    vec3 oc = uCamPos - centre;
                    float b = dot(oc, rayDir);
                    float c = dot(oc, oc) - radius * radius;
                    float disc = b * b - c;
                    if (disc < 0.0) continue;

                    float sq = sqrt(disc);
                    float t = -b - sq;
                    if (t < 0.0) t = -b + sq;
                    if (t < 0.0) continue;

                    
                    float scene = sceneViewDepth();
                    if (scene < 1.0e29) {
                        float viewDepth = t * max(dot(rayDir, uCamForward), 1.0e-3);
                        if (viewDepth > scene + 0.30 + 0.0020 * scene) continue;
                    }

                    vec3 hit = uCamPos + rayDir * t;
                    vec3 normal = normalize(hit - centre);
                    
                    
                    
                    float fresnel = 1.0 - abs(dot(normal, rayDir));
                    float rim = pow(fresnel, 0.80);

                    float intensity = uAlpha[i] * (0.10 + 0.90 * rim);
                    if (intensity <= 0.002) continue;

                    
                    vec3 colour = mix(vec3(0.14, 0.40, 1.0), vec3(0.86, 0.95, 1.0), rim);
                    accum += colour * intensity;
                }

                fragColor = vec4(accum, 1.0);
            }
            """;

    private static int program = -1;
    private static int vao = -1;
    private static int uCamPos = -1;
    private static int uCamRight = -1;
    private static int uCamUp = -1;
    private static int uCamForward = -1;
    private static int uTanHalfFov = -1;
    private static int uAspect = -1;
    private static int uCount = -1;
    private static int uOrb = -1;
    private static int uAlpha = -1;
    private static int uDepthTex = -1;
    private static int uUseDepth = -1;
    private static int uScreen = -1;
    private static int uProj22 = -1;
    private static int uProj32 = -1;
    private static boolean failed;

    private static final class Orb {
        final Vec3 offset;
        final long bornNanos;
        final float duration;
        final float startRadius;
        final float strength;

        Orb(Vec3 offset, long bornNanos, float duration, float startRadius, float strength) {
            this.offset = offset;
            this.bornNanos = bornNanos;
            this.duration = duration;
            this.startRadius = startRadius;
            this.strength = strength;
        }
    }

    private static final List<Orb> ORBS = new ArrayList<>();
    
    private static final java.util.Map<Integer, List<Orb>> REMOTE = new java.util.HashMap<>();

    public ChargeOrbRenderer() {
    }

    







    public static void spawn(Vec3 offset, float durationSeconds, float startRadius, float strength) {
        ORBS.add(new Orb(offset, System.nanoTime(), Math.max(0.04F, durationSeconds),
                startRadius, strength));
        while (ORBS.size() > MAX_ORBS) {
            ORBS.remove(0);
        }
    }

    public static void reset() {
        ORBS.clear();
        REMOTE.clear();
    }

    
    public static void spawnRemote(int ownerId, float durationSeconds, float startRadius, float strength) {
        List<Orb> list = REMOTE.computeIfAbsent(ownerId, key -> new ArrayList<>());
        list.add(new Orb(Vec3.ZERO, System.nanoTime(), Math.max(0.04F, durationSeconds), startRadius, strength));
        while (list.size() > MAX_ORBS) {
            list.remove(0);
        }
    }

    public static void resetRemote(int ownerId) {
        REMOTE.remove(ownerId);
    }

    public static void resetRemoteAll() {
        REMOTE.clear();
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!EffectOffsets.visible("orb") && !EffectEditMode.isEditing("orb")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        long nowNanos = System.nanoTime();
        ORBS.removeIf(orb -> (nowNanos - orb.bornNanos) / 1.0E9D > orb.duration);
        boolean anyRemote = false;
        for (List<Orb> list : REMOTE.values()) {
            list.removeIf(orb -> (nowNanos - orb.bornNanos) / 1.0E9D > orb.duration);
            if (!list.isEmpty()) {
                anyRemote = true;
            }
        }
        if (ORBS.isEmpty() && !anyRemote) {
            return;
        }
        if (mc.screen != null && !EffectEditMode.isActive()) {
            return;
        }

        RenderSystem.assertOnRenderThread();
        if (!ensure()) {
            return;
        }

        
        
        
        
        Vec3 body = EffectAnchor.chargeAnchor(player, event.getPartialTick());
        EffectProbe.recordWorld("充能球", body, null);

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();

        int count = Math.min(ORBS.size(), MAX_TOTAL);
        float[] orbs = new float[MAX_TOTAL * 4];
        float[] alphas = new float[MAX_TOTAL];

        for (int i = 0; i < count; i++) {
            Orb orb = ORBS.get(i);
            double age = (nowNanos - orb.bornNanos) / 1.0E9D;
            float progress = (float) Math.min(1.0, age / orb.duration);
            Vec3 centre = body.add(EffectAnchor.modelLocal(player, orb.offset.x, orb.offset.y, orb.offset.z));
            
            float radius = orb.startRadius * (float) EffectOffsets.scale("orb")
                    * (1.0F - progress * progress);
            float fadeOut = progress > 0.85F ? Math.max(0.0F, (1.0F - progress) / 0.15F) : 1.0F;
            alphas[i] = orb.strength * (0.35F + 0.65F * progress) * fadeOut;

            
            
            
            orbs[i * 4] = (float) (centre.x - camPos.x);
            orbs[i * 4 + 1] = (float) (centre.y - camPos.y);
            orbs[i * 4 + 2] = (float) (centre.z - camPos.z);
            orbs[i * 4 + 3] = radius;
        }
        
        for (java.util.Map.Entry<Integer, List<Orb>> entry : REMOTE.entrySet()) {
            if (count >= MAX_TOTAL) {
                break;
            }
            Vec3 anchor = ContrailRenderer.remoteChargeAnchor(entry.getKey(), event.getPartialTick());
            if (anchor == null) {
                continue;
            }
            if (ContrailRenderer.lineOfSightBlocked(mc, camPos, anchor)) {
                continue;
            }
            
            
            double camDistance = anchor.distanceTo(camPos);
            if (camDistance > 100000.0D) {
                continue;
            }
            double reference = Math.max(2.0D, ContrailRenderer.remoteOdCamDist(entry.getKey()));
            float gain = (float) Math.max(1.0D, Math.min(10.0D, camDistance / reference));
            for (Orb orb : entry.getValue()) {
                if (count >= MAX_TOTAL) {
                    break;
                }
                double age = (nowNanos - orb.bornNanos) / 1.0E9D;
                float progress = (float) Math.min(1.0, age / orb.duration);
                float radius = orb.startRadius * (1.0F - progress * progress) * gain;
                float fadeOut = progress > 0.85F ? Math.max(0.0F, (1.0F - progress) / 0.15F) : 1.0F;
                alphas[count] = orb.strength * (0.35F + 0.65F * progress) * fadeOut;
                orbs[count * 4] = (float) (anchor.x - camPos.x);
                orbs[count * 4 + 1] = (float) (anchor.y - camPos.y);
                orbs[count * 4 + 2] = (float) (anchor.z - camPos.z);
                orbs[count * 4 + 3] = radius;
                ++count;
            }
        }
        if (count == 0) {
            return;
        }

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        
        int sceneDepth = ContrailRenderer.requestEffectSceneDepth(mc);
        int sceneW = ContrailRenderer.effectDepthWidth();
        int sceneH = ContrailRenderer.effectDepthHeight();
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int previousTexture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(previousActiveTexture);

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);

        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);

        
        
        GL20.glUniform3f(uCamPos, 0.0F, 0.0F, 0.0F);
        GL20.glUniform1i(uCount, count);
        GL20.glUniform4fv(uOrb, orbs);
        GL20.glUniform1fv(uAlpha, alphas);
        RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);
        GL20.glUniform1i(uUseDepth, sceneDepth > 0 ? 1 : 0);
        GL20.glUniform1i(uDepthTex, 1);
        GL20.glUniform2f(uScreen, (float) sceneW, (float) sceneH);
        org.joml.Matrix4f projection = RenderSystem.getProjectionMatrix();
        GL20.glUniform1f(uProj22, projection.m22());
        GL20.glUniform1f(uProj32, projection.m32());
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sceneDepth > 0 ? sceneDepth : 0);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture1);
        GL13.glActiveTexture(previousActiveTexture);
        GL30.glBindVertexArray(0);
        GL20.glUseProgram(previousProgram);

        if (!blendWasEnabled) {
            GL11.glDisable(GL11.GL_BLEND);
        }
        if (depthWasEnabled) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        if (cullWasEnabled) {
            GL11.glEnable(GL11.GL_CULL_FACE);
        }
    }

    private static boolean ensure() {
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

            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            uCount = GL20.glGetUniformLocation(program, "uCount");
            uOrb = GL20.glGetUniformLocation(program, "uOrb");
            uAlpha = GL20.glGetUniformLocation(program, "uAlpha");
            uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
            uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
            uScreen = GL20.glGetUniformLocation(program, "uScreen");
            uProj22 = GL20.glGetUniformLocation(program, "uProj22");
            uProj32 = GL20.glGetUniformLocation(program, "uProj32");

            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            GL30.glBindVertexArray(0);

            LOG.info("[projectmach] charge orb shader compiled (program {})", program);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] charge orb shader failed", t);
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
