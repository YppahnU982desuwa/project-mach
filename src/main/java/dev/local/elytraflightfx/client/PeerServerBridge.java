package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.network.ContrailNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;





















final class PeerServerBridge implements ServerBridge {

    
    static final PeerServerBridge INSTANCE = new PeerServerBridge();

    
    private static final long READY_TTL_NS = 2_000_000_000L;
    
    private static final long NOT_READY_TTL_NS = 500_000_000L;
    
    private static final long QUERY_RETRY_NS = 1_000_000_000L;
    
    private static final long STATUS_ACTIVE_NS = 40_000_000L;
    
    private static final long STATUS_IDLE_NS = 1_000_000_000L;
    
    private static final int QUERY_BUDGET_PER_TICK = 8;
    
    private static final int MAX_CACHED = 4096;

    
    private static Object session;
    private static boolean supported;
    private static boolean allowed;
    private static int nextSeq = 1;
    
    private static int serverWorldHash = Integer.MIN_VALUE;

    
    
    private static boolean anchorPending;
    private static int anchorSeqSent = -1;
    private static int anchorSeqDone = -1;
    
    private static int anchorSurface = Integer.MIN_VALUE;

    
    
    private static boolean bodyProtectSent;
    private static long bodyProtectSentAt;

    
    private static final Map<Long, Integer> chunkReady = new HashMap<>();
    private static final Map<Long, Long> chunkReadyAt = new HashMap<>();
    private static final Map<Long, Integer> chunkOnDisk = new HashMap<>();
    private static final Map<Long, Integer> surfaceByChunk = new HashMap<>();
    private static final Set<Long> chunkQueryInFlight = new HashSet<>();
    private static final Map<Long, Long> chunkQuerySentAt = new HashMap<>();
    private static final Set<Long> diskQueryInFlight = new HashSet<>();
    private static final Set<Long> surfaceQueryInFlight = new HashSet<>();
    private static final Map<Long, Long> surfaceSentAt = new HashMap<>();

    
    private static long statusSentAt;
    private static long statusReplyAt;
    private static int serverTickMs = -1;
    private static int serverTickAgeMs = -1;
    private static int serverPendingTasks = -1;

    
    private static int queryBudget;

    private PeerServerBridge() {
    }

    

    
    static boolean active(Minecraft mc) {
        if (mc == null || mc.getConnection() == null) {
            if (session != null) {
                resetSession();
            }
            return false;
        }
        if (mc.getSingleplayerServer() != null) {
            
            return false;
        }
        Object connection = mc.getConnection();
        if (connection != session) {
            resetSession();
            session = connection;
            
            
            send(ContrailNetwork.PEER_OP_HELLO, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0, 0);
        }
        return supported && allowed;
    }

    private static void resetSession() {
        session = null;
        supported = false;
        allowed = false;
        nextSeq = 1;
        serverWorldHash = Integer.MIN_VALUE;
        anchorPending = false;
        anchorSeqSent = -1;
        anchorSeqDone = -1;
        anchorSurface = Integer.MIN_VALUE;
        bodyProtectSent = false;
        bodyProtectSentAt = 0L;
        chunkReady.clear();
        chunkReadyAt.clear();
        chunkOnDisk.clear();
        surfaceByChunk.clear();
        chunkQueryInFlight.clear();
        chunkQuerySentAt.clear();
        diskQueryInFlight.clear();
        surfaceQueryInFlight.clear();
        surfaceSentAt.clear();
        statusSentAt = 0L;
        statusReplyAt = 0L;
        serverTickMs = -1;
        serverTickAgeMs = -1;
        serverPendingTasks = -1;
        queryBudget = 0;
    }

    private static void send(int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
        int seq = nextSeq++;
        try {
            ContrailNetwork.sendPeerRequest(seq, op, x, y, z, yaw, pitch, a, b);
        } catch (Throwable ignored) {
            
        }
    }

