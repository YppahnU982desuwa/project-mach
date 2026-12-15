package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;





















final class SelfModelWire implements MultiBufferSource {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    



    private static final float DISSOLVE_START = 0.00F;
    private static final float DISSOLVE_END = 0.85F;

    private static final int OP_VERTEX = 1;
    private static final int OP_COLOR = 2;
    private static final int OP_UV = 3;
    private static final int OP_OVERLAY = 4;
    private static final int OP_UV2 = 5;
    private static final int OP_NORMAL = 6;
    private static final int OP_END = 7;
    
    private static final int MAX_CALLS = 4 * 9;

    
    private static final int LINE_STRIDE_FLOATS = 4;
    
    private static final int MAX_LINE_FLOATS = 1 << 20;

    private static final String WIRE_VERTEX_SOURCE = """
            #version 150

            in vec4 aPos;         

            uniform mat4 uProj;

            out float vHeight;

            void main() {
                vHeight = aPos.w;
                
                
                if (aPos.z > -0.02) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    return;
                }
                gl_Position = uProj * vec4(aPos.xyz, 1.0);
            }
            """;

    private static final String WIRE_FRAGMENT_SOURCE = """
            #version 150

            in float vHeight;
            out vec4 fragColor;

            uniform float uProgress;
            uniform float uTime;

            void main() {
                
                
                
                float front = clamp(vHeight, 0.0, 1.0);
                float lit = smoothstep(front - 0.25, front + 0.05, uProgress * 1.45);
                float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vHeight * 4.0);
                float appear = smoothstep(0.0, 0.15, uProgress);
                float fade = 1.0 - smoothstep(0.72, 0.98, uProgress);
                vec3 wire = vec3(0.35, 0.75, 1.0);
                fragColor = vec4(wire * lit * pulse * appear * fade * (1.4 + 1.6 * uProgress), 1.0);
            }
            """;

    private static final List<Capture> CAPTURES = new ArrayList<>();
    private static FloatBuffer lineData = BufferUtils.createFloatBuffer(4096);
    private static boolean open;
    private static float progress;
    private static final Matrix3f viewToWorld = new Matrix3f();
    private static Quaternionf worldToModel;
    private static final Vector3f upAxis = new Vector3f(0.0F, 1.0F, 0.0F);
    private static double originX;
    private static double originY;
    private static double originZ;
    private static int primitives;
    private static int primitivesKept;
    private static long lastLogNanos;
    private static final Vector3f scratch = new Vector3f();

    private static int program = -1;
    private static boolean glFailed;
    private static int vao;
    private static int vbo;
    private static int attribPos = -1;
    private static int uniProj = -1;
    private static int uniProgress = -1;
    private static int uniTime = -1;
    private static final FloatBuffer projBuffer = BufferUtils.createFloatBuffer(16);

    private final MultiBufferSource delegate;

    private SelfModelWire(MultiBufferSource delegate) {
        this.delegate = delegate;
    }

    









    static void begin(float progress, Matrix3f viewToWorldMatrix, Quaternionf worldToModel,
                      Vector3f modelUp, double ox, double oy, double oz) {
        SelfModelWire.progress = Mth.clamp(progress, 0.0F, 1.0F);
        viewToWorld.set(viewToWorldMatrix);
        SelfModelWire.worldToModel = worldToModel;
        upAxis.set(modelUp == null ? new Vector3f(0.0F, 1.0F, 0.0F) : modelUp);
        originX = ox;
        originY = oy;
        originZ = oz;
        lineData.clear();
        CAPTURES.clear();
        primitives = 0;
        primitivesKept = 0;
        open = true;
    }

    static MultiBufferSource wrap(MultiBufferSource delegate) {
        return open ? new SelfModelWire(delegate) : delegate;
    }

    









