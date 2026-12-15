package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;










public final class HudRing {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final ResourceLocation SHADER_ID = new ResourceLocation("projectmach", "mach_hud_ring");
    private static ShaderInstance shader;
    private static boolean broken;

    private HudRing() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID,
                    DefaultVertexFormat.POSITION_TEX), loaded -> {
                shader = loaded;
                LOG.info("mach_hud_ring shader loaded");
            });
        } catch (IOException | RuntimeException e) {
            broken = true;
            LOG.error("mach_hud_ring shader failed to load", e);
        }
    }

    public static boolean available() {
        return shader != null && !broken;
    }

    














    public static void draw(GuiGraphics graphics, float left, float top, float width, float height, float radius,
                            float thickness, int baseColor, float sweep, float speed, float tail, float time) {
        if (shader == null || broken || width <= 1.0F || height <= 1.0F || thickness <= 0.0F) {
            return;
        }
        float centerX = left + width * 0.5F;
        float centerY = top + height * 0.5F;
        float halfW = width * 0.5F;
        float halfH = height * 0.5F;
        
        float margin = Math.max(6.0F, thickness * 4.0F);
        float x0 = left - margin;
        float y0 = top - margin;
        float x1 = left + width + margin;
        float y1 = top + height + margin;

        ShaderInstance instance = shader;
        
        float poseScale = UiScale.poseScale(graphics);
        setUniform(instance, "Center", UiScale.poseX(graphics, centerX, centerY),
                UiScale.poseY(graphics, centerX, centerY));
        setUniform(instance, "HalfSize", halfW * poseScale, halfH * poseScale);
        setUniform(instance, "BaseColor", (baseColor >>> 16 & 0xFF) / 255.0F, (baseColor >>> 8 & 0xFF) / 255.0F,
                (baseColor & 0xFF) / 255.0F, (baseColor >>> 24 & 0xFF) / 255.0F);
        setUniform(instance, "Radius", Math.min(radius, Math.min(halfW, halfH)) * poseScale);
        setUniform(instance, "Thickness", Math.max(0.5F, thickness) * poseScale);
        setUniform(instance, "Time", time);
        setUniform(instance, "SweepAmount", Math.max(0.0F, Math.min(1.0F, sweep)));
        setUniform(instance, "SweepSpeed", speed);
        setUniform(instance, "SweepWidth", Math.max(0.02F, Math.min(0.5F, tail)));
        setUniform(instance, "DebugMode", 0.0F);
        
        setUniform(instance, "Offline", HudFx.offline());
        RenderSystem.setShader(() -> instance);
        
        HudPass.begin();

        Matrix4f matrix = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, x0, y1, 0.0F).uv(0.0F, 1.0F).endVertex();
        buffer.vertex(matrix, x1, y1, 0.0F).uv(1.0F, 1.0F).endVertex();
        buffer.vertex(matrix, x1, y0, 0.0F).uv(1.0F, 0.0F).endVertex();
        buffer.vertex(matrix, x0, y0, 0.0F).uv(0.0F, 0.0F).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    private static void setUniform(ShaderInstance instance, String name, float... values) {
        Uniform uniform = instance.getUniform(name);
        if (uniform == null) {
            return;
        }
        switch (values.length) {
            case 1 -> uniform.set(values[0]);
            case 2 -> uniform.set(values[0], values[1]);
            case 3 -> uniform.set(values[0], values[1], values[2]);
            case 4 -> uniform.set(values[0], values[1], values[2], values[3]);
            default -> {
            }
        }
    }
}
