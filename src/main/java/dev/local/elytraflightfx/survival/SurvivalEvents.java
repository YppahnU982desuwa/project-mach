package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.compat.ElytraAccessoryGuard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraftforge.event.TickEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.level.GameRules;


@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class SurvivalEvents {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ProjectMach");

    
    private static final Map<UUID, ItemStack> KEPT_CORES = new HashMap<>();

    





    private static final Map<UUID, net.minecraft.nbt.CompoundTag> DEATH_LOGS = new HashMap<>();

    private SurvivalEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ItemStack worn = MachCoreData.wornCore(player);
            boolean offlineBefore = !worn.isEmpty() && MachCoreData.offline(worn);
            double burstBefore = worn.isEmpty() ? 0.0D
                    : MachCoreData.burstFuel(worn) + MachCoreData.burstHeat(worn);
            
            
            if (!worn.isEmpty() && !offlineBefore) {
                player.resetFallDistance();
            }
            SurvivalEngine.tick(player);
            
            ElytraAccessoryGuard.tickServer(player);
            ItemStack after = MachCoreData.wornCore(player);
            boolean offlineAfter = !after.isEmpty() && MachCoreData.offline(after);
            double burstAfter = after.isEmpty() ? 0.0D
                    : MachCoreData.burstFuel(after) + MachCoreData.burstHeat(after);
            
            
            
            
            
            boolean burstCharging = burstAfter > 0.0D || burstBefore > 0.0D;
            if (offlineBefore != offlineAfter || burstCharging || player.tickCount % 10 == 0) {
                SurvivalNetwork.send(player);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SurvivalNetwork.send(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SurvivalReports.clear(player);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        
        
        
        
        
        
        MachPlayerData.copy(event.getOriginal(), event.getEntity());
        if (event.getEntity() instanceof ServerPlayer respawned) {
            net.minecraft.nbt.CompoundTag saved = DEATH_LOGS.remove(respawned.getUUID());
            if (saved != null && !MachPlayerData.hasLog(respawned)) {
                MachPlayerData.restore(respawned, saved);
                LOG.info("[projectmach] restored the flight log snapshot after death (deaths keep the log)");
            }
        }
        if (event.getEntity() instanceof ServerPlayer copied) {
            LOG.info("[projectmach] pilot data carried over the player clone (death={}, mk={})",
                    event.isWasDeath(), MachPlayerData.mk(copied));
        }
        if (!event.isWasDeath()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack kept = KEPT_CORES.remove(player.getUUID());
        if (kept != null && !kept.isEmpty()) {
            player.setItemSlot(EquipmentSlot.CHEST, kept);
        }
    }

    






    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty() || MachCoreData.offline(core)) {
            return;
        }
        if (event.getSource().is(DamageTypeTags.IS_FALL)
                || event.getSource().is(DamageTypes.FLY_INTO_WALL)) {
            event.setCanceled(true);
        }
    }

    



    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (!core.isEmpty() && !MachCoreData.offline(core)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        
        
        DEATH_LOGS.put(player.getUUID(), MachPlayerData.snapshot(player));
        if (!SurvivalConfig.survivalEnabled() || player.isCreative()) {
            return;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            return;
        }
        
        
        if (MachCoreData.offline(core)) {
            MachPlayerData.count(player, MachPlayerData.Counter.CRASH);
        }
        
        
        
        
        boolean keepInventory = player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (keepInventory) {
            return;
        }
        boolean chestCore = player.getItemBySlot(EquipmentSlot.CHEST).getItem()
                instanceof dev.local.elytraflightfx.item.MachDriveItem;
        if (SurvivalConfig.dropCoreOnDeath() || !chestCore) {
            
            
            
            MachCoreData.clearConsumables(core);
            MachCoreData.setOffline(core, false);
            MachPlayerData.count(player, MachPlayerData.Counter.CORE_LOST);
        } else {
            
            KEPT_CORES.put(player.getUUID(), core.copy());
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }
    }
}
