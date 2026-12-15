package dev.local.elytraflightfx.mixin.ysm;

import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;



















@Mixin(targets = "com.elfmcys.yesstevemodel.oo00O000000OoOo0O0O00oOO")
public class YsmVariableEvalMixin {

    private static long projectmach$lastProbeNanos;

    @Inject(method = "oOooOOoooOo0O0OOOoo0000o", at = @At("HEAD"), cancellable = true, remap = false)
    private static void projectmach$zeroHeadYaw(CallbackInfoReturnable<Object> cir) {
        if (RealisticFlight.isYsmGlideVarsNeutralized()) {
            projectmach$probe("head_yaw");
            cir.setReturnValue(Float.valueOf(0.0F));
        }
    }

    @Inject(method = "ooO000OOoooo0OoOOo00o0Oo", at = @At("HEAD"), cancellable = true, remap = false)
    private static void projectmach$zeroHeadPitch(CallbackInfoReturnable<Object> cir) {
        if (RealisticFlight.isYsmGlideVarsNeutralized()) {
            projectmach$probe("head_pitch");
            cir.setReturnValue(Float.valueOf(0.0F));
        }
    }

    @Inject(method = "oOOOooO00oo0oOooooOO0Oo0", at = @At("HEAD"), cancellable = true, remap = false)
    private static void projectmach$zeroElytraRotZ(CallbackInfoReturnable<Object> cir) {
        if (RealisticFlight.isYsmGlideVarsNeutralized()) {
            projectmach$probe("elytra_rot_z");
            cir.setReturnValue(Float.valueOf(0.0F));
        }
    }

    
    private static void projectmach$probe(String name) {
        long now = System.nanoTime();
        if (now - projectmach$lastProbeNanos < 1000000000L) {
            return;
        }
        projectmach$lastProbeNanos = now;
        MachProbe.event("ysm_glide_var", "pinned " + name + " eval to 0");
    }
}
