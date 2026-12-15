package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
























public final class MachProbe {

    private static String toastText = "";
    private static long toastUntilMillis;

    
    public static void toast(String text) {
        toastText = text;
        toastUntilMillis = System.currentTimeMillis() + 2000L;
    }

    public static String currentToast() {
        return System.currentTimeMillis() < toastUntilMillis ? toastText : "";
    }

    public static final KeyMapping MARK_KEY = new KeyMapping(
            "key.projectmach.probe",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            "key.categories.projectmach");

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    
    private static final int RING_SIZE = 400;
    private static final int MAX_CONTEXT_ROWS = 150;
    private static final int FLUSH_EVERY = 20;
    private static final long MAX_FILE_BYTES = 32L * 1024L * 1024L;
    
    private static final long MARK_COOLDOWN_TICKS = 100L;

    private static final String[] ring = new String[RING_SIZE];
    private static final long[] ringGt = new long[RING_SIZE];
    private static int ringHead;
    private static int ringFill;

    private static BufferedWriter writer;
    private static Path file;
    private static long startMs;
    private static long bytes;
    private static int writes;
    private static int rotation;
    private static boolean failed;
    private static boolean hookInstalled;
    private static int lastSampleTick = Integer.MIN_VALUE;

    
    private static final Map<String, Long> lastAutoMark = new HashMap<>();
    private static int stallTicks;
    private static int wallTicks;
    private static int divergenceTicks;
    private static int missingSlowTicks;
    private static int stopTicks;
    private static boolean positionSeeded;
    private static double lastX;
    private static double lastY;
    private static double lastZ;
    
    private static long lastRowWallMs;
    private static long lastGapMs;
    private static long lastStallReportMs;
    private static float lastHealth = -1.0F;
    private static boolean lastDead;
    private static String lastDimension = "";

    public MachProbe() {
    }

    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(MARK_KEY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        
        if (mc.isPaused()) {
            return;
        }
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_PROBE.get()) {
            flushQuietly();
            return;
        }
        ensureOpen(mc);
        if (writer == null) {
            return;
        }

        if (ClientKeys.pressed(MARK_KEY)) {
            mark("manual", player, mc);
        }
        detectEvents(player, mc);
        autoMarks(player, mc);

