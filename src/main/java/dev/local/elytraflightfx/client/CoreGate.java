package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.MachCoreData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;








public final class CoreGate {

    
    private static final String NEED_CORE = "item.projectmach.mach_drive.need_core";

    private CoreGate() {
    }

    
    public static boolean worn() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.REQUIRE_DRIVE_UNIT.get()) {
            return true;
        }
        return MachCoreData.hasCore(player);
    }

    



    public static boolean allowPanel() {
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_CONTROL_PANEL.get()) {
            return false;
        }
        if (worn()) {
            return true;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(Component.translatable(NEED_CORE), true);
            PanelSounds.close();
        }
        return false;
    }
}
