package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import dev.local.elytraflightfx.client.SelfModelFallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;


















@Mixin(HumanoidModel.class)
public abstract class PlayerModelPoseMixin {

    
    private static final float FLIGHT_HEAD_PITCH = -0.7853982F;
    private static final float DEG_TO_RAD = (float) Math.PI / 180.0F;
    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    
    private static int liveFrames;

    @Inject(method = "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), remap = false)
    private void projectmach$rigidFlightPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        
        
        if (RealisticFlight.isYsmModelHandled() && RealisticFlight.isRealisticFlying(entity)) {
            HumanoidModelAccessor accessor = (HumanoidModelAccessor) (Object) this;
            flatten(accessor.projectmach$rightArm());
            flatten(accessor.projectmach$leftArm());
            flatten(accessor.projectmach$rightLeg());
            flatten(accessor.projectmach$leftLeg());
            return;
        }
        if (RealisticFlight.isYsmModelHandled() || entity != Minecraft.getInstance().player) {
            return;
        }
        float progress = Mth.clamp(SelfModelFallback.poseBlendProgress(), 0.0F, 1.0F);
        if (progress <= 0.002F) {
            return;
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        HumanoidModelAccessor accessor = (HumanoidModelAccessor) (Object) this;
        ModelPart rightArm = accessor.projectmach$rightArm();
        ModelPart leftArm = accessor.projectmach$leftArm();
        ModelPart rightLeg = accessor.projectmach$rightLeg();
        ModelPart leftLeg = accessor.projectmach$leftLeg();
        
        
        
        float normalHeadPitch = headPitch * DEG_TO_RAD;
        model.getHead().xRot = Mth.lerp(progress, normalHeadPitch, FLIGHT_HEAD_PITCH);
        
        
        model.hat.copyFrom(model.getHead());
        
        
        
        
        
        float swing = limbSwingAmount * (1.0F - progress);
        rightArm.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 2.0F * swing * 0.5F;
        leftArm.xRot = Mth.cos(limbSwing * 0.6662F) * 2.0F * swing * 0.5F;
        rightLeg.xRot = Mth.cos(limbSwing * 0.6662F) * 1.4F * swing;
        leftLeg.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * swing;
        if (progress < 0.999F && entity.tickCount % 2 == 0) {
            
            
            MachProbe.event("model_state", String.format(Locale.ROOT,
                    "ramp=%.2f head=%.2f armR=%.2f armL=%.2f legR=%.2f legL=%.2f swing=%.2f fallTicks=%d",
                    progress, model.getHead().xRot, rightArm.xRot, leftArm.xRot, rightLeg.xRot, leftLeg.xRot,
                    swing, entity.getFallFlyingTicks()));
        }
        if (progress < 0.999F) {
            if (++liveFrames % 10 == 0) {
                
                
                LOG.info("[projectmach] pose_anim model ramp={} head={} armR={} armL={} legR={} legL={} swing={} fallTicks={}",
                        String.format(Locale.ROOT, "%.2f", progress),
                        String.format(Locale.ROOT, "%.2f", model.getHead().xRot),
                        String.format(Locale.ROOT, "%.2f", rightArm.xRot),
                        String.format(Locale.ROOT, "%.2f", leftArm.xRot),
                        String.format(Locale.ROOT, "%.2f", rightLeg.xRot),
                        String.format(Locale.ROOT, "%.2f", leftLeg.xRot),
                        String.format(Locale.ROOT, "%.2f", swing),
                        entity.getFallFlyingTicks());
            }
        } else {
            liveFrames = 0;
        }
    }

    private static void flatten(ModelPart part) {
        part.xRot = 0.0F;
        part.yRot = 0.0F;
        part.zRot = 0.0F;
    }
}