    private static int sendWithSeq(int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
        int seq = nextSeq++;
        try {
            ContrailNetwork.sendPeerRequest(seq, op, x, y, z, yaw, pitch, a, b);
        } catch (Throwable ignored) {
            return -1;
        }
        return seq;
    }

    
    static void acceptReply(int seq, int op, int status, int i1, int i2, int i3) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getConnection() == null) {
            return;
        }
        
        
        if (session != mc.getConnection()) {
            resetSession();
            session = mc.getConnection();
        }
        boolean ok = status == ContrailNetwork.PEER_STATUS_OK;
        switch (op) {
            case ContrailNetwork.PEER_OP_HELLO -> {
                supported = true;
                allowed = ok;
                serverWorldHash = i1;
                MachProbe.event("peer_bridge", "hello allowed=" + ok + " world=" + i1);
            }
            case ContrailNetwork.PEER_OP_ANCHOR -> {
                if (seq != anchorSeqSent || !anchorPending) {
                    return;
                }
                anchorPending = false;
                if (ok) {
                    anchorSeqDone = seq;
                    anchorSurface = i1;
                    MachProbe.event("peer_anchor", "applied seq=" + seq + " surface=" + i1);
                } else {
                    MachProbe.event("peer_anchor", "failed seq=" + seq);
                }
            }
            case ContrailNetwork.PEER_OP_CHUNK_PUSH,
                 ContrailNetwork.PEER_OP_CHUNK_PREPARE,
                 ContrailNetwork.PEER_OP_CHUNK_FORCE -> {
                long key = ChunkPos.asLong(i1, i2);
                chunkQueryInFlight.remove(key);
                chunkQuerySentAt.remove(key);
                cacheReady(key, ok);
            }
            case ContrailNetwork.PEER_OP_CHUNK_UNFORCE -> {
                long key = ChunkPos.asLong(i1, i2);
                chunkReady.remove(key);
                chunkReadyAt.remove(key);
                chunkQueryInFlight.remove(key);
            }
            case ContrailNetwork.PEER_OP_CHUNK_STATUS -> {
                long key = ChunkPos.asLong(i1, i2);
                chunkQueryInFlight.remove(key);
                chunkQuerySentAt.remove(key);
                cacheReady(key, i3 == ContrailNetwork.PEER_STATUS_OK);
            }
            case ContrailNetwork.PEER_OP_CHUNK_DISK -> {
                long key = ChunkPos.asLong(i1, i2);
                diskQueryInFlight.remove(key);
                chunkOnDisk.put(key, i3 == ContrailNetwork.PEER_STATUS_OK ? 1 : 0);
            }
            case ContrailNetwork.PEER_OP_SURFACE -> {
                long key = ChunkPos.asLong(i1 >> 4, i2 >> 4);
                surfaceQueryInFlight.remove(key);
                surfaceSentAt.remove(key);
                if (ok) {
                    surfaceByChunk.put(key, i3);
                }
            }
            case ContrailNetwork.PEER_OP_STATUS -> {
                statusReplyAt = System.nanoTime();
                serverTickMs = i1;
                serverTickAgeMs = i2;
                serverPendingTasks = i3;
            }
            default -> {
            }
        }
    }

    private static void cacheReady(long key, boolean ready) {
        if (chunkReady.size() > MAX_CACHED) {
            chunkReady.clear();
            chunkReadyAt.clear();
        }
        chunkReady.put(key, ready ? 1 : 0);
        chunkReadyAt.put(key, System.nanoTime());
    }

    

    @Override
    public boolean local() {
        return false;
    }

    @Override
    public boolean canReanchor() {
        return supported && allowed;
    }

    @Override
    public boolean hasChunk(LocalPlayer player, BlockPos pos) {
        if (player == null || player.level() == null) {
            return false;
        }
        
        
        if (clientHasChunk(player, pos.getX() >> 4, pos.getZ() >> 4)) {
            return true;
        }
        
        
        Integer ready = chunkReady.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        return ready != null && ready == 1;
    }

    private static boolean clientHasChunk(LocalPlayer player, int chunkX, int chunkZ) {
        return player.level().getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null;
    }

    @Override
    public int surface(LocalPlayer player, int x, int z) {
        if (player == null || player.level() == null) {
            return Integer.MIN_VALUE;
        }
        
        
        ChunkAccess chunk = player.level().getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
        if (chunk != null) {
            int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
            if (height > player.level().getMinBuildHeight()) {
                return height;
            }
        }
        Integer sampled = surfaceByChunk.get(ChunkPos.asLong(x >> 4, z >> 4));
        return sampled == null ? Integer.MIN_VALUE : sampled;
    }

    @Override
    public boolean isFluid(LocalPlayer player, BlockPos pos) {
        return player != null && player.level() != null
                && clientHasChunk(player, pos.getX() >> 4, pos.getZ() >> 4)
                && !player.level().getFluidState(pos).isEmpty();
    }

    

    @Override
    public void requestChunk(LocalPlayer player, BlockPos pos) {
        send(ContrailNetwork.PEER_OP_CHUNK_PREPARE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F,
                pos.getX() >> 4, pos.getZ() >> 4);
    }

    @Override
    public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (chunkQueryInFlight.contains(key)) {
            return;
        }
        markQuery(key);
        send(ContrailNetwork.PEER_OP_CHUNK_PUSH, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
    }

    @Override
    public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (chunkQueryInFlight.contains(key)) {
            return;
        }
        markQuery(key);
        send(ContrailNetwork.PEER_OP_CHUNK_PREPARE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
    }

    @Override
    public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Integer cached = chunkReady.get(key);
        Long at = chunkReadyAt.get(key);
        long now = System.nanoTime();
        if (cached != null && at != null) {
            long ttl = cached == 1 ? READY_TTL_NS : NOT_READY_TTL_NS;
            if (now - at.longValue() < ttl) {
                return cached == 1;
            }
        }
        if (!chunkQueryInFlight.contains(key) && queryBudget > 0) {
            Long sentAt = chunkQuerySentAt.get(key);
            if (sentAt == null || now - sentAt.longValue() > QUERY_RETRY_NS) {
                queryBudget--;
                markQuery(key);
                chunkQuerySentAt.put(key, now);
                send(ContrailNetwork.PEER_OP_CHUNK_STATUS, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
            }
        }
        return false;
    }

    @Override
    public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Integer cached = chunkOnDisk.get(key);
        if (cached != null) {
            return cached == 1;
        }
        if (diskQueryInFlight.size() < 64 && !diskQueryInFlight.contains(key)) {
            diskQueryInFlight.add(key);
            send(ContrailNetwork.PEER_OP_CHUNK_DISK, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
        }
        return false;
    }

    @Override
    public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
        send(ContrailNetwork.PEER_OP_CHUNK_FORCE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
    }

    @Override
    public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
        send(ContrailNetwork.PEER_OP_CHUNK_UNFORCE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, chunkX, chunkZ);
    }

    @Override
    public boolean syncPlayer(LocalPlayer player) {
        if (player == null) {
            return false;
        }
        return syncPlayerTo(player, player.getX(), player.getY(), player.getZ());
    }

    @Override
    public boolean syncPlayerTo(LocalPlayer player, double x, double y, double z) {
        if (player == null) {
            return false;
        }
        int seq = sendWithSeq(ContrailNetwork.PEER_OP_ANCHOR, x, y, z,
                player.getYRot(), player.getXRot(), 0, 0);
        if (seq < 0) {
            return false;
        }
        anchorSeqSent = seq;
        anchorPending = true;
        
        
        
        return true;
    }

    @Override
    public boolean syncPending() {
        return anchorPending;
    }

    @Override
    public boolean syncApplied() {
        return !anchorPending && anchorSeqSent >= 0 && anchorSeqDone >= anchorSeqSent;
    }

    @Override
    public void alignPlayer(LocalPlayer player) {
        if (player != null) {
            syncPlayerTo(player, player.getX(), player.getY(), player.getZ());
        }
    }

    @Override
    public void syncRotation(LocalPlayer player) {
        if (player == null) {
            return;
        }
        send(ContrailNetwork.PEER_OP_ROTATION, 0.0D, 0.0D, 0.0D, player.getYRot(), player.getXRot(), 0, 0);
    }

    @Override
    public void setBodyProtected(LocalPlayer player, boolean protect) {
        long now = System.nanoTime();
        
        
        if (protect == bodyProtectSent && now - bodyProtectSentAt < 1_000_000_000L) {
            return;
        }
        bodyProtectSent = protect;
        bodyProtectSentAt = now;
        send(ContrailNetwork.PEER_OP_PROTECT, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, protect ? 1 : 0, 0);
    }

    @Override
    public boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
        
        
        
        if (!supported || !allowed) {
            return false;
        }
        send(ContrailNetwork.PEER_OP_SURFACE_RESCUE, x, y, z, 0.0F, 0.0F, reason, 0);
        MachProbe.event("surface_tp_request", "peer x=" + Math.round(x) + " y=" + Math.round(y)
                + " z=" + Math.round(z) + " reason=" + reason);
        return true;
    }

    @Override
    public boolean canSurfaceRescue() {
        return supported && allowed;
    }

    @Override
    public boolean canPathHeights() {
        return supported && allowed;
    }

    @Override
    public void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
        if (!supported || !allowed || xs == null || zs == null || xs.length == 0) {
            return;
        }
        int count = Math.min(Math.min(xs.length, zs.length), 6);
        ContrailNetwork.requestPathHeights(java.util.Arrays.copyOf(xs, count),
                java.util.Arrays.copyOf(zs, count));
    }

    @Override
    public boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
        
        
        send(ContrailNetwork.PEER_OP_RESUME, x, y, z, yaw, pitch, 0, 0);
        return true;
    }

    
    static int currentWorldHash() {
        return serverWorldHash;
    }

    @Override
    public boolean clearServerGlide(LocalPlayer player) {
        send(ContrailNetwork.PEER_OP_CLEAR_GLIDE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0, 0);
        return true;
    }

    @Override
    public void widenClientCache(LocalPlayer player, int radiusChunks) {
        send(ContrailNetwork.PEER_OP_CACHE_RADIUS, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F,
                Math.max(2, Math.min(64, radiusChunks)), 0);
    }

    @Override
    public void requestSurface(LocalPlayer player, int blockX, int blockZ) {
        long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
        if (surfaceQueryInFlight.contains(key) || surfaceQueryInFlight.size() >= 64) {
            return;
        }
        surfaceQueryInFlight.add(key);
        surfaceSentAt.put(key, System.nanoTime());
        send(ContrailNetwork.PEER_OP_SURFACE, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, blockX, blockZ);
    }

    @Override
    public int sampledSurface(int blockX, int blockZ) {
        Integer sampled = surfaceByChunk.get(ChunkPos.asLong(blockX >> 4, blockZ >> 4));
        return sampled == null ? Integer.MIN_VALUE : sampled;
    }

    @Override
    public int landingSurface() {
        return anchorSurface;
    }

    

    @Override
    public float tickRatio() {
        long now = System.nanoTime();
        if (statusReplyAt == 0L || now - statusReplyAt > 2_000_000_000L) {
            return -1.0F;
        }
        
        if (serverTickMs <= 70) {
            return 1.0F;
        }
        return Math.max(0.05F, Math.min(1.0F, 50.0F / Math.max(1, serverTickMs)));
    }

    @Override
    public long observedServerTickAgeMs() {
        if (statusReplyAt == 0L) {
            return -1L;
        }
        long now = System.nanoTime();
        if (now - statusReplyAt > 2_000_000_000L) {
            return -1L;
        }
        return (now - statusReplyAt) / 1_000_000L + Math.max(0, serverTickAgeMs);
    }

    @Override
    public long observedServerTickMs() {
        return statusReplyAt == 0L ? -1L : serverTickMs;
    }

    @Override
    public int pendingTasks() {
        long now = System.nanoTime();
        if (statusReplyAt == 0L || now - statusReplyAt > 2_000_000_000L) {
            return -1;
        }
        return serverPendingTasks;
    }

    @Override
    public int viewDistance() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options == null ? -1 : Math.max(2, mc.options.getEffectiveRenderDistance());
    }

    @Override
    public int trackingViewDistance() {
        return viewDistance();
    }

    @Override
    public boolean setViewDistance(int distance) {
        
        return false;
    }

    @Override
    public void sample(Minecraft mc) {
        queryBudget = QUERY_BUDGET_PER_TICK;
        if (mc == null || mc.getConnection() == null) {
            if (session != null) {
                resetSession();
            }
            return;
        }
        if (!active(mc)) {
            return;
        }
        
        
        long now = System.nanoTime();
        LocalPlayer player = mc.player;
        boolean flying = player != null && (player.isFallFlying() || ChunkSkip.isSkipping());
        long period = flying ? STATUS_ACTIVE_NS : STATUS_IDLE_NS;
        if (now - statusSentAt >= period) {
            statusSentAt = now;
            send(ContrailNetwork.PEER_OP_STATUS, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0, 0);
        }
        
        chunkQueryInFlight.removeIf(key -> {
            Long sentAt = chunkQuerySentAt.get(key);
            return sentAt != null && now - sentAt.longValue() > 3_000_000_000L;
        });
        if (diskQueryInFlight.size() > 256) {
            diskQueryInFlight.clear();
        }
        
        surfaceQueryInFlight.removeIf(key -> {
            Long sentAt = surfaceSentAt.get(key);
            return sentAt == null || now - sentAt.longValue() > 5_000_000_000L;
        });
        if (surfaceQueryInFlight.size() > 256) {
            surfaceQueryInFlight.clear();
        }
    }

    @Override
    public void serverTick() {
        
    }

    private static void markQuery(long key) {
        chunkQueryInFlight.add(key);
        chunkQuerySentAt.put(key, System.nanoTime());
    }
}
