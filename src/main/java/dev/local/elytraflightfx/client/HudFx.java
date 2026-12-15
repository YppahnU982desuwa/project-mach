package dev.local.elytraflightfx.client;











public final class HudFx {

    
    private static float offline;

    private HudFx() {
    }

    
    public static void setOffline(float weight) {
        offline = Math.max(0.0F, Math.min(1.0F, weight));
    }

    public static float offline() {
        return offline;
    }

    
    private static final int OFFLINE_R = 255;
    private static final int OFFLINE_G = 8;
    private static final int OFFLINE_B = 4;

    private static boolean dead() {
        return offline > 0.001F;
    }

    



    public static int tint(int argb) {
        if (!dead()) {
            return argb;
        }
        return (argb & 0xFF000000) | (OFFLINE_R << 16) | (OFFLINE_G << 8) | OFFLINE_B;
    }

    
    public static float alpha() {
        return dead() ? offline : 1.0F;
    }

    



    public static int fill(int argb) {
        if (!dead()) {
            return argb;
        }
        int alpha = Math.round(((argb >>> 24) & 0xFF) * offline);
        return (alpha << 24) | (OFFLINE_R << 16) | (OFFLINE_G << 8) | OFFLINE_B;
    }
}
