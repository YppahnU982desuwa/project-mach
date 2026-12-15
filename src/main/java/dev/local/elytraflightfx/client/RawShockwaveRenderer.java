package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;











public final class RawShockwaveRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    
    private static final int MAX_SHOCKS = 16;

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
            uniform vec3  uOrigin[16];
            uniform vec3  uAxis[16];
            uniform float uRadius[16];
            uniform float uAlpha[16];

            in vec2 vUv;
            out vec4 fragColor;

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                vec3 rayDir = normalize(uCamForward
                        + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                        + uCamUp * (ndc.y * uTanHalfFov));

                vec3 accum = vec3(0.0);

                for (int i = 0; i < 16; i++) {
                    if (i >= uCount) break;

                    
                    
                    
                    vec3 normal = uAxis[i];
                    float denom = dot(rayDir, normal);
                    if (abs(denom) < 1e-4) continue;

                    float t = dot(uOrigin[i] - uCamPos, normal) / denom;
                    if (t <= 0.0) continue;

                    vec3 hit = uCamPos + rayDir * t;
                    float dist = length(hit - uOrigin[i]);
                    float edge = abs(dist - uRadius[i]);

                    
                    
                    float aa = max(fwidth(dist) * 1.2, 0.01);
                    float coreWidth = max(uRadius[i] * 0.016, 0.045);
                    float core = 1.0 - smoothstep(coreWidth, coreWidth + aa * 2.0, edge);

                    
                    float halo = exp(-edge / (coreWidth * 7.0)) * 0.20;

                    float intensity = (core + halo) * uAlpha[i];
                    if (intensity <= 0.002) continue;

                    
                    vec3 colour = mix(vec3(0.62, 0.78, 1.0), vec3(1.0, 1.0, 0.98), core);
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
    private static int uOrigin = -1;
    private static int uAxis = -1;
    private static int uRadius = -1;
    private static int uAlpha = -1;
    private static boolean failed;

    private static final class Shock {
        final Vec3 origin;
        final Vec3 axis;
        



        final long bornNanos;
        final double speed;
        final double maxRadius;
        final float strength;

        Shock(Vec3 origin, Vec3 axis, long bornNanos, double speed, double maxRadius, float strength) {
            this.origin = origin;
            this.axis = axis;
            this.bornNanos = bornNanos;
            this.speed = speed;
            this.maxRadius = maxRadius;
            this.strength = strength;
        }
    }

    private static final List<Shock> SHOCKS = new ArrayList<>();

    public RawShockwaveRenderer() {
    }

    
    public static void warmUp() {
        if (program == -1 && !failed) {
            ensureInitialized();
        }
    }

    
    public static boolean available() {
        return program != -1 && !failed;
    }

    public static void trigger(Vec3 origin, Vec3 axis, double speed, double maxRadius, float strength) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        SHOCKS.add(new Shock(origin, axis, System.nanoTime(), speed, maxRadius, strength));
        while (SHOCKS.size() > MAX_SHOCKS) {
            SHOCKS.remove(0);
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
        if (mc.level == null) {
            return;
        }

        
        
        
        
        long nowNanos = System.nanoTime();
        SHOCKS.removeIf(shock -> {
            double age = (nowNanos - shock.bornNanos) / 1.0E9D;
            double life = shock.maxRadius / shock.speed;
            return age > life || age > 5.5D;
        });

        if (SHOCKS.isEmpty() || (mc.screen != null && !EffectEditMode.isActive())) {
            return;
        }

        double now = nowNanos / 1.0E9D;

        RenderSystem.assertOnRenderThread();
        if (!ensureInitialized()) {
            return;
        }

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();

        int count = Math.min(SHOCKS.size(), MAX_SHOCKS);
        float[] origins = new float[count * 3];
        float[] axes = new float[count * 3];
        float[] radii = new float[count];
        float[] alphas = new float[count];

        
        
        
        Vec3 anchor = mc.player == null
                ? Vec3.ZERO
                : mc.player.getPosition((float) event.getPartialTick()).add(0.0D, 0.35D, 0.0D);
        Vec3 travel = mc.player == null ? new Vec3(0.0D, 0.0D, 1.0D) : mc.player.getDeltaMovement();
        Vec3 axisNow = travel.length() > 0.05D ? travel.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        if (!SHOCKS.isEmpty()) {
            EffectProbe.recordWorld("冲击波", SHOCKS.get(SHOCKS.size() - 1).origin, axisNow);
        }

        for (int i = 0; i < count; i++) {
            Shock shock = SHOCKS.get(SHOCKS.size() - count + i);
            double ageSeconds = now - shock.bornNanos / 1.0E9D;
            radii[i] = (float) Math.min(shock.maxRadius, ageSeconds * shock.speed);
            float life = (float) Math.min(1.0, ageSeconds / (shock.maxRadius / shock.speed));
            alphas[i] = shock.strength * (1.0F - life) * (1.0F - life);

            
            
            
            origins[i * 3] = (float) (shock.origin.x - camPos.x);
            origins[i * 3 + 1] = (float) (shock.origin.y - camPos.y);
            origins[i * 3 + 2] = (float) (shock.origin.z - camPos.z);
            axes[i * 3] = (float) shock.axis.x;
            axes[i * 3 + 1] = (float) shock.axis.y;
            axes[i * 3 + 2] = (float) shock.axis.z;
        }

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);

        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);

        
        GL20.glUniform3f(uCamPos, 0.0F, 0.0F, 0.0F);
        GL20.glUniform1i(uCount, count);
        GL20.glUniform3fv(uOrigin, origins);
        GL20.glUniform3fv(uAxis, axes);
        GL20.glUniform1fv(uRadius, radii);
        GL20.glUniform1fv(uAlpha, alphas);
        RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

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
        RenderSystem.setShader(() -> (ShaderInstance) null);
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

            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            uCount = GL20.glGetUniformLocation(program, "uCount");
            uOrigin = GL20.glGetUniformLocation(program, "uOrigin");
            uAxis = GL20.glGetUniformLocation(program, "uAxis");
            uRadius = GL20.glGetUniformLocation(program, "uRadius");
            uAlpha = GL20.glGetUniformLocation(program, "uAlpha");

            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            GL30.glBindVertexArray(0);

            LOG.info("[projectmach] mach ring shader compiled (program {})", program);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] mach ring shader failed", t);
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
