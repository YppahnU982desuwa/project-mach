package dev.local.elytraflightfx.network;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.survival.MachCoreData;
import dev.local.elytraflightfx.survival.SurvivalConfig;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;































@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class PeerBridgeServer {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ProjectMach");

    
    private static final int MAX_CHUNK_QUEUE = 256;
    
    private static final int MAX_SURFACE_QUEUE = 16;
    
    private static final int CHUNK_BUDGET_PER_TICK = 8;
    
    private static final int SURFACE_BUDGET_PER_TICK = 2;
    
    private static final int JOB_TIMEOUT_TICKS = 200;
    
    private static final int ANCHOR_TIMEOUT_TICKS = 600;
    
    private static final int MAX_CHUNK_COORD = 2_000_000;

    
    private static final class PeerState {
        boolean anchorPending;
        int anchorSeq;
        double ax;
        double ay;
        double az;
        float anchorYaw;
        float anchorPitch;
        int anchorWait;

        
        boolean resumePending;
        double rx;
        double ry;
        double rz;
        float resumeYaw;
        float resumePitch;
        int resumeWait;

        
        final ArrayDeque<int[]> chunks = new ArrayDeque<>();
        
        final ArrayDeque<int[]> surfaces = new ArrayDeque<>();
        
        final Set<Long> forced = new HashSet<>();
    }

    private static final Map<UUID, PeerState> PEERS = new HashMap<>();

    
    private static volatile long lastTickEndNs;
    private static volatile long lastTickMs;
    
    private static boolean anchorProbed;
    private static boolean pushProbed;

    private PeerBridgeServer() {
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
        long now = System.nanoTime();
        if (lastTickEndNs != 0L) {
            lastTickMs = Math.min((now - lastTickEndNs) / 1_000_000L, 5_000L);
        } else {
            lastTickMs = 0L;
        }
        lastTickEndNs = now;

        if (!SurvivalConfig.peerChunkSkip()) {
            if (!PEERS.isEmpty()) {
                PEERS.clear();
            }
            return;
        }
        if (PEERS.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PeerState state = PEERS.get(player.getUUID());
            if (state == null) {
                continue;
            }
            if (player.hasDisconnected() || player.isRemoved()) {
                PEERS.remove(player.getUUID());
                continue;
            }
            try {
                pumpResume(player, state);
                pumpAnchor(player, state);
                pumpChunks(player, state);
                pumpSurfaces(player, state);
            } catch (Throwable t) {
                
                LOG.debug("[projectmach] peer pump failed for {}: {}", player.getName().getString(), t.toString());
            }
        }
    }

    




    public static int worldIdentity(MinecraftServer server) {
        if (server == null) {
            return 0;
        }
        String name = server.getWorldData().getLevelName();
        long seed = 0L;
        try {
            if (server.overworld() != null) {
                seed = server.overworld().getSeed();
            }
        } catch (Throwable ignored) {
            
        }
        return 31 * name.hashCode() + Long.hashCode(seed);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            
            
            
            
            ContrailNetwork.sendPeerHello(player, SurvivalConfig.peerChunkSkip(),
                    worldIdentity(player.server));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            releaseForced(player.serverLevel(), PEERS.remove(player.getUUID()));
        }
    }

    

    




    public static void handlePathHeights(ServerPlayer from, int[] xs, int[] zs) {
        if (from == null || from.hasDisconnected() || xs == null || zs == null || xs.length == 0) {
            return;
        }
        if (!SurvivalConfig.peerChunkSkip() || !MachCoreData.hasCore(from)) {
            return;
        }
        int count = Math.min(Math.min(xs.length, zs.length), 12);
        int[] hx = java.util.Arrays.copyOf(xs, count);
        int[] hz = java.util.Arrays.copyOf(zs, count);
        int[] hs = new int[count];
        ServerLevel level = from.serverLevel();
        for (int i = 0; i < count; ++i) {
            hs[i] = dev.local.elytraflightfx.survival.PathSurfaceProbe.surfaceAt(level, hx[i], hz[i]);
        }
        ContrailNetwork.sendPathHeights(from, hx, hz, hs);
    }

    




    public static void handleRequest(ServerPlayer from, int seq, int op, double x, double y, double z,
                                     float yaw, float pitch, int a, int b) {
        if (from == null || from.hasDisconnected()) {
            return;
        }
        if (op == ContrailNetwork.PEER_OP_HELLO) {
            ContrailNetwork.sendPeerHello(from, SurvivalConfig.peerChunkSkip(),
                    worldIdentity(from.server));
            return;
        }
        if (!SurvivalConfig.peerChunkSkip()) {
            return;
        }
        if (op == ContrailNetwork.PEER_OP_STATUS) {
            ContrailNetwork.sendPeerReply(from, seq, op, ContrailNetwork.PEER_STATUS_OK,
                    (int) Math.min(Integer.MAX_VALUE, lastTickMs), (int) serverTickAgeMs(),
                    pendingTasks(from));
            return;
        }
        if (op == ContrailNetwork.PEER_OP_PROTECT) {
            
            
            
            
            dev.local.elytraflightfx.survival.BodyGuard.protect(from, a != 0);
            return;
        }
        
        
        if (!MachCoreData.hasCore(from)) {
            return;
        }
        PeerState state = PEERS.computeIfAbsent(from.getUUID(), key -> new PeerState());
        switch (op) {
            case ContrailNetwork.PEER_OP_ANCHOR -> {
                
                
                state.anchorPending = true;
                state.anchorSeq = seq;
                state.ax = x;
                state.ay = y;
                state.az = z;
                state.anchorYaw = yaw;
                state.anchorPitch = pitch;
                state.anchorWait = 0;
            }
            case ContrailNetwork.PEER_OP_RESUME -> {
                
                
                state.resumePending = true;
                state.rx = x;
                state.ry = y;
                state.rz = z;
                state.resumeYaw = yaw;
                state.resumePitch = pitch;
                state.resumeWait = 0;
            }
            case ContrailNetwork.PEER_OP_ROTATION -> {
                
                
                from.setYRot(yaw);
                from.setXRot(pitch);
                from.setDeltaMovement(0.0D, 0.0D, 0.0D);
                from.fallDistance = 0.0F;
            }
            case ContrailNetwork.PEER_OP_CLEAR_GLIDE -> {
                try {
                    if (from.isFallFlying()) {
                        from.stopFallFlying();
                    }
                } catch (Throwable ignored) {
                    
                }
            }
            case ContrailNetwork.PEER_OP_CACHE_RADIUS -> {
                int radius = Math.max(2, Math.min(64, a));
                try {
                    from.connection.send(new ClientboundSetChunkCacheRadiusPacket(radius));
                } catch (Throwable ignored) {
                }
            }
            case ContrailNetwork.PEER_OP_SURFACE -> {
                if (validChunk(a >> 4, b >> 4)) {
                    if (state.surfaces.size() >= MAX_SURFACE_QUEUE) {
                        state.surfaces.pollFirst();
                    }
                    state.surfaces.addLast(new int[]{a, b, seq, 0});
                }
            }
            case ContrailNetwork.PEER_OP_SURFACE_RESCUE -> {
                
                
                
                try {
                    dev.local.elytraflightfx.survival.SurfaceRescue.request(from.getServer(), from.getUUID(),
                            from.serverLevel().dimension(), x, y, z, a);
                } catch (Throwable ignored) {
                    
                }
            }
            default -> {
                if (!validChunk(a, b)) {
                    ContrailNetwork.sendPeerReply(from, seq, op, ContrailNetwork.PEER_STATUS_FAIL, 0, 0, 0);
                    return;
                }
                if (state.chunks.size() >= MAX_CHUNK_QUEUE) {
                    state.chunks.pollFirst();
                }
                state.chunks.addLast(new int[]{op, a, b, seq, 0});
            }
        }
    }

    

    



    private static void pumpAnchor(ServerPlayer player, PeerState state) {
        if (!state.anchorPending) {
            return;
        }
        if (++state.anchorWait > ANCHOR_TIMEOUT_TICKS) {
            state.anchorPending = false;
            ContrailNetwork.sendPeerReply(player, state.anchorSeq, ContrailNetwork.PEER_OP_ANCHOR,
                    ContrailNetwork.PEER_STATUS_FAIL, 0, 0, 0);
            return;
        }
        ServerLevel level = player.serverLevel();
        int blockX = Mth.floor(state.ax);
        int blockZ = Mth.floor(state.az);
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) {
            ticket(level, chunkX, chunkZ);
            return;
        }
        int seq = state.anchorSeq;
        try {
            int surface = sampleLandingSurface(chunk, blockX, blockZ);
            state.anchorPending = false;
            state.anchorWait = 0;
            player.setPos(state.ax, state.ay, state.az);
            player.setYRot(state.anchorYaw);
            player.setXRot(state.anchorPitch);
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.fallDistance = 0.0F;
            resetMoveBookkeeping(player, state.ax, state.ay, state.az);
            
            
            
            level.getChunkSource().move(player);
            ContrailNetwork.sendPeerReply(player, seq, ContrailNetwork.PEER_OP_ANCHOR,
                    ContrailNetwork.PEER_STATUS_OK, surface, 0, 0);
            if (!anchorProbed) {
                anchorProbed = true;
                LOG.info("[projectmach] peer anchor applied for {} at {},{},{} surface={}",
                        player.getName().getString(), Mth.floor(state.ax), Mth.floor(state.ay),
                        Mth.floor(state.az), surface);
            }
        } catch (Throwable t) {
            state.anchorPending = false;
            ContrailNetwork.sendPeerReply(player, seq, ContrailNetwork.PEER_OP_ANCHOR,
                    ContrailNetwork.PEER_STATUS_FAIL, 0, 0, 0);
            LOG.debug("[projectmach] peer anchor failed for {}: {}", player.getName().getString(), t.toString());
        }
    }

    





    private static void pumpResume(ServerPlayer player, PeerState state) {
        if (!state.resumePending) {
            return;
        }
        if (++state.resumeWait > ANCHOR_TIMEOUT_TICKS) {
            state.resumePending = false;
            LOG.info("[projectmach] peer resume gave up for {} (destination chunk never loaded)",
                    player.getName().getString());
            return;
        }
        ServerLevel level = player.serverLevel();
        int chunkX = Mth.floor(state.rx) >> 4;
        int chunkZ = Mth.floor(state.rz) >> 4;
        if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
            ticket(level, chunkX, chunkZ);
            return;
        }
        state.resumePending = false;
        try {
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.fallDistance = 0.0F;
            
            
            player.connection.teleport(state.rx, state.ry, state.rz, state.resumeYaw, state.resumePitch);
            LOG.info("[projectmach] peer resume teleport for {} to {},{},{}",
                    player.getName().getString(), Mth.floor(state.rx), Mth.floor(state.ry),
                    Mth.floor(state.rz));
        } catch (Throwable t) {
            LOG.debug("[projectmach] peer resume failed for {}: {}", player.getName().getString(), t.toString());
        }
    }

    
    private static void pumpChunks(ServerPlayer player, PeerState state) {
        int budget = CHUNK_BUDGET_PER_TICK;
        ServerLevel level = player.serverLevel();
        while (budget-- > 0 && !state.chunks.isEmpty()) {
            int[] job = state.chunks.pollFirst();
            try {
                processChunkJob(player, level, state, job);
            } catch (Throwable t) {
                reply(player, job[3], job[0], ContrailNetwork.PEER_STATUS_FAIL, job[1], job[2], 0);
            }
        }
    }

    private static void processChunkJob(ServerPlayer player, ServerLevel level, PeerState state, int[] job) {
        int op = job[0];
        int chunkX = job[1];
        int chunkZ = job[2];
        int seq = job[3];
        int wait = job[4];
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (op == ContrailNetwork.PEER_OP_CHUNK_UNFORCE) {
            ChunkPos pos = new ChunkPos(chunkX, chunkZ);
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
            state.forced.remove(key);
            reply(player, seq, op, ContrailNetwork.PEER_STATUS_OK, chunkX, chunkZ, 0);
            return;
        }
        if (op == ContrailNetwork.PEER_OP_CHUNK_STATUS) {
            boolean ready = level.getChunkSource().hasChunk(chunkX, chunkZ);
            reply(player, seq, op, ContrailNetwork.PEER_STATUS_OK, chunkX, chunkZ,
                    ready ? ContrailNetwork.PEER_STATUS_OK : ContrailNetwork.PEER_STATUS_FAIL);
            return;
        }
        if (op == ContrailNetwork.PEER_OP_CHUNK_DISK) {
            boolean exists = chunkExistsOnDisk(level, chunkX, chunkZ);
            reply(player, seq, op, ContrailNetwork.PEER_STATUS_OK, chunkX, chunkZ,
                    exists ? ContrailNetwork.PEER_STATUS_OK : ContrailNetwork.PEER_STATUS_FAIL);
            return;
        }
        
        if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            if (op == ContrailNetwork.PEER_OP_CHUNK_FORCE && state.forced.add(key)) {
                ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                level.getChunkSource().addRegionTicket(TicketType.FORCED, pos, 0, pos);
            } else {
                ticket(level, chunkX, chunkZ);
            }
            if (wait < JOB_TIMEOUT_TICKS) {
                job[4] = wait + 1;
                state.chunks.addLast(job);
            }
            return;
        }
        if (op == ContrailNetwork.PEER_OP_CHUNK_PUSH) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk != null) {
                pushChunk(player, level, chunk);
                if (!pushProbed) {
                    pushProbed = true;
                    LOG.info("[projectmach] peer chunk push for {} chunk={},{}",
                            player.getName().getString(), chunkX, chunkZ);
                }
            }
        }
        reply(player, seq, op, ContrailNetwork.PEER_STATUS_OK, chunkX, chunkZ, 0);
    }

    
    private static void pumpSurfaces(ServerPlayer player, PeerState state) {
        int budget = SURFACE_BUDGET_PER_TICK;
        ServerLevel level = player.serverLevel();
        while (budget-- > 0 && !state.surfaces.isEmpty()) {
            int[] probe = state.surfaces.pollFirst();
            int blockX = probe[0];
            int blockZ = probe[1];
            int seq = probe[2];
            int wait = probe[3];
            int chunkX = blockX >> 4;
            int chunkZ = blockZ >> 4;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                ticket(level, chunkX, chunkZ);
                if (wait < JOB_TIMEOUT_TICKS) {
                    probe[3] = wait + 1;
                    state.surfaces.addLast(probe);
                }
                continue;
            }
            int surface = sampleLandingSurface(chunk, blockX, blockZ);
            ContrailNetwork.sendPeerReply(player, seq, ContrailNetwork.PEER_OP_SURFACE,
                    surface == Integer.MIN_VALUE ? ContrailNetwork.PEER_STATUS_FAIL : ContrailNetwork.PEER_STATUS_OK,
                    blockX, blockZ, surface);
        }
    }

    

    private static void reply(ServerPlayer player, int seq, int op, int status, int chunkX, int chunkZ) {
        ContrailNetwork.sendPeerReply(player, seq, op, status, chunkX, chunkZ, 0);
    }

    private static void reply(ServerPlayer player, int seq, int op, int status, int chunkX, int chunkZ,
                              int flag) {
        ContrailNetwork.sendPeerReply(player, seq, op, status, chunkX, chunkZ, flag);
    }

    
    private static void ticket(ServerLevel level, int chunkX, int chunkZ) {
        try {
            if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                return;
            }
            ChunkPos pos = new ChunkPos(chunkX, chunkZ);
            level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 0, pos);
        } catch (Throwable ignored) {
            
        }
    }

    
    private static void pushChunk(ServerPlayer player, ServerLevel level, LevelChunk chunk) {
        try {
            player.connection.send(new ClientboundLevelChunkWithLightPacket(
                    chunk, level.getLightEngine(), null, null));
        } catch (Throwable ignored) {
            
        }
    }

    



    private static int sampleLandingSurface(LevelChunk chunk, int blockX, int blockZ) {
        int best = Integer.MIN_VALUE;
        int minY = chunk.getMinBuildHeight();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        (blockX + dx) & 15, (blockZ + dz) & 15);
                if (height > minY && height > best) {
                    best = height;
                }
            }
        }
        return best;
    }

    private static boolean validChunk(int chunkX, int chunkZ) {
        return Math.abs((long) chunkX) <= MAX_CHUNK_COORD && Math.abs((long) chunkZ) <= MAX_CHUNK_COORD;
    }

    
    private static long serverTickAgeMs() {
        long last = lastTickEndNs;
        if (last == 0L) {
            return 0L;
        }
        return Math.min((System.nanoTime() - last) / 1_000_000L, 10_000L);
    }

    private static int pendingTasks(ServerPlayer player) {
        try {
            return player.serverLevel().getChunkSource().getPendingTasksCount();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    
    private static void releaseForced(ServerLevel level, PeerState state) {
        if (state == null || state.forced.isEmpty() || level == null) {
            return;
        }
        for (long key : state.forced) {
            try {
                ChunkPos pos = new ChunkPos(key);
                level.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
            } catch (Throwable ignored) {
                
            }
        }
        state.forced.clear();
    }

    
    private static boolean chunkExistsOnDisk(ServerLevel level, int chunkX, int chunkZ) {
        try {
            MinecraftServer server = level.getServer();
            Path root = server.getWorldPath(LevelResource.ROOT);
            String dimensionFolder = dimensionFolder(level.dimension().location());
            Path regionDir = dimensionFolder.isEmpty()
                    ? root.resolve("region") : root.resolve(dimensionFolder).resolve("region");
            Path file = regionDir.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
            if (!Files.exists(file)) {
                return false;
            }
            byte[] header = new byte[4096];
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file.toFile(), "r")) {
                raf.readFully(header);
            }
            int index = (chunkX & 31) + (chunkZ & 31) * 32;
            int offset = index * 4;
            int sectorOffset = ((header[offset] & 255) << 16) | ((header[offset + 1] & 255) << 8)
                    | (header[offset + 2] & 255);
            int sectorCount = header[offset + 3] & 255;
            return sectorOffset != 0 && sectorCount != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String dimensionFolder(net.minecraft.resources.ResourceLocation id) {
        if (id.equals(net.minecraft.world.level.Level.OVERWORLD.location())) {
            return "";
        }
        if (id.equals(net.minecraft.world.level.Level.NETHER.location())) {
            return "DIM-1";
        }
        if (id.equals(net.minecraft.world.level.Level.END.location())) {
            return "DIM1";
        }
        return "dimensions/" + id.getNamespace() + "/" + id.getPath();
    }

    






    private static void resetMoveBookkeeping(ServerPlayer serverPlayer, double x, double y, double z) {
        Object listener = serverPlayer.connection;
        if (listener == null) {
            return;
        }
        resetMoveField(listener, x, "f_9753_", "firstGoodX");
        resetMoveField(listener, y, "f_9754_", "firstGoodY");
        resetMoveField(listener, z, "f_9755_", "firstGoodZ");
        resetMoveField(listener, x, "f_9756_", "lastGoodX");
        resetMoveField(listener, y, "f_9757_", "lastGoodY");
        resetMoveField(listener, z, "f_9758_", "lastGoodZ");
    }

    private static void resetMoveField(Object target, double value, String srg, String official) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            for (String name : new String[]{srg, official}) {
                try {
                    java.lang.reflect.Field field = type.getDeclaredField(name);
                    field.setAccessible(true);
                    field.setDouble(target, value);
                    return;
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }
}
