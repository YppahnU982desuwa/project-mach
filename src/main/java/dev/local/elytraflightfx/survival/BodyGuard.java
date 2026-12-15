package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

































@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class BodyGuard {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ProjectMach");

    
    private static final int LEASE_TICKS = 200;
    
    private static final int SWEEP_INTERVAL_TICKS = 20;

    
    private static final Map<UUID, Long> PROTECTED_UNTIL = new HashMap<>();
    
    private static final Map<UUID, Boolean> PREVIOUS_NO_GRAVITY = new HashMap<>();
    private static long serverTicks;

    private BodyGuard() {
    }

    



    public static void protect(ServerPlayer player, boolean on) {
        if (player == null) {
            return;
        }
        UUID id = player.getUUID();
        if (on) {
            boolean fresh = PROTECTED_UNTIL.put(id, serverTicks + LEASE_TICKS) == null;
            if (fresh) {
                PREVIOUS_NO_GRAVITY.put(id, player.isNoGravity());
                player.setInvulnerable(true);
                keepParked(player);
                LOG.info("[projectmach] body guard on for {} (the server copy is frozen during the chunk skip)",
                        player.getName().getString());
            } else {
                
                
                keepParked(player);
            }
        } else if (PROTECTED_UNTIL.remove(id) != null) {
            releaseParking(player);
            if (player.isInvulnerable()) {
                player.setInvulnerable(false);
            }
            LOG.info("[projectmach] body guard off for {}", player.getName().getString());
        }
    }

    







    private static void keepParked(ServerPlayer player) {
        if (!player.isNoGravity()) {
            player.setNoGravity(true);
        }
        if (!player.isFallFlying()) {
            player.startFallFlying();
        }
        if (player.onGround()) {
            player.setPos(player.getX(), player.getY() + 1.5D, player.getZ());
            player.setOnGround(false);
        }
        player.fallDistance = 0.0F;
        if (player.getDeltaMovement().lengthSqr() > 1.0E-6D) {
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
    }

    
    private static void releaseParking(ServerPlayer player) {
        Boolean previous = PREVIOUS_NO_GRAVITY.remove(player.getUUID());
        if (previous != null && player.isNoGravity() != previous.booleanValue()) {
            player.setNoGravity(previous.booleanValue());
        }
    }

    
    public static boolean isProtected(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        Long until = PROTECTED_UNTIL.get(player.getUUID());
        return until != null && until.longValue() > serverTicks;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        serverTicks++;
        if (PROTECTED_UNTIL.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server == null) {
            return;
        }
        
        
        for (Iterator<Map.Entry<UUID, Long>> park = PROTECTED_UNTIL.entrySet().iterator(); park.hasNext();) {
            ServerPlayer player = server.getPlayerList().getPlayer(park.next().getKey());
            if (player != null) {
                keepParked(player);
            }
        }
        if (serverTicks % SWEEP_INTERVAL_TICKS != 0) {
            return;
        }
        Iterator<Map.Entry<UUID, Long>> it = PROTECTED_UNTIL.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            if (entry.getValue().longValue() > serverTicks) {
                continue;
            }
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                releaseParking(player);
                if (player.isInvulnerable()) {
                    player.setInvulnerable(false);
                }
                LOG.info("[projectmach] body guard expired for {} (no refresh from the client)",
                        player.getName().getString());
            }
        }
    }

    




    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) {
            return;
        }
        if (isProtected(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    
    private static void clear(ServerPlayer player) {
        if (PROTECTED_UNTIL.remove(player.getUUID()) != null) {
            releaseParking(player);
            if (player.isInvulnerable()) {
                player.setInvulnerable(false);
            }
        }
    }
}
