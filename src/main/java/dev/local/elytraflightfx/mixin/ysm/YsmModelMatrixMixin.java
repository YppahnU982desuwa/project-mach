package dev.local.elytraflightfx.mixin.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.client.ModelAnchor;
import dev.local.elytraflightfx.client.ModelMotion;
import dev.local.elytraflightfx.client.SelfModelFallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;











@Mixin(targets = "com.elfmcys.yesstevemodel.ooOOo000OOO0ooO0oo0ooooO", remap = false)
public class YsmModelMatrixMixin {

    @Inject(method = "Oo0Oo0o00O00Oo0OOoOOoooo("
            + "Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
            + "Lcom/elfmcys/yesstevemodel/OOoOoooOOooO0o0000o0O0o0;"
            + "[F[FIIIIFFFF)V",
            at = @At("HEAD"), remap = false, require = 0)
    private static void projectmach$captureModelMatrix(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            @Coerce Object skeleton,
            float[] boneTransforms,
            float[] boneQuaternions,
            int light,
            int overlay,
            int packedLight,
            int packedOverlay,
            float partialTick,
            float scale,
            float extraA,
            float extraB,
            CallbackInfo ci) {
        if (SelfModelFallback.isRenderingLocalModel()) {
            ModelAnchor.capture(pose.pose());
            
            
            ModelMotion.sample(boneTransforms, boneQuaternions);
        }
    }
}
