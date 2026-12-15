package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;












public final class VoidLimits {

    
    private static final double DEFAULT_OFFSET = 1.0D;

    private VoidLimits() {
    }

    
    public static double catchLine(Minecraft mc) {
        double bottom = mc == null || mc.level == null ? -64.0D : mc.level.getMinBuildHeight();
        double offset = FxConfig.SPEC.isLoaded() ? FxConfig.voidFloorOffset() : DEFAULT_OFFSET;
        return bottom + Math.max(0.0D, offset);
    }

    
    public static boolean voidFall(LocalPlayer player, Minecraft mc) {
        return player != null && player.getY() <= catchLine(mc);
    }

    
    public static boolean atOrBelowBottom(LocalPlayer player, Minecraft mc) {
        return voidFall(player, mc);
    }
}
