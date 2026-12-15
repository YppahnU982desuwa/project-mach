package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;





public final class MachCoreData {

    private static final String FUEL = "MachFuel";
    private static final String HEAT = "MachHeat";
    private static final String OFFLINE = "MachOffline";
    
    private static final String BURST_FUEL = "MachBurstFuel";
    private static final String BURST_HEAT = "MachBurstHeat";

    
    public static final double UNSET = -1.0D;

    private MachCoreData() {
    }

    
    public static ItemStack wornCore(Player player) {
        return MachDriveItem.wornStack(player);
    }

    public static boolean hasCore(Player player) {
        return !wornCore(player).isEmpty();
    }

    public static double fuel(ItemStack core) {
        CompoundTag tag = core.getTag();
        return tag != null && tag.contains(FUEL) ? tag.getDouble(FUEL) : UNSET;
    }

    public static double heat(ItemStack core) {
        CompoundTag tag = core.getTag();
        return tag != null && tag.contains(HEAT) ? tag.getDouble(HEAT) : UNSET;
    }

    public static void setFuel(ItemStack core, double endurance) {
        core.getOrCreateTag().putDouble(FUEL, Math.max(0.0D, endurance));
    }

    public static void setHeat(ItemStack core, double heat) {
        core.getOrCreateTag().putDouble(HEAT, Math.max(0.0D, heat));
    }

    
    public static boolean offline(ItemStack core) {
        CompoundTag tag = core.getTag();
        return tag != null && tag.getBoolean(OFFLINE);
    }

    public static void setOffline(ItemStack core, boolean offline) {
        core.getOrCreateTag().putBoolean(OFFLINE, offline);
    }

    
    public static double burstFuel(ItemStack core) {
        CompoundTag tag = core.getTag();
        return tag != null && tag.contains(BURST_FUEL) ? tag.getDouble(BURST_FUEL) : 0.0D;
    }

    
    public static double burstHeat(ItemStack core) {
        CompoundTag tag = core.getTag();
        return tag != null && tag.contains(BURST_HEAT) ? tag.getDouble(BURST_HEAT) : 0.0D;
    }

    
    public static void addBurst(ItemStack core, double fuel, double heat) {
        CompoundTag tag = core.getOrCreateTag();
        tag.putDouble(BURST_FUEL, burstFuel(core) + Math.max(0.0D, fuel));
        tag.putDouble(BURST_HEAT, burstHeat(core) + Math.max(0.0D, heat));
    }

    public static void setBurst(ItemStack core, double fuel, double heat) {
        CompoundTag tag = core.getOrCreateTag();
        tag.putDouble(BURST_FUEL, Math.max(0.0D, fuel));
        tag.putDouble(BURST_HEAT, Math.max(0.0D, heat));
    }

    
    public static void initialise(ItemStack core, Player player) {
        if (fuel(core) == UNSET) {
            setFuel(core, SurvivalRules.tankMax(MachPlayerData.track(player, SurvivalRules.TRACK_FUEL)));
        }
        if (heat(core) == UNSET) {
            setHeat(core, 0.0D);
        }
    }

    






    public static void clearConsumables(ItemStack core) {
        setFuel(core, 0.0D);
        setHeat(core, 0.0D);
        setBurst(core, 0.0D, 0.0D);
    }
}
