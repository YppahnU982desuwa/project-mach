package dev.local.elytraflightfx.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraftforge.fml.ModList;













public final class PathSurfaceProbe {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ProjectMach");
    private static final java.util.concurrent.atomic.AtomicLong REQUESTS = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong SAMPLES = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong RESOLVED = new java.util.concurrent.atomic.AtomicLong();

    private PathSurfaceProbe() {
    }

    
    public static void request(MinecraftServer server, ResourceKey<Level> dimension, int[] xs, int[] zs) {
        if (server == null || dimension == null || xs == null || zs == null || xs.length == 0
                || !server.isSingleplayer()) {
            return;
        }
        final int[] reqX = xs.clone();
        final int[] reqZ = zs.clone();
        server.execute(() -> compute(server, dimension, reqX, reqZ));
    }

    private static void compute(MinecraftServer server, ResourceKey<Level> dimension, int[] xs, int[] zs) {
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            return;
        }
        long startNs = System.nanoTime();
        int resolved = 0;
        for (int i = 0; i < xs.length; i++) {
            int height = surfaceAt(level, xs[i], zs[i]);
            if (height != Integer.MIN_VALUE) {
                PathHeights.offer(xs[i], zs[i], height);
                resolved++;
            }
        }
        long tookUs = (System.nanoTime() - startNs) / 1_000L;
        long requests = REQUESTS.incrementAndGet();
        SAMPLES.addAndGet(xs.length);
        RESOLVED.addAndGet(resolved);
        if ((requests % 20) == 0) {
            LOG.info("[projectmach] path probe batch={} resolved={} took={}us totalSamples={} totalResolved={}",
                    xs.length, resolved, tookUs, SAMPLES.get(), RESOLVED.get());
        }
    }

    






    
    private static boolean isJjtOverworld(ServerLevel level) {
        try {
            if (!ModList.get().isLoaded("jjthunder_to_the_max")) {
                return false;
            }
            return level != null && level.dimension() == Level.OVERWORLD;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int surfaceAt(ServerLevel level, int x, int z) {
        if (level == null) {
            return Integer.MIN_VALUE;
        }
        try {
            if (level.dimension() == Level.NETHER) {
                return netherSurfaceAt(level, x, z);
            }
            BlockPos pos = new BlockPos(x, 0, z);
            if (level.hasChunkAt(pos)) {
                int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                    return height;
                }
            }
            if (isJjtOverworld(level)) {
                
                
                
                
                return Integer.MIN_VALUE;
            }
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (generator instanceof NoiseBasedChunkGenerator noise) {
                int height = noise.getBaseHeight(x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level,
                        level.getChunkSource().randomState());
                if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                    return height;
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
                            return height;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            
        }
        return Integer.MIN_VALUE;
    }

    



    private static int netherSurfaceAt(ServerLevel level, int x, int z) {
        BlockPos base = new BlockPos(x, 0, z);
        if (!level.hasChunkAt(base)) {
            return Integer.MIN_VALUE;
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
            return y;
        }
        return Integer.MIN_VALUE;
    }
}
