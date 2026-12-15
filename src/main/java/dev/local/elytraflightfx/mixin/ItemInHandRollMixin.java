package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.local.elytraflightfx.client.CameraController;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;







@Mixin(ItemInHandRenderer.class)
public class ItemInHandRollMixin {

    @Inject(method = "m_109314_", remap = false, at = @At("HEAD"))
    private void projectmach$handRoll(float partialTicks, PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
            LocalPlayer player, int light, CallbackInfo ci) {
        if (RealisticFlight.isRealisticFlying(player) && CameraController.cameraOverridesEnabled()) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(RealisticFlight.getRenderRoll()));
        }
    }
}