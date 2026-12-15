package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;











@Mixin(ItemInHandRenderer.class)
public class HandBobTermMixin {

    @Redirect(method = "m_109314_", remap = false,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_5686_:(F)F", remap = false))
    private static float projectmach$noPitchBob(LocalPlayer player, float partialTicks) {
        if (RealisticFlight.isRealisticFlying(player)) {
            return 0.0F;
        }
        return player.getViewXRot(partialTicks);
    }

    @Redirect(method = "m_109314_", remap = false,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_5675_:(F)F", remap = false))
    private static float projectmach$noYawBob(LocalPlayer player, float partialTicks) {
        if (RealisticFlight.isRealisticFlying(player)) {
            return 0.0F;
        }
        return player.getViewYRot(partialTicks);
    }
}