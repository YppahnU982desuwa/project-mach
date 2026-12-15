package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.DabrBoost;
import dev.local.elytraflightfx.client.RemoteFxRenderer;
import dev.local.elytraflightfx.client.RealisticFlight;
import dev.local.elytraflightfx.client.Stage3Sequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
















@Mixin(GameRenderer.class)
public class HandBobMixin {

    @Inject(method = "m_109138_", remap = false, at = @At("HEAD"), cancellable = true)
    private void projectmach$noViewBob(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (modCameraFxActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "m_109117_", remap = false, at = @At("HEAD"), cancellable = true)
    private void projectmach$noHurtBob(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (modCameraFxActive()) {
            ci.cancel();
        }
    }

    
    private static boolean modCameraFxActive() {
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_CAMERA_OVERRIDES.get()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (RealisticFlight.isRealisticFlying(mc.player)) {
            return true;
        }
        
        if (DabrBoost.getStage() >= DabrBoost.STAGE3 || Stage3Sequence.getState() != Stage3Sequence.OFF) {
            return true;
        }
        
        return RemoteFxRenderer.remoteEffectsRecent();
    }
}
