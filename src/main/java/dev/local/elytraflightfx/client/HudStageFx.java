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






public final class HudStageFx {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final ResourceLocation SHADER_ID = new ResourceLocation("projectmach", "mach_hud_stagefx");
    private static ShaderInstance shader;
    private static boolean broken;

    private HudStageFx() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID,
                    DefaultVertexFormat.POSITION_TEX), loaded -> {
                shader = loaded;
                LOG.info("mach_hud_stagefx shader loaded");
            });
        } catch (IOException | RuntimeException e) {
            broken = true;
            LOG.error("mach_hud_stagefx shader failed to load", e);
        }
    }

    








    public static void draw(GuiGraphics graphics, float centerX, float centerY, float halfW, float halfH,
                            int mode, float strength, float time, int color, float margin) {
        if (shader == null || broken || strength < 0.01F) {
            return;
        }
        float extra = Math.max(20.0F, margin);
        float x0 = centerX - halfW - extra;
        float y0 = centerY - halfH - extra;
        float x1 = centerX + halfW + extra;
        float y1 = centerY + halfH + extra;

        ShaderInstance instance = shader;
        
        float poseScale = UiScale.poseScale(graphics);
        setUniform(instance, "Center", UiScale.poseX(graphics, centerX, centerY),
                UiScale.poseY(graphics, centerX, centerY));
        setUniform(instance, "HalfSize", halfW * poseScale, halfH * poseScale);
        setUniform(instance, "Color", argb(color));
        setUniform(instance, "Mode", (float) mode);
        setUniform(instance, "Strength", Math.min(1.0F, strength));
        setUniform(instance, "Time", time);
        HudPass.bind(instance);

        Matrix4f matrix = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, x0, y1, 0.0F).uv(0.0F, 1.0F).endVertex();
        buffer.vertex(matrix, x1, y1, 0.0F).uv(1.0F, 1.0F).endVertex();
        buffer.vertex(matrix, x1, y0, 0.0F).uv(1.0F, 0.0F).endVertex();
        buffer.vertex(matrix, x0, y0, 0.0F).uv(0.0F, 0.0F).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    private static float[] argb(int color) {
        return new float[]{
                (color >>> 16 & 0xFF) / 255.0F,
                (color >>> 8 & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F,
                (color >>> 24 & 0xFF) / 255.0F
        };
    }

    private static void setUniform(ShaderInstance instance, String name, float value) {
        Uniform uniform = instance.getUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static void setUniform(ShaderInstance instance, String name, float a, float b) {
        Uniform uniform = instance.getUniform(name);
        if (uniform != null) {
            uniform.set(a, b);
        }
    }

    private static void setUniform(ShaderInstance instance, String name, float[] values) {
        Uniform uniform = instance.getUniform(name);
        if (uniform != null) {
            uniform.set(values[0], values[1], values[2], values[3]);
        }
    }

    private static void setUniform(ShaderInstance instance, String name, float a, float b, float c, float d) {
        Uniform uniform = instance.getUniform(name);
        if (uniform != null) {
            uniform.set(a, b, c, d);
        }
    }
}
