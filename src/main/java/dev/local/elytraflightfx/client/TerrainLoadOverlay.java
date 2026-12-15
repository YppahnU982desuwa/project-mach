package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;





public class TerrainLoadOverlay {

    private static final String ZH_CAUGHT = "\u5DF2\u63A5\u4F4F \u00B7 ";
    private static final String ZH_SECONDS = " \u79D2\u540E\u5F00\u59CB\u52A0\u8F7D\u533A\u5757";
    private static final String ZH_LOADING = "\u5DF2\u63A5\u4F4F \u00B7 \u6B63\u5728\u52A0\u8F7D\u5730\u5F62";
    private static final String ZH_LOADED = "\u5730\u5F62\u5DF2\u52A0\u8F7D";
    private static final String ZH_PRELOAD = "\u9884\u52A0\u8F7D\u843D\u70B9\u5730\u9762 ";
    private static final String ZH_PRELOAD_READY = "\u843D\u70B9\u5730\u9762\u5DF2\u5C31\u7EEA";
    private static final String ZH_PRELOAD_GIVEUP = "\u9884\u8F7D\u6765\u4E0D\u53CA \u00B7 \u4F7F\u7528\u865A\u62DF\u5730\u9762";
    private static final String ZH_MODE_ON = "\u9884\u8F7D\u6A21\u5F0F\uFF1A\u5F00";
    private static final String ZH_MODE_OFF = "\u9884\u8F7D\u6A21\u5F0F\uFF1A\u5173";

    

    private static int pulse(float r, float g, float b) {
        float pulse = 0.75F + 0.25F * (float) Math.sin(System.nanoTime() / 1.0E8);
        return 0xFF000000
                | ((int) (r * pulse) << 16)
                | ((int) (g * pulse) << 8)
                | (int) (b * pulse);
    }
    