    static void endCapture() {
        for (int i = 0; i < CAPTURES.size(); i++) {
            CAPTURES.get(i).flush();
        }
        java.util.LinkedHashMap<RenderType, java.util.List<Capture>> byType = new java.util.LinkedHashMap<>();
        for (int i = 0; i < CAPTURES.size(); i++) {
            Capture capture = CAPTURES.get(i);
            if (!capture.hasKept()) {
                continue;
            }
            byType.computeIfAbsent(capture.type, k -> new java.util.ArrayList<>()).add(capture);
        }
        for (java.util.Map.Entry<RenderType, java.util.List<Capture>> entry : byType.entrySet()) {
            java.util.List<Capture> group = entry.getValue();
            MultiBufferSource source = group.get(0).delegate;
            try {
                VertexConsumer out = source.getBuffer(entry.getKey());
                for (int i = 0; i < group.size(); i++) {
                    group.get(i).replay(out);
                }
            } catch (IllegalStateException closedBuilder) {
                
                
                VertexConsumer out = source.getBuffer(entry.getKey());
                for (int i = 0; i < group.size(); i++) {
                    group.get(i).replay(out);
                }
            }
            for (int i = 0; i < group.size(); i++) {
                group.get(i).clearKept();
            }
        }
        CAPTURES.clear();
        open = false;
    }

    
    static boolean hasGeometry() {
        return lineData.position() >= 2 * LINE_STRIDE_FLOATS;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (!open) {
            return delegate.getBuffer(type);
        }
        Capture capture = new Capture(delegate, type);
        CAPTURES.add(capture);
        return capture;
    }

    
    
    

    private static final class Capture implements VertexConsumer {

        private final MultiBufferSource delegate;
        private final RenderType type;
        private final int primitiveSize;
        




        private final java.util.List<int[]> keptOps = new java.util.ArrayList<>();
        private final java.util.List<float[]> keptArgs = new java.util.ArrayList<>();
        private final int[] op = new int[MAX_CALLS];
        private final float[] arg = new float[MAX_CALLS * 4];
        private final float[] pos = new float[4 * 3];
        private int calls;
        private int vertices;

        Capture(MultiBufferSource delegate, RenderType type) {
            this.delegate = delegate;
            this.type = type;
            VertexFormat.Mode mode = type.mode();
            this.primitiveSize = switch (mode) {
                case QUADS -> 4;
                case TRIANGLES -> 3;
                case LINES, DEBUG_LINES -> 2;
                
                default -> 1;
            };
        }

