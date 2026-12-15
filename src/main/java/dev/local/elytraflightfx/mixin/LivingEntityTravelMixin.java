package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;












@Mixin(LivingEntity.class)
public abstract class LivingEntityTravelMixin {

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void elytraflightfx$ownElytraPhysics(Vec3 travelVector, CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof LocalPlayer player)) {
            return;
        }
        if (!ElytraPhysics.enabled(player)) {
            return;
        }
        ElytraPhysics.travel(player);
        ci.cancel();
    }
}
