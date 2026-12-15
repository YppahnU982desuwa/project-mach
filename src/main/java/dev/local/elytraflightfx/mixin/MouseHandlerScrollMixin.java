package dev.local.elytraflightfx.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.local.elytraflightfx.client.MachBinds;






@Mixin(MouseHandler.class)
public class MouseHandlerScrollMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void projectmach$captureWheel(long window, double xOffset, double yOffset, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.screen != null || mc.getWindow() == null) {
            return;
        }
        if (window != mc.getWindow().getWindow()) {
            return;
        }
        if (MachBinds.onWheel(yOffset)) {
            ci.cancel();
        }
    }
}
