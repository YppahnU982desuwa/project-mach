package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;











public final class RawGlowRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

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

            uniform vec2 uResolution;
            uniform float uTime;
            uniform float uIntensity;

            in vec2 vUv;
            out vec4 fragColor;

            void main() {
                vec2 centred = vUv - 0.5;
                centred.x *= uResolution.x / max(uResolution.y, 1.0);

                float dist = length(centred);
                float core = smoothstep(0.20, 0.0, dist);
                float halo = smoothstep(0.42, 0.05, dist) * 0.45;
                float pulse = 0.75 + 0.25 * sin(uTime * 5.0);

                vec3 heat = mix(vec3(1.0, 0.28, 0.05), vec3(1.0, 0.90, 0.70), core);
                float glow = (core + halo) * pulse * uIntensity;

                
                fragColor = vec4(heat * glow, 1.0);
            }
            """;

    private static int program = -1;
    private static int vao = -1;
    private static int uResolution = -1;
    private static int uTime = -1;
    private static int uIntensity = -1;
    private static boolean failed;

    public RawGlowRenderer() {
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!Stage3Sequence.isBurning()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        RenderSystem.assertOnRenderThread();
        if (!ensureInitialized()) {
            return;
        }

        float intensity = 1.0F;
        double time = mc.level.getGameTime() + event.getPartialTick();

        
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

        GL20.glUniform2f(uResolution, mc.getWindow().getWidth(), mc.getWindow().getHeight());
        GL20.glUniform1f(uTime, (float) time * 0.05F);
        GL20.glUniform1f(uIntensity, intensity);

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

            uResolution = GL20.glGetUniformLocation(program, "uResolution");
            uTime = GL20.glGetUniformLocation(program, "uTime");
            uIntensity = GL20.glGetUniformLocation(program, "uIntensity");

            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            GL30.glBindVertexArray(0);

            LOG.info("[projectmach] raw glow pass compiled (program {})", program);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] raw glow pass failed", t);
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
