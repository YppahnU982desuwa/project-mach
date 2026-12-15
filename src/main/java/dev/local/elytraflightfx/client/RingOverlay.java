package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;








public class RingOverlay {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/shockwave_ring.png");
    private static final int TEX_SIZE = 512;
    private static final float DURATION_SECONDS = 0.55F;

    private static volatile long startTick = -1L;
    private static volatile int startStage = 0;

    
    public static void trigger(int stage) {
        Minecraft mc = Minecraft.getInstance();
        startTick = mc.level == null ? -1L : mc.level.getGameTime();
        startStage = stage;
    }

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        if (startTick < 0L || !cfgBool(FxConfig.ENABLE_BOOM_RING, true)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) {
            return;
        }

        long now = mc.level.getGameTime();
        float ageSeconds = (now - startTick) + event.getPartialTick();
        float progress = ageSeconds / (DURATION_SECONDS * 20.0F);
        if (progress >= 1.0F || progress < 0.0F) {
            startTick = -1L;
            return;
        }

        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();

        
        float maxSize = Math.max(screenWidth, screenHeight) * 1.9F;
        float size = maxSize * (0.30F + 0.70F * (float) Math.sqrt(progress));
        float alpha = (1.0F - progress) * (1.0F - progress) * 0.85F;

        int tint = startStage >= DabrBoost.STAGE2 ? 0xFF7A34 : 0x8FD8FF;
        float red = ((tint >> 16) & 0xFF) / 255.0F;
        float green = ((tint >> 8) & 0xFF) / 255.0F;
        float blue = (tint & 0xFF) / 255.0F;

        GuiGraphics graphics = event.getGuiGraphics();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);

        graphics.pose().pushPose();
        graphics.pose().translate(screenWidth / 2.0F, screenHeight / 2.0F, 0.0F);
        graphics.pose().scale(size / TEX_SIZE, size / TEX_SIZE, 1.0F);
        graphics.blit(TEXTURE, -TEX_SIZE / 2, -TEX_SIZE / 2, 0, 0, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE);
        graphics.pose().popPose();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static boolean cfgBool(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }
}
