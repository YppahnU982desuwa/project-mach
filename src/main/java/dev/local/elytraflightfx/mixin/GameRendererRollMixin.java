package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.local.elytraflightfx.client.FlightFeel;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;






@Mixin(GameRenderer.class)
public abstract class GameRendererRollMixin {

    @Inject(method = "m_109089_", at = @At("HEAD"))
    private void projectmach$rollWorld(float partialTicks, long nanoTime, PoseStack poseStack, CallbackInfo ci) {
        if (!FlightFeel.isRolling()) {
            return;
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(FlightFeel.getCameraRoll(partialTicks)));
    }
}