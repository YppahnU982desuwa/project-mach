package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.survival.PathHeights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;



















public class ChunkSkip {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static final double THRESHOLD_FLOOR = 7.0D;
    
    private static final double THRESHOLD_START = 10.0D;
    
    private static final double SKIP_MIN_SPEED = 8.0D;
    
    private static final int REENGAGE_COOLDOWN_TICKS = 20;
    
    private static final double RAISE_PER_TICK = 0.02D;
    
    private static final int RESCUE_RETRY_TICKS = 5;
    



    private static final double VOID_MARGIN = 1.0D;
    



    private static final int VOID_RESCUE_TICKS = 60;

    
    private static final double TERRAIN_SIGNAL_SPEED = 10.0D;
    
    private static final double HEALTH_SIGNAL_SPEED = 8.0D;
    
    private static final double SETTLE_TOLERANCE = 2.0D;
    
    private static final int SETTLE_GRACE_TICKS = 40;
    
    private static final int CLIENT_CHUNK_PATIENCE = 60;
    
    private static final int BURROW_TICKS = 10;
    
    private static final int LANDING_SYNC_DELAY_TICKS = 40;
    
    private static final int POST_LOAD_GRACE_TICKS = 40;
    






    private static final double LOD_LOAD_MARGIN = 8.0D;
    
    private static final double LOD_CONTACT_MARGIN = 12.0D;
    
    private static final int LOD_SAMPLES_PER_TICK = 12;
    
    private static final int PATH_REQUEST_LIMIT = 6;
    
    private static final int LOD_LOAD_COOLDOWN_TICKS = 20;
    
    private static final int FLIGHT_VIEW_DISTANCE = 2;
    
    private static final long SERVER_LAG_TICK_MS = 70L;
    
    private static final double SERVER_SKIP_MIN_ENGAGE_SPEED = 1.5D;
    
    private static final double TERRAIN_SKIP_MIN_ENGAGE_SPEED = 5.0D;
    
    private static final double SERVER_SKIP_MIN_HEIGHT = 20.0D;
    
    private static final int SERVER_SKIP_HOLD_TICKS = 60;
    
    private static final long CLIENT_LAG_TICK_MS = 100L;

    private static double threshold = THRESHOLD_START;
    private static boolean initialised;
    
    private static boolean skipWanted;
    
    private static boolean skipThisTick;
    private static boolean wasSkipping;
    private static boolean rescuePending;
    private static int rescueCooldown;
    private static int rescueAttempts;
    private static boolean voidHold;
    
    private static int voidEscapeTicks;
    private static int voidStuckTicks;
    
    private static int roofFloorGrace;
    private static final int ROOF_FLOOR_GRACE_TICKS = 240;
    private static double settledY = Double.NaN;
    private static int settleGrace;
    
    private static boolean inhibitPackets;
    
    private static Object lastLevel;
    private static boolean viewDistanceApplied;
    private static int burrowTicks;
    
    private static boolean forceLanding;
    private static int reengageCooldown;
    private static int preloadChunkX = Integer.MIN_VALUE;
    private static int preloadChunkZ = Integer.MIN_VALUE;
    private static int preloadAttempts;
    private static int preloadCooldown;
    private static int preloadHoldTicks;
    private static boolean preloadDone;
    
    private static int preloadBudget;
    private static int forcedChunkX = Integer.MIN_VALUE;
    private static int forcedChunkZ = Integer.MIN_VALUE;
    private static boolean landingApproachSynced;
    private static int pushCooldown;
    private static int pushProbeX = Integer.MIN_VALUE;
    private static int pushProbeZ;
    private static boolean pushProbePending;
    
    private static final int[][] LANDING_PATCH = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static int patchIndex;
    private static int patchCooldown;
    private static int landingSyncDelay;
    
    private static int predictChunkX = Integer.MIN_VALUE;
    private static int predictChunkZ = Integer.MIN_VALUE;
    private static int predictCooldown;
    private static boolean landingHoldActive;
    
    private static int landingHoldTicks;
    
    private static final int LANDING_HOLD_TIMEOUT_TICKS = 20 * 20;
    private static int postLandingCountdown;
    private static int terrainLoadGrace;
    private static int terrainLoadedTicks;
    private static int postLandingPushTicks;
    
    private static int skipOnTicks;
    
    private static int inhibitStableOnTicks;
    private static int inhibitStableOffTicks;
    private static int skipOffTicks;
    
    private static int appliedViewDistance = -1;
    private static int catchUpCooldown;
    




    private static boolean hoverCatchUpRequested;
    
    private static int gateHoldTicks;

    
    private static boolean surfaceTpPending;
    private static int surfaceTpStartTick;
    private static double surfaceTpTargetX;
    private static double surfaceTpTargetZ;
    private static volatile boolean surfaceTpAcked;
    private static int surfaceTpLastRetick;
    
    private static final int SURFACE_TP_MAX_WAIT_TICKS = 300;
    
    private static int surfaceTpCancelCooldown;
    
    private static int surfaceTpReason;
    private static double surfaceTpStartX;
    private static double surfaceTpStartY;
    private static double surfaceTpStartZ;
    
    private static int solidStuckTicks;
    
    private static final int SOLID_STUCK_TRIGGER_TICKS = 20;
    





    private static final java.util.concurrent.ConcurrentHashMap<Long, double[]> LOD_HEIGHT_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Set<Long> LOD_HEIGHT_PENDING =
            java.util.concurrent.ConcurrentHashMap.newKeySet();
    




    private static final java.util.concurrent.ExecutorService LOD_HEIGHT_POOL =
            java.util.concurrent.Executors.newFixedThreadPool(3, runnable -> {
                Thread thread = new Thread(runnable, "projectmach-lod-height");
                thread.setDaemon(true);
                return thread;
            });
    private static int lodHeightBudget;
    
    private static volatile double lodHitX = Double.NaN;
    private static volatile double lodHitY = Double.NaN;
    private static volatile double lodHitZ = Double.NaN;
    private static volatile double lodHitDist = Double.NaN;
    private static volatile double lodCastX = Double.NaN;
    private static volatile double lodCastY = Double.NaN;
    private static volatile double lodCastZ = Double.NaN;
    private static volatile long lodHitAtMs;
    private static volatile boolean lodRayPending;
    private static final java.util.concurrent.atomic.AtomicInteger LOD_QUERY_COUNT =
            new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger LOD_RAY_COUNT =
            new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicLong PATH_SAMPLES_REQUESTED =
            new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong PATH_SAMPLES_RESOLVED =
            new java.util.concurrent.atomic.AtomicLong();
    private static net.minecraft.world.level.Level lodHeightLevel;
    private static final long LOD_HEIGHT_TTL_MS = 2_000L;
    private static final long LOD_HEIGHT_NAN_TTL_MS = 2_000L;
    
    private static int savedRenderDistance = -1;
    



    private static int playerRenderDistance = -1;
    
    private static final Path RENDER_DISTANCE_FILE =
            FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-render-distance.txt");
    private static boolean renderDistanceRecovered;
    private static boolean preloadActive;
    private static int preloadRadius;
    private static int preloadTotal;
    private static int keyPreloadDone;
    private static boolean preloadMode;
    private static boolean preloadGiveUp;
    private static int preloadRetarget;
    private static int modeNoticeTicks;
    
    private static boolean fallbackLoad;
    
    private static int viewRampTicks;
    
    private static int shrinkSettleTicks;
    
    private static int levelAgeTicks;
    






    private static int groundViewResyncTicks;
    
    private static int lastPlayerListViewDistance = -1;
    
    private static final int PLAYER_LIST_RESYNC_TICKS = 5;
    
    private static boolean landingAnchorStarted;
    private static int landingAnchorTicks;
    
    private static boolean hoverLoadPending;
    
    private static int hoverLoadPendingTicks;
    private static boolean modeNoticeOn;
    private static int preloadCacheRadius = 12;
    
    private static int intentDescentTicks;
    private static int intentPullUpTicks;
    private static double intentLastVy;
    private static boolean intentCommitted;
    private static double preloadMarkX;
    private static double preloadMarkY;
    private static double preloadMarkZ;
    private static boolean preloadMarkValid;
    
    private static boolean scanActive;
    private static double scanEyeX;
    private static double scanEyeY;
    private static double scanEyeZ;
    private static double scanDirX;
    private static double scanDirY;
    private static double scanDirZ;
    private static double scanDistance;
    private static int scanCooldown;
    private static boolean refineActive;
    private static double refineLo;
    private static double refineHi;
    private static int refineIter;
    private static int markerIdleTicks;
    private static double markerLastDistance = Double.NaN;
    private static int markerCheckTicks;
    private static final java.util.Set<Long> SCAN_TICKETED = new java.util.HashSet<>();
    private static int keyPreloadChunkX;
    private static int keyPreloadChunkZ;
    private static int keyPreloadDoneFlash;
    private static int preloadTicks;
    private static final java.util.Set<Long> PRELOAD_TICKETED = new java.util.HashSet<>();
    
    private static volatile long lastServerTickMs;
    
    private static volatile long lastServerAgeMs;
    
    private static int serverSlowTicks;
    
    private static long lastClientTickMs;
    private static int clientSlowTicks;
    
    private static int landingPushCooldown;
    
    private static int serverSkipHold;
    
    



    



    private static int landingSurfaceChunkX = Integer.MIN_VALUE;
    private static int landingSurfaceChunkZ = Integer.MIN_VALUE;

    
    
    
    

    
    private static volatile long lastServerTickEndNs;
    
