package dev.local.elytraflightfx.item;

import dev.local.elytraflightfx.compat.CuriosCompat;
import dev.local.elytraflightfx.compat.ElytraAccessoryGuard;
import dev.local.elytraflightfx.survival.MachCoreData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

















public class MachDriveItem extends ArmorItem {

    




    private static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            return 0;
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return type == ArmorItem.Type.CHESTPLATE ? 10 : 0;
        }

        @Override
        public int getEnchantmentValue() {
            return 12;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_ELYTRA;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.PHANTOM_MEMBRANE);
        }

        @Override
        public String getName() {
            return "mach_drive";
        }

        @Override
        public float getToughness() {
            return 5.0F;
        }

        @Override
        public float getKnockbackResistance() {
            return 0.0F;
        }
    };

    public MachDriveItem(Properties properties) {
        super(MATERIAL, ArmorItem.Type.CHESTPLATE, properties);
    }

    



    public static ItemStack wornStack(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof MachDriveItem) {
            return chest;
        }
        return CuriosCompat.wornStack(player);
    }

    
    public static boolean isWorn(Player player) {
        
        
        return !wornStack(player).isEmpty() && !ElytraAccessoryGuard.blocked(player);
    }

    




    @Override
    public boolean canEquip(ItemStack stack, EquipmentSlot armorType, net.minecraft.world.entity.Entity entity) {
        if (entity instanceof Player player && ElytraAccessoryGuard.blocked(player)) {
            ElytraAccessoryGuard.warnNow(player);
            return false;
        }
        return super.canEquip(stack, armorType, entity);
    }

    







    public static boolean dead(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        return MachCoreData.offline(stack);
    }

    
    public static ItemStack accessoryStack(Player player) {
        return CuriosCompat.wornStack(player);
    }

    
    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        
        
        
        
        return !dead(stack, entity);
    }

    




    @Override
    public String getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity,
                                  net.minecraft.world.entity.EquipmentSlot slot, String type) {
        return "projectmach:textures/models/armor/mach_drive_layer_1.png";
    }

    
    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        return !dead(stack, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.projectmach.mach_drive.desc").withStyle(ChatFormatting.GRAY));
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && dev.local.elytraflightfx.FxConfig.BLOCK_ELYTRA_ACCESSORIES.get()) {
            tooltip.add(Component.translatable("item.projectmach.mach_drive.accessory_warning")
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }
}
