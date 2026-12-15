package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.FloatBuffer;














final class OdExitRays {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    static final int RAY_COUNT = 72;
    static final float RAY_SPEED = 520.0F;
    static final float RAY_WIDTH = 6.0F;
    static final float RAY_LEN = 200.0F;
    static final float RAY_DUR = 1.2F;
    
    private static final float RAY_BRIGHT_SCALE = 0.80F;

    private static final int MAX_RAYS = 96;
    
    private static final int FLOATS_PER_VERTEX = 9;
    private static final FloatBuffer VERTICES =
            BufferUtils.createFloatBuffer(MAX_RAYS * 6 * FLOATS_PER_VERTEX);
    private static final FloatBuffer PROJ_BUFFER = BufferUtils.createFloatBuffer(16);

    private static final String VERTEX_SOURCE = """
            #version 150

            in vec3 aPos;
            in vec3 aDir;
            in float aU;
            in float aW;
            in float aSide;

            uniform mat4 uProj;
            uniform vec3 uCamPos;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform vec3 uCamForward;

            out float vU;
            out float vSide;

            void main() {
                vec3 toCam = normalize(uCamPos - aPos);
                vec3 side = cross(normalize(aDir + vec3(1.0e-6)), toCam);
                float sl = length(side);
                side = sl < 1.0e-5 ? vec3(0.0, 1.0, 0.0) : side / sl;
                vec3 pos = aPos + side * (aSide * aW * 0.5);
                vec3 rel = pos - uCamPos;
                float depth = dot(rel, uCamForward);
                vU = aU;
                vSide = aSide;
                if (depth <= 0.05) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    return;
                }
                vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);
                gl_Position = uProj * vec4(cam, 1.0);
            }
            """;

    private static final String FRAGMENT_SOURCE = """
            #version 150

            in float vU;
            in float vSide;
            out vec4 fragColor;

            uniform float uBright;

            
            uniform sampler2D uDepthTex;
            uniform int   uUseDepth;
            uniform vec2  uScreen;

            void main() {
                if (uUseDepth == 1) {
                    float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;
                    if (gl_FragCoord.z > scene + 0.00002) {
                        discard;
                    }
                }
                float t = abs(vSide);
                float soft = exp(-t * t * 3.2) * pow(max(1.0 - t * t, 0.0), 1.2);
                float along = smoothstep(0.0, 0.05, vU) * (1.0 - smoothstep(0.55, 1.0, vU));
                vec3 col = mix(vec3(1.0, 0.96, 0.86), vec3(1.0, 0.52, 0.18), clamp(vU, 0.0, 1.0));
                float a = soft * along * uBright;
                if (a < 0.002) {
                    discard;
                }
                fragColor = vec4(col * a, 1.0);
            }
            """;

    private static int program = -1;
    private static int vao;
    private static int vbo;
    private static int attribPos = -1;
    private static int attribDir = -1;
    private static int attribU = -1;
    private static int attribW = -1;
    private static int attribSide = -1;
    private static int uProj = -1;
    private static int uCamPos = -1;
    private static int uCamRight = -1;
    private static int uCamUp = -1;
    private static int uCamForward = -1;
    private static int uBright = -1;
    private static int uDepthTex = -1;
    private static int uUseDepth = -1;
    private static int uScreen = -1;
    private static boolean failed;

    
    private static int occlusionDepth = -1;
    private static int occlusionWidth = 1;
    private static int occlusionHeight = 1;

    static void setOcclusionDepth(int texture, int width, int height) {
        occlusionDepth = texture;
        occlusionWidth = Math.max(1, width);
        occlusionHeight = Math.max(1, height);
    }

    private OdExitRays() {
    }

    
    static boolean active(float flashAge) {
        return flashAge > 0.0F && flashAge < RAY_DUR;
    }

    








