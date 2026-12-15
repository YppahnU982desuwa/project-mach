package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.Locale;
















public final class ModelShakeProbe {

    private static long lastStamp = Long.MIN_VALUE;
    private static boolean capturing;
    private static int vertexCounter;
    private static double sumX;
    private static double sumY;
    private static double sumZ;
    private static double sumX2;
    private static double sumY2;
    private static double sumZ2;

    
    public static boolean beginFrame(long stamp) {
        if (stamp == lastStamp) {
            capturing = false;
            return false;
        }
        lastStamp = stamp;
        capturing = true;
        vertexCounter = 0;
        sumX = 0.0D;
        sumY = 0.0D;
        sumZ = 0.0D;
        sumX2 = 0.0D;
        sumY2 = 0.0D;
        sumZ2 = 0.0D;
        return true;
    }

    
    public static MultiBufferSource wrap(MultiBufferSource delegate) {
        return capturing ? new Wrapper(delegate) : delegate;
    }

    




    public static void finishFrame(LocalPlayer player, double rootX, double rootY, double rootZ) {
        if (!capturing) {
            return;
        }
        capturing = false;
        int count = vertexCounter;
        if (count < 200 || player == null || !player.isFallFlying()) {
            return;
        }
        double scale = 1.0D / count;
        double cx = sumX * scale;
        double cy = sumY * scale;
        double cz = sumZ * scale;
        double meanSquare = (sumX2 + sumY2 + sumZ2) * scale;
        double spread = Math.sqrt(Math.max(0.0D, meanSquare - (cx * cx + cy * cy + cz * cz)));
        
        
        
        Vector3f worldCentroid = new Matrix3f(RenderSystem.getInverseViewRotationMatrix())
                .transform(new Vector3f((float) cx, (float) cy, (float) cz));
        double swayX = worldCentroid.x - rootX;
        double swayY = worldCentroid.y - rootY;
        double swayZ = worldCentroid.z - rootZ;
        MachProbe.event("model_curve", String.format(Locale.ROOT,
                "speed=%.3f stage=%d yaw=%.2f pitch=%.2f n=%d sway=%.3f,%.3f,%.3f spread=%.3f",
                player.getDeltaMovement().length(), DabrBoost.getStage(), player.getYRot(), player.getXRot(),
                count, swayX, swayY, swayZ, spread));
    }

    private ModelShakeProbe() {
    }

    private static final class Wrapper implements MultiBufferSource {

        private final MultiBufferSource delegate;

        Wrapper(MultiBufferSource delegate) {
            this.delegate = delegate;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return new Sink(delegate.getBuffer(type));
        }
    }

    
    private static final class Sink implements VertexConsumer {

        private final VertexConsumer inner;

        Sink(VertexConsumer inner) {
            this.inner = inner;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            vertexCounter++;
            sumX += x;
            sumY += y;
            sumZ += z;
            sumX2 += x * x;
            sumY2 += y * y;
            sumZ2 += z * z;
            return inner.vertex(x, y, z);
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            return inner.color(r, g, b, a);
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return inner.uv(u, v);
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return inner.overlayCoords(u, v);
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return inner.uv2(u, v);
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return inner.normal(x, y, z);
        }

        @Override
        public void endVertex() {
            inner.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            inner.defaultColor(r, g, b, a);
        }

        @Override
        public void unsetDefaultColor() {
            inner.unsetDefaultColor();
        }
    }
}
