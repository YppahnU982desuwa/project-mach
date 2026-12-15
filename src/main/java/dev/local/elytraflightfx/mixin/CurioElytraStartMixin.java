package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.item.MachDriveItem;
import dev.local.elytraflightfx.survival.MachCoreData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;










@Mixin(Player.class)
public abstract class CurioElytraStartMixin {

    @Inject(method = "m_36319_", remap = false, at = @At("HEAD"), cancellable = true)
    private void projectmach$startGlideWithCurioCore(CallbackInfoReturnable<Boolean> cir) {
        Object self = this;
        if (!(self instanceof Player player) || player.level().isClientSide()
                || player.onGround() || player.isFallFlying() || player.isInWater()
                || player.hasEffect(MobEffects.LEVITATION)) {
            return;
        }
        ItemStack curioCore = MachDriveItem.accessoryStack(player);
        if (curioCore.isEmpty() || MachDriveItem.dead(curioCore, player)) {
            return;
        }
        player.startFallFlying();
        cir.setReturnValue(true);
    }
}
