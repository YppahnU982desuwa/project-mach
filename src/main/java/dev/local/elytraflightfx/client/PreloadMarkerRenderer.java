package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;











public class PreloadMarkerRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    private static final String VERTEX_SOURCE = """
            #version 150

            uniform vec3  uCamPos;
            uniform vec3  uCamRight;
            uniform vec3  uCamUp;
            uniform vec3  uCamForward;
            uniform float uTanHalfFov;
            uniform float uAspect;

            in vec3  aPos;
            in float aGlow;

            out float vGlow;

            void main() {
                vec3 rel = aPos - uCamPos;
                float z = dot(rel, uCamForward);
                if (z < 0.05) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    vGlow = 0.0;
                    return;
                }
                float invZ = 1.0 / (z * uTanHalfFov);
                vec2 ndc = vec2(dot(rel, uCamRight) * invZ / uAspect, dot(rel, uCamUp) * invZ);
                gl_Position = vec4(ndc, 0.0, 1.0);
                vGlow = aGlow;
            }
            """;

    private static final String FRAGMENT_SOURCE = """
            #version 150

            uniform vec3  uColour;
            uniform float uIntensity;

            in float vGlow;
            out vec4 fragColor;

            void main() {
                fragColor = vec4(uColour * vGlow * uIntensity, 1.0);
            }
            """;

    private static final int FLOATS_PER_VERTEX = 4;
    private static final int MAX_FLOATS = 16384;
    private static final int SEGMENTS = 96;

    private static final float MIN_ANGULAR = 0.060F;

    private static int program = -1;
    private static int vao = -1;
    private static int vbo = -1;
    private static int uCamPos = -1;
    private static int uCamRight = -1;
    private static int uCamUp = -1;
    private static int uCamForward = -1;
    private static int uTanHalfFov = -1;
    private static int uAspect = -1;
    private static int uColour = -1;
    private static int uIntensity = -1;
    private static boolean failed;

    private static final float[] DATA = new float[MAX_FLOATS];
    private static int cursor;

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!ChunkSkip.isPreloadMarkerVisible()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        if (!ensureInitialized()) {
            return;
        }

        double mx = ChunkSkip.getPreloadMarkX();
        double my = ChunkSkip.getPreloadMarkY() + 0.25D;
        double mz = ChunkSkip.getPreloadMarkZ();
        float radius = (float) ((ChunkSkip.getPreloadRadiusChunks() * 2 + 1) * 8.0D);

        Vec3 camera = event.getCamera().getPosition();
        double dx = mx - camera.x;
        double dy = my - camera.y;
        double dz = mz - camera.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        float scale = 1.0F;
        if (distance > 1.0D) {
            scale = (float) Math.max(1.0D, (double) MIN_ANGULAR * distance / Math.max(0.001D, radius));
        }
        float ringRadius = radius * Math.min(scale, 40.0F);
        float band = Math.max(0.9F, ringRadius * 0.035F);

        cursor = 0;
        
        addRing(mx, my, mz, ringRadius, band * 3.2F, 0.16F);
        addRing(mx, my, mz, ringRadius, band, 0.85F);

        long nanos = System.nanoTime();
        float sweep = (float) ((nanos / 5.0E8D) % (Math.PI * 2.0D));
        float pulse = 0.78F + 0.22F * (float) Math.sin(nanos / 2.2E8D);
        for (int tail = 0; tail < 3; tail++) {
            float angle = sweep - tail * 0.11F;
            float glow = 1.0F - tail * 0.30F;
            addWedge(mx, my, mz, ringRadius, angle, 0.045F, glow);
        }

        if (!ChunkSkip.isScanActive()) {
            float cycle = (float) ((nanos / 1.4E9D) % 1.0D);
            float drop = cycle * 26.0F;
            float arrowSize = Math.max(7.0F, ringRadius * 0.55F);
            addDownArrow((float) mx, (float) my + 34.0F - drop, (float) mz, arrowSize);
        }

        float dotSize = Math.max(0.6F, ringRadius * 0.012F);
        addQuad(mx - dotSize, my, mz - dotSize, mx + dotSize, my, mz + dotSize, 1.0F);

        draw(mc, event, pulse);
    }

    private static void addRing(double mx, double my, double mz, float radius, float width, float glow) {
        double inner = radius - width * 0.5D;
        double outer = radius + width * 0.5D;
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = i * Math.PI * 2.0D / SEGMENTS;
            double a1 = (i + 1) * Math.PI * 2.0D / SEGMENTS;
            double c0 = Math.cos(a0);
            double s0 = Math.sin(a0);
            double c1 = Math.cos(a1);
            double s1 = Math.sin(a1);
            
            addVertex(mx + c0 * inner, my, mz + s0 * inner, glow);
            addVertex(mx + c1 * inner, my, mz + s1 * inner, glow);
            addVertex(mx + c1 * outer, my, mz + s1 * outer, glow);
            addVertex(mx + c0 * inner, my, mz + s0 * inner, glow);
            addVertex(mx + c1 * outer, my, mz + s1 * outer, glow);
            addVertex(mx + c0 * outer, my, mz + s0 * outer, glow);
        }
    }

    private static void addWedge(double mx, double my, double mz, float radius, float angle, float halfWidth,
            float glow) {
        double a0 = angle - halfWidth;
        double a1 = angle + halfWidth;
        addVertex(mx, my, mz, glow);
        addVertex(mx + Math.cos(a0) * radius, my, mz + Math.sin(a0) * radius, glow * 0.55F);
        addVertex(mx + Math.cos(a1) * radius, my, mz + Math.sin(a1) * radius, glow * 0.55F);
    }

    private static void addQuad(double x0, double y0, double z0, double x1, double y1, double z1, float glow) {
        addVertex(x0, y0, z0, glow);
        addVertex(x1, y0, z0, glow);
        addVertex(x1, y1, z1, glow);
        addVertex(x0, y0, z0, glow);
        addVertex(x1, y1, z1, glow);
        addVertex(x0, y1, z1, glow);
    }

    private static void addVertex(double x, double y, double z, float glow) {
        if (cursor + FLOATS_PER_VERTEX > MAX_FLOATS) {
            return;
        }
        DATA[cursor++] = (float) x;
        DATA[cursor++] = (float) y;
        DATA[cursor++] = (float) z;
        DATA[cursor++] = glow;
    }

    private static void draw(Minecraft mc, RenderLevelStageEvent event, float pulse) {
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
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        float[] floats = new float[cursor];
        System.arraycopy(DATA, 0, floats, 0, cursor);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, floats, GL15.GL_STREAM_DRAW);

        RawMeteorRenderer.uploadCameraBasis(event.getCamera(), mc, uCamRight, uCamUp, uCamForward,
                uTanHalfFov, uAspect);
        Vec3 cam = event.getCamera().getPosition();
        GL20.glUniform3f(uCamPos, (float) cam.x, (float) cam.y, (float) cam.z);
        GL20.glUniform3f(uColour, 0.28F, 0.58F, 1.0F);
        GL20.glUniform1f(uIntensity, pulse);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, cursor / FLOATS_PER_VERTEX);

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
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    private static void addDownArrow(float x, float y, float z, float size) {
        float w = size * 0.15F;
        float shaftTop = y + size * 1.9F;
        float shaftBottom = y + size * 0.75F;
        addVerticalQuadXY(x - w, shaftBottom, x + w, shaftTop, z, 0.9F);
        addTriangle(x, y, z, x - size * 0.45F, y + size * 0.8F, z, x + size * 0.45F, y + size * 0.8F, z, 1.0F);
        addVerticalQuadZY(z - w, shaftBottom, z + w, shaftTop, x, 0.9F);
        addTriangle(x, y, z, x, y + size * 0.8F, z - size * 0.45F, x, y + size * 0.8F, z + size * 0.45F, 1.0F);
    }

    private static void addVerticalQuadXY(float x0, float y0, float x1, float y1, float z, float glow) {
        addVertex(x0, y0, z, glow);
        addVertex(x1, y0, z, glow);
        addVertex(x1, y1, z, glow);
        addVertex(x0, y0, z, glow);
        addVertex(x1, y1, z, glow);
        addVertex(x0, y1, z, glow);
    }

    private static void addVerticalQuadZY(float z0, float y0, float z1, float y1, float x, float glow) {
        addVertex(x, y0, z0, glow);
        addVertex(x, y0, z1, glow);
        addVertex(x, y1, z1, glow);
        addVertex(x, y0, z0, glow);
        addVertex(x, y1, z1, glow);
        addVertex(x, y1, z0, glow);
    }

    private static void addTriangle(float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float glow) {
        addVertex(x0, y0, z0, glow);
        addVertex(x1, y1, z1, glow);
        addVertex(x2, y2, z2, glow);
    }

    private static synchronized boolean ensureInitialized() {
        if (failed) {
            return false;
        }
        if (program != -1) {
            return true;
        }
        try {
            program = compileProgram();
            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            uColour = GL20.glGetUniformLocation(program, "uColour");
            uIntensity = GL20.glGetUniformLocation(program, "uIntensity");

            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            vbo = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            int stride = FLOATS_PER_VERTEX * Float.BYTES;
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L);
            GL20.glEnableVertexAttribArray(1);
            GL20.glVertexAttribPointer(1, 1, GL11.GL_FLOAT, false, stride, 3L * Float.BYTES);
            GL30.glBindVertexArray(0);
            return true;
        } catch (Throwable t) {
            failed = true;
            LOG.error("[projectmach] preload marker shader failed", t);
            return false;
        }
    }

    private static int compileProgram() {
        int vertex = compileShader(GL20.GL_VERTEX_SHADER, VERTEX_SOURCE);
        int fragment = compileShader(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SOURCE);
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, vertex);
        GL20.glAttachShader(prog, fragment);
        GL20.glBindAttribLocation(prog, 0, "aPos");
        GL20.glBindAttribLocation(prog, 1, "aGlow");
        GL20.glLinkProgram(prog);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("marker program link failed: "
                    + GL20.glGetProgramInfoLog(prog));
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return prog;
    }

    private static int compileShader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("marker shader compile failed: "
                    + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }
}