        private void record(int opcode, float a, float b, float c, float d) {
            if (calls >= MAX_CALLS) {
                flush();
            }
            int base = calls * 4;
            op[calls] = opcode;
            arg[base] = a;
            arg[base + 1] = b;
            arg[base + 2] = c;
            arg[base + 3] = d;
            calls++;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            
            if (vertices >= 4) {
                flush();
            }
            record(OP_VERTEX, (float) x, (float) y, (float) z, 0.0F);
            int base = vertices * 3;
            pos[base] = (float) x;
            pos[base + 1] = (float) y;
            pos[base + 2] = (float) z;
            vertices++;
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            record(OP_COLOR, r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            record(OP_UV, u, v, 0.0F, 0.0F);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            record(OP_OVERLAY, u, v, 0.0F, 0.0F);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            record(OP_UV2, u, v, 0.0F, 0.0F);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            record(OP_NORMAL, x, y, z, 0.0F);
            return this;
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            
            
        }

        @Override
        public void unsetDefaultColor() {
        }

        @Override
        public void endVertex() {
            record(OP_END, 0.0F, 0.0F, 0.0F, 0.0F);
            if (vertices >= primitiveSize) {
                flush();
            }
        }

        boolean hasKept() {
            return !keptOps.isEmpty();
        }

        void clearKept() {
            keptOps.clear();
            keptArgs.clear();
        }

        
        void replay(VertexConsumer out) {
            for (int p = 0; p < keptOps.size(); p++) {
                int[] ops = keptOps.get(p);
                float[] args = keptArgs.get(p);
                for (int i = 0; i < ops.length; i++) {
                    int base = i * 4;
                    switch (ops[i]) {
                        case OP_VERTEX -> out.vertex((double) args[base], (double) args[base + 1],
                                (double) args[base + 2]);
                        case OP_COLOR -> out.color((int) args[base], (int) args[base + 1],
                                (int) args[base + 2], (int) args[base + 3]);
                        case OP_UV -> out.uv(args[base], args[base + 1]);
                        case OP_OVERLAY -> out.overlayCoords((int) args[base], (int) args[base + 1]);
                        case OP_UV2 -> out.uv2((int) args[base], (int) args[base + 1]);
                        case OP_NORMAL -> out.normal(args[base], args[base + 1], args[base + 2]);
                        case OP_END -> out.endVertex();
                        default -> {
                        }
                    }
                }
            }
        }

        void flush() {
            if (calls == 0) {
                return;
            }
            if (vertices > 0) {
                ++primitives;
                boolean keep = keepSolid();
                if (keep) {
                    ++primitivesKept;
                }
                captureEdges();
                if (keep) {
                    
                    keptOps.add(java.util.Arrays.copyOf(op, calls));
                    keptArgs.add(java.util.Arrays.copyOf(arg, calls * 4));
                }
            }
            calls = 0;
            vertices = 0;
        }

        





        private boolean keepSolid() {
            float dissolve = smoothStep(DISSOLVE_START, DISSOLVE_END, progress);
            if (dissolve <= 0.0F) {
                return true;
            }
            if (dissolve >= 1.0F) {
                return false;
            }
            float cx = 0.0F;
            float cy = 0.0F;
            float cz = 0.0F;
            for (int i = 0; i < vertices; i++) {
                cx += pos[i * 3];
                cy += pos[i * 3 + 1];
                cz += pos[i * 3 + 2];
            }
            float inv = 1.0F / vertices;
            scratch.set(cx * inv, cy * inv, cz * inv);
            viewToWorld.transform(scratch);
            scratch.sub((float) originX, (float) originY, (float) originZ);
            if (worldToModel != null) {
                scratch.rotate(worldToModel);
            }
            float noise = vnoise3(scratch.x * 11.0F + 7.3F, scratch.y * 11.0F + 7.3F,
                    scratch.z * 11.0F + 7.3F);
            float threshold = -0.15F + 1.30F * dissolve;
            return noise > threshold + 0.005F;
        }

        
        private void captureEdges() {
            int edges;
            if (vertices == 4) {
                edges = 4;
            } else if (vertices == 3) {
                edges = 3;
            } else if (vertices == 2) {
                edges = 1;
            } else {
                return;
            }
            if (!ensureLineData(edges * 2 * LINE_STRIDE_FLOATS)) {
                return;
            }
            for (int e = 0; e < edges; e++) {
                emit(e, (e + 1) % (vertices == 2 ? 2 : vertices));
            }
        }

        private void emit(int a, int b) {
            putLineVertex(a);
            putLineVertex(b);
        }

        private void putLineVertex(int index) {
            float x = pos[index * 3];
            float y = pos[index * 3 + 1];
            float z = pos[index * 3 + 2];
            scratch.set(x, y, z);
            viewToWorld.transform(scratch);
            float height = (float) ((scratch.x - originX) * upAxis.x + (scratch.y - originY) * upAxis.y
                    + (scratch.z - originZ) * upAxis.z);
            lineData.put(x);
            lineData.put(y);
            lineData.put(z);
            lineData.put(Mth.clamp(height * 0.5F + 0.5F, 0.0F, 1.0F));
        }
    }

    
    private static boolean ensureLineData(int floats) {
        if (lineData.remaining() >= floats) {
            return true;
        }
        if (lineData.position() + floats > MAX_LINE_FLOATS) {
            return false;
        }
        int capacity = Math.max(lineData.capacity() * 2, lineData.position() + floats);
        FloatBuffer bigger = BufferUtils.createFloatBuffer(capacity);
        lineData.flip();
        bigger.put(lineData);
        lineData = bigger;
        return true;
    }

    
    
    

