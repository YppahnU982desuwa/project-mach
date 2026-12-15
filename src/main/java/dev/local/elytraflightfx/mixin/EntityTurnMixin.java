package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.CameraController;
import dev.local.elytraflightfx.client.FlightFeel;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;





@Mixin(Entity.class)
public class EntityTurnMixin {

    @Inject(method = "m_19884_", at = @At("HEAD"), cancellable = true)
    private void projectmach$orbitCameraTurn(double yRot, double xRot, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        
        
        if (dev.local.elytraflightfx.client.BorderDash.isLocked()) {
            ci.cancel();
            return;
        }
        
        if (CameraController.captureTurn(self, yRot, xRot) || FlightFeel.captureTurn(self, yRot, xRot)
                || RealisticFlight.captureTurn(self, yRot, xRot)) {
            ci.cancel();
        }
    }
    }
