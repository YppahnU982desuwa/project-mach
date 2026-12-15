package dev.local.elytraflightfx.compat;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
















public final class ElytraAccessoryGuard {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    private ElytraAccessoryGuard() {
    }

    
    private static long lastDetectLogMs;

    
    public static boolean blocked(Player player) {
        if (player == null) {
            return false;
        }
        try {
            if (!FxConfig.SPEC.isLoaded() || !FxConfig.BLOCK_ELYTRA_ACCESSORIES.get()) {
                return false;
            }
        } catch (Throwable t) {
            return false;
        }
        return CuriosCompat.hasElytraLikeCurio(player);
    }

    
    private static boolean configured() {
        try {
            return FxConfig.SPEC.isLoaded() && FxConfig.BLOCK_ELYTRA_ACCESSORIES.get();
        } catch (Throwable t) {
            return false;
        }
    }

    
    public static void warnNow(Player player) {
        if (player == null) {
            return;
        }
        ItemStack wing = CuriosCompat.elytraLikeCurio(player);
        String name = wing.isEmpty() ? "?" : wing.getHoverName().getString();
        player.displayClientMessage(Component.translatable("message.projectmach.accessory_blocked", name), true);
    }

    
    public static void warn(Player player) {
        if (player == null || player.tickCount % 40 != 0) {
            return;
        }
        ItemStack wing = CuriosCompat.elytraLikeCurio(player);
        String name = wing.isEmpty() ? "?" : wing.getHoverName().getString();
        player.displayClientMessage(Component.translatable("message.projectmach.accessory_blocked", name), true);
    }

    



    public static void tickServer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!blocked(player)) {
            
            
            if (!configured() && player.tickCount % 200 == 0) {
                ItemStack wing = CuriosCompat.elytraLikeCurio(player);
                if (!wing.isEmpty()) {
                    long now = System.currentTimeMillis();
                    if (now - lastDetectLogMs > 10000L) {
                        lastDetectLogMs = now;
                        LOG.info("[projectmach] an elytra type accessory ({}) is worn with the unit; " + "blockElytraAccessories is off, so both stay equipped (this is the combination one speed report blamed)",
                                wing.getHoverName().getString());
                    }
                }
            }
            return;
        }
        ItemStack worn = MachDriveItem.wornStack(player);
        if (worn.isEmpty()) {
            return;
        }
        ItemStack ejected = ItemStack.EMPTY;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof MachDriveItem) {
            ejected = chest.copy();
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        } else {
            ejected = CuriosCompat.removeWornCurio(player);
        }
        if (ejected.isEmpty()) {
            return;
        }
        ItemStack wing = CuriosCompat.elytraLikeCurio(player);
        String wingName = wing.isEmpty() ? "?" : wing.getHoverName().getString();
        LOG.info("[projectmach] {} returned to the pilot: an elytra type accessory ({}) is worn in an "
                        + "accessory slot, the two flight systems cannot share a pilot",
                ejected.getHoverName().getString(), wingName);
        if (!player.getInventory().add(ejected)) {
            player.drop(ejected, false);
        }
        player.displayClientMessage(Component.translatable("message.projectmach.accessory_blocked", wingName),
                false);
    }
}
