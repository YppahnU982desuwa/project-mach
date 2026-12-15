package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;






public class OverheatOverlay {

    private static final String TEXT = "///OVERHEAT///";
    private static final int COLOR = 0xFFFF2A14;
    
    private static final int BLINK_TICKS = 4;
    
    private static final int HUD_BOTTOM_OFFSET = 78;
    private static final int LINE_HEIGHT = 14;

    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        if (!HeatAlarm.active()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.level == null) {
            return;
        }

        long time = mc.level.getGameTime();
        int phase = (int) (time % BLINK_TICKS);
        if (phase >= 2) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();

        int x = (screenWidth - font.width(TEXT)) / 2 + dev.local.elytraflightfx.FxConfig.HUD_X.get();
        int y = screenHeight - HUD_BOTTOM_OFFSET - LINE_HEIGHT + dev.local.elytraflightfx.FxConfig.HUD_Y.get();

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.scale(1.15F, 1.15F, 1.0F);
        graphics.drawString(font, TEXT, 0, 0, COLOR, true);
        pose.popPose();
    }
}
