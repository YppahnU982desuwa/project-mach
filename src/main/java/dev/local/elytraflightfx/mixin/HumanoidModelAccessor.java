package dev.local.elytraflightfx.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;





@Mixin(HumanoidModel.class)
public interface HumanoidModelAccessor {

    @Accessor(value = "f_102811_", remap = false)
    ModelPart projectmach$rightArm();

    @Accessor(value = "f_102812_", remap = false)
    ModelPart projectmach$leftArm();

    @Accessor(value = "f_102813_", remap = false)
    ModelPart projectmach$rightLeg();

    @Accessor(value = "f_102814_", remap = false)
    ModelPart projectmach$leftLeg();
}