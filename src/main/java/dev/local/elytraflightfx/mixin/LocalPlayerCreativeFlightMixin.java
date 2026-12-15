package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;











@Mixin(LocalPlayer.class)
public class LocalPlayerCreativeFlightMixin {

    @Inject(method = "m_8107_", at = @At("TAIL"), remap = false)
    private void projectmach$blockCreativeFlightToggle(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer)(Object)this;
        
        
        if (!player.isSpectator()) {
            ElytraPhysics.suppressCreativeFlight(player);
        }
    }
}
