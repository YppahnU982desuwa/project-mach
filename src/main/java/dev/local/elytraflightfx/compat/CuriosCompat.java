package dev.local.elytraflightfx.compat;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.UUID;

















public final class CuriosCompat {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    private static final String CURIO_MOD_ID = "curios";
    private static final String API_CLASS = "top.theillusivec4.curios.api.CuriosApi";
    private static final String HANDLER_INTERFACE =
            "top.theillusivec4.curios.api.type.capability.ICuriosItemHandler";

    private static Boolean loaded;
    private static Method getCuriosInventory;
    private static Method getEquippedCurios;
    private static volatile boolean failed;

    
    private static UUID cachedPlayer;
    private static int cachedTick = Integer.MIN_VALUE;
    private static ItemStack cachedStack = ItemStack.EMPTY;
    private static ItemStack cachedElytra = ItemStack.EMPTY;
    private static int cachedElytraSlot = -1;

    private CuriosCompat() {
    }

    
    public static boolean available() {
        return active();
    }

    private static synchronized boolean active() {
        if (loaded == null) {
            boolean present;
            try {
                present = ModList.get() != null && ModList.get().isLoaded(CURIO_MOD_ID);
            } catch (Throwable t) {
                present = false;
            }
            if (present) {
                try {
                    Class<?> api = Class.forName(API_CLASS);
                    getCuriosInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
                    Class<?> handler = Class.forName(HANDLER_INTERFACE);
                    getEquippedCurios = handler.getMethod("getEquippedCurios");
                } catch (Throwable t) {
                    failed = true;
                    LOG.warn("[projectmach] Curios is installed but its API could not be reached, "
                            + "accessory slots stay disabled: {}", t.toString());
                }
            }
            loaded = present;
        }
        return loaded.booleanValue() && !failed;
    }

    




    public static ItemStack wornStack(Player player) {
        scan(player);
        return cachedStack;
    }

    



    public static ItemStack elytraLikeCurio(Player player) {
        scan(player);
        return cachedElytra;
    }

    
    public static boolean hasElytraLikeCurio(Player player) {
        return !elytraLikeCurio(player).isEmpty();
    }

    



    public static ItemStack removeWornCurio(Player player) {
        if (player == null || !active()) {
            return ItemStack.EMPTY;
        }
        try {
            Object lazy = getCuriosInventory.invoke(null, player);
            if (lazy instanceof LazyOptional<?> optional) {
                Object handler = optional.orElse(null);
                if (handler != null) {
                    Object inventory = getEquippedCurios.invoke(handler);
                    if (inventory instanceof IItemHandlerModifiable items) {
                        for (int slot = 0; slot < items.getSlots(); slot++) {
                            ItemStack stack = items.getStackInSlot(slot);
                            if (stack.getItem() instanceof MachDriveItem) {
                                ItemStack removed = stack.copy();
                                items.setStackInSlot(slot, ItemStack.EMPTY);
                                invalidate();
                                return removed;
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            LOG.warn("[projectmach] Curios core removal failed: {}", t.toString());
        }
        return ItemStack.EMPTY;
    }

    private static void invalidate() {
        cachedPlayer = null;
        cachedTick = Integer.MIN_VALUE;
        cachedStack = ItemStack.EMPTY;
        cachedElytra = ItemStack.EMPTY;
        cachedElytraSlot = -1;
    }

    private static void scan(Player player) {
        if (player == null || !active()) {
            return;
        }
        
        
        UUID id = player.getUUID();
        int tick = player.tickCount;
        if (id.equals(cachedPlayer) && tick == cachedTick) {
            return;
        }
        ItemStack unit = ItemStack.EMPTY;
        ItemStack elytra = ItemStack.EMPTY;
        int elytraSlot = -1;
        try {
            Object lazy = getCuriosInventory.invoke(null, player);
            if (lazy instanceof LazyOptional<?> optional) {
                Object handler = optional.orElse(null);
                if (handler != null) {
                    Object inventory = getEquippedCurios.invoke(handler);
                    if (inventory instanceof IItemHandlerModifiable items) {
                        for (int slot = 0; slot < items.getSlots(); slot++) {
                            ItemStack stack = items.getStackInSlot(slot);
                            if (stack.isEmpty()) {
                                continue;
                            }
                            if (stack.getItem() instanceof MachDriveItem) {
                                if (unit.isEmpty()) {
                                    unit = stack;
                                }
                            } else if (elytra.isEmpty() && isElytraLike(stack, player)) {
                                elytra = stack;
                                elytraSlot = slot;
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[projectmach] Curios inventory read failed, accessory slots stay disabled: {}",
                    t.toString());
            return;
        }
        cachedPlayer = id;
        cachedTick = tick;
        cachedStack = unit;
        cachedElytra = elytra;
        cachedElytraSlot = elytraSlot;
    }

    




    private static boolean isElytraLike(ItemStack stack, Player player) {
        try {
            if (stack.getItem() instanceof ElytraItem) {
                return true;
            }
            if (stack.canElytraFly(player)) {
                return true;
            }
            String path = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem())
                    .toString().toLowerCase(java.util.Locale.ROOT);
            return path.contains("elytra") || path.contains("glider");
        } catch (Throwable t) {
            return false;
        }
    }
}
