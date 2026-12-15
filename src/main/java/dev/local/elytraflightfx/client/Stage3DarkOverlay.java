package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;








public class Stage3DarkOverlay {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/gui/vignette_warm.png");
    private static final int TEXTURE_SIZE = 512;

    
    private static float tintR() {
        return dev.local.elytraflightfx.FxTheme.drop(dev.local.elytraflightfx.FxTheme.r(), 0.35F);
    }

    private static float tintG() {
        return dev.local.elytraflightfx.FxTheme.drop(dev.local.elytraflightfx.FxTheme.g(), 0.35F);
    }

    private static float tintB() {
        return dev.local.elytraflightfx.FxTheme.drop(dev.local.elytraflightfx.FxTheme.b(), 0.35F);
    }

    private static float fade;

    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        if (CountdownOverlay.impactActive()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        
        float target = 0.0F;
        if (Stage3Sequence.isBurning() && mc.screen == null && !mc.isPaused()) {
            target = Math.max(0.35F, RawMeteorRenderer.getStage3Ramp());
        }
        fade += (target - fade) * 0.05F;
        if (fade <= 0.01F) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();

        float strength = fade * 0.92F;

        PoseStack pose = graphics.pose();
        pose.pushPose();
        graphics.setColor(tintR(), tintG(), tintB(), strength);
        graphics.blit(TEXTURE, 0, 0, width, height, 0.0F, 0.0F, TEXTURE_SIZE, TEXTURE_SIZE,
                TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
    }
}
