package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;










@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class SurfaceRescue {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ProjectMach");

    
    private static final double END_VOID_LIFT_Y = 200.0D;

    
    public static final int REASON_SURFACE = 0;
    public static final int REASON_VOID = 1;

    private static final class Request {
        final UUID id;
        final ResourceKey<Level> dimension;
        final int x;
        final int z;
        final int reason;
        ChunkPos ticket;

        Request(UUID id, ResourceKey<Level> dimension, int x, int z, int reason) {
            this.id = id;
            this.dimension = dimension;
            this.x = x;
            this.z = z;
            this.reason = reason;
        }
    }

    private static final Map<UUID, Request> REQUESTS = new HashMap<>();

    private SurfaceRescue() {
    }

    
    public static void request(MinecraftServer server, UUID id, ResourceKey<Level> dimension,
                               double x, double y, double z, int reason) {
        if (server == null || id == null || dimension == null) {
            return;
        }
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        Request existing = REQUESTS.get(id);
        if (existing != null && existing.x == bx && existing.z == bz) {
            return;
        }
        Request request = new Request(id, dimension, bx, bz, reason);
        REQUESTS.put(id, request);
        armTicket(server, request);
        LOG.info("[projectmach] surface tp: requested column {} {} (point to point)", bx, bz);
    }

    




    private static volatile boolean surfaceTeleportLanded;

    public static boolean takeSurfaceTeleportLanded() {
        if (!surfaceTeleportLanded) {
            return false;
        }
        surfaceTeleportLanded = false;
        return true;
    }
    private static void armTicket(MinecraftServer server, Request request) {
        try {
            ServerLevel level = server.getLevel(request.dimension);
            if (level == null) {
                return;
            }
            ChunkPos pos = new ChunkPos(request.x >> 4, request.z >> 4);
            request.ticket = pos;
            level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 1, pos);
        } catch (Throwable ignored) {
            
        }
    }

    private static void releaseTicket(MinecraftServer server, Request request) {
        if (request.ticket == null) {
            return;
        }
        try {
            ServerLevel level = server.getLevel(request.dimension);
            if (level != null) {
                level.getChunkSource().removeRegionTicket(TicketType.UNKNOWN, request.ticket, 1, request.ticket);
            }
        } catch (Throwable ignored) {
            
        }
        request.ticket = null;
    }

    







    private static double survivalTargetY(ServerLevel level, int x, int z, int reason) {
        if (level.dimension() == Level.NETHER) {
            return netherTargetY(level, x, z);
        }
        if (level.dimension() == Level.END && reason == REASON_VOID) {
            
            
            return Math.min(END_VOID_LIFT_Y, level.getMaxBuildHeight() - 2.0D);
        }
        if (level.hasChunkAt(new BlockPos(x, 0, z))) {
            int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                return Math.min(height + 1.0D, level.getMaxBuildHeight() - 2.0D);
            }
        }
        for (int radius = 1; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos ring = new BlockPos(x + dx, 0, z + dz);
                    if (!level.hasChunkAt(ring)) {
                        continue;
                    }
                    int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ring.getX(), ring.getZ());
                    if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                        return Math.min(height + 1.0D, level.getMaxBuildHeight() - 2.0D);
                    }
                }
            }
        }
        if (level.dimension() == Level.END) {
            
            
            return Math.min(END_VOID_LIFT_Y, level.getMaxBuildHeight() - 2.0D);
        }
        return Double.NaN;
    }

    
    private static double netherTargetY(ServerLevel level, int x, int z) {
        BlockPos base = new BlockPos(x, 0, z);
        if (!level.hasChunkAt(base)) {
            return Double.NaN;
        }
        int min = level.getMinBuildHeight() + 1;
        int max = level.getMaxBuildHeight() - 3;
        for (int y = max; y >= min; y--) {
            BlockPos below = new BlockPos(x, y - 1, z);
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos head = new BlockPos(x, y + 1, z);
            var belowState = level.getBlockState(below);
            if (belowState.getCollisionShape(level, below).isEmpty()
                    || !belowState.getFluidState().isEmpty()) {
                continue;
            }
            var feetState = level.getBlockState(feet);
            if (!feetState.getCollisionShape(level, feet).isEmpty()
                    || !feetState.getFluidState().isEmpty()) {
                continue;
            }
            var headState = level.getBlockState(head);
            if (!headState.getCollisionShape(level, head).isEmpty()) {
                continue;
            }
            return y + 0.1D;
        }
        return Double.NaN;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || REQUESTS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server == null) {
            return;
        }
        Iterator<Map.Entry<UUID, Request>> iterator = REQUESTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Request request = iterator.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(request.id);
            ServerLevel level = server.getLevel(request.dimension);
            if (player == null || level == null) {
                releaseTicket(server, request);
                iterator.remove();
                continue;
            }
            if (player.isPassenger()) {
                
                
                releaseTicket(server, request);
                iterator.remove();
                continue;
            }
            
            
            if (level.getChunkSource().getChunkNow(request.x >> 4, request.z >> 4) == null) {
                armTicket(server, request);
                continue;
            }
            BlockPos column = new BlockPos(request.x, 0, request.z);
            if (!level.hasChunkAt(column)) {
                continue;
            }
            double targetY = survivalTargetY(level, request.x, request.z, request.reason);
            if (Double.isNaN(targetY)) {
                
                
                LOG.info("[projectmach] surface tp: no safe target at {} {}", request.x, request.z);
                releaseTicket(server, request);
                iterator.remove();
                continue;
            }
            player.connection.teleport(request.x + 0.5D, targetY, request.z + 0.5D,
                    player.getYRot(), player.getXRot());
            surfaceTeleportLanded = true;
            LOG.info("[projectmach] surface tp: teleported the player to y={} at {} {}",
                    String.format("%.1f", targetY), request.x, request.z);
            releaseTicket(server, request);
            iterator.remove();
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Request request = REQUESTS.remove(player.getUUID());
        if (request != null) {
            MinecraftServer server = player.getServer();
            if (server != null) {
                releaseTicket(server, request);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        REQUESTS.clear();
    }
}