    private static void drawMarkerIndicator(GuiGraphics hud, Minecraft mc, boolean english) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.getPosition();
        double dx = ChunkSkip.getPreloadMarkX() - cam.x;
        double dy = ChunkSkip.getPreloadMarkY() - cam.y;
        double dz = ChunkSkip.getPreloadMarkZ() - cam.z;
        Vec3 forward = new Vec3(camera.getLookVector());
        Vec3 up = new Vec3(camera.getUpVector());
        Vec3 right = new Vec3(camera.getLeftVector()).scale(-1.0D);
        double z = dx * forward.x + dy * forward.y + dz * forward.z;
        double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) * 0.5D);
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        double aspect = (double) width / Math.max(1, height);
        double ndcX = z > 0.05D ? (dx * right.x + dy * right.y + dz * right.z) / (z * tanHalf * aspect) : 0.0D;
        double ndcY = z > 0.05D ? (dx * up.x + dy * up.y + dz * up.z) / (z * tanHalf) : -1.0D;
        int seconds = ChunkSkip.getMarkerTimeoutSeconds();
        if (seconds >= 0) {
            String text = english ? "Marker despawns in " + seconds + "s"
                    : "\u6807\u8BB0\u5C06\u5728 " + seconds + " \u79D2\u540E\u6D88\u5931";
            HudRenderer.drawHudString(hud, text, 8, 22, 0xFF9FD8FF);
        }
        boolean onScreen = z > 0.05D && Math.abs(ndcX) < 0.92D && Math.abs(ndcY) < 0.92D;
        if (onScreen) {
            return;
        }
        double dirX = ndcX;
        double dirY = -ndcY;
        if (z <= 0.05D) {
            dirX = 0.0D;
            dirY = 1.0D;
        }
        double len = Math.sqrt(dirX * dirX + dirY * dirY);
        if (len < 1.0E-4D) {
            dirX = 0.0D;
            dirY = 1.0D;
            len = 1.0D;
        }
        dirX /= len;
        dirY /= len;
        double limitX = width * 0.5D - 34.0D;
        double limitY = height * 0.5D - 34.0D;
        double t = Math.min(limitX / Math.max(1.0E-4D, Math.abs(dirX)),
                limitY / Math.max(1.0E-4D, Math.abs(dirY)));
        int ax = (int) (width * 0.5D + dirX * t);
        int ay = (int) (height * 0.5D + dirY * t);
        float degrees = (float) Math.toDegrees(Math.atan2(dirY, dirX));
        hud.pose().pushPose();
        hud.pose().translate(ax, ay, 0.0D);
        hud.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(degrees));
        int colour = 0xCC3C9BFF;
        hud.fill(-16, -3, 2, 3, colour);
        hud.fill(2, -7, 7, 7, colour);
        hud.fill(7, -5, 11, 5, colour);
        hud.fill(11, -3, 14, 3, colour);
        hud.pose().popPose();
    }


    



    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().equals(new ResourceLocation("minecraft", "crosshair"))) {
            return;
        }
        if (CameraController.isActive()) {
            event.setCanceled(true);
            return;
        }
        boolean hideInFlight = !FxConfig.SPEC.isLoaded() || FxConfig.HIDE_CROSSHAIR_IN_FLIGHT.get();
        if (hideInFlight) {
            var player = Minecraft.getInstance().player;
            
            
            if (RealisticFlight.isRealisticFlying(player)) {
                event.setCanceled(true);
            }
        }
    }

    
    
    private static float visStickRoll;
    private static float visStickPitch;
    private static long stickFrameNanos;

    
    private static void drawStick(GuiGraphics hud, Minecraft mc) {
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        if (!HudLayout.visible(HudLayout.Element.STICK)) {
            return;
        }
        float[] stickCentre = HudLayout.centre(HudLayout.Element.STICK, sw, sh);
        int cx = Math.round(stickCentre[0]);
        int cy = Math.round(stickCentre[1]);
        float stickScale = HudLayout.scale(HudLayout.Element.STICK);
        int radius = Math.max(10, Math.round(24 * stickScale));
        long now = System.nanoTime();
        float dt = stickFrameNanos == 0L ? 0.016F : Math.min(0.1F, (now - stickFrameNanos) / 1.0E9F);
        stickFrameNanos = now;
        float k = 1.0F - (float) Math.exp(-dt / 0.028F);
        visStickRoll += (RealisticFlight.getStickRoll() - visStickRoll) * k;
        visStickPitch += (RealisticFlight.getStickPitch() - visStickPitch) * k;

        drawDiamondOutline(hud, cx, cy, radius, 0x66E8F4FF);
        drawDisc(hud, cx, cy, 1, 0x88FFFFFF);
        float roll = visStickRoll;
        float pitch = visStickPitch;
        
        float sum = Math.abs(roll) + Math.abs(pitch);
        if (sum > 1.0F) {
            roll /= sum;
            pitch /= sum;
        }
        int bx = cx + Math.round(roll * radius);
        int by = cy + Math.round(pitch * radius);
        drawDisc(hud, bx, by, 4, 0xFF7FD8FF);
        drawDisc(hud, bx, by, 2, 0xFFFFFFFF);
    }

    
    private static void drawDiamondOutline(GuiGraphics hud, int cx, int cy, int radius, int color) {
        for (int t = 0; t <= radius; t++) {
            hud.fill(cx + t, cy - radius + t, cx + t + 1, cy - radius + t + 1, color);
            hud.fill(cx + radius - t, cy + t, cx + radius - t + 1, cy + t + 1, color);
            hud.fill(cx - t, cy + radius - t, cx - t + 1, cy + radius - t + 1, color);
            hud.fill(cx - radius + t, cy - t, cx - radius + t + 1, cy - t + 1, color);
        }
    }
    
    private static void drawRingSmooth(GuiGraphics hud, int cx, int cy, int radius, int color) {
        int inner = radius - 1;
        for (int dy = -radius; dy <= radius; dy++) {
            int outerX = (int) Math.sqrt((double) (radius * radius - dy * dy));
            if (outerX <= 0) {
                continue;
            }
            int innerX = Math.abs(dy) < inner ? (int) Math.sqrt((double) (inner * inner - dy * dy)) : -1;
            if (innerX < 0) {
                hud.fill(cx - outerX, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            } else {
                hud.fill(cx - outerX, cy + dy, cx - innerX + 1, cy + dy + 1, color);
                hud.fill(cx + innerX, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            }
        }
    }

    
    private static void drawDisc(GuiGraphics hud, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt((double) (radius * radius - dy * dy));
            hud.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }
}
