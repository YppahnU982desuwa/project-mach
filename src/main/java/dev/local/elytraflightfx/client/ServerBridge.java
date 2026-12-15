package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;









public interface ServerBridge {

    ServerBridge NONE = new NoServer();
    ServerBridge LOCAL = new Local();

    
    boolean local();

    








    default boolean canReanchor() {
        return false;
    }

    




    default long observedServerTickAgeMs() {
        return -1L;
    }

    
    default long observedServerTickMs() {
        return -1L;
    }

    
    boolean hasChunk(LocalPlayer player, BlockPos pos);

    
    int surface(LocalPlayer player, int x, int z);

    
    boolean isFluid(LocalPlayer player, BlockPos pos);

    
    void requestChunk(LocalPlayer player, BlockPos pos);

    




    void pushChunk(LocalPlayer player, int chunkX, int chunkZ);

    
    void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ);

    
    boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ);

    



    boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ);

    
    void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ);

    
    void unforceChunk(LocalPlayer player, int chunkX, int chunkZ);

    
    boolean syncPlayer(LocalPlayer player);

    




    default boolean syncPlayerTo(LocalPlayer player, double x, double y, double z) {
        return false;
    }

    
    void alignPlayer(LocalPlayer player);

    









    default void syncRotation(LocalPlayer player) {
    }

    
    void widenClientCache(LocalPlayer player, int radiusChunks);

    
    float tickRatio();

    
    int pendingTasks();

    
    int viewDistance();

    
    int trackingViewDistance();

    




    boolean setViewDistance(int distance);

    
    void sample(Minecraft mc);

    




    default void requestSurface(LocalPlayer player, int blockX, int blockZ) {
    }

    
    default int sampledSurface(int blockX, int blockZ) {
        return Integer.MIN_VALUE;
    }

    



    default boolean canPathHeights() {
        return false;
    }

    



    default void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
    }

    
    default int landingSurface() {
        return Integer.MIN_VALUE;
    }

    



    default void serverTick() {
    }

    
    default boolean syncPending() {
        return false;
    }

    
    default boolean syncApplied() {
        return true;
    }

    





    default void setBodyProtected(LocalPlayer player, boolean protect) {
    }

    








    
    int RESCUE_SURFACE = 0;
    
    int RESCUE_VOID = 1;

    default boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z) {
        return beginSurfaceRescue(player, x, y, z, RESCUE_SURFACE);
    }

    default boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
        return false;
    }

    




    default boolean canSurfaceRescue() {
        return false;
    }

    





    default boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
        return false;
    }

    





    default boolean clearServerGlide(LocalPlayer player) {
        return false;
    }

    static ServerBridge current(Minecraft mc) {
        if (mc == null) {
            return NONE;
        }
        if (mc.getSingleplayerServer() != null) {
            return LOCAL;
        }
        
        
        return PeerServerBridge.INSTANCE.active(mc) ? PeerServerBridge.INSTANCE : NONE;
    }

    
    final class Local implements ServerBridge {

        private int lastServerTick = -1;
        private int accServer;
        private int accClient;
        private float ratio = -1.0F;
        
        private int viewDistanceOverride = -1;
        





        private volatile boolean syncPending;
        private volatile double syncX;
        private volatile double syncY;
        private volatile double syncZ;
        private volatile java.util.UUID syncPlayerId;
        private volatile net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> syncDimension;
        private volatile int syncRequested;
        private volatile int syncDone;
        
        private volatile float syncYaw;
        private volatile float syncPitch;
        
        private int syncWaitTicks;

        
        
        private volatile boolean resumePending;
        private volatile double resumeX;
        private volatile double resumeY;
        private volatile double resumeZ;
        private volatile float resumeYaw;
        private volatile float resumePitch;
        private volatile java.util.UUID resumePlayerId;
        private volatile net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> resumeDimension;
        private int resumeWaitTicks;
        
        private volatile int probeX = Integer.MIN_VALUE;
        private volatile int probeZ = Integer.MIN_VALUE;
        private volatile net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> probeDimension;
        private volatile int probeSurface = Integer.MIN_VALUE;
        private volatile int probeChunkX = Integer.MIN_VALUE;
        private volatile int probeChunkZ = Integer.MIN_VALUE;
        private volatile int anchorSurface = Integer.MIN_VALUE;

        @Override
        public boolean local() {
            return true;
        }

        @Override
        public boolean canReanchor() {
            
            return true;
        }

        private ServerLevel level(LocalPlayer player) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            return server == null || player == null ? null : server.getLevel(player.level().dimension());
        }

        private ServerPlayer serverPlayer(LocalPlayer player) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null) {
                return null;
            }
            for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
                if (candidate.getUUID().equals(player.getUUID())) {
                    return candidate;
                }
            }
            return null;
        }

        @Override
        public boolean hasChunk(LocalPlayer player, BlockPos pos) {
            ServerLevel level = level(player);
            return level != null && level.hasChunkAt(pos);
        }

        @Override
        public int surface(LocalPlayer player, int x, int z) {
            if (player == null || player.level() == null) {
                return Integer.MIN_VALUE;
            }
            
            
            
            
            net.minecraft.world.level.chunk.ChunkAccess chunk = player.level().getChunkSource().getChunk(
                    x >> 4, z >> 4, ChunkStatus.FULL, false);
            if (chunk == null) {
                return Integer.MIN_VALUE;
            }
            return chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
        }

        @Override
        public boolean isFluid(LocalPlayer player, BlockPos pos) {
            if (player == null || player.level() == null) {
                return false;
            }
            
            net.minecraft.world.level.chunk.ChunkAccess chunk = player.level().getChunkSource().getChunk(
                    pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
            return chunk instanceof LevelChunk levelChunk && !levelChunk.getFluidState(pos).isEmpty();
        }

        @Override
        public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
            if (!validChunkCoord(chunkX, chunkZ)) {
                MachProbe.event("chunk_coord_reject", "push " + chunkX + "," + chunkZ);
                return;
            }
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = level(player);
            if (server == null || level == null) {
                MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " no server/level");
                return;
            }
            MachProbe.event("push_begin", "chunk=" + chunkX + "," + chunkZ);
            server.execute(() -> {
                try {
                    ServerPlayer serverPlayer = serverPlayer(player);
                    if (serverPlayer == null) {
                        MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " no server player");
                        return;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                    if (chunk == null) {
                        
                        
                        
                        MachProbe.event("push_wait", "chunk=" + chunkX + "," + chunkZ);
                        return;
                    }
                    int highest = chunk.getHighestFilledSectionIndex();
                    ClientboundLevelChunkWithLightPacket packet = new ClientboundLevelChunkWithLightPacket(
                            chunk, level.getLightEngine(), null, null);
                    serverPlayer.connection.send(packet);
                    MachProbe.event("push_sent", "chunk=" + chunkX + "," + chunkZ
                            + " highest=" + highest);
                } catch (Throwable t) {
                    MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " "
                            + t.getClass().getSimpleName() + ": " + t.getMessage());
                }
            });
        }

        @Override
        public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = level(player);
            if (server == null || level == null) {
                return;
            }
            server.execute(() -> {
                try {
                    if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                        return;
                    }
                    net.minecraft.world.level.ChunkPos pos = new net.minecraft.world.level.ChunkPos(chunkX, chunkZ);
                    level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.UNKNOWN, pos, 0, pos);
                } catch (Throwable ignored) {
                    
                }
            });
        }

        @Override
        public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
            ServerLevel level = level(player);
            return level != null && level.getChunkSource().hasChunk(chunkX, chunkZ);
        }

        
        private final java.util.Map<java.nio.file.Path, byte[]> regionHeaders = new java.util.HashMap<>();
        private final java.util.Map<java.nio.file.Path, Long> regionStamps = new java.util.HashMap<>();

        @Override
        public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = level(player);
            if (server == null || level == null) {
                return false;
            }
            try {
                java.nio.file.Path root = server.getWorldPath(
                        net.minecraft.world.level.storage.LevelResource.ROOT);
                String dimFolder = dimensionFolder(level.dimension().location());
                java.nio.file.Path regionDir = dimFolder.isEmpty()
                        ? root.resolve("region") : root.resolve(dimFolder).resolve("region");
                java.nio.file.Path file = regionDir.resolve(
                        "r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
                byte[] header = regionHeader(file);
                if (header == null) {
                    return false;
                }
                int index = (chunkX & 31) + (chunkZ & 31) * 32;
                int i = index * 4;
                int sectorOffset = ((header[i] & 255) << 16) | ((header[i + 1] & 255) << 8) | (header[i + 2] & 255);
                int sectorCount = header[i + 3] & 255;
                return sectorOffset != 0 && sectorCount != 0;
            } catch (Throwable ignored) {
                return false;
            }
        }

        
        private static boolean validChunkCoord(int chunkX, int chunkZ) {
            return Math.abs((long) chunkX) <= 2_000_000L && Math.abs((long) chunkZ) <= 2_000_000L;
        }

        private byte[] regionHeader(java.nio.file.Path file) {
            try {
                long stamp = java.nio.file.Files.getLastModifiedTime(file).toMillis();
                Long cachedStamp = regionStamps.get(file);
                byte[] cached = regionHeaders.get(file);
                if (cached != null && cachedStamp != null && cachedStamp.longValue() == stamp) {
                    return cached;
                }
                byte[] header = new byte[4096];
                try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file.toFile(), "r")) {
                    raf.readFully(header);
                }
                if (regionHeaders.size() > 24) {
                    regionHeaders.clear();
                    regionStamps.clear();
                }
                regionHeaders.put(file, header);
                regionStamps.put(file, stamp);
                return header;
            } catch (Throwable ignored) {
                return null;
            }
        }

        @Override
        public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
            if (!validChunkCoord(chunkX, chunkZ)) {
                MachProbe.event("chunk_coord_reject", "force " + chunkX + "," + chunkZ);
                return;
            }
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = level(player);
            if (server == null || level == null) {
                return;
            }
            server.execute(() -> {
                try {
                    net.minecraft.world.level.ChunkPos pos = new net.minecraft.world.level.ChunkPos(chunkX, chunkZ);
                    if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                        level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.FORCED, pos, 0, pos);
                    }
                } catch (Throwable ignored) {
                }
            });
        }

        @Override
        public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = level(player);
            if (server == null || level == null) {
                return;
            }
            server.execute(() -> {
                try {
                    net.minecraft.world.level.ChunkPos pos = new net.minecraft.world.level.ChunkPos(chunkX, chunkZ);
                    level.getChunkSource().removeRegionTicket(net.minecraft.server.level.TicketType.FORCED, pos, 0, pos);
                } catch (Throwable ignored) {
                }
            });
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

        @Override
        public void requestChunk(LocalPlayer player, BlockPos pos) {
            ServerLevel level = level(player);
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (level == null || server == null) {
                return;
            }
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            if (level.hasChunkAt(pos)) {
                return;
            }
            
            
            
            server.execute(() -> {
                try {
                    if (level.getChunkSource().hasChunk(cx, cz)) {
                        return;
                    }
                    
                    
                    ChunkPos ticketPos = new ChunkPos(cx, cz);
                    level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.UNKNOWN,
                            ticketPos, 0, ticketPos);
                } catch (Throwable ignored) {
                    
                }
            });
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
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null) {
                return false;
            }
            
            
            
            
            syncX = x;
            syncY = y;
            syncZ = z;
            syncYaw = player.getYRot();
            syncPitch = player.getXRot();
            syncPlayerId = player.getUUID();
            syncDimension = player.level().dimension();
            syncRequested++;
            syncPending = true;
            syncWaitTicks = 0;
            return true;
        }

        @Override
        public boolean syncPending() {
            return syncPending;
        }

        @Override
        public boolean syncApplied() {
            return !syncPending && syncRequested > 0 && syncDone >= syncRequested;
        }

        @Override
        public void syncRotation(LocalPlayer player) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null) {
                return;
            }
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            java.util.UUID id = player.getUUID();
            
            
            server.execute(() -> {
                try {
                    ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
                    if (serverPlayer != null) {
                        serverPlayer.setYRot(yaw);
                        serverPlayer.setXRot(pitch);
                        
                        
                        
                        
                        
                        serverPlayer.setDeltaMovement(0.0D, 0.0D, 0.0D);
                        serverPlayer.fallDistance = 0.0F;
                    }
                } catch (Throwable ignored) {
                    
                }
            });
        }

        
        private boolean bodyProtected;
        private long bodyProtectedSentAt;

        @Override
        public void setBodyProtected(LocalPlayer player, boolean protect) {
            long now = System.nanoTime();
            
            if (protect == bodyProtected && now - bodyProtectedSentAt < 1_000_000_000L) {
                return;
            }
            bodyProtected = protect;
            bodyProtectedSentAt = now;
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null) {
                return;
            }
            java.util.UUID id = player.getUUID();
            server.execute(() -> {
                try {
                    ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
                    if (serverPlayer != null) {
                        dev.local.elytraflightfx.survival.BodyGuard.protect(serverPlayer, protect);
                    }
                } catch (Throwable ignored) {
                    
                }
            });
        }

        @Override
        public boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null || player.level() == null) {
                return false;
            }
            java.util.UUID id = player.getUUID();
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension =
                    player.level().dimension();
            server.execute(() -> dev.local.elytraflightfx.survival.SurfaceRescue.request(server, id, dimension,
                    x, y, z, reason));
            return true;
        }

        @Override
        public boolean canSurfaceRescue() {
            return true;
        }

        @Override
        public boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
            if (player == null || player.level() == null) {
                return false;
            }
            resumeX = x;
            resumeY = y;
            resumeZ = z;
            resumeYaw = yaw;
            resumePitch = pitch;
            resumePlayerId = player.getUUID();
            resumeDimension = player.level().dimension();
            resumeWaitTicks = 0;
            resumePending = true;
            return true;
        }

        






        private void pumpResume(MinecraftServer server) {
            if (!resumePending) {
                return;
            }
            if (++resumeWaitTicks > 600) {
                resumePending = false;
                MachProbe.event("flight_resume", "teleport gave up (destination chunk never loaded)");
                return;
            }
            java.util.UUID id = resumePlayerId;
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension = resumeDimension;
            if (id == null || dimension == null) {
                resumePending = false;
                return;
            }
            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                resumePending = false;
                return;
            }
            int chunkX = net.minecraft.util.Mth.floor(resumeX) >> 4;
            int chunkZ = net.minecraft.util.Mth.floor(resumeZ) >> 4;
            if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                
                
                ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.UNKNOWN, pos, 0, pos);
                return;
            }
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
            if (serverPlayer == null) {
                
                return;
            }
            resumePending = false;
            try {
                serverPlayer.setDeltaMovement(0.0D, 0.0D, 0.0D);
                serverPlayer.fallDistance = 0.0F;
                serverPlayer.connection.teleport(resumeX, resumeY, resumeZ, resumeYaw, resumePitch);
                MachProbe.event("flight_resume", "teleport x=" + String.format(java.util.Locale.ROOT, "%.0f", resumeX)
                        + " y=" + String.format(java.util.Locale.ROOT, "%.0f", resumeY)
                        + " z=" + String.format(java.util.Locale.ROOT, "%.0f", resumeZ));
            } catch (Throwable t) {
                MachProbe.event("flight_resume", "teleport failed: " + t);
            }
        }

        @Override
        public boolean clearServerGlide(LocalPlayer player) {            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null) {
                return false;
            }
            java.util.UUID id = player.getUUID();
            
            
            server.execute(() -> {
                try {
                    for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
                        if (candidate.getUUID().equals(id) && candidate.isFallFlying()) {
                            candidate.stopFallFlying();
                            MachProbe.event("server_glide_cleared", "");
                        }
                    }
                } catch (Throwable ignored) {
                    
                }
            });
            return true;
        }

        @Override
        public void requestSurface(LocalPlayer player, int blockX, int blockZ) {
            if (player == null || player.level() == null) {
                return;
            }
            probeX = blockX;
            probeZ = blockZ;
            probeDimension = player.level().dimension();
        }

        @Override
        public int sampledSurface(int blockX, int blockZ) {
            if (probeSurface != Integer.MIN_VALUE
                    && probeChunkX == (blockX >> 4) && probeChunkZ == (blockZ >> 4)) {
                return probeSurface;
            }
            return Integer.MIN_VALUE;
        }

        @Override
        public boolean canPathHeights() {
            return Minecraft.getInstance().getSingleplayerServer() != null;
        }

        @Override
        public void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null || player.level() == null) {
                return;
            }
            dev.local.elytraflightfx.survival.PathSurfaceProbe.request(server, player.level().dimension(), xs, zs);
        }

        @Override
        public int landingSurface() {
            return anchorSurface;
        }

        




        private void pumpProbe(MinecraftServer server) {
            int px = probeX;
            int pz = probeZ;
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension = probeDimension;
            if (px == Integer.MIN_VALUE || dimension == null) {
                return;
            }
            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                return;
            }
            int cx = px >> 4;
            int cz = pz >> 4;
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                ChunkPos ticketPos = new ChunkPos(cx, cz);
                level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.UNKNOWN,
                        ticketPos, 0, ticketPos);
                return;
            }
            int surface = sampleLandingSurface(chunk, px, pz);
            probeSurface = surface;
            probeChunkX = cx;
            probeChunkZ = cz;
        }

        




        private static int sampleLandingSurface(LevelChunk chunk, int blockX, int blockZ) {
            int best = Integer.MIN_VALUE;
            int minY = chunk.getMinBuildHeight();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int h = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            (blockX + dx) & 15, (blockZ + dz) & 15);
                    if (h > minY && h > best) {
                        best = h;
                    }
                }
            }
            return best;
        }

        




        @Override
        public void serverTick() {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null) {
                syncPending = false;
                return;
            }
            pumpProbe(server);
            
            
            pumpResume(server);
            if (!syncPending) {
                return;
            }
            if (++syncWaitTicks > 600) {
                
                
                syncPending = false;
                syncWaitTicks = 0;
                MachProbe.event("anchor_timeout", "destination chunk never loaded");
                return;
            }
            if (syncPlayerId == null || syncDimension == null) {
                syncPending = false;
                return;
            }
            ServerLevel level = server.getLevel(syncDimension);
            if (level == null) {
                syncPending = false;
                return;
            }
            int cx = net.minecraft.util.Mth.floor(syncX) >> 4;
            int cz = net.minecraft.util.Mth.floor(syncZ) >> 4;
            
            LevelChunk ready = level.getChunkSource().getChunkNow(cx, cz);
            if (ready == null) {
                ChunkPos ticketPos = new ChunkPos(cx, cz);
                level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.UNKNOWN,
                        ticketPos, 0, ticketPos);
                return;
            }
            ServerPlayer serverPlayer = null;
            for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
                if (candidate.getUUID().equals(syncPlayerId)) {
                    serverPlayer = candidate;
                    break;
                }
            }
            if (serverPlayer == null) {
                syncPending = false;
                return;
            }
            int requested = syncRequested;
            try {
                
                
                anchorSurface = sampleLandingSurface(ready,
                        net.minecraft.util.Mth.floor(syncX), net.minecraft.util.Mth.floor(syncZ));
                serverPlayer.setPos(syncX, syncY, syncZ);
                
                
                serverPlayer.setYRot(syncYaw);
                serverPlayer.setXRot(syncPitch);
                resetMoveBookkeeping(serverPlayer, syncX, syncY, syncZ);
                syncDone = requested;
                syncPending = syncRequested != requested;
            } catch (Throwable ignored) {
                
            }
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

        @Override
        public void alignPlayer(LocalPlayer player) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null || player == null || player.level() == null) {
                return;
            }
            double px = player.getX();
            double py = player.getY();
            double pz = player.getZ();
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension =
                    player.level().dimension();
            server.execute(() -> {
                try {
                    ServerLevel level = server.getLevel(dimension);
                    if (level == null) {
                        return;
                    }
                    
                    
                    if (level.getChunkSource().getChunkNow(
                            net.minecraft.util.Mth.floor(px) >> 4,
                            net.minecraft.util.Mth.floor(pz) >> 4) == null) {
                        return;
                    }
                    ServerPlayer serverPlayer = serverPlayer(player);
                    if (serverPlayer == null) {
                        return;
                    }
                    serverPlayer.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    serverPlayer.fallDistance = 0.0F;
                    serverPlayer.teleportTo(level, px, py, pz, yaw, pitch);
                } catch (Throwable ignored) {
                }
            });
        }

        @Override
        public void widenClientCache(LocalPlayer player, int radiusChunks) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null) {
                return;
            }
            int radius = Math.min(64, Math.max(12, radiusChunks));
            server.execute(() -> {
                try {
                    ServerPlayer serverPlayer = serverPlayer(player);
                    if (serverPlayer != null) {
                        serverPlayer.connection.send(
                                new net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket(radius));
                    }
                } catch (Throwable ignored) {
                }
            });
        }

        @Override
        public float tickRatio() {
            return ratio;
        }

        @Override
        public int pendingTasks() {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = server == null ? null : server.overworld();
            return level == null ? -1 : level.getChunkSource().getPendingTasksCount();
        }

        @Override
        public int viewDistance() {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            return server == null ? -1 : server.getPlayerList().getViewDistance();
        }

        @Override
        public int trackingViewDistance() {
            return viewDistanceOverride >= 0 ? viewDistanceOverride : viewDistance();
        }

        @Override
        public boolean setViewDistance(int distance) {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server == null) {
                return false;
            }
            
            
            
            
            
            
            
            viewDistanceOverride = distance;
            server.execute(() -> {
                try {
                    for (ServerLevel level : server.getAllLevels()) {
                        level.getChunkSource().setViewDistance(distance);
                    }
                } catch (Throwable t) {
                    org.slf4j.LoggerFactory.getLogger("ProjectMach")
                            .warn("[projectmach] view distance change to {} failed: {}", distance, t.toString());
                }
            });
            return true;
        }

        @Override
        public void sample(Minecraft mc) {
            MinecraftServer server = mc == null ? null : mc.getSingleplayerServer();
            if (server == null) {
                lastServerTick = -1;
                accServer = 0;
                accClient = 0;
                ratio = -1.0F;
                return;
            }
            int tick = server.getTickCount();
            if (lastServerTick >= 0 && tick >= lastServerTick) {
                accServer += tick - lastServerTick;
            }
            lastServerTick = tick;
            accClient++;
            if (accClient >= 20) {
                ratio = accServer / (float) accClient;
                accServer = 0;
                accClient = 0;
            }
        }
    }

    



    final class NoServer implements ServerBridge {

        @Override
        public boolean local() {
            return false;
        }

        @Override
        public boolean hasChunk(LocalPlayer player, BlockPos pos) {
            return player != null && player.level().hasChunkAt(pos);
        }

        @Override
        public int surface(LocalPlayer player, int x, int z) {
            return Integer.MIN_VALUE;
        }

        @Override
        public boolean isFluid(LocalPlayer player, BlockPos pos) {
            return player != null && player.level() != null
                    && player.level().hasChunkAt(pos)
                    && !player.level().getFluidState(pos).isEmpty();
        }

        @Override
        public void requestChunk(LocalPlayer player, BlockPos pos) {
            
        }

        @Override
        public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
            
        }

        @Override
        public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
            
        }

        @Override
        public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
            return false;
        }

        @Override
        public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
            return false;
        }

        @Override
        public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
        }

        @Override
        public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
        }

        @Override
        public boolean syncPlayer(LocalPlayer player) {
            return false;
        }

        @Override
        public void alignPlayer(LocalPlayer player) {
        }

        @Override
        public void widenClientCache(LocalPlayer player, int radiusChunks) {
        }

        @Override
        public float tickRatio() {
            return -1.0F;
        }

        @Override
        public int pendingTasks() {
            return -1;
        }

        @Override
        public int viewDistance() {
            return -1;
        }

        @Override
        public int trackingViewDistance() {
            return -1;
        }

        @Override
        public boolean setViewDistance(int distance) {
            return false;
        }

        @Override
        public void sample(Minecraft mc) {
            
        }
    }
}
