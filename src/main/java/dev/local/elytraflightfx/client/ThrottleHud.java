package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;








public final class ThrottleHud {

    private static final String FALLBACK_LABEL = "THR ";

    public ThrottleHud() {
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        if (!UiSpecRenderer.enabled || UiSpecRenderer.suspended) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || mc.screen != null) {
            return;
        }
        if (!player.isFallFlying() && !RealisticFlight.isRealisticFlying(player)) {
            return;
        }
        if (FxConfig.SPEC.isLoaded() && !FxConfig.ENABLE_HUD.get()) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        double value = Throttle.value();
        int percent = (int) Math.round(value * 100.0D);
        String text = FALLBACK_LABEL + percent + "%";

        int x = 8;
        int y = 8;
        int colour = Throttle.atZero() ? 0xFFBFD8E8 : 0xFFF2FBFF;
        boolean drawn = MsdfFont.available()
                && MsdfFont.drawPlain(graphics, text, x, y + 9.0F, 9.0F, colour);
        if (!drawn) {
            graphics.drawString(mc.font, text, x, y, colour, true);
        }

        int barY = y + 12;
        int barWidth = 64;
        graphics.fill(x, barY, x + barWidth, barY + 3, 0x66000000);
        int filled = (int) Math.round(barWidth * value);
        if (filled > 0) {
            int fillColour = Throttle.atZero() ? 0xFF8FA9BC : 0xFF7FE7FF;
            graphics.fill(x, barY, x + filled, barY + 3, fillColour);
        }
    }
}