        int interval = Math.max(1, FxConfig.PROBE_INTERVAL_TICKS.get());
        boolean interesting = ElytraPhysics.wearingUnit(player) || player.isFallFlying() || DabrBoost.isActive();
        int effective = interesting ? interval : Math.max(20, interval);
        if (lastSampleTick == Integer.MIN_VALUE || player.tickCount - lastSampleTick >= effective
                || player.tickCount < lastSampleTick) {
            lastSampleTick = player.tickCount;
            sample(player, mc);
        }
    }

    

    
    public static void event(String name, String detail) {
        Minecraft mc = Minecraft.getInstance();
        if (writer == null || failed || mc.level == null) {
            return;
        }
        StringBuilder b = new StringBuilder(200);
        b.append("{\"type\":\"e\",\"ms\":").append(System.currentTimeMillis() - startMs);
        b.append(",\"gt\":").append(mc.level.getGameTime());
        b.append(",\"dim\":").append(q(mc.level.dimension().location().toString()));
        b.append(",\"name\":").append(q(name));
        if (detail != null && !detail.isEmpty()) {
            b.append(",\"detail\":").append(q(detail));
        }
        b.append('}');
        write(b.toString());
    }

    private static void detectEvents(LocalPlayer player, Minecraft mc) {
        String dim = player.level().dimension().location().toString();
        if (!dim.equals(lastDimension)) {
            if (!lastDimension.isEmpty()) {
                event("dimension", dim);
            }
            lastDimension = dim;
        }
        boolean dead = player.isDeadOrDying();
        if (dead && !lastDead) {
            event("death", "hp=" + f(player.getHealth()));
        }
        lastDead = dead;
    }

    

    private static void autoMarks(LocalPlayer player, Minecraft mc) {
        double speed = player.getDeltaMovement().length();
        long gt = mc.level.getGameTime();
        boolean flying = player.isFallFlying() && ElytraPhysics.wearingUnit(player);

        if (flying && speed > 3.0D && (player.horizontalCollision || player.verticalCollision)) {
            stallTicks++;
        } else {
            stallTicks = 0;
        }
        if (stallTicks >= 5) {
            autoMark("collision_stall", gt, player, mc, "speed=" + f(speed));
            stallTicks = 0;
        }

        if (player.isInWall()) {
            wallTicks++;
        } else {
            wallTicks = 0;
        }
        if (wallTicks >= 10) {
            autoMark("in_wall", gt, player, mc, "y=" + f(player.getY()));
            wallTicks = 0;
        }

        if (flying && ElytraPhysics.probeIntendedMove > 4.0D
                && ElytraPhysics.probeActualMove < ElytraPhysics.probeIntendedMove * 0.25D) {
            stopTicks++;
        } else {
            stopTicks = 0;
        }
        if (stopTicks >= 3) {
            autoMark("collision_stop", gt, player, mc,
                    "intended=" + f(ElytraPhysics.probeIntendedMove) + " actual=" + f(ElytraPhysics.probeActualMove));
            stopTicks = 0;
        }

        MinecraftServer server = mc.getSingleplayerServer();
        ServerPlayer serverPlayer = findServerPlayer(server, player);
        if (serverPlayer != null && serverPlayer.position().distanceTo(player.position()) > 8.0D) {
            divergenceTicks++;
        } else {
            divergenceTicks = 0;
        }
        if (divergenceTicks >= 10) {
            autoMark("server_divergence", gt, player, mc,
                    "div=" + f(serverPlayer == null ? -1.0D : serverPlayer.position().distanceTo(player.position())));
            divergenceTicks = 0;
        }

        BlockPos feet = player.blockPosition();
        if (player.isFallFlying() && speed < 5.0D && !mc.level.hasChunkAt(feet)) {
            missingSlowTicks++;
        } else {
            missingSlowTicks = 0;
        }
        if (missingSlowTicks >= 10) {
            autoMark("missing_chunk_slow", gt, player, mc, "speed=" + f(speed));
            missingSlowTicks = 0;
        }

        if (positionSeeded) {
            double dx = player.getX() - lastX;
            double dy = player.getY() - lastY;
            double dz = player.getZ() - lastZ;
            double posDelta = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (posDelta > ElytraPhysics.probeIntendedMove + 3.0D) {
                autoMark("position_jump", gt, player, mc,
                        "posDelta=" + f(posDelta) + " intended=" + f(ElytraPhysics.probeIntendedMove));
            }
        }
        lastX = player.getX();
        lastY = player.getY();
        lastZ = player.getZ();
        positionSeeded = true;

        if (lastHealth >= 0.0F && player.getHealth() < lastHealth - 0.5F) {
            autoMark("damage", gt, player, mc, "hp=" + f(player.getHealth()));
        }
        lastHealth = player.getHealth();
    }

    private static void autoMark(String reason, long gt, LocalPlayer player, Minecraft mc, String detail) {
        Long last = lastAutoMark.get(reason);
        if (last != null && gt - last < MARK_COOLDOWN_TICKS) {
            return;
        }
        lastAutoMark.put(reason, gt);
        event("auto_mark", reason + (detail == null || detail.isEmpty() ? "" : " " + detail));
        mark("auto:" + reason, player, mc);
    }

    private static ServerPlayer findServerPlayer(MinecraftServer server, LocalPlayer player) {
        if (server == null) {
            return null;
        }
        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(player.getUUID())) {
                return candidate;
            }
        }
        return null;
    }

    

    private static void sample(LocalPlayer player, Minecraft mc) {
        String line = "{\"type\":\"s\"," + body(player, mc) + "}";
        write(line);
        
        long now = System.currentTimeMillis();
        if (lastGapMs > 400L && now - lastStallReportMs > 2000L) {
            lastStallReportMs = now;
            event("stall", "gap=" + lastGapMs + " y=" + f(player.getY())
                    + " fps=" + mc.getFps() + " inh=" + ChunkSkip.shouldSuppressMovement()
                    + " hold=" + ChunkSkip.isLandingHoldActive());
        }
        ring[ringHead] = line;
        ringGt[ringHead] = mc.level.getGameTime();
        ringHead = (ringHead + 1) % RING_SIZE;
        if (ringFill < RING_SIZE) {
            ringFill++;
        }
    }

    private static void mark(String reason, LocalPlayer player, Minecraft mc) {
        long gt = mc.level.getGameTime();
        StringBuilder b = new StringBuilder(8192);
        b.append("{\"type\":\"mark\",\"reason\":").append(q(reason)).append(',');
        b.append(body(player, mc));
        int contextTicks = FxConfig.SPEC.isLoaded() ? FxConfig.PROBE_CONTEXT_TICKS.get() : 100;
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < ringFill; i++) {
            int idx = (ringHead - ringFill + i + RING_SIZE * 2) % RING_SIZE;
            if (ring[idx] != null && ringGt[idx] >= gt - contextTicks) {
                rows.add(ring[idx]);
            }
        }
        if (rows.size() > MAX_CONTEXT_ROWS) {
            rows = rows.subList(rows.size() - MAX_CONTEXT_ROWS, rows.size());
        }
        b.append(",\"context\":[");
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) {
                b.append(',');
            }
            b.append(rows.get(i));
        }
        b.append("]}");
        write(b.toString());
    }

    
    
    private static boolean clientChunkUsable(Minecraft mc, BlockPos pos) {
        if (mc.level == null) {
            return false;
        }
        LevelChunk chunk = mc.level.getChunkSource().getChunk(
                pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
        return chunk != null && chunk.getHighestFilledSectionIndex() >= 0;
    }

    private static long heapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
    }

    private static String body(LocalPlayer player, Minecraft mc) {
        long nowWall = System.currentTimeMillis();
        lastGapMs = lastRowWallMs == 0L ? 0L : Math.max(0L, nowWall - lastRowWallMs);
        lastRowWallMs = nowWall;
        MinecraftServer server = mc.getSingleplayerServer();
        ServerLevel serverLevel = null;
        ServerPlayer serverPlayer = null;
        if (server != null) {
            serverLevel = server.getLevel(player.level().dimension());
            serverPlayer = findServerPlayer(server, player);
        }
        BlockPos feet = player.blockPosition();
        BlockPos eye = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        BlockState feetState = player.level().getBlockState(feet);
        BlockState eyeState = player.level().getBlockState(eye);
        int surface = -1;
        
        
        
        net.minecraft.world.level.chunk.ChunkAccess probeChunk = mc.level.getChunkSource().getChunk(
                feet.getX() >> 4, feet.getZ() >> 4, ChunkStatus.FULL, false);
        if (probeChunk != null) {
            surface = probeChunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    feet.getX() & 15, feet.getZ() & 15);
        }
        double speed = player.getDeltaMovement().length();

        StringBuilder b = new StringBuilder(640);
        b.append("\"ms\":").append(System.currentTimeMillis() - startMs);
        b.append(",\"gt\":").append(mc.level.getGameTime());
        b.append(",\"tick\":").append(player.tickCount);
        b.append(",\"dim\":").append(q(player.level().dimension().location().toString()));
        b.append(",\"stage\":").append(DabrBoost.getStage());
        b.append(",\"ceiling\":").append(f(DabrBoost.getStageCeiling(Math.max(1, DabrBoost.getStage()))));
        b.append(",\"unit\":").append(ElytraPhysics.wearingUnit(player));
        b.append(",\"creative\":").append(player.isCreative());
        b.append(",\"flyAbility\":").append(player.getAbilities().flying);
        b.append(",\"flying\":").append(player.isFallFlying());
        b.append(",\"hover\":").append(ElytraPhysics.isHovering(player));
        b.append(",\"speed\":").append(f(speed));
        b.append(",\"mach\":").append(f(speed / 17.15D));
        double horizontalSpeed = Math.sqrt(player.getDeltaMovement().x * player.getDeltaMovement().x
                + player.getDeltaMovement().z * player.getDeltaMovement().z);
        b.append(",\"hspeed\":").append(f(horizontalSpeed));
        b.append(",\"x\":").append(f(player.getX()));
        b.append(",\"y\":").append(f(player.getY()));
        b.append(",\"z\":").append(f(player.getZ()));
        b.append(",\"yr\":").append(f(player.getYRot()));
        b.append(",\"xr\":").append(f(player.getXRot()));
        b.append(",\"cMode\":").append(FlightFeel.probeMode());
        b.append(",\"cRoll\":").append(f(FlightFeel.probeRoll()));
        b.append(",\"cRollT\":").append(f(FlightFeel.probeRollTarget()));
        b.append(",\"cDYaw\":").append(f(FlightFeel.probeLastYawStep));
        b.append(",\"cDPitch\":").append(f(FlightFeel.probeLastPitchStep));
        b.append(",\"cDRoll\":").append(f(FlightFeel.probeLastRollStep));
        {
            Vec3 motion = player.getDeltaMovement();
            double motionLen = motion.length();
            double hdgYaw = motionLen > 1.0E-4D ? Math.toDegrees(Math.atan2(-motion.x, motion.z)) : 0.0D;
            double hdgPitch = motionLen > 1.0E-4D
                    ? -Math.toDegrees(Math.asin(Math.max(-1.0D, Math.min(1.0D, motion.y / motionLen))))
                    : 0.0D;
            b.append(",\"cVel\":").append(f(motionLen));
            b.append(",\"cHdgYaw\":").append(f(hdgYaw));
            b.append(",\"cHdgPitch\":").append(f(hdgPitch));
            Vec3 lookVec = player.getLookAngle();
            b.append(",\"cLookX\":").append(f(lookVec.x));
            b.append(",\"cLookY\":").append(f(lookVec.y));
            b.append(",\"cLookZ\":").append(f(lookVec.z));
            b.append(",\"rYaw\":").append(f(RealisticFlight.probeYaw()));
            b.append(",\"rPitch\":").append(f(RealisticFlight.probePitch()));
            b.append(",\"rRoll\":").append(f(RealisticFlight.probeRoll()));
            b.append(",\"rOx\":").append(f(RealisticFlight.probeOmega(0)));
            b.append(",\"rOy\":").append(f(RealisticFlight.probeOmega(1)));
            b.append(",\"rOz\":").append(f(RealisticFlight.probeOmega(2)));
            b.append(",\"rTrv\":").append(RealisticFlight.probeTravelRan());
            b.append(",\"rYin\":").append(f(RealisticFlight.probeYawInput()));
            b.append(",\"rCalls\":").append(RealisticFlight.probeTravelCalls());
            b.append(",\"rAct\":").append(RealisticFlight.probeActiveFlag());
            b.append(",\"rFly\":").append(RealisticFlight.probeFlyingFlag());
            b.append(",\"rWear\":").append(RealisticFlight.probeWearingFlag(player));
        }
        b.append(",\"hp\":").append(f(player.getHealth()));
        b.append(",\"air\":").append(player.getAirSupply());
        b.append(",\"inWater\":").append(player.isInWater());
        b.append(",\"onGround\":").append(player.onGround());
        b.append(",\"fallDist\":").append(f(player.fallDistance));
        b.append(",\"hColl\":").append(player.horizontalCollision);
        b.append(",\"vColl\":").append(player.verticalCollision);
        b.append(",\"inWall\":").append(player.isInWall());
        b.append(",\"feetSolid\":").append(feetState.blocksMotion());
        b.append(",\"eyeSolid\":").append(eyeState.blocksMotion());
        b.append(",\"cChunk\":").append(mc.level.hasChunkAt(feet));
        b.append(",\"sChunk\":").append(serverLevel != null && serverLevel.hasChunkAt(feet));
        
        
        b.append(",\"cChunkOk\":").append(clientChunkUsable(mc, feet));
        b.append(",\"sChunkOk\":").append(serverLevel != null
                && serverLevel.getChunkSource().hasChunk(feet.getX() >> 4, feet.getZ() >> 4));
        b.append(",\"disk\":").append(ServerBridge.current(mc).chunkExistsOnDisk(
                player, feet.getX() >> 4, feet.getZ() >> 4));
        b.append(",\"cChunks\":").append(mc.level.getChunkSource().getLoadedChunksCount());
        b.append(",\"surface\":").append(surface);
        b.append(",\"hold\":").append(ChunkSkip.isLandingHoldActive());
        b.append(",\"loadCd\":").append(ChunkSkip.getLandingCountdownSeconds());
        b.append(",\"inhibit\":").append(ChunkSkip.probeInhibit());
        b.append(",\"hoverLoad\":").append(ChunkSkip.probeHoverLoadPending());
        b.append(",\"tpPending\":").append(ChunkSkip.probeSurfaceTpPending());
        b.append(",\"fallbackLoad\":").append(ChunkSkip.probeFallbackLoad());
        b.append(",\"terrainGrace\":").append(ChunkSkip.probeTerrainGrace());
        b.append(",\"pushTicks\":").append(ChunkSkip.probePostLandingPush());
        b.append(",\"hudFb\":").append(ChunkSkip.isFallbackLoading());
        b.append(",\"hudTl\":").append(ChunkSkip.isTerrainLoading());
        b.append(",\"hudHold\":").append(ChunkSkip.isLandingHoldActive());
        b.append(",\"hudLcd\":").append(ChunkSkip.isLandingCountdownActive());
        b.append(",\"hudDebug\":").append(HudDebugLink.active());
        b.append(",\"gap\":").append(lastGapMs);
        b.append(",\"heapMb\":").append(heapMb());
        b.append(",\"noPhysBefore\":").append(ElytraPhysics.probeNoPhysicsBefore);
        b.append(",\"noPhysMove\":").append(ElytraPhysics.probeNoPhysicsAtMove);
        b.append(",\"noPhysEnd\":").append(player.noPhysics);
        b.append(",\"intended\":").append(f(ElytraPhysics.probeIntendedMove));
        b.append(",\"actual\":").append(f(ElytraPhysics.probeActualMove));
        b.append(",\"skipState\":").append(ChunkSkip.isSkipping());
        b.append(",\"inhibit\":").append(ChunkSkip.shouldSuppressMovement());
        b.append(",\"skipThresh\":").append(f(ChunkSkip.threshold()));
        b.append(",\"rescue\":").append(ChunkSkip.isRescuePending());
        ServerBridge bridge = ServerBridge.current(mc);
        b.append(",\"sratio\":").append(f(bridge.tickRatio()));
        b.append(",\"viewDist\":").append(bridge.trackingViewDistance());
        if (serverPlayer != null) {
            b.append(",\"sx\":").append(f(serverPlayer.getX()));
            b.append(",\"sy\":").append(f(serverPlayer.getY()));
            b.append(",\"sz\":").append(f(serverPlayer.getZ()));
            b.append(",\"spcx\":").append(serverPlayer.chunkPosition().x);
            b.append(",\"spcz\":").append(serverPlayer.chunkPosition().z);
            b.append(",\"sdiv\":").append(f(serverPlayer.position().distanceTo(player.position())));
            b.append(",\"sfly\":").append(serverPlayer.isFallFlying());
            b.append(",\"shp\":").append(f(serverPlayer.getHealth()));
        }
        if (server != null) {
            b.append(",\"mspt\":").append(f(server.getAverageTickTime()));
            b.append(",\"sTick\":").append(server.getTickCount());
            if (serverLevel != null) {
                b.append(",\"sChunks\":").append(serverLevel.getChunkSource().getLoadedChunksCount());
                b.append(",\"sPending\":").append(serverLevel.getChunkSource().getPendingTasksCount());
            }
        }
        b.append(",\"cfps\":").append(mc.getFps());
        
        
        b.append(",\"thr\":").append(f(Throttle.value()));
        b.append(",\"thrBurning\":").append(DabrBoost.isOverdriveBurning() ? 1 : 0);
        
        
        
        b.append(",\"tAcc\":").append(f(RealisticFlight.probeThrustAccel()));
        b.append(",\"vIn\":").append(f(RealisticFlight.probeVelocityIn()));
        b.append(",\"vOut\":").append(f(RealisticFlight.probeVelocityOut()));
        b.append(",\"mass\":").append(f(FxConfig.SPEC.isLoaded() ? (double) FxConfig.MASS_KG.get() : 45.0D));
        b.append(",\"cda\":").append(f(FxConfig.SPEC.isLoaded() ? (double) FxConfig.DRAG_AREA_M2.get() : 0.0D));
        b.append(",\"thrN\":").append(f(DabrBoost.thrustForStage(Math.max(1, DabrBoost.getStage()))));
        b.append(",\"keys\":").append(keyMask(mc));
        b.append(",\"intensity\":").append(f(ClientFxHandler.getIntensity()));
        b.append(",\"fov\":").append(f(ClientFxHandler.getFovMultiplier()));
        b.append(",\"shake\":").append(f(ClientFxHandler.getShakeAmplitude()));
        b.append(",\"punch\":").append(f(ClientFxHandler.getShakePunch()));
        b.append(",\"punch\":").append(f(ClientFxHandler.getShakePunch()));
        return b.toString();
    }

    private static int keyMask(Minecraft mc) {
        int mask = 0;
        if (mc.options.keyUp.isDown()) {
            mask |= 1;
        }
        if (mc.options.keyLeft.isDown()) {
            mask |= 2;
        }
        if (mc.options.keyDown.isDown()) {
            mask |= 4;
        }
        if (mc.options.keyRight.isDown()) {
            mask |= 8;
        }
        if (mc.options.keyJump.isDown()) {
            mask |= 16;
        }
        if (mc.options.keyShift.isDown()) {
            mask |= 32;
        }
        return mask;
    }

    

    private static synchronized void ensureOpen(Minecraft mc) {
        if (writer != null || failed) {
            return;
        }
        try {
            Path dir = mc.gameDirectory.toPath().resolve("logs").resolve("mach-probe");
            Files.createDirectories(dir);
            startMs = System.currentTimeMillis();
            
            
            
            file = dir.resolve("mach-" + LocalDateTime.now().format(STAMP) + "-"
                    + ProcessHandle.current().pid() + ".jsonl");
            open();
            installHook();
            LOG.info("[projectmach] probe writing to {}", file);
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[projectmach] probe could not open its file: {}", t.toString());
        }
    }

    private static void open() throws java.io.IOException {
        writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        writes = 0;
        bytes = 0;
        writeHeader();
    }

    private static void writeHeader() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        String version = ModList.get().getModContainerById("projectmach")
                .map(container -> container.getModInfo().getVersion().toString()).orElse("?");
        StringBuilder b = new StringBuilder(400);
        b.append("{\"type\":\"session\",\"wall\":").append(q(LocalDateTime.now().toString()));
        b.append(",\"file\":").append(q(file.getFileName().toString()));
        b.append(",\"mod\":").append(q(version));
        b.append(",\"java\":").append(q(System.getProperty("java.version", "?")));
        b.append(",\"renderDistance\":").append(mc.options.renderDistance().get());
        if (server != null) {
            b.append(",\"viewDistance\":").append(server.getPlayerList().getViewDistance());
        }
        b.append(",\"dh\":").append(ModList.get().isLoaded("distanthorizons"));
        b.append(",\"config\":{\"interval\":").append(FxConfig.PROBE_INTERVAL_TICKS.get());
        b.append(",\"contextTicks\":").append(FxConfig.PROBE_CONTEXT_TICKS.get());
        b.append(",\"chunkSkip\":").append(FxConfig.chunkSkipEnabled(net.minecraft.client.Minecraft.getInstance().level));
        b.append(",\"chunkSkipSpeed\":").append(f(FxConfig.chunkSkipSpeed(net.minecraft.client.Minecraft.getInstance().level)));
        b.append(",\"serverViewDistance\":").append(FxConfig.SERVER_VIEW_DISTANCE.get());
        b.append(",\"landingRitual\":").append(FxConfig.ENABLE_LANDING_RITUAL.get());
        b.append(",\"landingRitualSeconds\":").append(FxConfig.LANDING_RITUAL_SECONDS.get());
        b.append(",\"safeLanding\":").append(FxConfig.ENABLE_SAFE_LANDING.get());
        b.append("}}");
        write(b.toString());
        flushQuietly();
    }

    private static synchronized void write(String line) {
        if (writer == null || failed) {
            return;
        }
        try {
            writer.write(line);
            writer.newLine();
            bytes += line.length() + 1L;
            writes++;
            if (writes % FLUSH_EVERY == 0) {
                writer.flush();
            }
            if (bytes > MAX_FILE_BYTES) {
                rotate();
            }
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[projectmach] probe write failed: {}", t.toString());
        }
    }

    private static void rotate() {
        try {
            writer.flush();
            writer.close();
        } catch (Throwable ignored) {
            
        }
        writer = null;
        rotation++;
        try {
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String next = dot > 0 ? name.substring(0, dot) + "-" + rotation + name.substring(dot) : name + "-" + rotation;
            file = file.resolveSibling(next);
            open();
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[projectmach] probe rotation failed: {}", t.toString());
        }
    }

    private static synchronized void flushQuietly() {
        if (writer == null) {
            return;
        }
        try {
            writer.flush();
        } catch (Throwable ignored) {
            
        }
    }

    private static synchronized void close() {
        if (writer == null) {
            return;
        }
        try {
            writer.flush();
            writer.close();
        } catch (Throwable ignored) {
            
        } finally {
            writer = null;
        }
    }

    private static void installHook() {
        if (hookInstalled) {
            return;
        }
        hookInstalled = true;
        try {
            Runtime.getRuntime().addShutdownHook(new Thread(MachProbe::close, "mach-probe-close"));
        } catch (Throwable ignored) {
            
        }
    }

    

    private static String q(String raw) {
        if (raw == null) {
            return "null";
        }
        StringBuilder b = new StringBuilder(raw.length() + 8);
        b.append('"');
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        b.append('"');
        return b.toString();
    }

    private static String f(double value) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