    static void draw(float partialTick, double gameTime) {
        if (!hasGeometry() || !ensureGl()) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        float time = (float) ((gameTime + partialTick) * 0.05D);

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        lineData.flip();
        int lineVertices = lineData.remaining() / LINE_STRIDE_FLOATS;
        try {
            if (lineVertices < 2) {
                return;
            }
            RenderSystem.getProjectionMatrix().get(projBuffer.clear());

            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL11.glDisable(GL11.GL_CULL_FACE);

            GL20.glUseProgram(program);
            GL20.glUniformMatrix4fv(uniProj, false, projBuffer);
            GL20.glUniform1f(uniProgress, progress);
            GL20.glUniform1f(uniTime, time);

            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, lineData, GL15.GL_DYNAMIC_DRAW);
            GL20.glEnableVertexAttribArray(attribPos);
            GL20.glVertexAttribPointer(attribPos, 4, GL11.GL_FLOAT, false, 0, 0L);
            GL11.glDrawArrays(GL11.GL_LINES, 0, lineVertices);

            long now = System.nanoTime();
            if (now - lastLogNanos > 1_000_000_000L) {
                lastLogNanos = now;
                LOG.info("[projectmach] od_wire progress={} solid={}/{} lines={}",
                        String.format("%.2f", progress), primitivesKept, primitives, lineVertices);
            }
        } finally {
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
            GL11.glDepthFunc(previousDepthFunc);
            GL11.glDepthMask(depthMask);
            if (depthWasEnabled) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            } else {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            if (blendWasEnabled) {
                GL11.glEnable(GL11.GL_BLEND);
            } else {
                GL11.glDisable(GL11.GL_BLEND);
            }
            if (cullWasEnabled) {
                GL11.glEnable(GL11.GL_CULL_FACE);
            } else {
                GL11.glDisable(GL11.GL_CULL_FACE);
            }
            RenderSystem.setShader(() -> (net.minecraft.client.renderer.ShaderInstance) null);
            lineData.clear();
        }
    }

    private static boolean ensureGl() {
        if (program > 0) {
            return true;
        }
        if (glFailed) {
            return false;
        }
        try {
            program = link(WIRE_VERTEX_SOURCE, WIRE_FRAGMENT_SOURCE);
            attribPos = GL20.glGetAttribLocation(program, "aPos");
            if (attribPos < 0) {
                throw new IllegalStateException("aPos not found");
            }
            uniProj = location(program, "uProj");
            uniProgress = location(program, "uProgress");
            uniTime = location(program, "uTime");
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            LOG.info("[projectmach] overdrive model wireframe pass compiled");
            return true;
        } catch (Throwable t) {
            glFailed = true;
            program = -1;
            LOG.error("[projectmach] overdrive model wireframe pass failed", t);
            return false;
        }
    }

    private static int link(String vertex, String fragment) {
        int vs = compile(GL20.GL_VERTEX_SHADER, vertex);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, fragment);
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

    private static int location(int shaderProgram, String name) {
        return GL20.glGetUniformLocation(shaderProgram, name);
    }

    
    
    

    private static float vnoise3(float x, float y, float z) {
        float ix = (float) Math.floor(x);
        float iy = (float) Math.floor(y);
        float iz = (float) Math.floor(z);
        float fx = x - ix;
        float fy = y - iy;
        float fz = z - iz;
        float ux = fx * fx * (3.0F - 2.0F * fx);
        float uy = fy * fy * (3.0F - 2.0F * fy);
        float uz = fz * fz * (3.0F - 2.0F * fz);
        float n000 = hash31(ix, iy, iz);
        float n100 = hash31(ix + 1.0F, iy, iz);
        float n010 = hash31(ix, iy + 1.0F, iz);
        float n110 = hash31(ix + 1.0F, iy + 1.0F, iz);
        float n001 = hash31(ix, iy, iz + 1.0F);
        float n101 = hash31(ix + 1.0F, iy, iz + 1.0F);
        float n011 = hash31(ix, iy + 1.0F, iz + 1.0F);
        float n111 = hash31(ix + 1.0F, iy + 1.0F, iz + 1.0F);
        return Mth.lerp(uz,
                Mth.lerp(uy, Mth.lerp(ux, n000, n100), Mth.lerp(ux, n010, n110)),
                Mth.lerp(uy, Mth.lerp(ux, n001, n101), Mth.lerp(ux, n011, n111)));
    }

    private static float hash31(float x, float y, float z) {
        float px = fract(x * 0.1031F);
        float py = fract(y * 0.1031F);
        float pz = fract(z * 0.1031F);
        float dot = px * (py + 33.33F) + py * (pz + 33.33F) + pz * (px + 33.33F);
        px += dot;
        py += dot;
        pz += dot;
        return fract((px + py) * pz);
    }

    private static float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private static float smoothStep(float edge0, float edge1, float value) {
        float t = Mth.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