    private static volatile boolean serverTickClockValid;
    private static long lastSlowServerLogNs;

    
    private static boolean testShrinkClientRd() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.TEST_SHRINK_CLIENT_RENDER_DISTANCE.get();
    }

    
    private static boolean testShrinkServerViewDistance() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.TEST_SHRINK_SERVER_VIEW_DISTANCE.get();
    }

    
    private static boolean testWriteDhOverdraw() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.TEST_WRITE_DH_OVERDRAW.get();
    }

    
    private static boolean testBypassRenderDistanceRebuild() {
        return FxConfig.SPEC.isLoaded() && FxConfig.TEST_BYPASS_RENDER_DISTANCE_REBUILD.get();
    }

    
    
    private static java.lang.reflect.Field optionValueField;
    private static java.lang.reflect.Field lastViewDistanceField;
    private static boolean directRenderDistanceWarned;

    





    private static boolean setRenderDistanceDirect(Minecraft mc, int value) {
        try {
            if (optionValueField == null) {
                optionValueField = findField(net.minecraft.client.OptionInstance.class, "value", "f_231481_");
            }
            if (lastViewDistanceField == null) {
                lastViewDistanceField = findField(net.minecraft.client.renderer.LevelRenderer.class,
                        "lastViewDistance", "f_109438_");
            }
            optionValueField.set(mc.options.renderDistance(), value);
            lastViewDistanceField.setInt(mc.levelRenderer, mc.options.getEffectiveRenderDistance());
            return true;
        } catch (Throwable t) {
            if (!directRenderDistanceWarned) {
                directRenderDistanceWarned = true;
                LOG.warn("[projectmach] direct render distance change unavailable: {}", t.toString());
            }
            return false;
        }
    }

    private static java.lang.reflect.Field findField(Class<?> type, String official, String srg)
            throws NoSuchFieldException {
        for (String name : new String[]{official, srg}) {
            try {
                java.lang.reflect.Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                
            }
        }
        throw new NoSuchFieldException(official);
    }

    




    private static void setClientRenderDistance(Minecraft mc, int value, String reason) {
        if (mc.options == null) {
            return;
        }
        int before = mc.options.renderDistance().get();
        if (before == value) {
            return;
        }
        boolean direct = testBypassRenderDistanceRebuild() && setRenderDistanceDirect(mc, value);
        long start = System.nanoTime();
        if (!direct) {
            mc.options.renderDistance().set(value);
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        LOG.info("[projectmach] client render distance {} -> {} ({}) took {} ms{}", before, value, reason, ms,
                direct ? " [direct, no allChanged]" : "");
        MachProbe.event("rd_change", before + "->" + value + " " + reason + " " + (direct ? "direct" : "set")
                + " " + ms + " ms");
    }

    
    private static long pauseStartedNs;
    private static long pauseEndedNs;

    




    public static boolean shouldSkipCollision(LocalPlayer player, double horizontalSpeed) {
        if (player == null || player.isSpectator() || !FxConfig.SPEC.isLoaded()
                || !FxConfig.chunkSkipEnabled(Minecraft.getInstance().level)) {
            skipWanted = false;
            skipThisTick = false;
            serverSkipHold = 0;
            serverSlowTicks = 0;
            clientSlowTicks = 0;
            return false;
        }
        if (!ElytraPhysics.wearingUnit(player) || !player.isFallFlying()) {
            skipWanted = false;
            skipThisTick = false;
            serverSkipHold = 0;
            serverSlowTicks = 0;
            clientSlowTicks = 0;
            return false;
        }
        if (forceLanding) {
            skipWanted = false;
            skipThisTick = false;
            serverSkipHold = 0;
            serverSlowTicks = 0;
            clientSlowTicks = 0;
            return false;
        }
        skipWanted = evaluate(player, horizontalSpeed);
        skipThisTick = skipWanted || rescuePending;
        return skipThisTick;
    }

    private static boolean evaluate(LocalPlayer player, double horizontalSpeed) {
        Minecraft mc = Minecraft.getInstance();
        double ceiling = Math.max(THRESHOLD_FLOOR, FxConfig.chunkSkipSpeed(mc.level));
        if (!initialised) {
            initialised = true;
            threshold = Math.min(THRESHOLD_START, ceiling);
        }
        ServerBridge bridge = ServerBridge.current(mc);
        boolean rawTerrainMissing = terrainMissing(player, bridge);
        boolean rawUnhealthy = serverUnhealthy(bridge);
        boolean terrainMissing = horizontalSpeed >= TERRAIN_SIGNAL_SPEED && rawTerrainMissing;
        boolean unhealthy = horizontalSpeed >= HEALTH_SIGNAL_SPEED && rawUnhealthy;

        
        
        
        
        
        boolean earlyEnabled = !FxConfig.SPEC.isLoaded() || FxConfig.EARLY_SKIP_ON_LAG.get();
        if (lastServerTickMs >= SERVER_LAG_TICK_MS) {
            serverSlowTicks++;
        } else {
            serverSlowTicks = 0;
        }
        if (lastClientTickMs >= CLIENT_LAG_TICK_MS) {
            clientSlowTicks++;
        } else {
            clientSlowTicks = 0;
        }
        
        
        
        long serverAgeMs = 0L;
        if (serverTickClockValid && lastServerTickEndNs != 0L) {
            serverAgeMs = (System.nanoTime() - lastServerTickEndNs) / 1_000_000L;
            if (serverAgeMs > 10_000L) {
                serverAgeMs = 0L;
            }
        }
        lastServerAgeMs = serverAgeMs;
        boolean serverStuckNow = serverAgeMs >= 120L;
        boolean serverBehindNow = rawUnhealthy || serverSlowTicks >= 2 || serverStuckNow;
        
        
        
        boolean clientStutterNow = clientSlowTicks >= 2;
        boolean canDrop = canDropCollisionNow(player, mc);
        
        
        
        
        boolean serverLagUrgent = serverBehindNow && horizontalSpeed >= SERVER_SKIP_MIN_ENGAGE_SPEED;
        boolean terrainUrgent = rawTerrainMissing && horizontalSpeed >= TERRAIN_SKIP_MIN_ENGAGE_SPEED;
        boolean clientStutterUrgent = clientStutterNow && horizontalSpeed >= 2.0D;
        boolean urgent = earlyEnabled && canDrop
                && (serverLagUrgent || terrainUrgent || clientStutterUrgent);
        if (urgent) {
            serverSkipHold = SERVER_SKIP_HOLD_TICKS;
        } else if (serverSkipHold > 0) {
            serverSkipHold--;
        }
        boolean held = earlyEnabled && serverSkipHold > 0 && horizontalSpeed >= 1.0D && canDrop;

        
        
        
        
        double gate = wasSkipping ? threshold * 0.9D : threshold;
        boolean speedTrigger = horizontalSpeed >= Math.max(gate, SKIP_MIN_SPEED)
                && (reengageCooldown <= 0 || horizontalSpeed >= threshold * 1.3D);
        boolean wanted = speedTrigger || terrainMissing || unhealthy || urgent || held;

        
        
        
        boolean learnTerrain = horizontalSpeed >= 5.0D && rawTerrainMissing;
        boolean learnHealth = horizontalSpeed >= 4.0D && rawUnhealthy;
        if (learnTerrain || learnHealth) {
            double cut = Math.max(THRESHOLD_FLOOR, Math.min(threshold, horizontalSpeed * 0.8D));
            if (cut < threshold) {
                threshold = cut;
            }
        } else if (horizontalSpeed < threshold) {
            
            threshold = Math.min(ceiling, threshold + RAISE_PER_TICK);
        }
        
        
        
        
        if (urgent) {
            skipOnTicks = 3;
            skipOffTicks = 0;
            return true;
        }
        if (wanted) {
            skipOnTicks++;
            skipOffTicks = 0;
        } else {
            skipOffTicks++;
            skipOnTicks = 0;
        }
        if (wasSkipping) {
            return skipOffTicks < 10;
        }
        return skipOnTicks >= 3;
    }

    





    private static boolean canDropCollisionNow(LocalPlayer player, Minecraft mc) {
        if (isLandingIntent()) {
            return false;
        }
        double above = Double.NaN;
        if (mc.level != null && mc.level.hasChunkAt(player.blockPosition())) {
            BlockPos feet = player.blockPosition();
            
            
            double surface = surfaceEstimate(player, mc, null, feet);
            if (!Double.isNaN(surface)) {
                above = player.getY() - surface;
            }
        }
        if (!Double.isNaN(above) && above < SERVER_SKIP_MIN_HEIGHT) {
            return false;
        }
        
        double vy = player.getDeltaMovement().y;
        if (vy < -0.15D && (Double.isNaN(above) || above < 80.0D)) {
            return false;
        }
        return true;
    }

    
    private static boolean terrainMissing(LocalPlayer player, ServerBridge bridge) {
        BlockPos feet = player.blockPosition();
        if (!bridge.hasChunk(player, feet)) {
            return true;
        }
        Vec3 motion = player.getDeltaMovement();
        double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        if (horizontal < 0.05D) {
            return false;
        }
        int aheadX = feet.getX() + (int) Math.round(motion.x / horizontal * 16.0D);
        int aheadZ = feet.getZ() + (int) Math.round(motion.z / horizontal * 16.0D);
        return !bridge.hasChunk(player, new BlockPos(aheadX, feet.getY(), aheadZ));
    }

    
    private static boolean serverUnhealthy(ServerBridge bridge) {
        float ratio = bridge.tickRatio();
        return ratio >= 0.0F && ratio < 0.9F;
    }

    





    



    private static double clientColumnSurface(Minecraft mc, BlockPos feet) {
        if (mc == null || mc.level == null || !mc.level.hasChunkAt(feet)) {
            return Double.NaN;
        }
        if (mc.level.dimension() == net.minecraft.world.level.Level.NETHER) {
            
            return Double.NaN;
        }
        int surface = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
        if (surface <= mc.level.getMinBuildHeight() || surface >= mc.level.getMaxBuildHeight()) {
            return Double.NaN;
        }
        if (mc.level.getBlockState(new BlockPos(feet.getX(), surface - 1, feet.getZ())).isAir()) {
            return Double.NaN;
        }
        return surface;
    }

    private static double surfaceEstimate(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
        
        
        
        if (isNether(mc)) {
            return netherSurfaceEstimate(player, mc, feet);
        }
        if (bridge != null) {
            int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
            if (sampled != Integer.MIN_VALUE) {
                return sampled;
            }
        }
        if (mc.level != null && mc.level.hasChunkAt(feet)) {
            int surface = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
            if (surface > mc.level.getMinBuildHeight()) {
                return surface;
            }
        }
        return Double.NaN;
    }

    









    public static double radarAltitude(LocalPlayer player) {
        if (player == null || player.level() == null) {
            return Double.NaN;
        }
        Minecraft mc = Minecraft.getInstance();
        BlockPos feet = player.blockPosition();
        double ground = Double.NaN;
        if (isNether(mc)) {
            ground = netherSurfaceEstimate(player, mc, feet);
        }
        if (Double.isNaN(ground) && player.level().hasChunkAt(feet)) {
            int h = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
            
            
            if (h > player.level().getMinBuildHeight() && h < player.level().getMaxBuildHeight()
                    && !player.level().getBlockState(new BlockPos(feet.getX(), h - 1, feet.getZ())).isAir()) {
                ground = h;
            }
        }
        if (Double.isNaN(ground)) {
            ServerBridge bridge = ServerBridge.current(mc);
            if (bridge != null) {
                int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
                if (sampled != Integer.MIN_VALUE) {
                    ground = sampled;
                }
            }
        }
        if (Double.isNaN(ground)) {
            if (player.onGround() && !player.isFallFlying()) {
                return 0.0D;
            }
            
            
            
            ground = player.level().getSeaLevel();
        }
        return Math.max(0.0D, player.getY() - ground);
    }

    private static boolean isNether(Minecraft mc) {
        return mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
    }

    private static boolean isEnd(Minecraft mc) {
        return mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.END;
    }

    
    private static boolean netherBlocked(Minecraft mc, BlockPos column, int y) {
        BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
        return !mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty();
    }

    
    private static boolean netherFluid(Minecraft mc, BlockPos column, int y) {
        BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
        return !mc.level.getBlockState(pos).getFluidState().isEmpty();
    }

    






    private static double netherSurfaceEstimate(LocalPlayer player, Minecraft mc, BlockPos feet) {
        if (mc.level == null || !mc.level.hasChunkAt(feet)) {
            return Double.NaN;
        }
        int minY = mc.level.getMinBuildHeight();
        int maxY = mc.level.getMaxBuildHeight() - 1;
        int startY = Math.max(minY, Math.min(maxY, net.minecraft.util.Mth.floor(player.getY())));
        if (netherBlocked(mc, feet, startY)) {
            
            
            int y = startY;
            while (y < maxY && netherBlocked(mc, feet, y + 1)) {
                y++;
            }
            return y + 1.0D;
        }
        
        for (int y = startY; y >= minY; y--) {
            if (netherBlocked(mc, feet, y) || netherFluid(mc, feet, y)) {
                return y + 1.0D;
            }
        }
        
        for (int y = minY + 1; y < maxY; y++) {
            if (netherBlocked(mc, feet, y - 1) && !netherBlocked(mc, feet, y) && !netherBlocked(mc, feet, y + 1)
                    && !netherFluid(mc, feet, y)) {
                return y;
            }
        }
        return Double.NaN;
    }

    





    private static boolean safeTeleportSpot(Minecraft mc, double x, double y, double z) {
        if (mc.level == null) {
            return false;
        }
        int bx = net.minecraft.util.Mth.floor(x);
        int bz = net.minecraft.util.Mth.floor(z);
        int by = net.minecraft.util.Mth.floor(y);
        BlockPos feet = new BlockPos(bx, by, bz);
        if (!mc.level.getFluidState(feet).isEmpty() || !mc.level.getFluidState(feet.above()).isEmpty()
                || !mc.level.getFluidState(feet.below()).isEmpty()) {
            return false;
        }
        for (int dy = 1; dy <= 4; dy++) {
            BlockPos below = feet.below(dy);
            if (!mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    
    private static int netherLowestStand(Minecraft mc, BlockPos column) {        if (mc.level == null || !mc.level.hasChunkAt(column)) {
            return mc.level == null ? Integer.MIN_VALUE : mc.level.getMinBuildHeight() - 1;
        }
        int minY = mc.level.getMinBuildHeight();
        int maxY = mc.level.getMaxBuildHeight() - 1;
        for (int y = minY + 1; y < maxY; y++) {
            BlockPos feet = new BlockPos(column.getX(), y, column.getZ());
            boolean solidFloor = netherBlocked(mc, column, y - 1);
            boolean airHere = !netherBlocked(mc, column, y) && !netherBlocked(mc, column, y + 1);
            boolean dry = !netherFluid(mc, column, y) && !netherFluid(mc, column, y + 1)
                    && !netherFluid(mc, column, y - 1);
            if (solidFloor && airHere && dry) {
                return y;
            }
        }
        return minY - 1;
    }

    




    private static double netherRoofFloor(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return 128.0D;
        }
        BlockPos feet = mc.player.blockPosition();
        int minY = mc.level.getMinBuildHeight();
        int maxY = mc.level.getMaxBuildHeight() - 1;
        for (int y = maxY; y >= minY; y--) {
            BlockPos pos = new BlockPos(feet.getX(), y, feet.getZ());
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
                return y + 1.0D;
            }
        }
        return 128.0D;
    }

    
    private static boolean aboveNetherRoof(LocalPlayer player, Minecraft mc) {
        return isNether(mc) && player.getY() >= netherRoofFloor(mc) - 2.0D;
    }

    
    private static double landingGround(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        
        if (!isNether(mc) && bridge != null) {
            int landing = bridge.landingSurface();
            if (landing != Integer.MIN_VALUE && mc.level != null && landing > mc.level.getMinBuildHeight()) {
                return landing;
            }
        }
        double estimate = surfaceEstimate(player, mc, bridge, player.blockPosition());
        if (!Double.isNaN(estimate)) {
            return estimate;
        }
        if (aboveNetherRoof(player, mc)) {
            
            
            return Math.max(player.getY() - 1.0D, netherRoofFloor(mc));
        }
        
        
        return Double.NaN;
    }

    



    public static Vec3 landingFlare(LocalPlayer player, Vec3 next) {
        if (player == null || next.y >= -1.0D || !ElytraPhysics.wearingUnit(player)) {
            return next;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return next;
        }
        double surface = surfaceEstimate(player, mc, ServerBridge.current(mc), player.blockPosition());
        if (Double.isNaN(surface)) {
            return next;
        }
        double above = player.getY() - surface;
        if (above <= 0.0D) {
            return next;
        }
        
        
        BlockPos surfaceBlock = new BlockPos(
                net.minecraft.util.Mth.floor(player.getX()),
                (int) Math.floor(surface) - 1,
                net.minecraft.util.Mth.floor(player.getZ()));
        
        
        
        if (!player.level().getFluidState(surfaceBlock).isEmpty()) {
            return next;
        }
        double descent = -next.y;
        double window = Math.max(6.0D, descent * 10.0D);
        if (above > window) {
            return next;
        }
        
        double allowed = Math.max(0.3D, Math.min(descent, above / 5.0D));
        return new Vec3(next.x, -allowed, next.z);
    }

    






    private static boolean isStuckInSolid(LocalPlayer player, Minecraft mc) {
        if (player == null || mc.level == null) {
            return false;
        }
        if (player.isInWall()) {
            return true;
        }
        BlockPos feet = player.blockPosition();
        if (!mc.level.hasChunkAt(feet)) {
            return false;
        }
        net.minecraft.world.level.block.state.BlockState state = player.level().getBlockState(feet);
        if (!state.blocksMotion()) {
            return false;
        }
        net.minecraft.world.phys.shapes.VoxelShape shape =
                state.getCollisionShape(player.level(), feet);
        if (shape.isEmpty()) {
            return false;
        }
        
        
        
        
        if (!state.isCollisionShapeFullBlock(player.level(), feet)) {
            return false;
        }
        double top = feet.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        return player.getY() < top - 1.0E-3D;
    }

    
    private static boolean isAtVoidFloor(LocalPlayer player, Minecraft mc) {
        
        return VoidLimits.atOrBelowBottom(player, mc);
    }

    
    private static boolean clientChunkUsable(Minecraft mc, int chunkX, int chunkZ) {
        if (mc.level == null) {
            return false;
        }
        LevelChunk chunk = mc.level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        return chunk != null && chunk.getHighestFilledSectionIndex() >= 0;
    }

    






    





    private static void updateLodRay(LocalPlayer player, Minecraft mc) {
        if (lodRayPending) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (speed < 0.05D) {
            return;
        }
        double eyeX = player.getX();
        double eyeY = player.getY() + 1.0D;
        double eyeZ = player.getZ();
        double dirX = motion.x / speed;
        double dirY = motion.y / speed;
        double dirZ = motion.z / speed;
        int maxDistance = (int) Math.max(64.0D, Math.min(512.0D, 48.0D + speed * 3.0D));
        lodCastX = eyeX;
        lodCastY = eyeY;
        lodCastZ = eyeZ;
        lodRayPending = true;
        LOD_HEIGHT_POOL.execute(() -> {
            try {
                long rayStart = System.nanoTime();
                Vec3 hit = DhCompat.raycast(Minecraft.getInstance(), new Vec3(eyeX, eyeY, eyeZ),
                        new Vec3(dirX, dirY, dirZ), maxDistance);
                if ((LOD_RAY_COUNT.incrementAndGet() % 10) == 0) {
                    LOG.info("[projectmach] lod ray speed={} maxD={} hit={} took={}ms",
                            String.format("%.1f", speed), maxDistance,
                            hit == null ? "null" : String.format("%.1f,%.1f,%.1f", hit.x, hit.y, hit.z),
                            (System.nanoTime() - rayStart) / 1_000_000L);
                }
                if (hit != null) {
                    lodHitX = hit.x;
                    lodHitY = hit.y;
                    lodHitZ = hit.z;
                    lodHitDist = Math.sqrt((hit.x - eyeX) * (hit.x - eyeX)
                            + (hit.y - eyeY) * (hit.y - eyeY)
                            + (hit.z - eyeZ) * (hit.z - eyeZ));
                    lodHitAtMs = System.currentTimeMillis();
                }
            } catch (Throwable ignored) {
                
            } finally {
                lodRayPending = false;
            }
        });
    }

    
    private static boolean lodRayContact(LocalPlayer player) {
        if (Double.isNaN(lodHitX) || System.currentTimeMillis() - lodHitAtMs > 800L) {
            return false;
        }
        double speed = player.getDeltaMovement().length();
        double travelled = Math.sqrt(
                (player.getX() - lodCastX) * (player.getX() - lodCastX)
                        + (player.getY() + 1.0D - lodCastY) * (player.getY() + 1.0D - lodCastY)
                        + (player.getZ() - lodCastZ) * (player.getZ() - lodCastZ));
        double remaining = lodHitDist - travelled;
        
        
        
        double margin = Math.max(8.0D, speed * 1.2D + 8.0D);
        if (remaining <= margin && remaining > -speed * 2.0D) {
            return true;
        }
        double dx = player.getX() - lodHitX;
        double dy = player.getY() - lodHitY;
        double dz = player.getZ() - lodHitZ;
        double reach = Math.max(10.0D, speed + 6.0D);
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    private static void maybeLoadForTerrainContact(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        if (player == null || mc == null || mc.level == null || bridge == null) {
            return;
        }
        if (surfaceTpPending || !player.isFallFlying()) {
            return;
        }
        
        
        
        if (!skipWanted) {
            return;
        }
        if ((player.tickCount % 100) == 0) {
            LOG.info("[projectmach] lod stats pending={} budget={} queries={} rays={} pathReq={} pathHit={}",
                    LOD_HEIGHT_PENDING.size(), lodHeightBudget,
                    LOD_QUERY_COUNT.get(), LOD_RAY_COUNT.get(),
                    PATH_SAMPLES_REQUESTED.get(), PATH_SAMPLES_RESOLVED.get());
        }
        
        
        
        Vec3 flightMotion = player.getDeltaMovement();
        boolean lodProbeMuted = skipLodProbeMuted();
        if (lodProbeMuted) {
            retrySkipProbe();
        }
        if (flightMotion.length() > 1.0D && !lodProbeMuted) {
            int samples = LOD_SAMPLES_PER_TICK;
            
            
            boolean sweep = bridge.canPathHeights() && !isJjtOverworldClient(mc);
            int[] pathX = sweep ? new int[PATH_REQUEST_LIMIT] : null;
            int[] pathZ = sweep ? new int[PATH_REQUEST_LIMIT] : null;
            int pathCount = 0;
            for (int i = 1; i <= samples; i++) {
                
                
                double t = 1.0D + 2.0D * (double) i / samples;
                int pfX = net.minecraft.util.Mth.floor(player.getX() + flightMotion.x * t);
                int pfZ = net.minecraft.util.Mth.floor(player.getZ() + flightMotion.z * t);
                lodHeightAsync(pfX, pfZ);
                if (pathX != null && pathCount < PATH_REQUEST_LIMIT
                        && PathHeights.get(pfX, pfZ) == Integer.MIN_VALUE) {
                    pathX[pathCount] = pfX;
                    pathZ[pathCount] = pfZ;
                    pathCount++;
                }
            }
            if (pathX != null && pathCount > 0) {
                int[] reqX = java.util.Arrays.copyOf(pathX, pathCount);
                int[] reqZ = java.util.Arrays.copyOf(pathZ, pathCount);
                bridge.requestPathHeights(player, reqX, reqZ);
                PATH_SAMPLES_REQUESTED.addAndGet(pathCount);
            }
        }
        
        
        
        
        if (!lodProbeMuted) {
            updateLodRay(player, mc);
        }
        BlockPos hullColumn = player.blockPosition();
        double hullSurface = coarseTerrainHeight(player, mc, bridge, hullColumn);
        if (!Double.isNaN(hullSurface) && player.getY() + 1.0D < hullSurface) {
            
            MachProbe.event("lod_contact", "hull y=" + String.format("%.1f", player.getY())
                    + " terrain=" + String.format("%.1f", hullSurface));
            beginSurfaceTp(player, mc, bridge, hullColumn.getX() + 0.5D, hullColumn.getZ() + 0.5D);
            return;
        }
        if (LodDepthCollision.contact(player)) {
            
            int depthX = LodDepthCollision.hitBlockX();
            int depthZ = LodDepthCollision.hitBlockZ();
            MachProbe.event("lod_contact", "depth at=" + depthX + "," + depthZ
                    + " took=" + LodDepthCollision.lastReadMicros() + "us");
            beginSurfaceTp(player, mc, bridge, depthX + 0.5D, depthZ + 0.5D);
            return;
        }
        if (lodRayContact(player)) {
            int hitX = net.minecraft.util.Mth.floor(lodHitX);
            int hitZ = net.minecraft.util.Mth.floor(lodHitZ);
            MachProbe.event("lod_contact", "ray y=" + String.format("%.1f", lodHitY)
                    + " at=" + hitX + "," + hitZ);
            lodHitX = Double.NaN;
            beginSurfaceTp(player, mc, bridge, hitX + 0.5D, hitZ + 0.5D);
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        
        
        if ((player.tickCount % 20) == 0) {
            int probeX = net.minecraft.util.Mth.floor(player.getX());
            int probeZ = net.minecraft.util.Mth.floor(player.getZ());
            int probe2X = net.minecraft.util.Mth.floor(player.getX() + motion.x * 2);
            int probe2Z = net.minecraft.util.Mth.floor(player.getZ() + motion.z * 2);
            int probe4X = net.minecraft.util.Mth.floor(player.getX() + motion.x * 4);
            int probe4Z = net.minecraft.util.Mth.floor(player.getZ() + motion.z * 4);
            if (!lodProbeMuted) {
            LOG.info("[projectmach] lod probe y={} feet={} ahead2={} ahead4={} dh={} chunkFeet={} chunkAhead2={}",
                    String.format("%.1f", player.getY()),
                    String.format("%.1f", lodHeightAsync(probeX, probeZ)),
                    String.format("%.1f", lodHeightAsync(probe2X, probe2Z)),
                    String.format("%.1f", lodHeightAsync(probe4X, probe4Z)),
                    DhCompat.isAvailable(),
                    clientChunkUsable(mc, probeX >> 4, probeZ >> 4),
                    clientChunkUsable(mc, probe2X >> 4, probe2Z >> 4));
            }
        }
        int samplesNow = LOD_SAMPLES_PER_TICK * 2;
        
        
        
        int slamX = net.minecraft.util.Mth.floor(player.getX() + motion.x);
        int slamZ = net.minecraft.util.Mth.floor(player.getZ() + motion.z);
        double slamSurface = Double.NaN;
        if (clientChunkUsable(mc, slamX >> 4, slamZ >> 4)) {
            
            
            slamSurface = clientColumnSurface(mc, new BlockPos(slamX, 0, slamZ));
        }
        if (Double.isNaN(slamSurface)) {
            slamSurface = PathHeights.get(slamX, slamZ);
        }
        if (Double.isNaN(slamSurface)) {
            slamSurface = lodHeightCached(slamX, slamZ);
        }
        if (isNether(mc) && !Double.isNaN(slamSurface)
                && slamSurface >= mc.level.getMaxBuildHeight() - 3.0D) {
            
            slamSurface = Double.NaN;
        }
        if (!Double.isNaN(slamSurface)
                && player.getY() + motion.y * 2.0D <= slamSurface + LOD_CONTACT_MARGIN) {
            MachProbe.event("lod_contact", "slam y=" + String.format("%.1f", player.getY())
                    + " vy=" + String.format("%.2f", motion.y)
                    + " terrain=" + String.format("%.1f", slamSurface));
            beginSurfaceTp(player, mc, bridge, slamX + 0.5D, slamZ + 0.5D);
            return;
        }
        double contactMargin = LOD_CONTACT_MARGIN;
        int scanKnown = 0;
        double scanMinGap = Double.MAX_VALUE;
        for (int i = 1; i <= samplesNow; i++) {
            double t = 2.0D * (double) i / samplesNow;
            double px = player.getX() + motion.x * t;
            double py = player.getY() + motion.y * t;
            double pz = player.getZ() + motion.z * t;
            int bx = net.minecraft.util.Mth.floor(px);
            int bz = net.minecraft.util.Mth.floor(pz);
            int serverHeight = PathHeights.get(bx, bz);
            double surface;
            if (clientChunkUsable(mc, bx >> 4, bz >> 4)) {
                
                
                
                surface = clientColumnSurface(mc, new BlockPos(bx, 0, bz));
                if (Double.isNaN(surface)) {
                    continue;
                }
            } else if (serverHeight != Integer.MIN_VALUE) {
                surface = serverHeight;
                PATH_SAMPLES_RESOLVED.incrementAndGet();
            } else {
                surface = lodHeightCached(bx, bz);
            }
            if (isNether(mc) && !Double.isNaN(surface)
                    && surface >= mc.level.getMaxBuildHeight() - 3.0D) {
                
                surface = Double.NaN;
            }
            if (!Double.isNaN(surface)) {
                scanKnown++;
                double gap = py - surface;
                if (gap < scanMinGap) {
                    scanMinGap = gap;
                }
            }
            if (Double.isNaN(surface) || py > surface + contactMargin) {
                continue;
            }
            MachProbe.event("lod_contact", "seg y=" + String.format("%.1f", py)
                    + " terrain=" + String.format("%.1f", surface)
                    + " t=" + String.format("%.2f", t));
            beginSurfaceTp(player, mc, bridge, bx + 0.5D, bz + 0.5D);
            return;
        }
        if ((player.tickCount % 10) == 0) {
            LOG.info("[projectmach] seg scan known={}/{} minGap={} y={} vy={} spd={}",
                    scanKnown, samplesNow,
                    scanMinGap == Double.MAX_VALUE ? "none" : String.format("%.1f", scanMinGap),
                    String.format("%.1f", player.getY()),
                    String.format("%.2f", motion.y),
                    String.format("%.1f", motion.length()));
        }
    }

    
    private static double lodHeightCached(int x, int z) {
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        double[] cached = LOD_HEIGHT_CACHE.get(key);
        if (cached == null) {
            return Double.NaN;
        }
        long ttl = Double.isNaN(cached[0]) ? LOD_HEIGHT_NAN_TTL_MS : LOD_HEIGHT_TTL_MS;
        if (System.currentTimeMillis() - (long) cached[1] >= ttl) {
            return Double.NaN;
        }
        return cached[0];
    }

    private static double lodHeightAsync(int x, int z) {
        Minecraft mcNow = Minecraft.getInstance();
        if (mcNow != null && mcNow.level != lodHeightLevel) {
            
            lodHeightLevel = mcNow.level;
            LOD_HEIGHT_CACHE.clear();
            LOD_HEIGHT_PENDING.clear();
            PathHeights.clear();
        }
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        long now = System.currentTimeMillis();
        double[] cached = LOD_HEIGHT_CACHE.get(key);
        if (cached != null) {
            long ttl = Double.isNaN(cached[0]) ? LOD_HEIGHT_NAN_TTL_MS : LOD_HEIGHT_TTL_MS;
            if (now - (long) cached[1] < ttl) {
                return cached[0];
            }
        }
        if (lodHeightBudget > 0 && LOD_HEIGHT_PENDING.size() < 48 && LOD_HEIGHT_PENDING.add(key)) {
            lodHeightBudget--;
            LOD_HEIGHT_POOL.execute(() -> {
                double height = Double.NaN;
                long queryStartNs = System.nanoTime();
                try {
                    height = DhCompat.lodSurfaceHeightAt(x, z);
                } catch (Throwable ignored) {
                    
                }
                long queryMs = (System.nanoTime() - queryStartNs) / 1_000_000L;
                LOD_HEIGHT_CACHE.put(key, new double[]{height, System.currentTimeMillis()});
                if (!Double.isNaN(height)) {
                    lastDhAnswerMs = System.currentTimeMillis();
                    skipProbePaused = false;
                }
                if ((LOD_QUERY_COUNT.incrementAndGet() % 40) == 0) {
                    LOG.info("[projectmach] lod column {} {} height={} took={}ms pending={} points={}", x, z,
                            String.format("%.1f", height), queryMs, LOD_HEIGHT_PENDING.size(),
                            DhCompat.describeColumn(x, z));
                }
                LOD_HEIGHT_PENDING.remove(key);
                if (LOD_HEIGHT_CACHE.size() > 4096) {
                    LOD_HEIGHT_CACHE.clear();
                }
            });
        }
        return cached == null ? Double.NaN : cached[0];
    }

    
    private static boolean isJjtOverworldClient(Minecraft mc) {
        try {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("jjthunder_to_the_max")) {
                return false;
            }
            return mc != null && mc.level != null
                    && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD;
        } catch (Throwable ignored) {
            return false;
        }
    }

    
    private static volatile long lastDhAnswerMs;
    
    private static volatile boolean skipProbePaused;
    private static volatile long lastProbeRetryMs;

    






    private static boolean skipLodProbeMuted() {
        if (!skipWanted) {
            skipProbePaused = false;
            return false;
        }
        if (!FxConfig.SPEC.isLoaded()) {
            return false;
        }
        if (!FxConfig.SKIP_SMART_LOD_PROBE.get()) {
            return true;
        }
        if (skipProbePaused) {
            
            return true;
        }
        if (lastDhAnswerMs != 0L && System.currentTimeMillis() - lastDhAnswerMs > 2500L) {
            skipProbePaused = true;
            lastProbeRetryMs = System.currentTimeMillis();
            MachProbe.event("skip_lod_probe", "paused: no DH answer");
            return true;
        }
        return false;
    }

    




    private static void retrySkipProbe() {
        if (!skipWanted || !FxConfig.SPEC.isLoaded() || !FxConfig.SKIP_SMART_LOD_PROBE.get()) {
            return;
        }
        if (!skipProbePaused) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastProbeRetryMs < 2000L) {
            return;
        }
        lastProbeRetryMs = now;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        lodHeightAsync(net.minecraft.util.Mth.floor(mc.player.getX()),
                net.minecraft.util.Mth.floor(mc.player.getZ()));
    }

    
    private static void noteDhAnswer() {
        lastDhAnswerMs = System.currentTimeMillis();
        if (skipProbePaused) {
            skipProbePaused = false;
            MachProbe.event("skip_lod_probe", "resumed: DH data back");
        }
    }

    private static double coarseTerrainHeight(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
        
        
        double result = Double.NaN;
        if (clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4)) {
            double client = surfaceEstimate(player, mc, bridge, feet);
            if (!Double.isNaN(client)) {
                result = client;
            }
        }
        if (Double.isNaN(result) && !skipLodProbeMuted()) {
            
            
            
            double lod = lodHeightAsync(feet.getX(), feet.getZ());
            if (!Double.isNaN(lod)) {
                result = lod;
            }
        }
        if (Double.isNaN(result) && bridge != null) {
            int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
            if (sampled != Integer.MIN_VALUE) {
                result = sampled;
            }
        }
        if (isNether(mc) && !Double.isNaN(result)
                && result >= mc.level.getMaxBuildHeight() - 3.0D) {
            
            
            return Double.NaN;
        }
        return result;
    }

    



    private static boolean nearTerrainContact(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
        if (player == null || mc == null || mc.level == null) {
            return false;
        }
        double surface = coarseTerrainHeight(player, mc, bridge, feet);
        return !Double.isNaN(surface) && player.getY() <= surface + LOD_LOAD_MARGIN;
    }

    





    private static void preloadLandingChunks(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
        int chunkX = feet.getX() >> 4;
        int chunkZ = feet.getZ() >> 4;
        if (chunkX != preloadChunkX || chunkZ != preloadChunkZ) {
            preloadChunkX = chunkX;
            preloadChunkZ = chunkZ;
            preloadAttempts = 0;
            preloadDone = false;
            preloadHoldTicks = 0;
        }
        if (preloadDone) {
            return;
        }
        if (clientChunkUsable(mc, chunkX, chunkZ)) {
            preloadDone = true;
            MachProbe.event("preload_ok", "y=" + String.format("%.1f", player.getY()));
            return;
        }
        double ground = coarseTerrainHeight(player, mc, bridge, feet);
        if (isNether(mc)) {
            
            double column = netherSurfaceEstimate(player, mc, feet);
            if (!Double.isNaN(column)) {
                ground = column;
            }
        }
        if (!Double.isNaN(ground) && player.getY() < ground + 12.0D) {
            
            
            player.setPos(player.getX(), ground + 12.0D, player.getZ());
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            player.fallDistance = 0.0F;
            preloadHoldTicks++;
            if (preloadHoldTicks == 20) {
                MachProbe.event("preload_hold", "y=" + String.format("%.1f", ground));
            }
            if (preloadHoldTicks > 100) {
                
                MachProbe.event("preload_giveup", "y=" + String.format("%.1f", player.getY()));
                bridge.syncPlayer(player);
                inhibitPackets = false;
                preloadDone = true;
                return;
            }
        }
        if (preloadCooldown > 0) {
            preloadCooldown--;
            return;
        }
        preloadCooldown = 4;
        if (!bridge.serverChunkReady(player, chunkX, chunkZ)) {
            
            bridge.pregenerateChunk(player, chunkX, chunkZ);
            return;
        }
        
        preloadAttempts++;
        bridge.pushChunk(player, chunkX, chunkZ);
    }

    private static void resetPreload() {
        preloadChunkX = Integer.MIN_VALUE;
        preloadChunkZ = Integer.MIN_VALUE;
        preloadAttempts = 0;
        preloadCooldown = 0;
        preloadHoldTicks = 0;
        preloadDone = false;
    }

    private static boolean ritualEnabled() {
        return FxConfig.SPEC.isLoaded() && FxConfig.ENABLE_LANDING_RITUAL.get();
    }

    
    
    public static boolean probeInhibit() {
        return inhibitPackets;
    }

    public static boolean probeHoverLoadPending() {
        return hoverLoadPending;
    }

    public static boolean probeSurfaceTpPending() {
        return surfaceTpPending;
    }

    public static boolean probeFallbackLoad() {
        return fallbackLoad;
    }

    public static int probeTerrainGrace() {
        return terrainLoadGrace;
    }

    public static int probePostLandingPush() {
        return postLandingPushTicks;
    }

    public static boolean isLandingCountdownActive() {
        
        
        
        return postLandingCountdown > 0 && (inhibitPackets || landingHoldActive);
    }

    
    public static int getLandingCountdownSeconds() {
        return (postLandingCountdown + 19) / 20;
    }

    
    public static boolean isTerrainLoading() {
        return terrainLoadGrace > 0 || hoverLoadPending;
    }

    
    public static boolean isTerrainLoadedJustNow() {
        return terrainLoadedTicks > 0;
    }


    
    public static boolean isLandingHoldActive() {
        return landingHoldActive;
    }

    
    public static boolean isPushProbeTarget(int chunkX, int chunkZ) {
        return chunkX == pushProbeX && chunkZ == pushProbeZ;
    }
    private static void resetPrediction() {
        predictChunkX = Integer.MIN_VALUE;
        predictChunkZ = Integer.MIN_VALUE;
        predictCooldown = 0;
    }

    
    private static void keepLandingHold(LocalPlayer player, double ground) {
        double targetY = ground + 2.0D;
        Minecraft mc = Minecraft.getInstance();
        if (isNether(mc)) {
            
            
            double roofFloor = netherRoofFloor(mc);
            if (player.getY() >= roofFloor - 2.0D) {
                targetY = Math.max(targetY, roofFloor + 1.0D);
            }
        }
        player.setPos(player.getX(), targetY, player.getZ());
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        player.fallDistance = 0.0F;
    }

    





    private static void ritualFlightMonitor(LocalPlayer player, Minecraft mc, ServerBridge bridge,
            BlockPos feet, boolean skipping) {
        
        
        
        
        
        
        if (skipping || surfaceTpPending) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        
        
        double descent = Math.max(0.0D, -motion.y);
        int chunkX = feet.getX() >> 4;
        int chunkZ = feet.getZ() >> 4;
        double estimated = surfaceEstimate(player, mc, bridge, feet);
        double ground = estimated;
        if (Double.isNaN(ground)) {
            
            double lod = lodHeightAsync(feet.getX(), feet.getZ());
            if (!Double.isNaN(lod)) {
                ground = lod;
            }
        }
        
        
        double requestGround = ground;
        
        
        
        
        
        boolean nearTerrain = nearTerrainContact(player, mc, bridge, feet);
        if (!skipping && nearTerrain && !Double.isNaN(requestGround)) {
            double tti = descent > 0.05D
                    ? Math.max(0.0D, Math.min(120.0D, (player.getY() - requestGround) / descent))
                    : 0.0D;
            int predictX = net.minecraft.util.Mth.floor(player.getX() + motion.x * tti);
            int predictZ = net.minecraft.util.Mth.floor(player.getZ() + motion.z * tti);
            if ((player.tickCount & 7) == 0) {
                bridge.requestSurface(player, predictX, predictZ);
            }
            if (player.getY() < requestGround + 40.0D && (player.tickCount & 3) == 0) {
                bridge.requestSurface(player, feet.getX(), feet.getZ());
            }
        }
        if (prelandEnabled() && !skipping && nearTerrain && !Double.isNaN(requestGround)) {
            
            
            double tti = descent > 0.05D ? (player.getY() - requestGround) / descent : 0.0D;
            if (tti <= 200.0D && clientChunkUsable(mc, chunkX, chunkZ) == false
                    && bridge.serverChunkReady(player, chunkX, chunkZ)) {
                if (pushCooldown > 0) {
                    pushCooldown--;
                } else {
                    pushCooldown = 10;
                    bridge.pushChunk(player, chunkX, chunkZ);
                    pushProbeX = chunkX;
                    pushProbeZ = chunkZ;
                    pushProbePending = true;
                }
            }
            if (clientChunkUsable(mc, chunkX, chunkZ) && patchIndex < LANDING_PATCH.length) {
                if (patchCooldown > 0) {
                    patchCooldown--;
                } else {
                    int[] offset = LANDING_PATCH[patchIndex];
                    int patchX = chunkX + offset[0];
                    int patchZ = chunkZ + offset[1];
                    if (clientChunkUsable(mc, patchX, patchZ)) {
                        patchIndex++;
                    } else if (bridge.serverChunkReady(player, patchX, patchZ)) {
                        bridge.pushChunk(player, patchX, patchZ);
                        patchIndex++;
                        patchCooldown = 6;
                    }
                }
            }
        }
        
        
        
        if (nearTerrain && !Double.isNaN(ground) && !clientChunkUsable(mc, chunkX, chunkZ)
                && player.getY() < ground + 6.0D) {
            boolean first = !landingHoldActive;
            landingHoldActive = true;
            landingHoldTicks = 0;
            fallbackLoad = true;
            keepLandingHold(player, ground);
            bridge.requestSurface(player, feet.getX(), feet.getZ());
            if (first) {
                MachProbe.event("catch_hold", "y=" + String.format("%.1f", player.getY())
                        + " ground=" + String.format("%.1f", ground)
                        + " preland=" + prelandEnabled());
                landingSurfaceChunkX = feet.getX() >> 4;
                landingSurfaceChunkZ = feet.getZ() >> 4;
                bridge.syncPlayer(player);
                MachProbe.event("landing_anchor", "request (catch) y=" + String.format("%.1f", player.getY()));
            }
        }
    }

    




    private static boolean landedForLoad(LocalPlayer player) {
        if (player.onGround() || player.verticalCollisionBelow) {
            return true;
        }
        if (player.isFallFlying() || ElytraPhysics.isHovering(player)) {
            return false;
        }
        return true;
    }

    private static boolean catchUpEnabled() {
        return FxConfig.SPEC.isLoaded() && FxConfig.CATCH_UP_WHEN_SLOW.get();
    }

    private static boolean prelandEnabled() {
        return FxConfig.SPEC.isLoaded() && FxConfig.PRELOAD_BEFORE_LANDING.get();
    }

    





    private static void preloadOneLandingChunk(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
        int chunkX = feet.getX() >> 4;
        int chunkZ = feet.getZ() >> 4;
        if (chunkX != preloadChunkX || chunkZ != preloadChunkZ) {
            preloadChunkX = chunkX;
            preloadChunkZ = chunkZ;
            preloadCooldown = 0;
            preloadAttempts = 0;
            preloadDone = false;
            preloadBudget--;
            MachProbe.event("preload_start", "chunk=" + chunkX + "," + chunkZ
                    + " disk=" + bridge.chunkExistsOnDisk(player, chunkX, chunkZ)
                    + " budget=" + preloadBudget);
        }
        if (clientChunkUsable(mc, chunkX, chunkZ)) {
            if (!preloadDone) {
                preloadDone = true;
                MachProbe.event("preload_ok", "y=" + String.format("%.1f", player.getY()));
            }
            return;
        }
        if (preloadCooldown > 0) {
            preloadCooldown--;
            return;
        }
        preloadCooldown = 8;
        if (!bridge.serverChunkReady(player, chunkX, chunkZ)) {
            bridge.pregenerateChunk(player, chunkX, chunkZ);
            return;
        }
        if (preloadAttempts < 3) {
            preloadAttempts++;
            bridge.pushChunk(player, chunkX, chunkZ);
            MachProbe.event("preload_push", "chunk=" + chunkX + "," + chunkZ + " attempt=" + preloadAttempts);
        }
    }


    




    private static void startTargetedPreload(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        ServerBridge bridge = ServerBridge.current(mc);
        if (preloadActive || scanActive) {
            cancelTargeting(player);
            return;
        }
        double maxDist = 256.0D;
        Vec3 look = player.getViewVector(1.0F);
        Vec3 eye = player.getEyePosition();
        preloadMarkX = eye.x + look.x * 48.0D;
        preloadMarkY = eye.y + look.y * 48.0D;
        preloadMarkZ = eye.z + look.z * 48.0D;
        preloadMarkValid = true;
        markerIdleTicks = 0;
        markerLastDistance = Double.NaN;
        net.minecraft.world.phys.HitResult hit = player.pick(maxDist, 0.0F, false);
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.world.phys.BlockHitResult blockHit = (net.minecraft.world.phys.BlockHitResult) hit;
            finishAim(player, bridge, blockHit.getBlockPos().getX() + 0.5D,
                    blockHit.getBlockPos().getY() + 1.0D, blockHit.getBlockPos().getZ() + 0.5D, "pick");
            return;
        }
        MachProbe.event("aim_press", "scan");
        
        
        
        scanActive = true;
        scanEyeX = eye.x;
        scanEyeY = eye.y;
        scanEyeZ = eye.z;
        scanDirX = look.x;
        scanDirY = look.y;
        scanDirZ = look.z;
        scanDistance = 8.0D;
        scanCooldown = 0;
        markerIdleTicks = 0;
        markerLastDistance = Double.NaN;
        MachProbe.event("aim_scan", "start");
    }

    private static void finishAim(LocalPlayer player, ServerBridge bridge, double px, double py, double pz,
            String source) {
        int radius = FxConfig.SPEC.isLoaded() ? FxConfig.PRELOAD_PATCH_RADIUS.get() : 2;
        cancelTargeting(player);
        preloadRadius = radius;
        keyPreloadChunkX = net.minecraft.util.Mth.floor(px) >> 4;
        keyPreloadChunkZ = net.minecraft.util.Mth.floor(pz) >> 4;
        preloadTotal = (radius * 2 + 1) * (radius * 2 + 1);
        keyPreloadDone = 0;
        preloadTicks = 0;
        preloadActive = true;
        preloadGiveUp = false;
        preloadMarkX = px;
        preloadMarkY = py;
        preloadMarkZ = pz;
        preloadMarkValid = true;
        int distX = Math.abs(keyPreloadChunkX - (player.blockPosition().getX() >> 4));
        int distZ = Math.abs(keyPreloadChunkZ - (player.blockPosition().getZ() >> 4));
        bridge.widenClientCache(player, Math.min(40, Math.max(16, Math.max(distX, distZ) + radius + 4)));
        MachProbe.event("preload_aim", "chunk=" + keyPreloadChunkX + "," + keyPreloadChunkZ
                + " r=" + radius + " source=" + source);
    }

    private static void cancelTargeting(LocalPlayer player) {
        preloadActive = false;
        scanActive = false;
        preloadMarkValid = false;
        keyPreloadDoneFlash = 0;
        releasePreloadTickets(player);
        releaseScanTickets(player);
    }

    private static void releaseScanTickets(LocalPlayer player) {
        if (SCAN_TICKETED.isEmpty()) {
            return;
        }
        ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
        for (long key : SCAN_TICKETED) {
            bridge.unforceChunk(player, (int) (key >> 32), (int) key);
        }
        SCAN_TICKETED.clear();
    }

    
    private static void refineStep(LocalPlayer player, ServerBridge bridge) {
        if (scanCooldown > 0) {
            scanCooldown--;
            return;
        }
        if (refineIter >= 5) {
            refineActive = false;
            scanActive = false;
            releaseScanTickets(player);
            double d = (refineLo + refineHi) * 0.5D;
            double rayY = scanEyeY + scanDirY * d;
            double x = scanEyeX + scanDirX * d;
            double z = scanEyeZ + scanDirZ * d;
            int bx = net.minecraft.util.Mth.floor(x);
            int bz = net.minecraft.util.Mth.floor(z);
            int surface = bridge.surface(player, bx, bz);
            if (surface == Integer.MIN_VALUE) {
                surface = (int) Math.round(rayY);
            }
            finishAim(player, bridge, x, surface + 1.0D, z, "scan");
            return;
        }
        double mid = (refineLo + refineHi) * 0.5D;
        double rayY = scanEyeY + scanDirY * mid;
        double x = scanEyeX + scanDirX * mid;
        double z = scanEyeZ + scanDirZ * mid;
        int bx = net.minecraft.util.Mth.floor(x);
        int bz = net.minecraft.util.Mth.floor(z);
        int cx = bx >> 4;
        int cz = bz >> 4;
        if (!bridge.serverChunkReady(player, cx, cz)) {
            bridge.forceLoadChunk(player, cx, cz);
            SCAN_TICKETED.add(((long) cx << 32) ^ (cz & 0xFFFFFFFFL));
            scanCooldown = 1;
            return;
        }
        int surface = bridge.surface(player, bx, bz);
        if (surface != Integer.MIN_VALUE && rayY <= surface + 1.0D) {
            refineHi = mid;
        } else {
            refineLo = mid;
        }
        refineIter++;
        scanCooldown = 1;
    }

    
    private static void scanStep(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        if (refineActive) {
            refineStep(player, bridge);
            return;
        }
        if (scanCooldown > 0) {
            scanCooldown--;
            return;
        }
        if (scanDistance > 512.0D) {
            cancelTargeting(player);
            MachProbe.event("aim_scan", "miss");
            return;
        }
        double rayY = scanEyeY + scanDirY * scanDistance;
        double x = scanEyeX + scanDirX * scanDistance;
        double z = scanEyeZ + scanDirZ * scanDistance;
        preloadMarkX = x;
        preloadMarkY = rayY;
        preloadMarkZ = z;
        preloadMarkValid = true;
        int bx = net.minecraft.util.Mth.floor(x);
        int bz = net.minecraft.util.Mth.floor(z);
        int cx = bx >> 4;
        int cz = bz >> 4;
        if (!bridge.serverChunkReady(player, cx, cz)) {
            bridge.forceLoadChunk(player, cx, cz);
            SCAN_TICKETED.add(((long) cx << 32) ^ (cz & 0xFFFFFFFFL));
            scanCooldown = 2;
            return;
        }
        int surface = bridge.surface(player, bx, bz);
        if (surface != Integer.MIN_VALUE && rayY <= surface + 1.0D) {
            refineActive = true;
            refineLo = Math.max(0.0D, scanDistance - 8.0D);
            refineHi = scanDistance;
            refineIter = 0;
        }
        scanDistance += 8.0D;
        scanCooldown = 1;
    }

    
    private static void tickMarkerLifetime(LocalPlayer player) {
        if (!preloadMarkValid) {
            markerIdleTicks = 0;
            markerLastDistance = Double.NaN;
            return;
        }
        double dx = player.getX() - preloadMarkX;
        double dz = player.getZ() - preloadMarkZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (Double.isNaN(markerLastDistance)) {
            markerLastDistance = distance;
            markerIdleTicks = 0;
            return;
        }
        markerCheckTicks++;
        if (markerCheckTicks >= 10) {
            markerCheckTicks = 0;
            if (distance < markerLastDistance - 1.0D) {
                markerIdleTicks = 0;
            } else {
                markerIdleTicks += 10;
            }
            markerLastDistance = distance;
        }
        if (distance <= 24.0D) {
            cancelTargeting(player);
            MachProbe.event("marker_arrived", "dist=" + String.format("%.1f", distance));
            return;
        }
        if (markerIdleTicks >= 300) {
            cancelTargeting(player);
            MachProbe.event("marker_timeout", "dist=" + String.format("%.1f", distance));
        }
    }

    private static void tickTargetedPreload(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        if (scanActive) {
            scanStep(player, mc, bridge);
            return;
        }
        tickMarkerLifetime(player);
        if (keyPreloadDoneFlash > 0) {
            keyPreloadDoneFlash--;
        }
        if (!preloadActive && keyPreloadDoneFlash <= 0) {
            return;
        }
        if (!preloadMarkValid) {
            double surface = surfaceEstimate(player, mc, bridge,
                    BlockPos.containing(preloadMarkX, preloadMarkY, preloadMarkZ));
            if (!Double.isNaN(surface)) {
                preloadMarkY = surface + 0.2D;
                preloadMarkValid = true;
            }
        }
        if (!preloadActive) {
            return;
        }
        preloadTicks++;
        int done = 0;
        int maxActions = (preloadTicks & 1) == 0 ? 2 : 1;
        int actions = 0;
        for (int dz = -preloadRadius; dz <= preloadRadius; dz++) {
            for (int dx = -preloadRadius; dx <= preloadRadius; dx++) {
                int cx = keyPreloadChunkX + dx;
                int cz = keyPreloadChunkZ + dz;
                if (clientChunkUsable(mc, cx, cz)) {
                    done++;
                    continue;
                }
                if (actions >= maxActions) {
                    continue;
                }
                long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
                if (!PRELOAD_TICKETED.contains(key)) {
                    bridge.forceLoadChunk(player, cx, cz);
                    PRELOAD_TICKETED.add(key);
                    actions++;
                } else if (bridge.serverChunkReady(player, cx, cz)) {
                    bridge.pushChunk(player, cx, cz);
                    actions++;
                }
            }
        }
        keyPreloadDone = done;
        if (keyPreloadDone >= preloadTotal) {
            preloadActive = false;
            keyPreloadDoneFlash = 80;
            releasePreloadTickets(player);
            MachProbe.event("preload_ready", "chunks=" + preloadTotal);
        } else if (preloadTicks > 600) {
            preloadActive = false;
            releasePreloadTickets(player);
            MachProbe.event("preload_abort", "done=" + keyPreloadDone + "/" + preloadTotal);
        }
    }

    private static void releasePreloadTickets(LocalPlayer player) {
        if (PRELOAD_TICKETED.isEmpty()) {
            return;
        }
        ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
        for (long key : PRELOAD_TICKETED) {
            int cx = (int) (key >> 32);
            int cz = (int) key;
            bridge.unforceChunk(player, cx, cz);
        }
        PRELOAD_TICKETED.clear();
    }

    public static boolean isPreloadActive() {
        return preloadActive;
    }

    public static int getPreloadDone() {
        return keyPreloadDone;
    }

    public static int getPreloadTotal() {
        return preloadTotal;
    }

    public static boolean isPreloadReadyFlash() {
        return keyPreloadDoneFlash > 0;
    }

    public static boolean isPreloadMarkerVisible() {
        return preloadMarkValid;
    }

    public static boolean isScanActive() {
        return scanActive;
    }

    public static int getMarkerTimeoutSeconds() {
        if (!preloadMarkValid || scanActive) {
            return -1;
        }
        return Math.max(0, (300 - markerIdleTicks) / 20);
    }

    public static double getPreloadMarkX() {
        return preloadMarkX;
    }

    public static double getPreloadMarkY() {
        return preloadMarkY;
    }

    public static double getPreloadMarkZ() {
        return preloadMarkZ;
    }

    public static int getPreloadRadiusChunks() {
        return preloadRadius;
    }

    public static boolean isPreloadMode() {
        return preloadMode;
    }

    public static boolean isPreloadGiveUp() {
        return preloadGiveUp;
    }

    public static boolean isLandingIntent() {
        return intentDescentTicks >= 10 && intentPullUpTicks < 8;
    }

    public static int getModeNoticeTicks() {
        return modeNoticeTicks;
    }

    public static boolean isModeNoticeOn() {
        return modeNoticeOn;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        long tickStart = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            if (pauseStartedNs == 0L) {
                pauseStartedNs = tickStart;
            }
            serverTickClockValid = false;
        } else if (pauseStartedNs != 0L) {
            pauseStartedNs = 0L;
            pauseEndedNs = tickStart;
        }
        ServerBridge bridge = ServerBridge.current(mc);
        bridge.sample(mc);
        
        
        if (mc.level != null) {
            if (mc.level != lastLevel) {
                lastLevel = mc.level;
                viewDistanceApplied = false;
                levelAgeTicks = 0;
                lastPlayerListViewDistance = -1;
                groundViewResyncTicks = 0;
                
                
            }
            if (levelAgeTicks < 100000) {
                levelAgeTicks++;
            }
        }
        
        recoverFlightRenderDistance(mc);
        
        enforceFlightRenderDistance(mc);
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            resetState();
            return;
        }
        
        
        if (player.isSpectator()) {
            resetState();
            return;
        }
        
        
        if (player.isPassenger() || player.getVehicle() != null) {
            resetState();
            return;
        }
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.chunkSkipEnabled(mc.level)
                || !ElytraPhysics.wearingUnit(player)) {
            resetState();
            return;
        }
        
        
        if (mc.isPaused()) {
            return;
        }

        
        lodHeightBudget = skipWanted ? 28 : 8;
        
        if ((player.tickCount & 19) == 0) {
            DhCompat.primeLevelWrapper();
        }
        
        
        
        tickSurfaceTp(player, mc, bridge);
        
        
        
        maybeLoadForTerrainContact(player, mc, bridge);

        
        
        
        if (voidEscapeTicks > 0) {
            voidEscapeTicks--;
            if (voidEscapeTicks == 0) {
                escapeVoidFloor(player, mc, bridge);
            }
        }

        
        
        
        if (!player.isFallFlying()) {
            skipWanted = false;
            skipThisTick = false;
            serverSkipHold = 0;
            serverSlowTicks = 0;
            clientSlowTicks = 0;
        }
        
        
        if (!inhibitPackets || !ElytraPhysics.isHoverActive()) {
            hoverCatchUpRequested = false;
        }

        if (reengageCooldown > 0) {
            reengageCooldown--;
        }

        if (settleGrace > 0) {
            settleGrace--;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        double horizontalSpeed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        BlockPos feet = player.blockPosition();
        boolean clientChunk = mc.level.hasChunkAt(feet);
        boolean serverChunk = bridge.hasChunk(player, feet);
        boolean missing = !clientChunk || !serverChunk;

        
        
        
        boolean insideSolid = clientChunk && isStuckInSolid(player, mc);
        
        
        if (insideSolid && !player.isFallFlying()) {
            solidStuckTicks++;
            if (solidStuckTicks >= SOLID_STUCK_TRIGGER_TICKS) {
                beginSurfaceTp(player, mc, bridge);
            }
        } else {
            solidStuckTicks = 0;
        }
        if (skipWanted && insideSolid) {
            burrowTicks++;
        } else {
            burrowTicks = 0;
        }
        if (burrowTicks >= BURROW_TICKS) {
            burrowTicks = 0;
            forceLanding = true;
            MachProbe.event("burrow", "y=" + String.format("%.1f", player.getY())
                    + " hspeed=" + String.format("%.2f", horizontalSpeed));
        }

        
        
        
        boolean skipping = skipWanted;
        
        
        
        if (inhibitPackets && !skipWanted && !surfaceTpPending && !rescuePending && !landingHoldActive) {
            
            
            
            boolean flightEnded = !player.isFallFlying();
            boolean safety = ++gateHoldTicks > 600;
            if (wantsTerrainLoad(mc, player) || flightEnded || safety) {
                gateHoldTicks = 0;
                inhibitPackets = false;
                bridge.syncPlayer(player);
                groundViewResyncTicks = 20;
                catchUpCooldown = 400;
                MachProbe.event("gate_reopen", wantsTerrainLoad(mc, player) ? "terrain load trigger"
                        : flightEnded ? "flight ended" : "gate safety timeout");
            }
        } else {
            gateHoldTicks = 0;
        }
        if (skipping && !wasSkipping) {
            settledY = Double.NaN;
            settleGrace = 0;
            
            
            inhibitPackets = true;
            groundViewResyncTicks = 0;
            landingSyncDelay = 0;
            landingHoldActive = false;
            resetPreload();
            preloadBudget = 3;
            patchIndex = 0;
            patchCooldown = 0;
            landingApproachSynced = false;
            if (forcedChunkX != Integer.MIN_VALUE) {
                forcedChunkX = Integer.MIN_VALUE;
                forcedChunkZ = Integer.MIN_VALUE;
            }
            if (ritualEnabled()) {
                
                
                
                if (testShrinkServerViewDistance() && canShrinkFlightView()) {
                    applyViewDistance(bridge, FLIGHT_VIEW_DISTANCE);
                } else {
                    MachProbe.event("shrink_deferred", "server busy, view distance kept");
                }
            }
            LOG.info("[projectmach] chunk skip on at {} blocks/tick horizontal (total {}, threshold {}, terrainMissing {}, unhealthy {}, serverTickMs={}, serverAgeMs={}, clientTickMs={}, clientRd={}, tracking={}, switches clientShrink={} serverShrink={} dhOverdraw={} directRd={})",
                    String.format("%.1f", horizontalSpeed), String.format("%.1f", speed), String.format("%.1f", threshold),
                    terrainMissing(player, bridge), serverUnhealthy(bridge), lastServerTickMs, lastServerAgeMs,
                    lastClientTickMs, mc.options.renderDistance().get(), bridge.trackingViewDistance(),
                    testShrinkClientRd(), testShrinkServerViewDistance(), testWriteDhOverdraw(),
                    testBypassRenderDistanceRebuild());
            DhTuning.logDiagnostics();
            MachProbe.event("chunk_skip", "on hspeed=" + String.format("%.2f", horizontalSpeed)
                    + " speed=" + String.format("%.2f", speed)
                    + " thresh=" + String.format("%.2f", threshold)
                    + " terrainMissing=" + terrainMissing(player, bridge)
                    + " unhealthy=" + serverUnhealthy(bridge)
                    + " clientRd=" + mc.options.renderDistance().get()
                    + " tracking=" + bridge.trackingViewDistance());
            fallbackLoad = false;
        }
        if (!skipping && wasSkipping) {
            LOG.info("[projectmach] chunk skip off at {} blocks/tick horizontal (total {}), threshold {}, clientRd={}, tracking={}",
                    String.format("%.1f", horizontalSpeed), String.format("%.1f", speed), String.format("%.1f", threshold),
                    mc.options.renderDistance().get(), bridge.trackingViewDistance());
            MachProbe.event("chunk_skip", "off hspeed=" + String.format("%.2f", horizontalSpeed)
                    + " speed=" + String.format("%.2f", speed));
            
            
            
            reengageCooldown = REENGAGE_COOLDOWN_TICKS;
        }
        wasSkipping = skipping;
        
        
        
        
        if (inhibitPackets) {
            if (serverSettled()) {
                if (shrinkSettleTicks < 200) {
                    shrinkSettleTicks++;
                }
            } else {
                shrinkSettleTicks = 0;
            }
        } else {
            shrinkSettleTicks = 0;
        }
        if (inhibitPackets && ritualEnabled() && testShrinkServerViewDistance()
                && shrinkSettleTicks >= 40 && appliedViewDistance != FLIGHT_VIEW_DISTANCE) {
            applyViewDistance(bridge, FLIGHT_VIEW_DISTANCE);
            MachProbe.event("shrink_deferred_apply", "settleTicks=" + shrinkSettleTicks);
        }
        
        
        
        
        
        boolean hovering = ElytraPhysics.isHoverActive();
        if (inhibitPackets && !skipping && !landingHoldActive && catchUpEnabled()
                && (catchUpCooldown <= 0 || hovering)
                && hovering) {
            bridge.syncPlayer(player);
            catchUpCooldown = 400;
            inhibitPackets = false;
            hoverCatchUpRequested = false;
            groundViewResyncTicks = 20;
            fallbackLoad = false;
            hoverLoadPending = true;
            hoverLoadPendingTicks = 0;
            terrainLoadGrace = POST_LOAD_GRACE_TICKS;
            MachProbe.event("catch_up", (hovering ? "hover y=" : "slow y=")
                    + String.format("%.1f", player.getY()));
        }        if (catchUpCooldown > 0) {
            catchUpCooldown--;
        }
        
        
        
        
        
        if (bridge.local()) {
            int playerListRd = bridge.viewDistance();
            if (playerListRd >= 2 && playerListRd != lastPlayerListViewDistance) {
                lastPlayerListViewDistance = playerListRd;
                if (!inhibitPackets) {
                    groundViewResyncTicks = PLAYER_LIST_RESYNC_TICKS;
                }
            }
            
            
            
            
            if (!inhibitPackets && groundViewResyncTicks > 0 && !bridge.syncPending()
                    && wantsTerrainLoad(mc, player)) {
                groundViewResyncTicks--;
                if (groundViewResyncTicks == 0) {
                    reapplyViewDistance(bridge, groundViewDistance());
                    MachProbe.event("view_restore", "ground=" + groundViewDistance()
                            + " playerList=" + lastPlayerListViewDistance);
                }
            }
        }
        if (modeNoticeTicks > 0) {
            modeNoticeTicks--;
        }
        if (terrainLoadedTicks > 0) {
            terrainLoadedTicks--;
        }
        
        if (hoverLoadPending) {
            BlockPos hoverFeet = player.blockPosition();
            if (clientChunkUsable(mc, hoverFeet.getX() >> 4, hoverFeet.getZ() >> 4)) {
                hoverLoadPending = false;
            } else if (player.isFallFlying() && !landingHoldActive && !surfaceTpPending) {
                
                
                hoverLoadPending = false;
            } else if (++hoverLoadPendingTicks > 100) {
                
                
                
                hoverLoadPending = false;
                hoverLoadPendingTicks = 0;
                MachProbe.event("hover_load_timeout", "y=" + String.format("%.1f", player.getY()));
            }
        }
        if (terrainLoadGrace > 0) {
            terrainLoadGrace--;
        }
        
        
        
        if (postLandingCountdown > 0 && !inhibitPackets && !landingHoldActive) {
            postLandingCountdown = 0;
        }
        
        
        
        
        
        
        
        
        
        
        
        
        
        int clientChunks = Math.max(2, mc.options.getEffectiveRenderDistance());
        int coveredChunks = Math.max(2, bridge.trackingViewDistance());
        int lodStartChunks = Math.max(2, coveredChunks - 1);
        float overdraw = inhibitPackets ? 0.0F
                : Math.max(0.05F, Math.min(1.0F, lodStartChunks / (float) clientChunks));
        if (testWriteDhOverdraw()) {
            DhTuning.setOverdraw(overdraw);
            DhTuning.setDitherFade(false);
        } else {
            
            DhTuning.restoreOverdraw();
            DhTuning.restoreDitherFade();
        }
        
        
        
        
        if (!player.isFallFlying()) {
            rescuePending = false;
        } else if (postLandingCountdown > 0) {
            
            
            postLandingCountdown = 0;
        }
        if (landingHoldActive && !inhibitPackets) {
            
            
            
            boolean clientReady = clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4);
            boolean groundKnown = !Double.isNaN(surfaceEstimate(player, mc, bridge, feet))
                    || bridge.landingSurface() != Integer.MIN_VALUE;
            
            
            if (clientReady && (groundKnown || landingHoldTicks > 100)) {
                landingHoldActive = false;
                landingHoldTicks = 0;
                MachProbe.event("catch_release", "y=" + String.format("%.1f", player.getY()));
                terrainLoadedTicks = 40;
            }
        }
        if (inhibitPackets) {
            
            
            boolean ritualLanded = landingHoldActive || landedForLoad(player);
            if (ritualEnabled()) {
                if (ritualLanded) {
                    
                    
                    int seconds = FxConfig.SPEC.isLoaded() ? FxConfig.LANDING_RITUAL_SECONDS.get() : 0;
                    if (postLandingCountdown == 0 && seconds > 0) {
                        postLandingCountdown = seconds * 20;
                        MachProbe.event("landing_countdown", "seconds=" + seconds);
                    }
                    if (postLandingCountdown > 0) {
                        postLandingCountdown--;
                    }
                    if (postLandingCountdown <= 0) {
                        
                        
                        
                        
                        
                        if (!landingAnchorStarted) {
                            landingAnchorStarted = true;
                            landingAnchorTicks = 0;
                            
                            
                            
                            
                            
                            
                            double knownGround = surfaceEstimate(player, mc, bridge, feet);
                            if (!Double.isNaN(knownGround) && player.getY() < knownGround - 2.0D) {
                                double liftMargin = FxConfig.SPEC.isLoaded()
                                        ? FxConfig.SAFE_LANDING_MARGIN.get() : 1.0D;
                                double from = player.getY();
                                player.setPos(player.getX(), knownGround + liftMargin, player.getZ());
                                player.setDeltaMovement(Vec3.ZERO);
                                player.fallDistance = 0.0F;
                                MachProbe.event("landing_anchor_lift", "from=" + String.format("%.1f", from)
                                        + " to=" + String.format("%.1f", player.getY())
                                        + " surface=" + String.format("%.1f", knownGround));
                            }
                            landingSurfaceChunkX = player.blockPosition().getX() >> 4;
                            landingSurfaceChunkZ = player.blockPosition().getZ() >> 4;
                            bridge.syncPlayer(player);
                            MachProbe.event("landing_anchor",
                                    "request y=" + String.format("%.1f", player.getY()));
                        }
                        landingAnchorTicks++;
                        if (bridge.syncApplied()) {
                            landingAnchorStarted = false;
                            startPostLandingLoad(player, bridge);
                        } else if (landingAnchorTicks > 1200) {
                            
                            
                            
                            MachProbe.event("landing_anchor_timeout", "ticks=" + landingAnchorTicks);
                            landingAnchorStarted = false;
                            startPostLandingLoad(player, bridge);
                        } else if (landingAnchorTicks % 100 == 0) {
                            bridge.syncPlayer(player);
                            MachProbe.event("landing_anchor_wait", "ticks=" + landingAnchorTicks);
                        }
                    }
                } else {
                    postLandingCountdown = 0;
                    landingAnchorStarted = false;
                }
            } else if (landedForLoad(player)) {
                
                landingSyncDelay++;
                if (landingSyncDelay >= LANDING_SYNC_DELAY_TICKS) {
                    bridge.syncPlayer(player);
                    inhibitPackets = false;
                    landingSyncDelay = 0;
                }
            }
        } else {
            landingSyncDelay = 0;
            if (postLandingCountdown > 0) {
                postLandingCountdown = 0;
            }
        }

        
        
        
        
        if (isNether(mc)) {
            double roofFloor = netherRoofFloor(mc);
            if (player.getY() >= roofFloor + 2.0D) {
                roofFloorGrace = ROOF_FLOOR_GRACE_TICKS;
            } else if (roofFloorGrace > 0) {
                roofFloorGrace--;
            }
            
            
            
            
            
            if (roofFloorGrace > 0 && player.getY() < roofFloor - 1.5D
                    && player.getDeltaMovement().y < -4.0D) {
                double from = player.getY();
                player.setPos(player.getX(), roofFloor + 1.2D, player.getZ());
                player.setDeltaMovement(0.0D, 0.0D, 0.0D);
                player.fallDistance = 0.0F;
                ElytraPhysics.endFlight(player, "roof floor");
                roofFloorGrace = 0;
                
                
                
                
                catchUpCooldown = 0;
                fallbackLoad = false;
                if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
                    ElytraPhysics.requestHover();
                }
                LOG.info("[projectmach] chunk skip: caught the aircraft on the nether roof floor from y={}",
                        String.format("%.1f", from));
                MachProbe.event("roof_floor", "from=" + String.format("%.1f", from)
                        + " to=" + String.format("%.1f", player.getY())
                        + " roof=" + String.format("%.1f", roofFloor));
                return;
            }
        }

        
        
        
        
        
        double floor = mc.level.getMinBuildHeight();
        
        
        
        boolean atVoidLine = VoidLimits.voidFall(player, mc);
        boolean preFloor = atVoidLine && !player.onGround() && !(isNether(mc) && player.isInLava())
                && (player.getDeltaMovement().y < -0.3D || !player.isFallFlying());
        if (preFloor && !surfaceTpPending) {
            beginSurfaceTp(player, mc, bridge, player.getX(), player.getZ(), ServerBridge.RESCUE_VOID);
        }
        
        
        
        boolean voidSeated = voidHold || atVoidLine;
        voidStuckTicks = voidSeated ? voidStuckTicks + 1 : 0;
        if (voidSeated) {
            
            
            beginSurfaceTp(player, mc, bridge, ServerBridge.RESCUE_VOID);
        }
        if (voidStuckTicks >= VOID_RESCUE_TICKS && !surfaceTpPending && !bridge.canSurfaceRescue()) {
            
            
            
            voidEscapeTicks = Math.max(voidEscapeTicks, 40);
        }
        
        
        
        
        
        if (voidHold || atVoidLine) {
            rescuePending = true;
            rescue(player, mc, bridge);
        }
        if (!surfaceTpPending && player.getY() < floor) {
            rescuePending = true;
            if (rescueCooldown <= 0) {
                rescue(player, mc, bridge);
            }
            if (player.getY() < floor) {
                player.setPos(player.getX(), floor, player.getZ());
                player.setDeltaMovement(0.0D, 0.0D, 0.0D);
                player.fallDistance = 0.0F;
                
                
                voidEscapeTicks = Math.max(voidEscapeTicks, 40);
                if (!voidHold) {
                    voidHold = true;
                    
                    
                    
                    
                    inhibitPackets = false;
                    groundViewResyncTicks = 20;
                    
                    
                    fallbackLoad = true;
                    terrainLoadGrace = POST_LOAD_GRACE_TICKS;
                    
                    
                    
                    
                    
                    
                    ElytraPhysics.endFlight(player, "void floor");
                    if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
                        ElytraPhysics.requestHover();
                        MachProbe.event("void_hover", "y=" + String.format("%.1f", floor));
                        LOG.info("[projectmach] chunk skip: caught the aircraft on the void floor in hover");
                    }
                    LOG.info("[projectmach] chunk skip: holding the aircraft above the void at y={}",
                            String.format("%.1f", floor));
                    MachProbe.event("void_hold", "y=" + String.format("%.1f", floor));
                }
            }
            return;
        }
        if (player.getY() > floor + 4.0D) {
            voidHold = false;
        }

        boolean settledRecently = settleGrace > 0 && Double.isFinite(settledY)
                && player.getY() >= settledY - SETTLE_TOLERANCE;
        boolean fallFlying = player.isFallFlying();
        
        
        boolean inFluid = player.isInWater() || player.isInLava();
        boolean ascending = motion.y > 0.3D;
        
        
        
        boolean stuckInGround = (insideSolid && !fallFlying) || player.getY() <= floor + 0.01D;

        
        
        
        
        boolean realClientChunk = clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4);
        boolean terrainUntrusted = skipWanted || !realClientChunk;
        double belowGroundY = clientColumnSurface(mc, feet);
        boolean belowGround = terrainUntrusted && !Double.isNaN(belowGroundY) && player.getY() < belowGroundY;

        
        
        
        if (inhibitPackets && (landingHoldActive || terrainLoadGrace > 0)) {
            
            
            
            mc.level.getChunkSource().updateViewCenter(feet.getX() >> 4, feet.getZ() >> 4);
        }

        
        
        
        if (landingHoldActive) {
            double holdGround = landingGround(player, mc, bridge);
            if (Double.isNaN(holdGround)) {
                
                landingHoldActive = false;
                landingHoldTicks = 0;
                postLandingCountdown = 0;
                landingAnchorStarted = false;
                inhibitPackets = false;
                fallbackLoad = false;
                MachProbe.event("catch_release", "ground unknown");
            } else {
            
            
            
            keepLandingHold(player, holdGround);
            landingHoldTicks++;
            if (landingHoldTicks > LANDING_HOLD_TIMEOUT_TICKS) {
                
                
                
                landingHoldActive = false;
                landingHoldTicks = 0;
                postLandingCountdown = 0;
                landingAnchorStarted = false;
                inhibitPackets = false;
                MachProbe.event("catch_timeout", "y=" + String.format("%.1f", player.getY())
                        + " ground=" + String.format("%.1f", landingGround(player, mc, bridge)));
                LOG.info("[projectmach] chunk skip: gave up the landing hold after {} s (no terrain arrived)",
                        LANDING_HOLD_TIMEOUT_TICKS / 20);
            } else if ((player.tickCount & 9) == 0) {
                bridge.requestSurface(player, feet.getX(), feet.getZ());
            }
            }
        } else if (fallFlying) {
            
            
            if (ritualEnabled()) {
                ritualFlightMonitor(player, mc, bridge, feet, skipping);
            } else if (!skipping && nearTerrainContact(player, mc, bridge, feet)) {
                preloadLandingChunks(player, mc, bridge, feet);
            }
        } else if (!fallFlying) {
            resetPreload();
            resetPrediction();
        }
        if (pushProbePending && pushProbeX != Integer.MIN_VALUE) {
            int px = pushProbeX;
            int pz = pushProbeZ;
            boolean has = mc.level.hasChunkAt(new BlockPos(px << 4, 0, pz << 4));
            boolean usable = clientChunkUsable(mc, px, pz);
            LevelChunk pushed = mc.level.getChunkSource().getChunk(px, pz, ChunkStatus.FULL, false);
            int highest = pushed == null ? -2 : pushed.getHighestFilledSectionIndex();
            int ddx = px - (player.blockPosition().getX() >> 4);
            int ddz = pz - (player.blockPosition().getZ() >> 4);
            MachProbe.event("push_client", "chunk=" + px + "," + pz + " has=" + has
                    + " usable=" + usable + " highest=" + highest
                    + " dChunks=" + ddx + "," + ddz
                    + " y=" + String.format("%.1f", player.getY()));
            pushProbePending = false;
        }

        if (postLandingPushTicks > 0) {
            postLandingPushTicks--;
            if (landingPushCooldown > 0) {
                landingPushCooldown--;
            } else {
                int pcx = feet.getX() >> 4;
                int pcz = feet.getZ() >> 4;
                boolean pushed = false;
                if (clientChunkUsable(mc, pcx, pcz)) {
                    for (int[] offset : LANDING_PATCH) {
                        int nx = pcx + offset[0];
                        int nz = pcz + offset[1];
                        if (!clientChunkUsable(mc, nx, nz) && bridge.serverChunkReady(player, nx, nz)) {
                            bridge.pushChunk(player, nx, nz);
                            pushed = true;
                            break;
                        }
                    }
                } else if (bridge.serverChunkReady(player, pcx, pcz)) {
                    bridge.pushChunk(player, pcx, pcz);
                    pushed = true;
                }
                
                
                
                if (pushed) {
                    landingPushCooldown = 20;
                }
            }
        }

        
        
        
        
        boolean landing = stuckInGround || (fallFlying && !inFluid && belowGround);
        if (!landing) {
            rescuePending = false;
        } else if (!settledRecently) {
            rescuePending = true;
        }
        if (rescuePending) {
            if ((!fallFlying && !stuckInGround) || inFluid) {
                rescuePending = false;
            } else {
                try {
                    rescue(player, mc, bridge);
                } catch (Throwable t) {
                    rescuePending = false;
                    LOG.warn("[projectmach] chunk skip rescue failed: {}", t.toString());
                }
            }
        }

        
        if (!viewDistanceApplied && bridge.local()) {
            applyViewDistance(bridge, configuredViewDistance(bridge));
            viewDistanceApplied = true;
        }
        enforceGroundRenderDistance(mc);
        
        long tickMs = (System.nanoTime() - tickStart) / 1_000_000L;
        lastClientTickMs = tickMs;
        if (tickMs >= 40L) {
            LOG.info("[projectmach] slow client tick {} ms (skip={} inhibit={} clientRd={} tracking={})",
                    tickMs, skipWanted, inhibitPackets, mc.options.renderDistance().get(),
                    bridge.trackingViewDistance());
            MachProbe.event("tick_slow", "client " + tickMs + " ms skip=" + skipWanted
                    + " inhibit=" + inhibitPackets + " clientRd=" + mc.options.renderDistance().get());
        }
    }

    



    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        
        
        
        try {
            ServerBridge.current(Minecraft.getInstance()).serverTick();
        } catch (Throwable ignored) {
            
        }
        long now = System.nanoTime();
        
        
        if (pauseStartedNs != 0L) {
            lastServerTickEndNs = now;
            lastServerTickMs = 0L;
            serverTickClockValid = false;
            return;
        }
        if (lastServerTickEndNs != 0L && lastServerTickEndNs < pauseEndedNs) {
            lastServerTickEndNs = now;
            lastServerTickMs = 0L;
            serverTickClockValid = false;
            pauseEndedNs = 0L;
            return;
        }
        if (lastServerTickEndNs != 0L) {
            long ms = (now - lastServerTickEndNs) / 1_000_000L;
            
            
            lastServerTickMs = Math.min(ms, 5_000L);
            if (ms >= 60L && now - lastSlowServerLogNs > 3_000_000_000L) {
                lastSlowServerLogNs = now;
                LOG.info("[projectmach] slow server tick {} ms (skip={} inhibit={} tracking={})",
                        ms, skipWanted, inhibitPackets, appliedViewDistance);
            }
        } else {
            lastServerTickMs = 0L;
        }
        serverTickClockValid = true;
        lastServerTickEndNs = now;
    }


    






    private static int effectiveServerViewDistance() {
        if (!distantHorizonsLoaded()) {
            return 12;
        }
        int configured = FxConfig.SPEC.isLoaded() ? FxConfig.SERVER_VIEW_DISTANCE.get() : 6;
        return Math.max(2, configured);
    }

    private static int configuredViewDistance(ServerBridge bridge) {
        int configured = effectiveServerViewDistance();
        return Math.min(configured, Math.max(2, bridge.viewDistance()));
    }

    
    private static int playerOwnRenderDistance() {
        if (savedRenderDistance > 0) {
            return savedRenderDistance;
        }
        if (playerRenderDistance > 0) {
            return playerRenderDistance;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.options != null ? mc.options.renderDistance().get() : -1;
    }

    




    private static int groundViewDistance() {
        int own = playerOwnRenderDistance();
        if (own > 0) {
            
            
            
            
            return Math.max(2, Math.min(32, own));
        }
        return effectiveServerViewDistance();
    }

    
    private static void applyViewDistance(ServerBridge bridge, int target) {
        if (!bridge.local()) {
            return;
        }
        int clamped = Math.max(2, target);
        if (clamped == appliedViewDistance) {
            return;
        }
        appliedViewDistance = clamped;
        bridge.setViewDistance(clamped);
        MachProbe.event("view_distance", "applied " + clamped);
    }

    




    private static void reapplyViewDistance(ServerBridge bridge, int target) {
        if (!bridge.local()) {
            return;
        }
        int clamped = Math.max(2, target);
        appliedViewDistance = clamped;
        bridge.setViewDistance(clamped);
    }

    






    private static boolean canShrinkFlightView() {
        if (levelAgeTicks < 1200) {
            return false;
        }
        return shrinkSettleTicks >= 10;
    }

    






    private static boolean canShrinkClientFlightView() {
        if (shrinkSettleTicks < 10) {
            return false;
        }
        return levelAgeTicks >= 1200 || appliedViewDistance == FLIGHT_VIEW_DISTANCE;
    }

    
    private static boolean serverSettled() {
        
        
        
        ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
        long peerAge = bridge.observedServerTickAgeMs();
        if (peerAge >= 0L) {
            long peerTick = bridge.observedServerTickMs();
            return peerAge <= 150L && (peerTick < 0L || peerTick <= 120L);
        }
        if (!serverTickClockValid) {
            return false;
        }
        if (lastServerTickMs > 120L) {
            return false;
        }
        return (System.nanoTime() - lastServerTickEndNs) / 1_000_000L <= 150L;
    }

    



    private static void startPostLandingLoad(LocalPlayer player, ServerBridge bridge) {
        
        
        
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.level.getChunkSource().updateViewCenter(player.getBlockX() >> 4, player.getBlockZ() >> 4);
        }
        preloadActive = false;
        preloadMarkValid = false;
        releasePreloadTickets(player);
        bridge.alignPlayer(player);
        
        
        
        
        
        
        int landing = isNether(mc) ? Integer.MIN_VALUE : bridge.landingSurface();
        if (landing != Integer.MIN_VALUE && mc.level != null && landing > mc.level.getMinBuildHeight()) {
            double margin = FxConfig.SPEC.isLoaded() ? FxConfig.SAFE_LANDING_MARGIN.get() : 1.0D;
            double target = landing + margin;
            if (player.getY() < target) {
                player.setPos(player.getX(), target, player.getZ());
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0.0F;
                bridge.syncPlayer(player);
            }
        }
        
        
        groundViewResyncTicks = appliedViewDistance == FLIGHT_VIEW_DISTANCE ? 40 : 0;
        inhibitPackets = false;
        terrainLoadGrace = POST_LOAD_GRACE_TICKS;
        postLandingPushTicks = 60;
        landingPushCooldown = 0;
        fallbackLoad = true;
        MachProbe.event("landing_load", "y=" + String.format("%.1f", player.getY()));
        if (forcedChunkX != Integer.MIN_VALUE) {
            bridge.unforceChunk(player, forcedChunkX, forcedChunkZ);
            forcedChunkX = Integer.MIN_VALUE;
            forcedChunkZ = Integer.MIN_VALUE;
        }
    }

    





    




    private static void escapeVoidFloor(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        if (surfaceTpPending) {
            
            voidEscapeTicks = Math.max(voidEscapeTicks, 40);
            return;
        }
        if (beginSurfaceTp(player, mc, bridge, ServerBridge.RESCUE_VOID)) {
            voidEscapeTicks = 0;
            return;
        }
        
        
        
        if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
            ElytraPhysics.requestHover();
        }
        voidHold = true;
        voidStuckTicks = 0;
        rescueAttempts = 0;
        rescuePending = false;
        inhibitPackets = false;
        groundViewResyncTicks = 20;
        fallbackLoad = false;
        voidEscapeTicks = Math.max(voidEscapeTicks, 40);
        MachProbe.event("void_wait", "y=" + String.format("%.1f", player.getY()));
        LOG.info("[projectmach] chunk skip: no surface rescue on this server, hovering the aircraft above the "
                + "void at y={} (fly out manually)", String.format("%.1f", player.getY()));
    }

    
    private static int clientHeightAt(Minecraft mc, int blockX, int blockZ, double floor) {
        if (mc.level == null || !mc.level.hasChunk(blockX >> 4, blockZ >> 4)) {
            return (int) floor;
        }
        return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
    }

    



    private static double[] nearestClientGround(LocalPlayer player, Minecraft mc, double floor) {
        BlockPos feet = player.blockPosition();
        int centreX = feet.getX() >> 4;
        int centreZ = feet.getZ() >> 4;
        for (int r = 1; r <= 8; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    if (!clientChunkUsable(mc, centreX + dx, centreZ + dz)) {
                        continue;
                    }
                    int blockX = ((centreX + dx) << 4) + 8;
                    int blockZ = ((centreZ + dz) << 4) + 8;
                    int height = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
                    if (height > floor + 1.0D) {
                        return new double[] {blockX + 0.5D, height + 2.0D, blockZ + 0.5D};
                    }
                }
            }
        }
        return null;
    }

    





    




    private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        return beginSurfaceTp(player, mc, bridge, player.getX(), player.getZ(), ServerBridge.RESCUE_SURFACE);
    }

    private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge, int reason) {
        return beginSurfaceTp(player, mc, bridge, player.getX(), player.getZ(), reason);
    }

    private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge,
                                          double targetX, double targetZ) {
        return beginSurfaceTp(player, mc, bridge, targetX, targetZ, ServerBridge.RESCUE_SURFACE);
    }

    private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge,
                                          double targetX, double targetZ, int reason) {
        if (surfaceTpPending) {
            return true;
        }
        if (player == null || mc == null || bridge == null
                || (surfaceTpCancelCooldown > 0 && reason != ServerBridge.RESCUE_VOID)) {
            return false;
        }
        if (reason == ServerBridge.RESCUE_VOID) {
            
            
            
            
            surfaceTpCancelCooldown = 0;
        }
        surfaceTpPending = true;
        surfaceTpStartTick = player.tickCount;
        surfaceTpLastRetick = player.tickCount;
        surfaceTpStartX = player.getX();
        surfaceTpStartY = player.getY();
        surfaceTpStartZ = player.getZ();
        surfaceTpTargetX = targetX;
        surfaceTpTargetZ = targetZ;
        surfaceTpReason = reason;
        ElytraPhysics.endFlight(player, "surface rescue");
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        inhibitPackets = true;
        landingHoldActive = false;
        landingHoldTicks = 0;
        postLandingCountdown = 0;
        landingAnchorStarted = false;
        voidHold = false;
        voidStuckTicks = 0;
        voidEscapeTicks = 0;
        rescuePending = false;
        fallbackLoad = true;
        hoverLoadPending = true;
            hoverLoadPendingTicks = 0;
        terrainLoadGrace = POST_LOAD_GRACE_TICKS;
        groundViewResyncTicks = 0;
        bridge.beginSurfaceRescue(player, targetX, player.getY(), targetZ, reason);
        MachProbe.event("surface_tp_request", "from=" + String.format("%.1f", player.getX()) + ","
                + String.format("%.1f", player.getY()) + "," + String.format("%.1f", player.getZ())
                + " toColumn=" + Math.round(targetX) + "," + Math.round(targetZ) + " reason=" + reason);
        return true;
    }

    



    private static void tickSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        if (surfaceTpCancelCooldown > 0) {
            surfaceTpCancelCooldown--;
        }
        if (!surfaceTpPending) {
            return;
        }
        
        
        if (dev.local.elytraflightfx.survival.SurfaceRescue.takeSurfaceTeleportLanded()) {
            surfaceTpAcked = true;
        }
        double dist = player.position().distanceTo(
                new Vec3(surfaceTpStartX, surfaceTpStartY, surfaceTpStartZ));
        if (surfaceTpAcked || dist > 0.5D) {
            surfaceTpAcked = false;
            finishSurfaceTp(player);
            return;
        }
        if (player.tickCount - surfaceTpStartTick > 600) {
            cancelSurfaceTp(player);
            return;
        }
        
        if (player.tickCount - surfaceTpLastRetick >= 40) {
            surfaceTpLastRetick = player.tickCount;
            bridge.beginSurfaceRescue(player, surfaceTpTargetX, surfaceTpStartY, surfaceTpTargetZ, surfaceTpReason);
        }
        player.setPos(surfaceTpStartX, surfaceTpStartY, surfaceTpStartZ);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        fallbackLoad = true;
        hoverLoadPending = true;
            hoverLoadPendingTicks = 0;
        terrainLoadGrace = POST_LOAD_GRACE_TICKS;
    }

    private static void finishSurfaceTp(LocalPlayer player) {
        surfaceTpPending = false;
        solidStuckTicks = 0;
        surfaceTpCancelCooldown = 100;
        voidHold = false;
        voidStuckTicks = 0;
        voidEscapeTicks = 0;
        rescuePending = false;
        rescueAttempts = 0;
        rescueCooldown = 0;
        landingHoldActive = false;
        landingHoldTicks = 0;
        postLandingCountdown = 0;
        landingAnchorStarted = false;
        inhibitPackets = false;
        fallbackLoad = false;
        hoverLoadPending = false;
        terrainLoadGrace = POST_LOAD_GRACE_TICKS;
        settleGrace = SETTLE_GRACE_TICKS;
        settledY = player.getY();
        groundViewResyncTicks = 20;
        MachProbe.event("surface_tp_done", "x=" + String.format("%.1f", player.getX())
                + " y=" + String.format("%.1f", player.getY())
                + " z=" + String.format("%.1f", player.getZ()));
        LOG.info("[projectmach] chunk skip: surface tp done at y={}", String.format("%.1f", player.getY()));
    }

    private static void cancelSurfaceTp(LocalPlayer player) {
        surfaceTpPending = false;
        surfaceTpCancelCooldown = 200;
        fallbackLoad = false;
        hoverLoadPending = false;
        inhibitPackets = false;
        terrainLoadGrace = POST_LOAD_GRACE_TICKS;
        if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
            ElytraPhysics.requestHover();
        }
        MachProbe.event("surface_tp_cancel", "y=" + String.format("%.1f", player.getY()));
    }




    private static void rescue(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
        
        
        
        
        if (player == null || player.isInWater() || player.isInLava()
                || (ElytraPhysics.isHovering(player) && !isAtVoidFloor(player, mc))) {
            rescuePending = false;
            return;
        }
        if (!player.isFallFlying() && !isStuckInSolid(player, mc) && !isAtVoidFloor(player, mc)) {
            rescuePending = false;
            return;
        }
        
        
        net.minecraft.core.BlockPos rescueFeet = player.blockPosition();
        boolean rescueClientChunk = clientChunkUsable(mc, rescueFeet.getX() >> 4, rescueFeet.getZ() >> 4);
        if (!skipWanted && rescueClientChunk
                && !isStuckInSolid(player, mc) && !isAtVoidFloor(player, mc)) {
            rescuePending = false;
            return;
        }
        
        
        
        if (surfaceTpPending) {
            return;
        }
        int rescueReason = isAtVoidFloor(player, mc) ? ServerBridge.RESCUE_VOID : ServerBridge.RESCUE_SURFACE;
        if ((isStuckInSolid(player, mc) || isAtVoidFloor(player, mc)) && beginSurfaceTp(player, mc, bridge, rescueReason)) {
            return;
        }
        if (rescueCooldown > 0) {
            rescueCooldown--;
            return;
        }
        rescueCooldown = RESCUE_RETRY_TICKS;
        rescueAttempts++;
        player.fallDistance = 0.0F;
        BlockPos feet = player.blockPosition();
        boolean serverChunk = bridge.hasChunk(player, feet);
        boolean clientChunk = clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4);
        if (!serverChunk || !clientChunk) {
            
            
            
            bridge.syncPlayer(player);
        }
        if (!serverChunk) {
            bridge.requestChunk(player, feet);
        }
        boolean impatient = rescueAttempts > CLIENT_CHUNK_PATIENCE;
        if (!serverChunk || (!clientChunk && !impatient)) {
            if (rescueAttempts == 1 || rescueAttempts % 10 == 0) {
                LOG.info("[projectmach] chunk skip rescue: waiting for chunk {} {} (attempt {}, server {}, client {})",
                        feet.getX() >> 4, feet.getZ() >> 4, rescueAttempts, serverChunk, clientChunk);
                MachProbe.event("chunk_request", "chunk=" + (feet.getX() >> 4) + "," + (feet.getZ() >> 4)
                        + " attempt=" + rescueAttempts + " server=" + serverChunk + " client=" + clientChunk);
            }
            return;
        }
        double estimate = surfaceEstimate(player, mc, bridge, feet);
        if (Double.isNaN(estimate) && !isNether(mc) && bridge.landingSurface() != Integer.MIN_VALUE
                && (feet.getX() >> 4) == landingSurfaceChunkX && (feet.getZ() >> 4) == landingSurfaceChunkZ) {
            
            
            
            estimate = bridge.landingSurface();
        }
        if (Double.isNaN(estimate)) {
            
            
            
            if (isStuckInSolid(player, mc)) {
                net.minecraft.world.level.block.state.BlockState state = player.level().getBlockState(feet);
                net.minecraft.world.phys.shapes.VoxelShape shape = state.getCollisionShape(player.level(), feet);
                double top = feet.getY() + (shape.isEmpty()
                        ? 1.0D : shape.max(net.minecraft.core.Direction.Axis.Y));
                double from = player.getY();
                player.setPos(player.getX(), top + 0.15D, player.getZ());
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0.0F;
                bridge.syncPlayer(player);
                MachProbe.event("chunk_unstick", "from=" + String.format("%.1f", from)
                        + " to=" + String.format("%.1f", top + 0.15D) + " attempts=" + rescueAttempts);
            }
            return;
        }
        double surface = estimate;
        double margin = FxConfig.SPEC.isLoaded() ? FxConfig.SAFE_LANDING_MARGIN.get() : 1.0D;
        double target = Math.max(surface + margin, mc.level.getMinBuildHeight() + VOID_MARGIN);
        
        
        boolean safeTarget = safeTeleportSpot(mc, player.getX(), target, player.getZ());
        boolean lifted = false;
        if (player.getY() < target && safeTarget) {
            lifted = true;
            double from = player.getY();
            player.setPos(player.getX(), target, player.getZ());
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            bridge.syncPlayer(player);
            LOG.info("[projectmach] chunk skip rescue: lifted onto the surface at y={} after {} attempts",
                    String.format("%.1f", target), rescueAttempts);
            MachProbe.event("chunk_lift", "from=" + String.format("%.1f", from)
                    + " to=" + String.format("%.1f", target) + " surface=" + surface
                    + " attempts=" + rescueAttempts);
        } else {
            if (player.getY() < target) {
                MachProbe.event("chunk_lift_skip", "unsafe surface=" + surface + " target=" + target
                        + " attempts=" + rescueAttempts);
            } else {
                MachProbe.event("chunk_settle", "y=" + String.format("%.1f", player.getY())
                        + " surface=" + surface + " attempts=" + rescueAttempts);
            }
        }
        settledY = player.getY();
        settleGrace = SETTLE_GRACE_TICKS;
        rescuePending = false;
        forceLanding = false;
        if (lifted) {
            
            ElytraPhysics.endFlight(player, "landing rescue");
        } else {
            
            
            MachProbe.event("rescue_no_land", "y=" + String.format("%.1f", player.getY())
                    + " surface=" + String.format("%.1f", surface) + " target=" + String.format("%.1f", target)
                    + " safe=" + safeTarget);
        }
        
        inhibitPackets = false;
    }

    private static void persistFlightRenderDistance(int value) {
        try {
            Files.writeString(RENDER_DISTANCE_FILE, Integer.toString(value));
        } catch (Exception e) {
            LOG.warn("[projectmach] could not write the render distance backup", e);
        }
    }

    private static void clearFlightRenderDistanceBackup() {
        try {
            Files.deleteIfExists(RENDER_DISTANCE_FILE);
        } catch (Exception e) {
            LOG.warn("[projectmach] could not delete the render distance backup", e);
        }
    }

    
    private static void syncRenderDistanceBackup(Minecraft mc) {
        if (!FxConfig.SPEC.isLoaded() || mc.options == null) {
            return;
        }
        int flightRd = FxConfig.FLIGHT_RENDER_DISTANCE.get();
        
        
        int current = playerRenderDistance > 0 ? playerRenderDistance : mc.options.renderDistance().get();
        if (current <= flightRd) {
            return;
        }
        try {
            if (Files.exists(RENDER_DISTANCE_FILE)
                    && Integer.parseInt(Files.readString(RENDER_DISTANCE_FILE).trim()) == current) {
                return;
            }
            Files.writeString(RENDER_DISTANCE_FILE, Integer.toString(current));
        } catch (Exception e) {
            LOG.warn("[projectmach] could not write the render distance backup", e);
        }
    }

    
    @SubscribeEvent
    public void onLevelUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (savedRenderDistance >= 0 && mc.options != null) {
            int restored = savedRenderDistance;
            setClientRenderDistance(mc, restored, "collect (unload)");
            MachProbe.event("render_distance", "restored to " + restored + " (unload)");
            savedRenderDistance = -1;
            persistFlightRenderDistance(restored);
        }
        DhTuning.restoreAll();
    }

    








    private static void enforceFlightRenderDistance(Minecraft mc) {
        if (!FxConfig.SPEC.isLoaded() || mc.options == null) {
            return;
        }
        
        
        if (inhibitPackets) {
            inhibitStableOnTicks++;
            inhibitStableOffTicks = 0;
        } else {
            inhibitStableOffTicks++;
            inhibitStableOnTicks = 0;
        }
        if (!testShrinkClientRd()) {
            
            
            if (savedRenderDistance >= 0) {
                int restored = savedRenderDistance;
                setClientRenderDistance(mc, restored, "bisect restore");
                savedRenderDistance = -1;
                persistFlightRenderDistance(restored);
            }
            return;
        }

        if (!inhibitPackets && savedRenderDistance < 0) {
            
            
            
            syncRenderDistanceBackup(mc);
        }
        if (!distantHorizonsLoaded()) {
            
            if (savedRenderDistance >= 0) {
                int restored = savedRenderDistance;
                setClientRenderDistance(mc, restored, "restore (no DH)");
                savedRenderDistance = -1;
                
                
                persistFlightRenderDistance(restored);
            }
            return;
        }
        int flightRd = FxConfig.FLIGHT_RENDER_DISTANCE.get();
        if (inhibitPackets) {
            if (savedRenderDistance < 0) {
                
                
                
                
                
                
                int playerRd = mc.options.renderDistance().get();
                if (playerRd <= flightRd) {
                    
                    return;
                }
                savedRenderDistance = playerRd;
                playerRenderDistance = playerRd;
                persistFlightRenderDistance(playerRd);
            }
            if (!canShrinkClientFlightView()) {
                
                
                
                
                return;
            }
            
            
            if (inhibitStableOnTicks < 20) {
                return;
            }
            if (mc.options.renderDistance().get() != flightRd) {
                setClientRenderDistance(mc, flightRd, "shrink for flight");
                MachProbe.event("render_distance", "shrunk to " + flightRd + " (was " + savedRenderDistance + ")");
            }
        } else if (savedRenderDistance >= 0 && wantsTerrainLoad(mc, mc.player)) {
            
            
            
            
            
            
            
            
            
            
            if (ServerBridge.current(mc).syncPending()) {
                return;
            }
            
            
            
            
            
            
            
            
            
            
            
            int playerValue = savedRenderDistance;
            playerRenderDistance = playerValue;
            
            
            
            int target = playerValue;
            setClientRenderDistance(mc, target, "restore after flight");
            savedRenderDistance = -1;
            MachProbe.event("render_distance", "restored to " + target + " (player " + playerValue + ")");
            persistFlightRenderDistance(playerValue);
        }
    }

    








    private static void enforceGroundRenderDistance(Minecraft mc) {
        
        
        
        
        if (mc == null || mc.options == null || inhibitPackets || savedRenderDistance >= 0) {
            return;
        }
        if (!distantHorizonsLoaded()) {
            return;
        }
        ServerBridge bridge = ServerBridge.current(mc);
        if (bridge != null) {
            reapplyViewDistance(bridge, groundViewDistance());
        }
    }


    private static boolean distantHorizonsLoaded() {
        return net.minecraftforge.fml.ModList.get().isLoaded("distanthorizons");
    }

    private static void recoverFlightRenderDistance(Minecraft mc) {
        if (renderDistanceRecovered || mc.options == null) {
            return;
        }
        
        
        renderDistanceRecovered = true;
        try {
            if (!Files.exists(RENDER_DISTANCE_FILE)) {
                return;
            }
            int value = Integer.parseInt(Files.readString(RENDER_DISTANCE_FILE).trim());
            int flightRd = FxConfig.SPEC.isLoaded() ? FxConfig.FLIGHT_RENDER_DISTANCE.get() : 2;
            if (value <= flightRd) {
                
                Files.deleteIfExists(RENDER_DISTANCE_FILE);
                return;
            }
            
            
            if (mc.options.renderDistance().get() <= flightRd) {
                setClientRenderDistance(mc, value, "recover after unclean exit");
                MachProbe.event("render_distance", "recovered to " + value + " after an unclean exit");
            }
            
        } catch (Exception e) {
            LOG.warn("[projectmach] could not recover the render distance backup", e);
        }
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft mc = Minecraft.getInstance();
        if (savedRenderDistance >= 0 && mc.options != null) {
            int restored = savedRenderDistance;
            setClientRenderDistance(mc, restored, "collect (logout)");
            MachProbe.event("render_distance", "restored to " + restored + " (logout)");
            savedRenderDistance = -1;
            persistFlightRenderDistance(restored);
        }
        
        
        DhTuning.restoreAll();
    }

    




    public static boolean isPositionStale() {
        return inhibitPackets;
    }

    private static void resetState() {
        skipWanted = false;
        serverSkipHold = 0;
        serverSlowTicks = 0;
        clientSlowTicks = 0;
        landingPushCooldown = 0;
        if (savedRenderDistance >= 0) {
            int restored = savedRenderDistance;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null) {
                setClientRenderDistance(mc, restored, "reset state");
            }
            savedRenderDistance = -1;
            persistFlightRenderDistance(restored);
        }
        
        
        if (playerRenderDistance > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null && mc.options.renderDistance().get() != playerRenderDistance) {
                setClientRenderDistance(mc, playerRenderDistance, "ground clamp released");
                MachProbe.event("render_distance", "restored to " + playerRenderDistance + " (unit removed)");
            }
            persistFlightRenderDistance(playerRenderDistance);
            playerRenderDistance = -1;
        }
        DhTuning.restoreOverdraw();
        DhTuning.restoreDitherFade();
        appliedViewDistance = -1;
        catchUpCooldown = 0;
        hoverCatchUpRequested = false;
        surfaceTpPending = false;
        solidStuckTicks = 0;
        surfaceTpStartTick = 0;
        surfaceTpLastRetick = 0;
        surfaceTpCancelCooldown = 0;
        surfaceTpAcked = false;
        inhibitStableOnTicks = 0;
        inhibitStableOffTicks = 0;
        preloadMarkValid = false;
        intentDescentTicks = 0;
        intentPullUpTicks = 0;
        intentCommitted = false;
        intentLastVy = 0.0D;
        preloadActive = false;
        PRELOAD_TICKETED.clear();
        skipOnTicks = 0;
        skipOffTicks = 0;
        skipThisTick = false;
        wasSkipping = false;
        rescuePending = false;
        rescueCooldown = 0;
        rescueAttempts = 0;
        voidHold = false;
        voidStuckTicks = 0;
        voidEscapeTicks = 0;
        roofFloorGrace = 0;
        settledY = Double.NaN;
        settleGrace = 0;
        inhibitPackets = false;
        burrowTicks = 0;
        forceLanding = false;
        reengageCooldown = 0;
        landingSyncDelay = 0;
        landingHoldActive = false;
        landingHoldTicks = 0;
        postLandingCountdown = 0;
        landingAnchorStarted = false;
        landingAnchorTicks = 0;
        groundViewResyncTicks = 0;
        shrinkSettleTicks = 0;
        terrainLoadGrace = 0;
        fallbackLoad = false;
        resetPreload();
        resetPrediction();
        landingSurfaceChunkX = Integer.MIN_VALUE;
        landingSurfaceChunkZ = Integer.MIN_VALUE;
    }

    





    private static final double FAST_PACKET_LIMIT = 8.0D;
    
    private static boolean speedGateClosed;

    






    private static boolean wantsTerrainLoad(Minecraft mc, LocalPlayer player) {
        if (fallbackLoad || hoverLoadPending || terrainLoadGrace > 0 || landingHoldActive) {
            return true;
        }
        if (player != null && player.onGround()) {
            return true;
        }
        return ElytraPhysics.isHoverActive();
    }

    













    public static boolean shouldSuppressMovement() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return false;
        }
        
        
        
        
        
        ServerBridge bridge = ServerBridge.current(mc);
        LocalPlayer player = mc.player;
        boolean suppress;
        if (!bridge.canReanchor()) {
            suppress = false;
        } else if (inhibitPackets) {
            suppress = true;
        } else if (bridge.syncPending()) {
            
            
            
            suppress = true;
        } else {
            boolean fast = false;
            if (player != null && player.isFallFlying()) {
                
                
                
                
                
                
                
                Vec3 motion = player.getDeltaMovement();
                fast = motion.length() > FAST_PACKET_LIMIT;
            }
            if (fast) {
                speedGateClosed = true;
                suppress = true;
            } else {
                if (speedGateClosed) {
                    
                    
                    speedGateClosed = false;
                    if (player != null) {
                        bridge.syncPlayer(player);
                    }
                }
                suppress = false;
            }
        }
        
        
        
        
        
        
        
        
        
        
        
        
        bridge.setBodyProtected(player, suppress && !ElytraPhysics.isHoverActive() && !surfaceTpPending);
        return suppress;
    }

    









    public static void onHoverEntered(LocalPlayer player) {
        hoverCatchUpRequested = true;
        if (player == null) {
            return;
        }
        ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
        if (bridge != null) {
            bridge.setBodyProtected(player, false);
        }
    }

    






    public static boolean isSkipping() {
        return skipWanted || skipThisTick || rescuePending;
    }

    
    public static boolean isSurfaceTpPending() {
        return surfaceTpPending;
    }

    
    public static boolean isFallbackLoading() {
        
        
        
        return fallbackLoad && (landingHoldActive || terrainLoadGrace > 0 || postLandingPushTicks > 0);
    }

    
    public static boolean isRescuePending() {
        return rescuePending;
    }

    
    public static double threshold() {
        return threshold;
    }
}
