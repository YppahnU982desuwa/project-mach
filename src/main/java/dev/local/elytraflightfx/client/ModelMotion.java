package dev.local.elytraflightfx.client;














public final class ModelMotion {

    
    private static final int MAX_SAMPLES = 96;
    private static final float[] PREVIOUS = new float[MAX_SAMPLES];
    private static final long FRESH_NANOS = 150_000_000L;

    private static int previousLength;
    private static boolean sampled;
    private static float activity;
    private static long sampledNanos;

    
    public static void sample(float[] boneTransforms, float[] boneQuaternions) {
        float[] source = boneQuaternions;
        if (source == null || source.length == 0) {
            source = boneTransforms;
        }
        if (source == null || source.length == 0) {
            return;
        }
        int count = Math.min(source.length, MAX_SAMPLES);
        float change = 0.0F;
        if (sampled && count == previousLength) {
            for (int i = 0; i < count; i++) {
                change += Math.abs(source[i] - PREVIOUS[i]);
            }
            change /= (float) count;
        } else {
            sampled = true;
        }
        for (int i = 0; i < count; i++) {
            PREVIOUS[i] = source[i];
        }
        previousLength = count;
        
        activity += (Math.min(1.0F, change * 8.0F) - activity) * 0.35F;
        sampledNanos = System.nanoTime();
    }

    
    public static float activity() {
        return System.nanoTime() - sampledNanos < FRESH_NANOS ? activity : 0.0F;
    }

    private ModelMotion() {
    }
}
