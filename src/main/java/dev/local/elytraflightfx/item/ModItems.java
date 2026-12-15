package dev.local.elytraflightfx.item;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;


public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElytraFlightFx.MODID);

    public static final RegistryObject<Item> MACH_DRIVE = ITEMS.register("mach_drive",
            () -> new MachDriveItem(new Item.Properties().stacksTo(1)));

    
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ElytraFlightFx.MODID);

    public static final RegistryObject<CreativeModeTab> MACH_TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.projectmach"))
                    .icon(() -> new ItemStack(MACH_DRIVE.get()))
                    .displayItems((params, output) -> output.accept(MACH_DRIVE.get()))
                    .build());

    private ModItems() {
    }
}
