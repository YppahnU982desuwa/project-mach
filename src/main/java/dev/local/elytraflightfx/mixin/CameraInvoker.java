package dev.local.elytraflightfx.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;





@Mixin(Camera.class)
public interface CameraInvoker {

    @org.spongepowered.asm.mixin.gen.Accessor(value = "f_90559_", remap = false)
    Quaternionf projectmach$rotation();

    @org.spongepowered.asm.mixin.gen.Accessor(value = "f_90557_", remap = false)
    void projectmach$setXRot(float value);

    @org.spongepowered.asm.mixin.gen.Accessor(value = "f_90558_", remap = false)
    void projectmach$setYRot(float value);

    @Invoker(value = "m_90581_", remap = false)
    void projectmach$setPosition(Vec3 position);

    @Invoker(value = "m_90572_", remap = false)
    void projectmach$setRotation(float yaw, float pitch);
}