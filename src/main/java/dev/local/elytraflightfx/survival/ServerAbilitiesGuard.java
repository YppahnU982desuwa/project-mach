package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;














@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class ServerAbilitiesGuard {

    private ServerAbilitiesGuard() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.isSpectator() || !MachDriveItem.isWorn(player)) {
            return;
        }
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            
            player.onUpdateAbilities();
        }
    }
}
