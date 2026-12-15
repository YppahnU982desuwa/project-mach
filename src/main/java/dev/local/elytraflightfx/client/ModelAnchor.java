package dev.local.elytraflightfx.client;

import org.joml.Matrix4f;
















public final class ModelAnchor {

    
    private static final Matrix4f MATRIX = new Matrix4f();
    private static long capturedNanos;
    private static boolean captured;

    public static void capture(Matrix4f cameraSpaceModelMatrix) {
        if (cameraSpaceModelMatrix == null) {
            return;
        }
        MATRIX.set(cameraSpaceModelMatrix);
        capturedNanos = System.nanoTime();
        captured = true;
    }

    
    private static final long FRESH_NANOS = 150_000_000L;

    public static boolean fresh() {
        return captured && System.nanoTime() - capturedNanos < FRESH_NANOS;
    }

    public static Matrix4f matrix() {
        return MATRIX;
    }

    private ModelAnchor() {
    }
}