    static void draw(Vec3 head, Vec3 camPos, Vector3f camRight, Vector3f camUp, Vector3f camForward,
                     float flashAge, float worldScale) {
        if (!active(flashAge) || !ensureInitialized()) {
            return;
        }
        float scale = Math.max(0.01F, Math.min(40000.0F, worldScale));
        float progress = Math.min(1.0F, flashAge / RAY_DUR);
        float fade = (float) Math.pow(Math.max(0.0F, 1.0F - progress), 1.5);
        if (fade <= 0.002F) {
            return;
        }
        VERTICES.clear();
        for (int i = 0; i < RAY_COUNT; i++) {
            float ha = hash(i * 3.1F + 1.7F);
            float hb = hash(i * 11.9F + 8.3F);
            float hc = hash(i * 5.7F + 2.9F);
            float hd = hash(i * 7.3F + 4.1F);
            float z = ha * 2.0F - 1.0F;
            float angle = hb * (float) (Math.PI * 2.0D);
            float radius = (float) Math.sqrt(Math.max(0.0F, 1.0F - z * z));
            float dx = radius * (float) Math.cos(angle);
            float dy = z;
            float dz = radius * (float) Math.sin(angle);
            float speed = RAY_SPEED * (0.55F + 0.90F * hc);
            float dist = speed * flashAge * scale;
            float len = RAY_LEN * (0.45F + 0.90F * hd) * (1.0F - 0.35F * progress) * scale;
            float sx = (float) head.x + dx * dist;
            float sy = (float) head.y + dy * dist;
            float sz = (float) head.z + dz * dist;
            float ex = sx + dx * len;
            float ey = sy + dy * len;
            float ez = sz + dz * len;
            float w = RAY_WIDTH * (0.45F + hd) * scale;
            float w0 = w * 0.12F;
            vertex(sx, sy, sz, dx, dy, dz, 0.0F, w0, -1.0F);
            vertex(sx, sy, sz, dx, dy, dz, 0.0F, w0, 1.0F);
            vertex(ex, ey, ez, dx, dy, dz, 1.0F, w, -1.0F);
            vertex(ex, ey, ez, dx, dy, dz, 1.0F, w, -1.0F);
            vertex(sx, sy, sz, dx, dy, dz, 0.0F, w0, 1.0F);
            vertex(ex, ey, ez, dx, dy, dz, 1.0F, w, 1.0F);
        }
        VERTICES.flip();

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int previousTexture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(previousActiveTexture);
        try {
            RenderSystem.getProjectionMatrix().get(PROJ_BUFFER.clear());
            GL20.glUseProgram(program);
            GL20.glUniformMatrix4fv(uProj, false, PROJ_BUFFER);
            GL20.glUniform3f(uCamPos, (float) camPos.x, (float) camPos.y, (float) camPos.z);
            GL20.glUniform3f(uCamRight, camRight.x, camRight.y, camRight.z);
            GL20.glUniform3f(uCamUp, camUp.x, camUp.y, camUp.z);
            GL20.glUniform3f(uCamForward, camForward.x, camForward.y, camForward.z);
            GL20.glUniform1f(uBright, RAY_BRIGHT_SCALE * 40.0F * fade);
            GL20.glUniform1i(uUseDepth, occlusionDepth > 0 ? 1 : 0);
            GL20.glUniform1i(uDepthTex, 1);
            GL20.glUniform2f(uScreen, (float) occlusionWidth, (float) occlusionHeight);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, occlusionDepth > 0 ? occlusionDepth : 0);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);

            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, VERTICES, GL15.GL_DYNAMIC_DRAW);
            int stride = FLOATS_PER_VERTEX * 4;
            attribute(attribPos, 3, stride, 0);
            attribute(attribDir, 3, stride, 12);
            attribute(attribU, 1, stride, 24);
            attribute(attribW, 1, stride, 28);
            attribute(attribSide, 1, stride, 32);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, RAY_COUNT * 6);
        } finally {
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture1);
            GL13.glActiveTexture(previousActiveTexture);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
            GL20.glUseProgram(previousProgram);
        }
    }

    private static void attribute(int location, int size, int stride, int offset) {
        if (location < 0) {
            return;
        }
        GL20.glEnableVertexAttribArray(location);
        GL20.glVertexAttribPointer(location, size, GL11.GL_FLOAT, false, stride, offset);
    }

    private static void vertex(float x, float y, float z, float dx, float dy, float dz,
                               float u, float w, float side) {
        VERTICES.put(x).put(y).put(z).put(dx).put(dy).put(dz).put(u).put(w).put(side);
    }

    private static float hash(float n) {
        float s = (float) Math.sin(n * 127.1F + 311.7F) * 43758.5453F;
        return s - (float) Math.floor(s);
    }

    private static boolean ensureInitialized() {
        if (program > 0) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            program = link(VERTEX_SOURCE, FRAGMENT_SOURCE);
            attribPos = GL20.glGetAttribLocation(program, "aPos");
            attribDir = GL20.glGetAttribLocation(program, "aDir");
            attribU = GL20.glGetAttribLocation(program, "aU");
            attribW = GL20.glGetAttribLocation(program, "aW");
            attribSide = GL20.glGetAttribLocation(program, "aSide");
            uProj = GL20.glGetUniformLocation(program, "uProj");
            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uBright = GL20.glGetUniformLocation(program, "uBright");
            uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
            uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
            uScreen = GL20.glGetUniformLocation(program, "uScreen");
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            LOG.info("[projectmach] od exit ray pass compiled");
            return true;
        } catch (Throwable t) {
            failed = true;
            program = -1;
            LOG.error("[projectmach] od exit ray pass failed", t);
            return false;
        }
    }

    private static int link(String vertexSource, String fragmentSource) {
        int vs = compile(GL20.GL_VERTEX_SHADER, vertexSource);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource);
        int shaderProgram = GL20.glCreateProgram();
        GL20.glAttachShader(shaderProgram, vs);
        GL20.glAttachShader(shaderProgram, fs);
        GL20.glLinkProgram(shaderProgram);
        if (GL20.glGetProgrami(shaderProgram, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(shaderProgram));
        }
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return shaderProgram;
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
