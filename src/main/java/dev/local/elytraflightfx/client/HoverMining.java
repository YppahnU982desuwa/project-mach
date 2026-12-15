package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;













public final class HoverMining {

    
    private static final float AIRBORNE_PENALTY = 5.0F;

    public HoverMining() {
    }

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player == null || player.onGround()) {
            return;
        }
        if (!MachDriveItem.isWorn(player)) {
            return;
        }
        LocalPlayer local = Minecraft.getInstance().player;
        if (local == null || !local.getUUID().equals(player.getUUID()) || !ElytraPhysics.isHovering(local)) {
            return;
        }
        event.setNewSpeed(event.getNewSpeed() * AIRBORNE_PENALTY);
    }
}
