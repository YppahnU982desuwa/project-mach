package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.network.ContrailNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Arrays;





















public final class ContrailRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    
    private static final java.util.Random ORB_RANDOM = new java.util.Random();

    private static final ResourceLocation TEXTURE = new ResourceLocation(
            dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/contrail_puff.png");

    
    private static final int MAX_POINTS = 8000;
    
    private static final double SAMPLE_SPACING = 2.0D;
    
    private static final double MIN_SPEED = 1.2D;
    
    private static final double TELEPORT_DIST = 512.0D;
    






    private static final double MAX_INTERPOLATE_DIST = 448.0D;
    





    private static final double MAX_INTERPOLATE_TICKS = 6.0D;
    
    private static final double HEAD_FADE_BLOCKS = 30.0D;
    
    private static final double TAIL_FADE_START = 0.50D;
    
    private static final double MAX_TRAIL_BLOCKS = 15000.0D;

    
    private static final double CORE_BASE = 2.00D;
    private static final double FLUFF_BASE = 2.80D;
    private static final double GROWTH = 0.16D;
    private static final double GROW_POW = 0.62D;
    private static final float CORE_ALPHA = 0.55F;
    private static final float FLUFF_ALPHA = 0.20F;
    
    private static final int PUFFS_NEAR = 4;
    
    private static final double MIN_HALF_PIXEL = 1.15D;
    
    private static final int MAX_PUFFS = 6000;

    
    private static final float FAR_EXTENDED = 100000.0F;
    private static final float NEAR_EXTENDED = 0.05F;

    private static final double[] PX = new double[MAX_POINTS];
    private static final double[] PY = new double[MAX_POINTS];
    private static final double[] PZ = new double[MAX_POINTS];
    
    private static final double[] BIRTH = new double[MAX_POINTS];
    
    private static final double[] CUM = new double[MAX_POINTS];
    
    private static final int[] SEED = new int[MAX_POINTS];

    private static int head;
    private static int count;
    private static int seedCounter = 0x13579BDF;
    private static double cumulative;
    private static long tick;
    private static long lastProbeTick = -100L;
    private static int lastProbePoints;
    private static int lastProbeQuads;
    private static double lastProbeLength;
    private static double lastProbeDrawMs;
    
    private static int lastProbeOccluded;
    
    private static int lastProbeRemotePoints;
    
    private static int lastProbeDhQueries;
    private static int lastProbeDhOccluded;
    
    private static int dhQueryBudget;

    
    private static final int REMOTE_POINTS = 8000;
    private static final int MAX_REMOTE_TRAILS = 8;
    private static final Map<Integer, RemoteTrail> REMOTE_TRAILS = new HashMap<>();
    private static final float[] NET_PENDING = new float[3 * 2048];
    
    private static final double[] NET_PENDING_BIRTH = new double[2048];
    
    private static final float[] NET_AGES = new float[2048];
    private static int netPendingCount;
    




    private static final double REMOTE_RENDER_DELAY_TICKS = 1.5D;
    
    private static final long MODEL_DELAY_MS = 75L;
    
    private static final float REMOTE_POSE_BLEND_IN_SECONDS = 0.28F;
    private static final float REMOTE_POSE_BLEND_OUT_SECONDS = 0.36F;
    
    private static final long REMOTE_ATTITUDE_HOLD_MS = 400L;
    









    private static final double BODY_YAW_MIN_STEP = 0.05D;
    private static final long BODY_YAW_MOVE_HOLD_MS = 250L;
    private static final float BODY_YAW_EASE_PER_TICK = 0.3F;
    private static final float BODY_YAW_MAX_LEAD = 50.0F;
    
    private static long lastDrivenFrameNanos;
    




    private static final long MAP_POSE_DELAY_MS = 160L;
    private static boolean netCapturing;
    private static double netLastX;
    private static double netLastY;
    private static double netLastZ;
    private static boolean netHasLast;
    private static final java.util.Set<Integer> headLoggedIds = new java.util.HashSet<>();
    private static long lastHeadSentMs;
    private static long syncLogLastMs;
    private static final long SYNC_PID = ProcessHandle.current().pid();

    
    private static void syncLog(String message) {
        try {
            String side = Minecraft.getInstance().getSingleplayerServer() != null ? "HOST" : "GUEST";
            String line = "[" + System.currentTimeMillis() + "] pid=" + SYNC_PID + " " + side + " " + message
                    + System.lineSeparator();
            java.nio.file.Files.writeString(java.nio.file.Paths.get("logs", "projectmach-sync.log"), line,
                    java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            
        }
    }

    
    public static void logSync(String message) {
        syncLog(message);
    }

    
    
    
    
    
    private static volatile long lastClientTickMs = System.currentTimeMillis();
    private static volatile long lastHangDumpMs;

    static {
        Thread watchdog = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(2000L);
                } catch (InterruptedException interrupted) {
                    return;
                }
                long now = System.currentTimeMillis();
                if (now - lastClientTickMs < 8000L || now - lastHangDumpMs < 60000L) {
                    continue;
                }
                lastHangDumpMs = now;
                writeHangDump(now - lastClientTickMs);
            }
        }, "projectmach-hang-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void writeHangDump(long stalledMs) {
        try {
            StringBuilder out = new StringBuilder(1 << 16);
            out.append("=== projectmach hang dump ").append(java.time.LocalDateTime.now())
                    .append(" stalled_ms=").append(stalledMs).append(" ===\n");
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                out.append("player=").append(mc.player.getX()).append(',').append(mc.player.getY())
                        .append(',').append(mc.player.getZ())
                        .append(" level=").append(mc.level == null ? "null" : "ok")
                        .append(" screen=").append(mc.screen == null ? "none" : mc.screen.getClass().getName())
                        .append('\n');
            }
            for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
                Thread thread = entry.getKey();
                out.append('\n').append('"').append(thread.getName()).append("\" id=").append(thread.getId())
                        .append(" state=").append(thread.getState()).append('\n');
                for (StackTraceElement frame : entry.getValue()) {
                    out.append("    at ").append(frame).append('\n');
                }
            }
            java.nio.file.Files.writeString(java.nio.file.Paths.get("logs", "projectmach-hang.txt"),
                    out.toString(), java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            
        }
    }
    private static final Map<Integer, Driven> DRIVEN = new HashMap<>();

    
    private static int occlusionHold;
    private static int occlusionTick;

    
    private static double frameRightX;
    private static double frameRightY;
    private static double frameRightZ;
    private static double frameUpX;
    private static double frameUpY;
    private static double frameUpZ;

    
    private static final float[] PUFF_X = new float[MAX_PUFFS];
    private static final float[] PUFF_Y = new float[MAX_PUFFS];
    private static final float[] PUFF_Z = new float[MAX_PUFFS];
    private static final float[] PUFF_HALF = new float[MAX_PUFFS];
    private static final float[] PUFF_ROT = new float[MAX_PUFFS];
    private static final float[] PUFF_ALPHA = new float[MAX_PUFFS];
    
    private static final int MAX_OCCLUDERS = 8;
    private static final double[] OCC_X = new double[MAX_OCCLUDERS];
    private static final double[] OCC_Y = new double[MAX_OCCLUDERS];
    private static final double[] OCC_R = new double[MAX_OCCLUDERS];
    private static final double[] OCC_Z = new double[MAX_OCCLUDERS];
    private static int occluderCount;
    private static int lastProbeCulls;

    private static final long[] PUFF_SORT = new long[MAX_PUFFS];
    private static int puffCount;

    
    private static final float[] RAW = new float[MAX_PUFFS * 6 * 7];
    private static final int RAW_FLOATS_PER_VERTEX = 7;
    private static int rawVertexCount;

    
    private static final Matrix4f CAPTURE_VIEW = new Matrix4f();
    private static final Matrix4f CAPTURE_PROJECTION = new Matrix4f();
    private static final float[] VIEW_FLOATS = new float[16];
    private static final float[] PROJECTION_FLOATS = new float[16];
    private static float brightness = 1.0F;
    
    private static double depthAlpha = 1.0D;
    private static double depthBeta;
    private static int frameWidth;
    private static int frameHeight;
    
    private static boolean frameOccludeTerrain;

    
    private static int program = -1;
    private static int vao = -1;
    private static int vbo = -1;
    private static int uTexture = -1;
    private static int uBrightness = -1;
    private static int uDebug = -1;
    private static int uDepth = -1;
    private static int uScreen = -1;
    private static int uUseDepth = -1;
    private static int uPilotDepth = -1;
    private static int uPilotUse = -1;
    private static int uPilotScreen = -1;
    private static int uProj = -1;
    private static int lastPilotDepthId = -1;
    private static final java.nio.FloatBuffer pilotProjBuffer =
            org.lwjgl.BufferUtils.createFloatBuffer(16);
    private static java.nio.ByteBuffer readPixelBuffer;

    
    
    private static int depthFbo = -1;
    private static int depthTex = -1;
    private static int depthW = -1;
    private static int depthH = -1;
    private static boolean gpuDepthActive;
    
    private static int lastDepthBlitError;
    private static int depthCheckCountdown;
    private static int allOneStreak;
    private static int diagnosticCountdown;
    
    private static boolean depthKnownGood;
    private static long depthSyncLogMs;
    
    private static int depthSourceFbo = -1;
    private static boolean depthSourceIris;
    private static java.nio.FloatBuffer depthPixelBuffer;
    private static int textureId = -1;
    private static boolean rawBroken;
    
    private static int lastDrawnVertices;
    private static int lastGlError;
    private static boolean loggedFirstDraw;

    
    private static boolean irisLookedUp;
    private static Method irisShaderPackInUse;
    private static Object irisApiInstance;

    private static final String VERTEX_SOURCE = """
            #version 150

            
            
            in vec4  aClip;
            in vec2  aUv;
            in float aAlpha;

            out vec2  vUv;
            out float vAlpha;

            void main() {
                vUv = aUv;
                vAlpha = aAlpha;
                gl_Position = aClip;
            }
            """;

    private static final String FRAGMENT_SOURCE = """
            #version 150

            uniform sampler2D uTex;
            uniform sampler2D uDepth;
            uniform vec2  uScreen;
            uniform float uBrightness;
            uniform int uDebug;
            uniform int uUseDepth;
            uniform sampler2D uPilotDepth;
            uniform int uPilotUse;
            uniform vec2 uPilotScreen;
            uniform mat4 uProj;


            in vec2  vUv;
            in float vAlpha;

            out vec4 fragColor;

            void main() {
                if (uDebug == 1) {
                    fragColor = vec4(1.0, 0.0, 1.0, 1.0);
                    return;
                }
                if (uUseDepth == 1) {
                    
                    
                    
                    
                    float scene = texture(uDepth, gl_FragCoord.xy / uScreen).r;
                    if (scene > 0.9 && gl_FragCoord.z > scene + 0.00001) {
                        discard;
                    }
                }
                if (uPilotUse == 1) {
                    
                    
                    
                    
                    float pilot = texture(uPilotDepth, gl_FragCoord.xy / uPilotScreen).r;
                    if (pilot > 0.9 && pilot < 0.99999) {
                        float zPilot = pilot * 2.0 - 1.0;
                        float dPilot = uProj[3][2] / (zPilot + uProj[2][2]);
                        float dFrag = 1.0 / max(0.00001, gl_FragCoord.w);
                        if (dFrag > dPilot + 0.05) {
                            discard;
                        }
                    }
                }
                vec4 cloud = texture(uTex, vUv);
                fragColor = vec4(cloud.rgb * uBrightness, cloud.a * vAlpha);
            }
            """;

    public ContrailRenderer() {
    }

    
    public static void reset() {
        head = 0;
        count = 0;
        cumulative = 0.0D;
        lastProbePoints = 0;
        lastProbeQuads = 0;
        lastProbeLength = 0.0D;
        lastProbeDrawMs = 0.0D;
        lastProbeOccluded = 0;
        lastProbeRemotePoints = 0;
        lastProbeDhQueries = 0;
        lastProbeDhOccluded = 0;
        rawVertexCount = 0;
        REMOTE_TRAILS.clear();
        DRIVEN.clear();
        RemoteHeadSync.clear();
        dev.local.elytraflightfx.client.ChargeOrbRenderer.resetRemoteAll();
        RemoteFlightLoop.stopAll();
        headLoggedIds.clear();
        netPendingCount = 0;
        netHasLast = false;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ++tick;
        lastClientTickMs = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reset();
            return;
        }
        sendHeadIfDue(mc);
        
        
        
        if (tick % 2L == 0L) {
            flushNetwork();
        }
        if (tick % 200L == 0L && mc.getConnection() != null && mc.level != null) {
            syncLog("state online=" + mc.getConnection().getOnlinePlayers().size()
                    + " levelPlayers=" + mc.level.players().size()
                    + " unit=" + (ElytraPhysics.wearingUnit(mc.player) ? 1 : 0)
                    + " fall=" + (mc.player.isFallFlying() ? 1 : 0)
                    + " y=" + String.format("%.0f", mc.player.getY())
                    + " driven=" + DRIVEN.size());
        }
        tickRemoteChargeOrbs();
        tickRemotePoseStates();
        tickRemoteFlightSounds();
        pruneDriven();
    }

    
    
    
    private static final String[] FLIGHT_BANDS_AIR = {"near", "low", "mid"};
    private static final double[] FLIGHT_BAND_METERS_AIR = {300.0D, 900.0D, 2000.0D};
    private static final String[] FLIGHT_BANDS_SUPER = {"near", "low", "mid", "far", "vfar"};
    private static final double[] FLIGHT_BAND_METERS_SUPER = {300.0D, 900.0D, 2500.0D, 5500.0D, 10000.0D};
    private static final String[] FLIGHT_BANDS_OD = {"near", "low", "mid", "far", "vfar", "vfar2"};
    private static final double[] FLIGHT_BAND_METERS_OD = {300.0D, 900.0D, 2500.0D, 5500.0D, 10000.0D,
            20000.0D};
    
    private static final double[] FLIGHT_CLASS_MACH = {0.30D, 1.20D, 2.20D};
    
    
    private static final double[] FLIGHT_CLASS_GAIN = {1.00D, 1.00D, 1.00D};
    
    
    
    
    private static final double FLIGHT_GAIN_CRUISE = 0.40D;
    private static final double FLIGHT_GAIN_PUSH = 0.60D;
    private static final double FLIGHT_GAIN_MAX = 1.00D;
    private static final double FLIGHT_GAIN_OD = 1.00D;
    
    public static final double THIRD_PERSON_MASTER_VOLUME = 0.5D;
    
    private static final long REMOTE_ACTIVE_MS = 500L;
    





    private static final double OD_WIND_START_SECONDS =
            (Stage3Sequence.COUNTDOWN_TICKS + Stage3Sequence.BOOM_TICKS) / 20.0D;
    
    
    private static final double FLIGHT_AIR_RANGE = 150.0D;
    private static final double FLIGHT_SUPER_RANGE = 10000.0D;
    private static final double FLIGHT_OD_RANGE = 20000.0D;
    private static final double FLIGHT_MAX_RANGE = 50000.0D;

    




    private static void tickRemoteFlightSounds() {
        if (DRIVEN.isEmpty()) {
            RemoteFlightLoop.stopAll();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        
        
        
        double globalVolume = cfgVolume(FxConfig.REMOTE_FLIGHT_VOLUME)
                * cfgVolume(FxConfig.REMOTE_MASTER_VOLUME) * THIRD_PERSON_MASTER_VOLUME;
        double airVolume = cfgVolume(FxConfig.REMOTE_AIR_VOLUME);
        double superVolume = cfgVolume(FxConfig.REMOTE_SUPER_VOLUME);
        double odVolume = cfgVolume(FxConfig.REMOTE_OD_VOLUME);
        long nowMs = System.currentTimeMillis();
        java.util.Set<Integer> live = new java.util.HashSet<>();
        StringBuilder probe = new StringBuilder();
        for (Driven driven : DRIVEN.values()) {
            live.add(driven.id);
            double[] pose = driven.renderPose(nowMs);
            double distance = -1.0D;
            double mach = 0.0D;
            boolean overdrive = false;
            java.util.Map<String, Float> targets = new java.util.HashMap<>();
            double doppler = 1.0F;
            boolean fallFlying = (driven.flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0;
            boolean hovering = (driven.flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0;
            
            
            
            
            if (RemoteHeadSync.isFresh(driven.id) && mc.player != null
                    && nowMs - driven.lastMs <= REMOTE_ACTIVE_MS && fallFlying) {
                double dx = pose[0] - mc.player.getX();
                double dy = pose[1] - mc.player.getY();
                double dz = pose[2] - mc.player.getZ();
                distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double speed = Math.sqrt(driven.fxVelX * driven.fxVelX + driven.fxVelY * driven.fxVelY
                        + driven.fxVelZ * driven.fxVelZ);
                mach = speed / 343.0D;
                overdrive = (driven.fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0;
                double closing = distance > 1.0E-3D
                        ? -(driven.fxVelX * dx + driven.fxVelY * dy + driven.fxVelZ * dz) / distance : 0.0D;
                
                
                doppler = Math.max(0.92D, Math.min(1.08D, 1.0D + closing / 343.0D * 0.12D));
                if (distance <= FLIGHT_MAX_RANGE) {
                    
                    
                    
                    
                    
                    
                    
                    int stage = Math.max(0, driven.fxStage);
                    
                    
                    
                    
                    boolean odClass = stage >= 3 && driven.fxOdElapsed >= OD_WIND_START_SECONDS;
                    
                    
                    
                    double stageGain = odClass ? FLIGHT_GAIN_OD
                            : stage >= 2 ? FLIGHT_GAIN_MAX
                            : stage == 1 ? FLIGHT_GAIN_PUSH : FLIGHT_GAIN_CRUISE;
                    String cls = odClass ? "od" : stage >= 1 ? "super" : "air";
                    double classRange;
                    String[] bands;
                    double[] centres;
                    double classUserVolume;
                    switch (cls) {
                        case "air" -> {
                            classRange = FLIGHT_AIR_RANGE;
                            bands = FLIGHT_BANDS_AIR;
                            centres = FLIGHT_BAND_METERS_AIR;
                            classUserVolume = airVolume;
                        }
                        case "super" -> {
                            classRange = FLIGHT_SUPER_RANGE;
                            bands = FLIGHT_BANDS_SUPER;
                            centres = FLIGHT_BAND_METERS_SUPER;
                            classUserVolume = superVolume;
                        }
                        default -> {
                            classRange = FLIGHT_OD_RANGE;
                            bands = FLIGHT_BANDS_OD;
                            centres = FLIGHT_BAND_METERS_OD;
                            classUserVolume = odVolume;
                        }
                    }
                    if (distance <= classRange * 1.25D) {
                        
                        
                        double reference = "air".equals(cls) ? 20.0D : 800.0D;
                        double falloff = physicalFalloff(distance, reference, classRange, odClass ? 0.65D : 1.0D);
                        if (odClass) {
                            
                            
                            
                            falloff *= 4.0D;
                        }
                        double level = globalVolume * classUserVolume * stageGain * falloff;
                        double[] bandWeights = weights(centres, distance);
                        for (int b = 0; b < bands.length; b++) {
                            if (bandWeights[b] <= 0.02D) {
                                continue;
                            }
                            double gain = level * bandWeights[b];
                            targets.put(cls + ":" + bands[b], (float) gain);
                        }
                    }
                    targets = keepLoudest(targets, 2);
                }
            }
            if (targets.size() > 0) {
                RemoteFlightLoop.apply(driven.id, targets, pose[0], pose[1], pose[2], (float) doppler);
            } else {
                
                
                RemoteFlightLoop.apply(driven.id, targets, pose[0], pose[1], pose[2], (float) doppler);
            }
            if (probe.length() < 220) {
                probe.append(" id=").append(driven.id)
                        .append(" d=").append(String.format(java.util.Locale.ROOT, "%.0f", distance))
                        .append(" m=").append(String.format(java.util.Locale.ROOT, "%.2f", mach))
                        .append(overdrive ? " od" : "")
                        .append(fallFlying ? " fly" : hovering ? " hov" : " gnd")
                        .append(" t=").append(targets.keySet());
            }
        }
        RemoteFlightLoop.prune(live);
        if (FxConfig.SPEC.isLoaded() && FxConfig.SOUND_PROBE.get() && tick % 20L == 0L) {
            syncLog("sound_probe driven=" + DRIVEN.size() + " " + RemoteFlightLoop.debugSummary() + probe);
        }
    }

    







    private static void tickRemotePoseStates() {
        long now = System.currentTimeMillis();
        for (Driven driven : DRIVEN.values()) {
            if (RemoteHeadSync.isFresh(driven.id) && now - driven.lastMs <= REMOTE_ACTIVE_MS
                    && !driven.entity.isRemoved()) {
                applyRemotePoseState(driven);
            }
        }
    }

    private static void applyRemotePoseState(Driven driven) {
        boolean fallFlying = (driven.flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0;
        boolean hovering = !fallFlying && (driven.flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0;
        driven.entity.setOnGround(!fallFlying && !hovering);
        EntitySharedFlags.setFallFlying(driven.entity, fallFlying);
    }

    
    public static boolean isRemoteHovering(net.minecraft.world.entity.Entity entity) {
        if (entity == null || DRIVEN.isEmpty()) {
            return false;
        }
        Driven driven = DRIVEN.get(entity.getId());
        return driven != null && driven.entity == entity
                && (driven.flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0
                && System.currentTimeMillis() - driven.lastMs <= REMOTE_ACTIVE_MS;
    }

    




    public static boolean isRemoteUnitWorn(net.minecraft.world.entity.Entity entity) {
        if (entity == null || DRIVEN.isEmpty()) {
            return false;
        }
        Driven driven = DRIVEN.get(entity.getId());
        return driven != null && driven.entity == entity
                && (driven.fxFlags & ContrailNetwork.FX_UNIT) != 0
                && System.currentTimeMillis() - driven.lastMs <= REMOTE_ACTIVE_MS;
    }

    











    public static float remoteLimbSwing(net.minecraft.world.entity.Entity entity) {
        if (entity == null || DRIVEN.isEmpty()) {
            return -1.0F;
        }
        Driven driven = DRIVEN.get(entity.getId());
        if (driven == null || driven.entity != entity
                || System.currentTimeMillis() - driven.lastMs > REMOTE_ACTIVE_MS) {
            return -1.0F;
        }
        boolean fallFlying = (driven.flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0;
        if (fallFlying) {
            return 0.0F;
        }
        boolean hovering = (driven.flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0;
        double horizontal = Math.sqrt((double) driven.fxVelX * driven.fxVelX
                + (double) driven.fxVelZ * driven.fxVelZ) / 20.0D;
        float swing = (float) Math.min(1.0D, horizontal * 4.0D);
        
        return hovering ? swing * 0.65F : swing;
    }

    private static double cfgVolume(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value) {
        return FxConfig.SPEC.isLoaded() ? Math.max(0.0D, Math.min(4.0D, value.get())) : 1.0D;
    }

    private static java.util.Map<String, Float> keepLoudest(java.util.Map<String, Float> targets, int keep) {
        if (targets.size() <= keep) {
            return targets;
        }
        java.util.List<java.util.Map.Entry<String, Float>> list = new java.util.ArrayList<>(targets.entrySet());
        list.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
        java.util.Map<String, Float> out = new java.util.HashMap<>();
        for (int i = 0; i < keep; i++) {
            out.put(list.get(i).getKey(), list.get(i).getValue());
        }
        return out;
    }

    
    private static double[] weights(double[] centres, double value) {
        double[] out = new double[centres.length];
        if (value <= centres[0]) {
            out[0] = 1.0D;
            return out;
        }
        for (int i = 0; i < centres.length - 1; i++) {
            if (value <= centres[i + 1]) {
                double t = (value - centres[i]) / (centres[i + 1] - centres[i]);
                out[i] = 1.0D - t;
                out[i + 1] = t;
                return out;
            }
        }
        out[centres.length - 1] = 1.0D;
        return out;
    }

    





    private static void tickRemotePassSounds() {
        if (DRIVEN.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        final double machOne = 343.0D;
        
        final double sonicMaxDistance = 10000.0D;
        long nowMs = System.currentTimeMillis();
        for (Driven driven : DRIVEN.values()) {
            if (!RemoteHeadSync.isFresh(driven.id)) {
                driven.passSeen = false;
                driven.passLastClosing = 0.0D;
                continue;
            }
            double[] pose = driven.renderPose(nowMs);
            double dx = pose[0] - mc.player.getX();
            double dy = pose[1] - mc.player.getY();
            double dz = pose[2] - mc.player.getZ();
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double speed = Math.sqrt(driven.fxVelX * driven.fxVelX + driven.fxVelY * driven.fxVelY
                    + driven.fxVelZ * driven.fxVelZ);
            boolean supersonic = speed >= machOne && speed <= 2500.0D;
            boolean overdrive = (driven.fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0;
            if (overdrive || !supersonic || distance > sonicMaxDistance || distance < 1.0E-3D) {
                driven.passSeen = false;
                driven.passLastClosing = 0.0D;
                continue;
            }
            
            double closing = -(driven.fxVelX * dx + driven.fxVelY * dy + driven.fxVelZ * dz) / distance;
            
            
            
            long nowBoom = System.currentTimeMillis();
            boolean boomAllowed = nowBoom - driven.lastBoomMs > 10000L;
            if (!driven.passSeen) {
                boolean firstSeen = RemotePassSound.isImmediate(distance, closing);
                boolean atPass = driven.passLastClosing > 0.0D && closing <= 0.0D;
                if (firstSeen || atPass) {
                    if (boomAllowed) {
                        RemotePassSound.playPass(pose[0], pose[1], pose[2], distance);
                        driven.lastBoomMs = nowBoom;
                    }
                    driven.passSeen = true;
                }
            }
            driven.passLastClosing = closing;
        }
    }

    




    private static void tickRemoteChargeOrbs() {
        if (DRIVEN.isEmpty()) {
            return;
        }
        for (Driven driven : DRIVEN.values()) {
            float progress = driven.fxCountdownProgress;
            if (progress < 0.0F || progress >= 1.0F || !RemoteHeadSync.isFresh(driven.id)) {
                driven.chargeOrbCooldown = 0;
                ChargeOrbRenderer.resetRemote(driven.id);
                continue;
            }
            if (driven.chargeOrbCooldown > 0) {
                driven.chargeOrbCooldown--;
            }
            if (driven.chargeOrbCooldown <= 0) {
                float remaining = 1.0F - progress;
                int gap = Math.max(1, Math.round(14.0F * remaining * remaining * remaining + 1.0F));
                float duration = 0.10F + 0.42F * remaining;
                float baseRadius = FxConfig.SPEC.isLoaded()
                        ? FxConfig.CHARGE_ORB_RADIUS.get().floatValue() : 9.0F;
                float variance = FxConfig.SPEC.isLoaded()
                        ? FxConfig.CHARGE_ORB_VARIANCE.get().floatValue() : 4.5F;
                float radius = baseRadius + ORB_RANDOM.nextFloat() * variance;
                ChargeOrbRenderer.spawnRemote(driven.id, duration, radius, 0.55F + 0.35F * progress);
                driven.chargeOrbCooldown = gap;
            }
        }
    }

    
    private static void sendHeadIfDue(Minecraft mc) {
        
        
        
        if (mc.getConnection() == null || mc.level == null || mc.player == null
                || mc.getConnection().getOnlinePlayers().size() <= 1) {
            return;
        }
        LocalPlayer player = mc.player;
        if (!ElytraPhysics.wearingUnit(player) && !player.isFallFlying()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastHeadSentMs < 10L) {
            return;
        }
        if (lastHeadSentMs > 0L && now - lastHeadSentMs > 1500L) {
            syncLog("tx RESUME gapMs=" + (now - lastHeadSentMs)
                    + " y=" + String.format("%.0f", player.getY()));
        }
        lastHeadSentMs = now;
        
        
        
        
        int flags = 0;
        Quaternionf attitude = new Quaternionf();
        if (RealisticFlight.isRealisticFlying(player)) {
            attitude = RealisticFlight.getRenderAttitude();
            flags |= ContrailNetwork.HEAD_FLAG_REALISTIC;
        }
        if (player.isFallFlying()) {
            flags |= ContrailNetwork.HEAD_FLAG_FALL_FLYING;
        }
        if (ElytraPhysics.isHovering(player)) {
            flags |= ContrailNetwork.HEAD_FLAG_HOVER;
        }
        
        
        
        int fxFlags = 0;
        if (ElytraPhysics.wearingUnit(player)) {
            fxFlags |= ContrailNetwork.FX_UNIT;
        }
        int stage = Math.max(0, Math.min(15, DabrBoost.getStage()));
        if (stage >= DabrBoost.STAGE1) {
            fxFlags |= ContrailNetwork.FX_BURNER;
        }
        if (Stage3Sequence.isBurning()) {
            fxFlags |= ContrailNetwork.FX_OVERDRIVE;
        }
        if (stage == DabrBoost.STAGE3 && Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN) {
            fxFlags |= ContrailNetwork.FX_COUNTDOWN;
        }
        if (AfterburnerFx.jetpackVisualsEnabled()) {
            fxFlags |= ContrailNetwork.FX_JETPACK;
        }
        float throttle = (float) Throttle.value();
        float plume = AfterburnerFx.plumeStrength();
        float reveal = AfterburnerFx.revealStrength();
        
        
        float countdownProgress = Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN
                ? 1.0F - Stage3Sequence.countdownTicksLeft() / (float) Stage3Sequence.totalCountdownTicks()
                : -1.0F;
        float odElapsed = stage >= DabrBoost.STAGE3
                ? (DabrBoost.stage3WindowTicks() - DabrBoost.stage3TicksLeftNow()) / 20.0F
                : -1.0F;
        float odScale = OdMeteorFx.currentScale();
        float odCamDist = OdMeteorFx.currentCamDistance();
        ContrailNetwork.sendHead(player.getUUID(), player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot(),
                attitude.x, attitude.y, attitude.z, attitude.w, flags,
                fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist);
        if (System.currentTimeMillis() - syncLogLastMs > 1000L) {
            syncLogLastMs = System.currentTimeMillis();
            syncLog("tx players=" + mc.level.players().size()
                    + " y=" + String.format("%.0f", player.getY())
                    + " x=" + String.format("%.0f", player.getX())
                    + " z=" + String.format("%.0f", player.getZ())
                    + " fall=" + (player.isFallFlying() ? 1 : 0)
                    + " realistic=" + ((flags & ContrailNetwork.HEAD_FLAG_REALISTIC) != 0 ? 1 : 0)
                    + " hover=" + ((flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0 ? 1 : 0)
                    + " quat=" + String.format(java.util.Locale.ROOT, "%.2f,%.2f,%.2f,%.2f",
                            attitude.x, attitude.y, attitude.z, attitude.w));
            MachProbe.event("head_tx", "flags=" + flags + " quat=" + String.format(java.util.Locale.ROOT,
                    "%.2f,%.2f,%.2f,%.2f", attitude.x, attitude.y, attitude.z, attitude.w));
        }
    }

    @SubscribeEvent
    public void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    
    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        if (!EffectOffsets.visible("contrail") && !EffectEditMode.isEditing("contrail")) {
            if (count > 0 || !REMOTE_TRAILS.isEmpty() || !DRIVEN.isEmpty()) {
                reset();
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !FxConfig.SPEC.isLoaded()) {
            reset();
            return;
        }
        if (!FxConfig.ENABLE_CONTRAIL.get()) {
            if (count > 0) {
                reset();
            }
            return;
        }


        float partialTicks = event.getPartialTick();
        double nowTicks = (double) mc.level.getGameTime() + (double) partialTicks;
        
        
        boolean emitting = shouldEmit(player) && !RawMeteorRenderer.odMeteorActive();
        if (emitting) {
            netCapturing = true;
            appendSamples(player, partialTicks, nowTicks);
            netCapturing = false;
            if (netPendingCount >= 600) {
                flushNetwork();
            }
        }
        prune(nowTicks);

        if (count < 1 && REMOTE_TRAILS.isEmpty() && DRIVEN.isEmpty()) {
            rawVertexCount = 0;
            probeIfDue(mc, emitting);
            return;
        }
        buildFrame(mc, event, player, partialTicks, nowTicks, emitting);
        renderDrivenModels(mc, event);
        probeIfDue(mc, emitting);
    }

    
    @SubscribeEvent
    public void onRenderLevelStageLate(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        int vertices = rawVertexCount;
        rawVertexCount = 0;
        if (vertices <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        long start = System.nanoTime();
        drawRaw(mc, vertices);
        lastProbeDrawMs += (System.nanoTime() - start) / 1.0E6D;
        probeIfDue(mc, false);
    }

    
    private static boolean shouldEmit(LocalPlayer player) {
        if (!ElytraPhysics.wearingUnit(player) || !player.isFallFlying()) {
            return false;
        }
        if (player.getDeltaMovement().length() < MIN_SPEED) {
            return false;
        }
        
        
        
        double altitude = radarAltitude(player);
        return altitude >= FxConfig.CONTRAIL_MIN_ALTITUDE.get() && altitude <= FxConfig.CONTRAIL_MAX_ALTITUDE.get();
    }

    
    private static double radarAltitude(LocalPlayer player) {
        return ChunkSkip.radarAltitude(player);
    }

    private static Vec3 samplePoint(LocalPlayer player, float partialTicks) {
        
        
        Vec3 up = EffectAnchor.up(player);
        return player.getPosition(partialTicks).add(up.scale(0.45D))
                .add(EffectOffsets.worldOffset(player, "contrail"));
    }

    




    private static void appendSamples(LocalPlayer player, float partialTicks, double nowTicks) {
        Vec3 headPos = samplePoint(player, partialTicks);
        if (count == 0) {
            appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            return;
        }
        int newest = (head - 1 + MAX_POINTS) % MAX_POINTS;
        double dx = headPos.x - PX[newest];
        double dy = headPos.y - PY[newest];
        double dz = headPos.z - PZ[newest];
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (nowTicks - BIRTH[newest] > MAX_INTERPOLATE_TICKS) {
            
            
            
            
            
            
            appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            return;
        }
        if (dist > TELEPORT_DIST) {
            
            
            reset();
            appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            return;
        }
        if (dist < SAMPLE_SPACING) {
            return;
        }
        if (dist > MAX_INTERPOLATE_DIST) {
            
            
            
            appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            return;
        }
        int steps = (int) (dist / SAMPLE_SPACING);
        if (steps <= 0) {
            return;
        }
        double lastBirth = BIRTH[newest];
        for (int i = 1; i <= steps; ++i) {
            double f = ((double) i * SAMPLE_SPACING) / dist;
            double x = PX[newest] + dx * f;
            double y = PY[newest] + dy * f;
            double z = PZ[newest] + dz * f;
            appendPoint(x, y, z, lastBirth + (nowTicks - lastBirth) * f);
        }
    }

    
    private static int previewTickCount;

    
    public static void previewTick(LocalPlayer player, double nowTicks) {
        if (player == null) {
            return;
        }
        Vec3 axis = EffectAnchor.axis(player, player.getDeltaMovement());
        if (axis.lengthSqr() < 1.0E-6D) {
            return;
        }
        axis = axis.normalize();
        double scale = Math.max(0.25D, EffectOffsets.scale("contrail"));
        int points = (int) Math.max(8.0D, 26.0D * scale);
        if (previewTickCount > points) {
            previewTickCount = 0;
            reset();
        }
        Vec3 base = player.getPosition(1.0F).add(EffectAnchor.up(player).scale(0.45D))
                .add(EffectOffsets.worldOffset(player, "contrail"));
        Vec3 point = base.subtract(axis.scale(previewTickCount * 1.5D * scale));
        appendPoint(point.x, point.y, point.z, nowTicks);
        previewTickCount++;
    }

    private static void appendPoint(double x, double y, double z, double birth) {
        int newest = (head - 1 + MAX_POINTS) % MAX_POINTS;
        double step = 0.0D;
        if (count > 0) {
            double dx = x - PX[newest];
            double dy = y - PY[newest];
            double dz = z - PZ[newest];
            step = Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        if (count == MAX_POINTS) {
            
            count = MAX_POINTS - 1;
        }
        cumulative += step;
        if (netCapturing && netPendingCount < NET_PENDING.length / 3) {
            
            boolean fresh = !netHasLast
                    || (x - netLastX) * (x - netLastX) + (y - netLastY) * (y - netLastY)
                    + (z - netLastZ) * (z - netLastZ) > 0.25D;
            if (fresh) {
                int base = netPendingCount * 3;
                NET_PENDING[base] = (float) x;
                NET_PENDING[base + 1] = (float) y;
                NET_PENDING[base + 2] = (float) z;
                NET_PENDING_BIRTH[netPendingCount] = birth;
                ++netPendingCount;
                netLastX = x;
                netLastY = y;
                netLastZ = z;
                netHasLast = true;
            }
        }
        PX[head] = x;
        PY[head] = y;
        PZ[head] = z;
        BIRTH[head] = birth;
        CUM[head] = cumulative;
        seedCounter += 0x9E3779B9;
        SEED[head] = seedCounter;
        head = (head + 1) % MAX_POINTS;
        ++count;
    }

    private static double lifetimeSeconds() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.CONTRAIL_LIFETIME_SECONDS.get() : 180.0D;
    }

    private static void prune(double nowTicks) {
        double lifetimeTicks = Math.max(20.0D, lifetimeSeconds() * 20.0D);
        while (count > 0) {
            int oldest = (head - count + MAX_POINTS) % MAX_POINTS;
            int newest = (head - 1 + MAX_POINTS) % MAX_POINTS;
            boolean tooOld = nowTicks - BIRTH[oldest] > lifetimeTicks;
            boolean tooLong = CUM[newest] - CUM[oldest] > MAX_TRAIL_BLOCKS;
            if (!tooOld && !tooLong) {
                break;
            }
            --count;
        }
    }

    private static int oldestIndex() {
        return (head - count + MAX_POINTS) % MAX_POINTS;
    }

    



    private static void buildFrame(Minecraft mc, RenderLevelStageEvent event, LocalPlayer player, float partialTicks,
                                   double nowTicks, boolean emitting) {
        long start = System.nanoTime();
        double lifetime = Math.max(1.0D, lifetimeSeconds());
        double widthScale = FxConfig.CONTRAIL_WIDTH_SCALE.get() * EffectOffsets.scale("contrail");
        double startGap = Math.max(0.0D, FxConfig.CONTRAIL_START_GAP.get());

        int oldest = 0;
        int newest = 0;
        double headCum = 0.0D;
        if (count > 0) {
            oldest = oldestIndex();
            newest = (head - 1 + MAX_POINTS) % MAX_POINTS;
            headCum = CUM[newest];
            if (emitting) {
                Vec3 hp = samplePoint(player, partialTicks);
                double dx = hp.x - PX[newest];
                double dy = hp.y - PY[newest];
                double dz = hp.z - PZ[newest];
                headCum += Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            lastProbeLength = headCum - CUM[oldest];
            lastProbePoints = count;
        } else {
            lastProbeLength = 0.0D;
            lastProbePoints = 0;
        }

        Vec3 camera = event.getCamera().getPosition();
        double camX = camera.x;
        double camY = camera.y;
        double camZ = camera.z;
        Vector3f look = event.getCamera().getLookVector();
        Quaternionf camRot = new Quaternionf(event.getCamera().rotation());
        Vector3f right = camRot.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f up = camRot.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        frameRightX = right.x;
        frameRightY = right.y;
        frameRightZ = right.z;
        frameUpX = up.x;
        frameUpY = up.y;
        frameUpZ = up.z;

        
        
        
        CAPTURE_VIEW.set(event.getPoseStack().last().pose());
        Matrix4f levelProjection = RenderSystem.getProjectionMatrix();
        CAPTURE_PROJECTION.set(levelProjection);
        
        
        
        updateDepthRemap(mc);
        CAPTURE_VIEW.get(VIEW_FLOATS);
        CAPTURE_PROJECTION.get(PROJECTION_FLOATS);
        brightness = 0.30F + 0.70F * Math.max(0.0F, Math.min(1.0F,
                mc.level.getSkyDarken(partialTicks)));

        double tanHalfFov = 1.0D / Math.max(0.05D, (double) levelProjection.m11());
        double pxPerBlockScale = (double) mc.getWindow().getHeight() * 0.5D / tanHalfFov;

        frameWidth = mc.getWindow().getWidth();
        frameHeight = mc.getWindow().getHeight();
        
        
        frameOccludeTerrain = !gpuDepthActive && isGroundViewer(mc, camX, camY, camZ);

        
        collectModelOccluders(mc, camX, camY, camZ, pxPerBlockScale);
        lastProbeCulls = 0;
        puffCount = 0;
        lastProbeOccluded = 0;
        lastProbeDhQueries = 0;
        lastProbeDhOccluded = 0;
        dhQueryBudget = 1200;
        occlusionHold = 0;
        occlusionTick = 0;
        if (count > 1) {
            emitTrailPuffs(mc, mc.level, camX, camY, camZ, nowTicks, lifetime, startGap, widthScale,
                    PX, PY, PZ, BIRTH, CUM, SEED, MAX_POINTS, oldest, count, headCum);
        }
        
        
        pruneRemoteTrails(nowTicks);
        double remoteNow = nowTicks - REMOTE_RENDER_DELAY_TICKS;
        int remotePoints = 0;
        for (RemoteTrail remote : REMOTE_TRAILS.values()) {
            if (remote.count < 2 || puffCount >= MAX_PUFFS) {
                continue;
            }
            remotePoints += remote.count;
            double remoteHeadCum = remote.headCumAt(remoteNow);
            if (remoteHeadCum < 0.0D) {
                continue;
            }
            int remoteOldest = (remote.head - remote.count + REMOTE_POINTS) % REMOTE_POINTS;
            
            double remoteLife = Math.max(lifetime, remote.lifetimeSeconds);
            emitTrailPuffs(mc, mc.level, camX, camY, camZ, remoteNow, remoteLife, startGap, widthScale,
                    remote.px, remote.py, remote.pz, remote.birth, remote.cum, remote.seed, REMOTE_POINTS,
                    remoteOldest, remote.count, remoteHeadCum);
        }
        lastProbeRemotePoints = remotePoints;

        
        for (int i = 0; i < puffCount; ++i) {
            double dx = PUFF_X[i] - camX;
            double dy = PUFF_Y[i] - camY;
            double dz = PUFF_Z[i] - camZ;
            float dist2 = (float) Math.min(Float.MAX_VALUE, dx * dx + dy * dy + dz * dz);
            PUFF_SORT[i] = ((long) Float.floatToIntBits(dist2) << 32) | (i & 0xFFFFFFFFL);
        }
        Arrays.sort(PUFF_SORT, 0, puffCount);

        int write = 0;
        int quads = 0;
        for (int s = puffCount - 1; s >= 0 && write + 6 * RAW_FLOATS_PER_VERTEX <= RAW.length; --s) {
            int i = (int) (PUFF_SORT[s] & 0xFFFFFFFFL);
            double relX = PUFF_X[i] - camX;
            double relY = PUFF_Y[i] - camY;
            double relZ = PUFF_Z[i] - camZ;
            double zView = relX * look.x + relY * look.y + relZ * look.z;
            if (zView < 0.75D) {
                continue;
            }
            
            
            mul4(VIEW_FLOATS, relX, relY, relZ, 1.0D, SCRATCH_A);
            mul4(PROJECTION_FLOATS, SCRATCH_A[0], SCRATCH_A[1], SCRATCH_A[2], SCRATCH_A[3], SCRATCH_B);
            if (SCRATCH_B[3] <= 0.1D) {
                continue;
            }
            double ndcX = SCRATCH_B[0] / SCRATCH_B[3];
            double ndcY = SCRATCH_B[1] / SCRATCH_B[3];
            double screenX = (ndcX * 0.5D + 0.5D) * frameWidth;
            double screenY = (0.5D - ndcY * 0.5D) * frameHeight;
            if (ndcX < -1.35D || ndcX > 1.35D || ndcY < -1.35D || ndcY > 1.35D) {
                continue;
            }
            double half = PUFF_HALF[i];
            double minHalf = MIN_HALF_PIXEL * zView / pxPerBlockScale;
            if (half < minHalf) {
                half = minHalf;
            }
            boolean behindModel = false;
            double puffDist = Math.sqrt(relX * relX + relY * relY + relZ * relZ);
            for (int o = 0; o < occluderCount; ++o) {
                if (puffDist <= OCC_Z[o] + 0.5D) {
                    continue; 
                }
                double halfW = Math.min(600.0D, OCC_R[o] * 0.6D);
                double halfH = OCC_R[o];
                
                
                
                double puffPx = half * pxPerBlockScale / Math.max(1.0D, puffDist);
                if (Math.abs(screenX - OCC_X[o]) + puffPx < halfW
                        && Math.abs(screenY - OCC_Y[o]) + puffPx < halfH) {
                    behindModel = true;
                    break;
                }
            }
            if (behindModel) {
                ++lastProbeCulls;
                continue;
            }
            int a = (int) (Math.min(1.0D, PUFF_ALPHA[i]) * 255.0D);
            if (a <= 1) {
                continue;
            }
            double cos = Math.cos(PUFF_ROT[i]);
            double sin = Math.sin(PUFF_ROT[i]);
            double ax = frameRightX * cos + frameUpX * sin;
            double ay = frameRightY * cos + frameUpY * sin;
            double az = frameRightZ * cos + frameUpZ * sin;
            double bx = -frameRightX * sin + frameUpX * cos;
            double by = -frameRightY * sin + frameUpY * cos;
            double bz = -frameRightZ * sin + frameUpZ * cos;
            double axs = ax * half;
            double ays = ay * half;
            double azs = az * half;
            double bxs = bx * half;
            double bys = by * half;
            double bzs = bz * half;
            
            double c0x = relX - axs - bxs;
            double c0y = relY - ays - bys;
            double c0z = relZ - azs - bzs;
            double c1x = relX + axs - bxs;
            double c1y = relY + ays - bys;
            double c1z = relZ + azs - bzs;
            double c2x = relX + axs + bxs;
            double c2y = relY + ays + bys;
            double c2z = relZ + azs + bzs;
            double c3x = relX - axs + bxs;
            double c3y = relY - ays + bys;
            double c3z = relZ - azs + bzs;
            float af = (float) (a / 255.0F);
            write = pushRawVertex(write, c0x, c0y, c0z, 0.0F, 1.0F, af);
            write = pushRawVertex(write, c1x, c1y, c1z, 1.0F, 1.0F, af);
            write = pushRawVertex(write, c2x, c2y, c2z, 1.0F, 0.0F, af);
            write = pushRawVertex(write, c0x, c0y, c0z, 0.0F, 1.0F, af);
            write = pushRawVertex(write, c2x, c2y, c2z, 1.0F, 0.0F, af);
            write = pushRawVertex(write, c3x, c3y, c3z, 0.0F, 0.0F, af);
            ++quads;
        }
        rawVertexCount = write / RAW_FLOATS_PER_VERTEX;
        lastProbeQuads = quads;
        lastProbeDrawMs = (System.nanoTime() - start) / 1.0E6D;
    }


    



    private static void emitTrailPuffs(Minecraft mc, Level level,
                                       double camX, double camY, double camZ, double nowTicks,
                                       double lifetime, double startGap, double widthScale,
                                       double[] sx, double[] sy, double[] sz,
                                       double[] sBirth, double[] sCum, int[] sSeed,
                                       int ringSize, int oldest, int trailCount, double headCum) {
        for (int k = 0; k < trailCount && puffCount < MAX_PUFFS; ++k) {
            int idx = (oldest + k) % ringSize;
            double behind = headCum - sCum[idx];
            if (behind < startGap) {
                continue;
            }
            double ageSec = Math.max(0.0D, (nowTicks - sBirth[idx]) / 20.0D);
            double ageNorm = ageSec / lifetime;
            if (ageNorm >= 1.0D) {
                continue;
            }
            double headFade = smoothstep(0.0D, HEAD_FADE_BLOCKS, behind - startGap);
            double tailFade = 1.0D - smoothstep(TAIL_FADE_START, 1.0D, ageNorm);
            double envelope = headFade * tailFade;
            if (envelope < 0.004D) {
                continue;
            }

            double px = sx[idx];
            double py = sy[idx];
            double pz = sz[idx];
            double dcx = px - camX;
            double dcy = py - camY;
            double dcz = pz - camZ;
            double camDistSq = dcx * dcx + dcy * dcy + dcz * dcz;
            int step;
            int keep;
            if (camDistSq < 1200.0D * 1200.0D) {
                step = 1;
                keep = PUFFS_NEAR;
            } else if (camDistSq < 3500.0D * 3500.0D) {
                step = 2;
                keep = 2;
            } else if (camDistSq < 9000.0D * 9000.0D) {
                step = 4;
                keep = 1;
            } else if (camDistSq < 20000.0D * 20000.0D) {
                step = 8;
                keep = 1;
            } else {
                step = 24;
                keep = 1;
            }
            if (step > 1 && (int) Math.round(behind / SAMPLE_SPACING) % step != 0) {
                continue;
            }
            if (frameOccludeTerrain) {
                int occlusionMask = camDistSq < 1500.0D * 1500.0D ? 1 : (camDistSq < 4000.0D * 4000.0D ? 3 : 7);
                if ((occlusionTick & occlusionMask) == 0 && terrainOccluded(level, camX, camY, camZ,
                        px, py - 2.5D, pz)) {
                    occlusionHold = Math.max(step, occlusionMask + 1);
                }
                ++occlusionTick;
                if (occlusionHold > 0) {
                    --occlusionHold;
                    ++lastProbeOccluded;
                    continue;
                }
            }

            int prev = k > 0 ? (idx - 1 + ringSize) % ringSize : idx;
            int next = k < trailCount - 1 ? (idx + 1) % ringSize : idx;
            if (prev == idx) {
                prev = next;
            }
            if (next == idx) {
                next = prev;
            }
            double tx = sx[next] - sx[prev];
            double ty = sy[next] - sy[prev];
            double tz = sz[next] - sz[prev];
            double tlen = Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tlen < 1.0E-5D) {
                continue;
            }
            tx /= tlen;
            ty /= tlen;
            tz /= tlen;

            double sideX = -tz;
            double sideY = 0.0D;
            double sideZ = tx;
            double slen = Math.sqrt(sideX * sideX + sideZ * sideZ);
            if (slen < 1.0E-4D) {
                sideX = 0.0D;
                sideY = tz;
                sideZ = -ty;
                slen = Math.sqrt(sideY * sideY + sideZ * sideZ);
                if (slen < 1.0E-5D) {
                    continue;
                }
            }
            sideX /= slen;
            sideY /= slen;
            sideZ /= slen;
            double vx = sideY * tz - sideZ * ty;
            double vy = sideZ * tx - sideX * tz;
            double vz = sideX * ty - sideY * tx;
            double vlen = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (vlen < 1.0E-5D) {
                continue;
            }
            vx /= vlen;
            vy /= vlen;
            vz /= vlen;

            double spread = 0.22D + 0.5D * Math.pow(Math.min(ageSec, 45.0D) / 45.0D, 0.6D);
            int seed = sSeed[idx];
            double coreHalf = sizeAt(CORE_BASE, ageSec) * (0.85D + 0.3D * hash(seed, 1)) * widthScale;
            double coreAlpha = CORE_ALPHA * envelope * (0.85D + 0.15D * hash(seed, 2));
            addPuff(px, py, pz, (float) coreHalf, hash(seed, 3) * Math.PI * 2.0D, (float) coreAlpha,
                    camX, camY, camZ);
            for (int j = 1; j < keep; ++j) {
                double ang = hash(seed, 10 + j) * Math.PI * 2.0D;
                double off = coreHalf * (0.20D + 0.55D * spread) * (0.6D + 0.8D * hash(seed, 20 + j));
                double cx = px + (sideX * Math.cos(ang) + vx * Math.sin(ang)) * off;
                double cy = py + (sideY * Math.cos(ang) + vy * Math.sin(ang)) * off;
                double cz = pz + (sideZ * Math.cos(ang) + vz * Math.sin(ang)) * off;
                float half = (float) (sizeAt(FLUFF_BASE, ageSec) * (0.70D + 0.55D * hash(seed, 30 + j)) * widthScale);
                float alpha = (float) (FLUFF_ALPHA * envelope * (0.55D + 0.7D * hash(seed, 40 + j)));
                addPuff(cx, cy, cz, half, hash(seed, 50 + j) * Math.PI * 2.0D, alpha, camX, camY, camZ);
            }
        }
    }

    














    public static void applyRemoteHead(int senderId, java.util.UUID playerId, double x, double y, double z,
                                       float yaw, float pitch, float qx, float qy, float qz, float qw,
                                       int flags, int fxFlags, int stage, float throttle, float plume, float reveal,
                                       float countdownProgress, float odElapsed, float odScale, float odCamDist) {
        try {
            applyRemoteHeadInternal(senderId, playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags,
                    fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist);
        } catch (Throwable t) {
            syncLog("rx ERROR sender=" + senderId + " " + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    private static void applyRemoteHeadInternal(int senderId, java.util.UUID playerId, double x, double y, double z,
                                                float yaw, float pitch, float qx, float qy, float qz, float qw,
                                                int flags, int fxFlags, int stage, float throttle, float plume, float reveal,
                                       float countdownProgress, float odElapsed, float odScale, float odCamDist) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || senderId == mc.player.getId()
                || playerId.equals(mc.player.getUUID())) {
            return;
        }
        if (System.currentTimeMillis() - syncLogLastMs > 1000L) {
            syncLogLastMs = System.currentTimeMillis();
            syncLog("rx sender=" + senderId + " uuid=" + playerId + " driven=" + DRIVEN.size()
                    + " x=" + String.format("%.0f", x) + " y=" + String.format("%.0f", y)
                    + " z=" + String.format("%.0f", z)
                    + " own=" + (mc.player == null ? -1 : mc.player.getId()));
        }
        Driven driven = DRIVEN.get(senderId);
        
        if (driven != null && driven.isGhost) {
            net.minecraft.world.entity.Entity current = mc.level.getEntity(senderId);
            if (current != null && current != driven.entity) {
                DRIVEN.remove(senderId);
                driven = null;
            }
        }
        if (driven != null && !driven.isGhost) {
            net.minecraft.world.entity.Entity current = mc.level.getEntity(senderId);
            if (current != driven.entity) {
                
                driven = null;
            }
        }
        if (driven == null) {
            net.minecraft.world.entity.Entity real = mc.level.getEntity(senderId);
            if (real != null) {
                driven = new Driven(real, senderId, false, playerId);
                DRIVEN.put(senderId, driven);
                if (headLoggedIds.add(senderId)) {
                    LOG.info("[projectmach] contrail sync driving real entity {}", senderId);
                    syncLog("drive REAL sender=" + senderId + " uuid=" + playerId + " entity=" + senderId);
                }
            } else {
                com.mojang.authlib.GameProfile profile = null;
                if (mc.getConnection() != null) {
                    net.minecraft.client.multiplayer.PlayerInfo info = mc.getConnection().getPlayerInfo(playerId);
                    if (info != null) {
                        profile = info.getProfile();
                    }
                }
                if (profile == null) {
                    profile = new com.mojang.authlib.GameProfile(playerId, "ProjectMACH");
                }
                net.minecraft.client.player.RemotePlayer ghost;
                try {
                    ghost = new net.minecraft.client.player.RemotePlayer(mc.level, profile);
                } catch (Throwable t) {
                    LOG.error("[projectmach] contrail ghost spawn failed", t);
                    return;
                }
                
                
                ghost.setId(senderId);
                ghost.setNoGravity(true);
                ghost.setPos(x, y, z);
                ghost.xo = x;
                ghost.yo = y;
                ghost.zo = z;
                ghost.setYRot(yaw);
                ghost.xRotO = pitch;
                ghost.setXRot(pitch);
                boolean fallFlying = (flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0;
                EntitySharedFlags.setFallFlying(ghost, fallFlying);
                ghost.yBodyRot = yaw;
                ghost.yBodyRotO = yaw;
                ghost.yHeadRot = yaw;
                ghost.yHeadRotO = yaw;
                mc.level.addPlayer(senderId, ghost);
                RemoteHeadSync.mark(senderId);
                driven = new Driven(ghost, senderId, true, playerId);
                DRIVEN.put(senderId, driven);
                if (headLoggedIds.add(senderId)) {
                    LOG.info("[projectmach] contrail sync driving ghost {}", senderId);
                    syncLog("drive GHOST sender=" + senderId + " uuid=" + playerId + " id=" + ghost.getId()
                            + " name=" + profile.getName());
                }
            }
        }
        net.minecraft.world.entity.Entity entity = driven.entity;
        long nowMs = System.currentTimeMillis();
        driven.pushPose(x, y, z, nowMs);
        if (driven.hasMotion) {
            driven.prevX = driven.curX;
            driven.prevY = driven.curY;
            driven.prevZ = driven.curZ;
            driven.prevYaw = driven.curYaw;
            driven.prevMs = driven.curMs;
        } else {
            driven.prevX = x;
            driven.prevY = y;
            driven.prevZ = z;
            driven.prevYaw = yaw;
            driven.prevMs = nowMs;
            driven.hasMotion = true;
        }
        
        
        
        
        if (driven.hasMotion && driven.prevMs > 0L && nowMs > driven.prevMs + 20L) {
            double dt = (nowMs - driven.prevMs) / 1000.0D;
            if (dt < 1.5D) {
                double vx = (x - driven.prevX) / dt;
                double vy = (y - driven.prevY) / dt;
                double vz = (z - driven.prevZ) / dt;
                if (vx * vx + vy * vy + vz * vz > 3000.0D * 3000.0D) {
                    driven.fxVelX = 0.0F;
                    driven.fxVelY = 0.0F;
                    driven.fxVelZ = 0.0F;
                } else {
                    float k = (float) Math.min(0.60D, dt * 8.0D);
                    driven.fxVelX += (float) vx * k - driven.fxVelX * k;
                    driven.fxVelY += (float) vy * k - driven.fxVelY * k;
                    driven.fxVelZ += (float) vz * k - driven.fxVelZ * k;
                }
            }
        }
        driven.curX = x;
        driven.curY = y;
        driven.curZ = z;
        driven.curYaw = yaw;
        driven.curMs = nowMs;
        
        
        
        
        if (driven.hasMotion && driven.prevMs > 0L) {
            double dt = (nowMs - driven.prevMs) / 1000.0D;
            double stepX = x - driven.prevX;
            double stepZ = z - driven.prevZ;
            double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
            if (dt > 0.0D && step > BODY_YAW_MIN_STEP && step / dt < 3000.0D) {
                driven.moveDirYaw = (float) (Math.toDegrees(Math.atan2(stepZ, stepX)) - 90.0D);
                driven.moveDirMs = nowMs;
            }
        }
        entity.xo = entity.getX();
        entity.yo = entity.getY();
        entity.zo = entity.getZ();
        entity.yRotO = entity.getYRot();
        entity.xRotO = entity.getXRot();
        entity.setPos(x, y, z);
        entity.setYRot(yaw);
        entity.setXRot(pitch);
        
        
        
        
        
        EntitySharedFlags.setFallFlying(entity, (flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0);
        driven.flags = flags;
        
        
        
        if ((flags & ContrailNetwork.HEAD_FLAG_REALISTIC) != 0) {
            Quaternionf attitude = new Quaternionf(qx, qy, qz, qw);
            if (attitude.lengthSquared() > 1.0E-6F) {
                attitude.normalize();
                if (driven.hasAttitude) {
                    driven.prevAttitude.set(driven.curAttitude);
                    driven.prevAttitudeMs = driven.curAttitudeMs;
                } else {
                    driven.prevAttitude.set(attitude);
                    driven.prevAttitudeMs = System.currentTimeMillis();
                    driven.hasAttitude = true;
                }
                driven.curAttitude.set(attitude);
                driven.curAttitudeMs = System.currentTimeMillis();
            }
        }
        driven.attitudeFlag = (flags & ContrailNetwork.HEAD_FLAG_REALISTIC) != 0;
        driven.attitudeFreshMs = System.currentTimeMillis();
        
        driven.fxFlags = fxFlags;
        driven.fxStage = stage;
        driven.fxThrottle = throttle;
        driven.fxPlume = plume;
        driven.fxReveal = reveal;
        driven.fxCountdownProgress = countdownProgress;
        
        
        driven.fxOdElapsed = odElapsed >= 0.0F ? odElapsed : -1.0F;
        driven.fxOdScale = odScale;
        driven.fxOdCamDist = odCamDist;
        if (odElapsed >= 0.0F || (fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0) {
            driven.trackOdPath(x, y + 0.35D, z);
        }
        driven.fxFreshMs = driven.attitudeFreshMs;
        entity.noCulling = true;
        RemoteHeadSync.mark(senderId);
        driven.lastMs = System.currentTimeMillis();
    }

    
    private static final class Driven {
        final net.minecraft.world.entity.Entity entity;
        final int id;
        final boolean isGhost;
        final java.util.UUID playerId;
        long lastMs;
        
        
        
        double prevX;
        double prevY;
        double prevZ;
        double curX;
        double curY;
        double curZ;
        float prevYaw;
        float curYaw;
        long prevMs;
        long curMs;
        boolean hasMotion;
        
        
        
        final Quaternionf prevAttitude = new Quaternionf();
        final Quaternionf curAttitude = new Quaternionf();
        long prevAttitudeMs;
        long curAttitudeMs;
        boolean hasAttitude;
        boolean attitudeFlag;
        long attitudeFreshMs;
        
        float poseRamp;
        




        boolean customPosePath;
        
        int fxFlags;
        
        int flags;
        int fxStage;
        float fxThrottle;
        float fxPlume;
        float fxReveal;
        float fxCountdownProgress;
        float fxOdElapsed;
        float fxOdScale;
        float fxOdCamDist;
        
        float odRamp;
        
        final java.util.ArrayList<net.minecraft.world.phys.Vec3> odPath = new java.util.ArrayList<>();
        
        int chargeOrbCooldown;
        

        
        boolean passSeen;
        
        double passLastClosing;
        
        long lastBoomMs;
        float fxVelX;
        float fxVelY;
        float fxVelZ;
        
        float bodyYaw;
        boolean bodyYawReady;
        
        float moveDirYaw;
        long moveDirMs;
        
        float renderPlume;
        float renderReveal;
        float renderThrottle;
        long fxFreshMs;
        
        
        
        static final int POSE_HISTORY = 8;
        final long[] poseMs = new long[POSE_HISTORY];
        final double[] poseX = new double[POSE_HISTORY];
        final double[] poseY = new double[POSE_HISTORY];
        final double[] poseZ = new double[POSE_HISTORY];
        int poseHead;
        int poseCount;

        Driven(net.minecraft.world.entity.Entity entity, int id, boolean isGhost, java.util.UUID playerId) {
            this.entity = entity;
            this.id = id;
            this.isGhost = isGhost;
            this.playerId = playerId;
            this.lastMs = System.currentTimeMillis();
        }

        void pushPose(double x, double y, double z, long nowMs) {
            poseMs[poseHead] = nowMs;
            poseX[poseHead] = x;
            poseY[poseHead] = y;
            poseZ[poseHead] = z;
            poseHead = (poseHead + 1) % POSE_HISTORY;
            if (poseCount < POSE_HISTORY) {
                ++poseCount;
            }
        }

        



















        Quaternionf sampleAttitude(float bodyYaw, float frameDtSeconds) {
            long now = System.currentTimeMillis();
            boolean fresh = attitudeFlag && hasAttitude && now - attitudeFreshMs <= REMOTE_ATTITUDE_HOLD_MS;
            float target = fresh ? 1.0F : 0.0F;
            float step = frameDtSeconds
                    / (target > poseRamp ? REMOTE_POSE_BLEND_IN_SECONDS : REMOTE_POSE_BLEND_OUT_SECONDS);
            if (poseRamp < target) {
                poseRamp = Math.min(target, poseRamp + step);
            } else if (poseRamp > target) {
                poseRamp = Math.max(target, poseRamp - step);
            }
            if (poseRamp <= 0.002F) {
                poseRamp = 0.0F;
                return null;
            }
            float yawRad = (float) Math.toRadians(180.0D - bodyYaw);
            Quaternionf hover = customPosePath
                    ? new Quaternionf()
                    : new Quaternionf().rotationY(yawRad);
            Quaternionf flight = new Quaternionf();
            if (hasAttitude) {
                double t;
                if (curAttitudeMs <= prevAttitudeMs) {
                    t = 1.0D;
                } else {
                    t = (double) (now - MODEL_DELAY_MS - prevAttitudeMs)
                            / (double) (curAttitudeMs - prevAttitudeMs);
                }
                t = Math.max(0.0D, Math.min(1.0D, t));
                flight.set(prevAttitude).slerp(curAttitude, (float) t);
                flight.normalize();
            } else {
                flight.set(hover);
            }
            if (customPosePath) {
                
                flight.mul(new Quaternionf().rotationY((float) Math.toRadians(bodyYaw)));
            } else {
                
                flight.mul(new Quaternionf().rotationY((float) Math.PI));
                flight.mul(new Quaternionf().rotationX((float) Math.toRadians(-90.0D)));
            }
            flight.normalize();
            return hover.slerp(flight, poseRamp);
        }

        
        double[] renderPose(long nowMs) {
            double x = entity.getX();
            double y = entity.getY();
            double z = entity.getZ();
            float yaw = entity.getViewYRot(0.0F);
            if (hasMotion) {
                double t;
                if (curMs <= prevMs) {
                    t = 1.0D;
                } else {
                    t = (double) (nowMs - MODEL_DELAY_MS - prevMs) / (double) (curMs - prevMs);
                }
                t = Math.max(0.0D, Math.min(1.0D, t));
                x = prevX + (curX - prevX) * t;
                y = prevY + (curY - prevY) * t;
                z = prevZ + (curZ - prevZ) * t;
                float deltaYaw = ((curYaw - prevYaw + 540.0F) % 360.0F) - 180.0F;
                yaw = prevYaw + deltaYaw * (float) t;
            }
            return new double[] { x, y, z, yaw };
        }

        












        float updateBodyYaw(float viewYaw, float frameDtSeconds) {
            if (!bodyYawReady) {
                bodyYaw = viewYaw;
                bodyYawReady = true;
            }
            float target = bodyYaw;
            long now = System.currentTimeMillis();
            if (moveDirMs > 0L && now - moveDirMs <= BODY_YAW_MOVE_HOLD_MS) {
                
                
                float facing = moveDirYaw;
                float viewToMove = Mth.wrapDegrees(viewYaw - facing);
                float abs = Math.abs(viewToMove);
                if (abs > 95.0F && abs < 265.0F) {
                    facing -= 180.0F;
                }
                target = facing;
            }
            float ticks = Mth.clamp(frameDtSeconds * 20.0F, 0.0F, 3.0F);
            float alpha = 1.0F - (float) Math.pow(1.0D - BODY_YAW_EASE_PER_TICK, ticks);
            bodyYaw += Mth.wrapDegrees(target - bodyYaw) * alpha;
            float headBody = Mth.wrapDegrees(viewYaw - bodyYaw);
            if (headBody > BODY_YAW_MAX_LEAD) {
                bodyYaw += headBody - BODY_YAW_MAX_LEAD;
            } else if (headBody < -BODY_YAW_MAX_LEAD) {
                bodyYaw += headBody + BODY_YAW_MAX_LEAD;
            }
            bodyYaw = Mth.wrapDegrees(bodyYaw);
            return bodyYaw;
        }

        
        Quaternionf renderAttitude(long nowMs) {
            if (!hasAttitude) {
                return null;
            }
            double t;
            if (curAttitudeMs <= prevAttitudeMs) {
                t = 1.0D;
            } else {
                t = (double) (nowMs - MODEL_DELAY_MS - prevAttitudeMs)
                        / (double) (curAttitudeMs - prevAttitudeMs);
            }
            t = Math.max(0.0D, Math.min(1.0D, t));
            Quaternionf attitude = new Quaternionf(prevAttitude).slerp(curAttitude, (float) t);
            attitude.normalize();
            return attitude;
        }

        



        float sampleOdRamp(float dt) {
            boolean burning = (fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0;
            if (burning) {
                odRamp = Math.min(1.0F, odRamp + dt / 0.70F);
            } else {
                odRamp = Math.max(0.0F, odRamp - dt / 0.90F);
            }
            if (odRamp <= 0.004F) {
                odRamp = 0.0F;
                odPath.clear();
                fxOdElapsed = -1.0F;
            }
            return odRamp;
        }

        
        void trackOdPath(double x, double y, double z) {
            net.minecraft.world.phys.Vec3 point = new net.minecraft.world.phys.Vec3(x, y, z);
            if (!odPath.isEmpty()) {
                net.minecraft.world.phys.Vec3 last = odPath.get(odPath.size() - 1);
                double step = last.distanceTo(point);
                if (step > 512.0D) {
                    odPath.clear();
                } else if (step < 1.0D) {
                    return;
                }
            }
            odPath.add(point);
            double keep = 1400.0D;
            double acc = 0.0D;
            int cut = -1;
            for (int i = odPath.size() - 1; i > 0; i--) {
                acc += odPath.get(i).distanceTo(odPath.get(i - 1));
                if (acc > keep) {
                    cut = i;
                    break;
                }
            }
            if (cut > 0) {
                odPath.subList(0, cut).clear();
            }
            if (odPath.size() > 800) {
                odPath.subList(0, odPath.size() - 800).clear();
            }
        }

        







        double[] poseAt(double timeMs) {
            if (poseCount <= 0) {
                return null;
            }
            int newest = (poseHead - 1 + POSE_HISTORY) % POSE_HISTORY;
            int oldest = (poseHead - poseCount + POSE_HISTORY) % POSE_HISTORY;
            if (poseCount == 1 || timeMs >= poseMs[newest]) {
                return new double[] { poseX[newest], poseY[newest], poseZ[newest] };
            }
            if (timeMs <= poseMs[oldest]) {
                return new double[] { poseX[oldest], poseY[oldest], poseZ[oldest] };
            }
            int segment = 0;
            for (int k = 0; k < poseCount - 1; ++k) {
                int a = (poseHead - poseCount + k + POSE_HISTORY) % POSE_HISTORY;
                int b = (a + 1) % POSE_HISTORY;
                if (poseMs[a] <= timeMs && timeMs <= poseMs[b]) {
                    segment = k;
                    break;
                }
            }
            int k1 = segment;
            int k2 = segment + 1;
            int k0 = Math.max(0, k1 - 1);
            int k3 = Math.min(poseCount - 1, k2 + 1);
            double t0 = chronoMs(k0);
            double t1 = chronoMs(k1);
            double t2 = chronoMs(k2);
            double t3 = chronoMs(k3);
            double span = t2 - t1;
            if (span <= 0.0D) {
                return new double[] { chronoX(k1), chronoY(k1), chronoZ(k1) };
            }
            double u = (timeMs - t1) / span;
            if (u < 0.0D) {
                u = 0.0D;
            } else if (u > 1.0D) {
                u = 1.0D;
            }
            double u2 = u * u;
            double u3 = u2 * u;
            double h00 = 2.0D * u3 - 3.0D * u2 + 1.0D;
            double h10 = u3 - 2.0D * u2 + u;
            double h01 = -2.0D * u3 + 3.0D * u2;
            double h11 = u3 - u2;
            double g0 = t2 - t0;
            double g1 = t3 - t1;
            return new double[] {
                    hermite(chronoX(k0), chronoX(k1), chronoX(k2), chronoX(k3),
                            t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11),
                    hermite(chronoY(k0), chronoY(k1), chronoY(k2), chronoY(k3),
                            t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11),
                    hermite(chronoZ(k0), chronoZ(k1), chronoZ(k2), chronoZ(k3),
                            t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11) };
        }

        private double hermite(double p0, double p1, double p2, double p3,
                               double t0, double t1, double t2, double t3,
                               double g0, double g1, double span,
                               double h00, double h10, double h01, double h11) {
            double m1 = g0 > 1.0E-6D ? (p2 - p0) / g0 * span : (p2 - p1);
            double m2 = g1 > 1.0E-6D ? (p3 - p1) / g1 * span : (p2 - p1);
            return h00 * p1 + h10 * m1 + h01 * p2 + h11 * m2;
        }

        private int chronoIndex(int k) {
            return (poseHead - poseCount + k + POSE_HISTORY) % POSE_HISTORY;
        }

        private double chronoMs(int k) {
            return poseMs[chronoIndex(k)];
        }

        private double chronoX(int k) {
            return poseX[chronoIndex(k)];
        }

        private double chronoY(int k) {
            return poseY[chronoIndex(k)];
        }

        private double chronoZ(int k) {
            return poseZ[chronoIndex(k)];
        }
    }

    
    public static java.util.List<java.util.UUID> drivenPlayerIds() {
        if (DRIVEN.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        java.util.List<java.util.UUID> ids = new java.util.ArrayList<>(DRIVEN.size());
        for (Driven driven : DRIVEN.values()) {
            if (driven.playerId != null && RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved()) {
                ids.add(driven.playerId);
            }
        }
        return ids;
    }

    




    public static double[] smoothedPose(java.util.UUID playerId, long nowMs) {
        if (playerId == null || DRIVEN.isEmpty()) {
            return null;
        }
        for (Driven driven : DRIVEN.values()) {
            if (driven.playerId == null || !driven.playerId.equals(playerId)
                    || !RemoteHeadSync.isFresh(driven.id) || driven.entity.isRemoved()) {
                continue;
            }
            double[] pose = driven.poseAt((double) (nowMs - MAP_POSE_DELAY_MS));
            if (pose != null) {
                return pose;
            }
            return new double[] { driven.entity.getX(), driven.entity.getY(), driven.entity.getZ() };
        }
        return null;
    }

    






    private static boolean trackedPoseLogged;

    public static double[] trackedPose(java.util.UUID playerId) {
        if (playerId == null || DRIVEN.isEmpty()) {
            return null;
        }
        for (Driven driven : DRIVEN.values()) {
            if (driven.playerId == null || !driven.playerId.equals(playerId)
                    || !RemoteHeadSync.isFresh(driven.id) || driven.entity.isRemoved()) {
                continue;
            }
            if (!trackedPoseLogged) {
                trackedPoseLogged = true;
                syncLog("tracked pose override active for " + playerId);
            }
            return new double[] { driven.entity.getX(), driven.entity.getY(), driven.entity.getZ() };
        }
        return null;
    }

    private static void pruneDriven() {
        Minecraft mc = Minecraft.getInstance();
        if (DRIVEN.isEmpty() || mc.level == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Integer, Driven>> iterator = DRIVEN.entrySet().iterator();
        while (iterator.hasNext()) {
            Driven driven = iterator.next().getValue();
            if (now - driven.lastMs > 5000L) {
                if (driven.isGhost) {
                    mc.level.removeEntity(driven.id,
                            net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                }
                iterator.remove();
            }
        }
    }

    
    private static boolean renderingDrivenInternally;

    






    public static boolean isDrivingGhost() {
        if (DRIVEN.isEmpty()) {
            return false;
        }
        for (Driven driven : DRIVEN.values()) {
            if (driven.isGhost && RemoteHeadSync.isFresh(driven.id)) {
                return true;
            }
        }
        return false;
    }

    
    public static boolean suppressVanillaRender(net.minecraft.world.entity.Entity entity) {
        if (renderingDrivenInternally || entity == null) {
            return false;
        }
        for (Driven driven : DRIVEN.values()) {
            if (driven.entity == entity && RemoteHeadSync.isFresh(driven.id)) {
                return true;
            }
        }
        return false;
    }

    




    public static boolean shouldReplaceRemotePose(net.minecraft.world.entity.Entity entity) {
        if (!renderingDrivenInternally || entity == null || DRIVEN.isEmpty()) {
            return false;
        }
        Driven driven = DRIVEN.get(entity.getId());
        return driven != null && driven.entity == entity && driven.poseRamp > 0.002F;
    }

    
    private static Driven poseProbeDriven;
    
    private static boolean poseProbeHooked;

    





    public static boolean noteRemotePoseHook(net.minecraft.world.entity.Entity entity) {
        if (poseProbeDriven == null || entity == null || entity != poseProbeDriven.entity) {
            return false;
        }
        poseProbeHooked = true;
        return true;
    }

    
    public static final class RemoteFxState {
        
        public int entityId;
        public double x;
        public double y;
        public double z;
        public float yaw;
        
        public final Quaternionf attitude = new Quaternionf();
        public boolean hasAttitude;
        public int fxFlags;
        public int stage;
        public float throttle;
        public float plume;
        public float reveal;
        
        public double velX;
        public double velY;
        public double velZ;
        public double speed;
        public float rawPlume;
        public float rawReveal;
        public float countdownProgress;
        public float odElapsed;
        public float odScale;
        public float odCamDist;
        
        public float odRamp;
        
        public java.util.List<net.minecraft.world.phys.Vec3> odPath;
    }

    
    public static float remoteOdCamDist(int ownerId) {
        Driven driven = DRIVEN.get(ownerId);
        if (driven == null) {
            return 5.0F;
        }
        return driven.fxOdCamDist > 1.0E-4F ? driven.fxOdCamDist : 5.0F;
    }

    



    public static net.minecraft.world.phys.Vec3 remoteChargeAnchor(int ownerId, float partialTicks) {
        Driven driven = DRIVEN.get(ownerId);
        if (driven == null || driven.entity.isRemoved() || !RemoteHeadSync.isFresh(ownerId)) {
            return null;
        }
        long nowMs = System.currentTimeMillis();
        double[] pose = driven.renderPose(nowMs);
        Quaternionf attitude = driven.renderAttitude(nowMs);
        double fx;
        double fy;
        double fz;
        if (attitude != null) {
            Vector3f forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
            fx = forward.x;
            fy = forward.y;
            fz = forward.z;
        } else {
            double yaw = Math.toRadians(pose[3]);
            fx = -Math.sin(yaw);
            fy = 0.0D;
            fz = Math.cos(yaw);
        }
        return new net.minecraft.world.phys.Vec3(pose[0] + fx, pose[1] + fy, pose[2] + fz);
    }

    




    public static void collectRemoteFx(java.util.List<RemoteFxState> out, float frameDtSeconds) {
        out.clear();
        if (DRIVEN.isEmpty() || Minecraft.getInstance().level == null) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        for (Driven driven : DRIVEN.values()) {
            if (!RemoteHeadSync.isFresh(driven.id) || driven.entity.isRemoved()) {
                continue;
            }
            if (nowMs - driven.fxFreshMs > 1000L) {
                continue;
            }
            RemoteFxState state = new RemoteFxState();
            state.entityId = driven.id;
            double[] pose = driven.renderPose(nowMs);
            state.x = pose[0];
            state.y = pose[1];
            state.z = pose[2];
            state.yaw = (float) pose[3];
            Quaternionf attitude = driven.renderAttitude(nowMs);
            if (attitude != null) {
                state.attitude.set(attitude);
                state.hasAttitude = true;
            }
            state.fxFlags = driven.fxFlags;
            state.stage = driven.fxStage;
            state.throttle = driven.fxThrottle;
            float ease = 1.0F - (float) Math.exp(-Math.max(0.001F, frameDtSeconds) * 22.0F);
            driven.renderPlume += (driven.fxPlume - driven.renderPlume) * ease;
            driven.renderReveal += (driven.fxReveal - driven.renderReveal) * ease;
            driven.renderThrottle += (driven.fxThrottle - driven.renderThrottle) * ease;
            state.rawPlume = driven.fxPlume;
            state.rawReveal = driven.fxReveal;
            state.plume = driven.renderPlume;
            state.reveal = driven.renderReveal;
            state.throttle = driven.renderThrottle;
            state.countdownProgress = driven.fxCountdownProgress;
            state.odElapsed = driven.fxOdElapsed;
            state.odScale = driven.fxOdScale;
            state.odCamDist = driven.fxOdCamDist;
            state.odRamp = driven.sampleOdRamp(frameDtSeconds);
            state.velX = driven.fxVelX;
            state.velY = driven.fxVelY;
            state.velZ = driven.fxVelZ;
            state.speed = Math.sqrt(state.velX * state.velX + state.velY * state.velY + state.velZ * state.velZ);
            state.odPath = driven.odPath;
            out.add(state);
        }
    }

    
    static long lastRemoteFxLogMs;

    static void logRemoteFx(String text) {
        long now = System.currentTimeMillis();
        if (now - lastRemoteFxLogMs < 1000L) {
            return;
        }
        lastRemoteFxLogMs = now;
        syncLog(text);
        MachProbe.event("remote_fx", text);
    }

    





    private static void renderDrivenModels(Minecraft mc, RenderLevelStageEvent event) {
        if (DRIVEN.isEmpty() || mc.level == null) {
            return;
        }
        net.minecraft.world.phys.Vec3 camera = event.getCamera().getPosition();
        float partialTicks = event.getPartialTick();
        net.minecraft.client.renderer.MultiBufferSource buffers = mc.renderBuffers().bufferSource();
        org.joml.Matrix4f pose = event.getPoseStack().last().pose();
        org.joml.Matrix3f normal = event.getPoseStack().last().normal();
        net.minecraft.client.renderer.entity.EntityRenderDispatcher dispatcher =
                mc.getEntityRenderDispatcher();
        renderingDrivenInternally = true;
        try {
            long nowMs = System.currentTimeMillis();
            long frameNanos = System.nanoTime();
            float frameDt = lastDrivenFrameNanos == 0L ? 0.016F
                    : Math.min(0.12F, Math.max(0.001F, (frameNanos - lastDrivenFrameNanos) / 1.0E9F));
            lastDrivenFrameNanos = frameNanos;
            for (Driven driven : DRIVEN.values()) {
                if (!RemoteHeadSync.isFresh(driven.id) || driven.entity.isRemoved()) {
                    continue;
                }
                
                
                
                boolean hostModelHidden = (driven.fxFlags & ContrailNetwork.FX_OVERDRIVE) != 0
                        || driven.fxCountdownProgress >= 1.0F;
                if (hostModelHidden) {
                    continue;
                }
                double smoothX = driven.entity.getX();
                double smoothY = driven.entity.getY();
                double smoothZ = driven.entity.getZ();
                float smoothYaw = driven.entity.getViewYRot(partialTicks);
                if (driven.hasMotion) {
                    double t;
                    if (driven.curMs <= driven.prevMs) {
                        t = 1.0D;
                    } else {
                        t = (double) (nowMs - MODEL_DELAY_MS - driven.prevMs)
                                / (double) (driven.curMs - driven.prevMs);
                    }
                    if (t < 0.0D) {
                        t = 0.0D;
                    } else if (t > 1.0D) {
                        t = 1.0D;
                    }
                    smoothX = driven.prevX + (driven.curX - driven.prevX) * t;
                    smoothY = driven.prevY + (driven.curY - driven.prevY) * t;
                    smoothZ = driven.prevZ + (driven.curZ - driven.prevZ) * t;
                    float deltaYaw = ((driven.curYaw - driven.prevYaw + 540.0F) % 360.0F) - 180.0F;
                    smoothYaw = driven.prevYaw + deltaYaw * (float) t;
                }
                double dx = smoothX - camera.x;
                double dy = smoothY - camera.y;
                double dz = smoothZ - camera.z;
                int packedLight = dispatcher.getPackedLightCoords(driven.entity, partialTicks);

                
                
                
                
                Quaternionf poseQuat = driven.sampleAttitude(smoothYaw, frameDt);
                boolean replacePose = poseQuat != null;
                net.minecraft.world.entity.Entity entity = driven.entity;
                float savedYBodyRot = 0.0F;
                float savedYBodyRotO = 0.0F;
                float savedYHeadRot = 0.0F;
                float savedYHeadRotO = 0.0F;
                float savedXRot = 0.0F;
                float savedXRotO = 0.0F;
                if (replacePose) {
                    net.minecraft.client.renderer.entity.EntityRenderer<?> renderer =
                            dispatcher.getRenderer(entity);
                    if (!(renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer)) {
                        
                        
                        poseQuat = null;
                        replacePose = false;
                    }
                }
                
                
                
                float bodyYaw = driven.updateBodyYaw(smoothYaw, frameDt);
                if (replacePose) {
                    bodyYaw = smoothYaw;
                }
                event.getPoseStack().pushPose();
                net.minecraft.world.entity.LivingEntity livingModel = null;
                try {
                    if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                        
                        
                        
                        
                        
                        
                        
                        
                        livingModel = living;
                        savedYBodyRot = living.yBodyRot;
                        savedYBodyRotO = living.yBodyRotO;
                        savedYHeadRot = living.yHeadRot;
                        savedYHeadRotO = living.yHeadRotO;
                        savedXRot = living.getXRot();
                        savedXRotO = living.xRotO;
                        living.yBodyRot = bodyYaw;
                        living.yBodyRotO = bodyYaw;
                        living.yHeadRot = smoothYaw;
                        living.yHeadRotO = smoothYaw;
                    }
                    if (replacePose) {
                        event.getPoseStack().translate(dx, dy, dz);
                        event.getPoseStack().mulPose(poseQuat);
                        event.getPoseStack().translate(-dx, -dy, -dz);
                        
                        
                        if (livingModel != null) {
                            float headLimit = FxConfig.SPEC.isLoaded()
                                    ? FxConfig.MANEUVER_HEAD_PITCH_LIMIT.get().floatValue() : 25.0F;
                            if (headLimit < 89.0F) {
                                livingModel.setXRot(Mth.clamp(livingModel.getXRot(), -headLimit, headLimit));
                                livingModel.xRotO = Mth.clamp(livingModel.xRotO, -headLimit, headLimit);
                            }
                        }
                    }
                    
                    
                    applyRemotePoseState(driven);
                    poseProbeDriven = driven;
                    poseProbeHooked = false;
                    dispatcher.render(entity, dx, dy, dz, smoothYaw, partialTicks,
                            event.getPoseStack(), buffers, packedLight);
                } finally {
                    if (livingModel != null) {
                        livingModel.yBodyRot = savedYBodyRot;
                        livingModel.yBodyRotO = savedYBodyRotO;
                        livingModel.yHeadRot = savedYHeadRot;
                        livingModel.yHeadRotO = savedYHeadRotO;
                        livingModel.setXRot(savedXRot);
                        livingModel.xRotO = savedXRotO;
                    }
                    event.getPoseStack().popPose();
                    
                    
                    
                    driven.customPosePath = !poseProbeHooked;
                    poseProbeDriven = null;
                }
                posePerFrameProbe(driven, smoothYaw, bodyYaw, poseQuat, replacePose);
            }
        } catch (Throwable t) {
            syncLog("render driven ERROR " + t.getClass().getSimpleName() + ": " + t.getMessage());
        } finally {
            renderingDrivenInternally = false;
        }
    }

    
    private static void posePerFrameProbe(Driven driven, float smoothYaw, float bodyYaw, Quaternionf poseQuat,
            boolean replacePose) {
        long now = System.currentTimeMillis();
        if (now - lastRemotePoseLogMs < 1000L) {
            return;
        }
        lastRemotePoseLogMs = now;
        String quat = poseQuat == null ? "none"
                : String.format(java.util.Locale.ROOT, "%.2f,%.2f,%.2f,%.2f",
                        poseQuat.x, poseQuat.y, poseQuat.z, poseQuat.w);
        String text = "remote_pose sender=" + driven.id + " src=" + (driven.isGhost ? "GHOST" : "REAL")
                + " path=" + (driven.customPosePath ? "CUSTOM" : "VANILLA")
                + " ramp=" + String.format(java.util.Locale.ROOT, "%.2f", driven.poseRamp)
                + " replace=" + replacePose
                + " att=" + driven.hasAttitude
                + " flag=" + driven.attitudeFlag
                + " fly=" + ((driven.flags & ContrailNetwork.HEAD_FLAG_FALL_FLYING) != 0)
                + " hover=" + ((driven.flags & ContrailNetwork.HEAD_FLAG_HOVER) != 0)
                + " ground=" + driven.entity.onGround()
                + " yaw=" + String.format(java.util.Locale.ROOT, "%.1f", smoothYaw)
                + " body=" + String.format(java.util.Locale.ROOT, "%.1f", bodyYaw)
                + " lead=" + String.format(java.util.Locale.ROOT, "%.1f",
                        Mth.wrapDegrees(smoothYaw - bodyYaw))
                + " hspeed=" + String.format(java.util.Locale.ROOT, "%.2f",
                        Math.sqrt((double) driven.fxVelX * driven.fxVelX + (double) driven.fxVelZ * driven.fxVelZ))
                + " quat=" + quat;
        syncLog(text);
        MachProbe.event("remote_pose", text);
    }

    
    private static long lastRemotePoseLogMs;

    
    private static void flushNetwork() {
        if (netPendingCount <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) {
            netPendingCount = 0;
            netHasLast = false;
            return;
        }
        
        
        double newestBirth = NET_PENDING_BIRTH[netPendingCount - 1];
        for (int i = 0; i < netPendingCount; ++i) {
            NET_AGES[i] = (float) Math.max(0.0D, newestBirth - NET_PENDING_BIRTH[i]);
        }
        
        
        
        ContrailNetwork.sendSamples(NET_PENDING, NET_AGES, netPendingCount, newestBirth,
                (float) lifetimeSeconds());
        netPendingCount = 0;
    }

    







    public static void acceptRemoteSamples(int senderId, float[] points, float[] ages, int count,
                                           double senderTime, float senderLifetime) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || count <= 0) {
            return;
        }
        if (senderId == mc.player.getId() || !FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_CONTRAIL.get()) {
            return;
        }
        RemoteTrail trail = REMOTE_TRAILS.get(senderId);
        if (trail == null) {
            if (REMOTE_TRAILS.size() >= MAX_REMOTE_TRAILS) {
                evictOldestRemote();
            }
            trail = new RemoteTrail();
            REMOTE_TRAILS.put(senderId, trail);
        }
        double now = (double) mc.level.getGameTime();
        if (senderLifetime > 0.0F) {
            trail.lifetimeSeconds = Math.max(trail.lifetimeSeconds, senderLifetime);
        }
        for (int i = 0; i < count; ++i) {
            double ageTicks = ages == null || i >= ages.length ? 0.0D : ages[i];
            double birth = senderTime > 0.0D ? senderTime - ageTicks : now - ageTicks;
            
            
            birth = Math.min(birth, now);
            trail.append(points[i * 3], points[i * 3 + 1], points[i * 3 + 2], birth);
        }
        trail.lastPacketTick = tick;
    }

    private static void evictOldestRemote() {
        Integer oldest = null;
        long oldestTick = Long.MAX_VALUE;
        for (Map.Entry<Integer, RemoteTrail> entry : REMOTE_TRAILS.entrySet()) {
            if (entry.getValue().lastPacketTick < oldestTick) {
                oldestTick = entry.getValue().lastPacketTick;
                oldest = entry.getKey();
            }
        }
        if (oldest != null) {
            REMOTE_TRAILS.remove(oldest);
        }
    }

    private static void pruneRemoteTrails(double nowTicks) {
        Iterator<Map.Entry<Integer, RemoteTrail>> iterator = REMOTE_TRAILS.entrySet().iterator();
        while (iterator.hasNext()) {
            RemoteTrail trail = iterator.next().getValue();
            
            double life = Math.max(lifetimeSeconds(), trail.lifetimeSeconds);
            double lifetimeTicks = Math.max(20.0D, life * 20.0D);
            trail.prune(nowTicks, lifetimeTicks);
            if (trail.count == 0 || tick - trail.lastPacketTick > (long) lifetimeTicks + 200L) {
                iterator.remove();
            }
        }
    }

    
    private static final class RemoteTrail {
        final double[] px = new double[REMOTE_POINTS];
        final double[] py = new double[REMOTE_POINTS];
        final double[] pz = new double[REMOTE_POINTS];
        final double[] birth = new double[REMOTE_POINTS];
        final double[] cum = new double[REMOTE_POINTS];
        final int[] seed = new int[REMOTE_POINTS];
        int head;
        int count;
        double cumulative;
        int seedCounter = 0x3C6EF372;
        long lastPacketTick;
        
        double lifetimeSeconds;

        void append(double x, double y, double z, double birthTick) {
            double step = 0.0D;
            boolean newSection = false;
            if (count > 0) {
                int newest = (head - 1 + REMOTE_POINTS) % REMOTE_POINTS;
                double dx = x - px[newest];
                double dy = y - py[newest];
                double dz = z - pz[newest];
                step = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (step > TELEPORT_DIST) {
                    double gap = birthTick - birth[newest];
                    if (gap > MAX_INTERPOLATE_TICKS) {
                        
                        
                        newSection = true;
                        step = 0.0D;
                    } else {
                        head = 0;
                        count = 0;
                        cumulative = 0.0D;
                        step = 0.0D;
                    }
                } else if (step < 0.25D) {
                    return;
                }
            }
            if (count == REMOTE_POINTS) {
                count = REMOTE_POINTS - 1;
            }
            cumulative += step;
            px[head] = x;
            py[head] = y;
            pz[head] = z;
            birth[head] = birthTick;
            cum[head] = cumulative;
            seedCounter += 0x9E3779B9;
            seed[head] = seedCounter;
            head = (head + 1) % REMOTE_POINTS;
            ++count;
        }

        




        double headCumAt(double timeTicks) {
            if (count < 1) {
                return -1.0D;
            }
            int newest = (head - 1 + REMOTE_POINTS) % REMOTE_POINTS;
            if (birth[newest] <= timeTicks) {
                return cum[newest];
            }
            int idx = newest;
            int walked = 0;
            while (walked < count && birth[idx] > timeTicks) {
                idx = (idx - 1 + REMOTE_POINTS) % REMOTE_POINTS;
                ++walked;
            }
            if (birth[idx] > timeTicks) {
                return -1.0D;
            }
            int next = (idx + 1) % REMOTE_POINTS;
            double span = birth[next] - birth[idx];
            double segment = cum[next] - cum[idx];
            if (span <= 1.0E-6D || segment <= 0.0D) {
                return cum[idx];
            }
            double f = (timeTicks - birth[idx]) / span;
            if (f < 0.0D) {
                f = 0.0D;
            } else if (f > 1.0D) {
                f = 1.0D;
            }
            return cum[idx] + segment * f;
        }

        void prune(double nowTicks, double lifetimeTicks) {
            while (count > 0) {
                int oldest = (head - count + REMOTE_POINTS) % REMOTE_POINTS;
                int newest = (head - 1 + REMOTE_POINTS) % REMOTE_POINTS;
                boolean tooOld = nowTicks - birth[oldest] > lifetimeTicks;
                boolean tooLong = cum[newest] - cum[oldest] > MAX_TRAIL_BLOCKS;
                if (!tooOld && !tooLong) {
                    break;
                }
                --count;
            }
        }
    }

    
    private static boolean isGroundViewer(Minecraft mc, double camX, double camY, double camZ) {
        if (mc.level == null) {
            return false;
        }
        BlockPos pos = BlockPos.containing(camX, camY, camZ);
        if (!mc.level.hasChunkAt(pos)) {
            return false;
        }
        int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        return camY - ground < 1000.0D;
    }

    





    private static final double[] OCCLUSION_DISTANCES = {
            1.0D, 2.0D, 3.0D, 4.0D, 5.0D, 6.0D, 7.0D, 8.0D, 9.0D, 10.0D,
            12.0D, 14.0D, 16.0D, 18.0D, 20.0D, 24.0D, 28.0D, 32.0D, 40.0D, 48.0D,
            56.0D, 64.0D, 72.0D, 80.0D, 88.0D, 96.0D, 112.0D, 128.0D, 144.0D, 160.0D,
            176.0D, 192.0D, 208.0D, 224.0D, 256.0D, 288.0D, 320.0D, 352.0D, 384.0D, 416.0D,
            448.0D, 480.0D, 512.0D, 576.0D, 640.0D, 704.0D, 768.0D, 896.0D, 1024.0D,
            1280.0D, 1536.0D, 1792.0D, 2048.0D, 2560.0D, 3072.0D, 3584.0D, 4096.0D, 5120.0D, 6144.0D
    };
    private static final BlockPos.MutableBlockPos OCCLUSION_POS = new BlockPos.MutableBlockPos();

    





    private static boolean terrainOccluded(net.minecraft.world.level.Level level,
                                           double camX, double camY, double camZ,
                                           double targetX, double targetY, double targetZ) {
        double dx = targetX - camX;
        double dy = targetY - camY;
        double dz = targetZ - camZ;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 8.0D) {
            return false;
        }
        double scale = 1.0D / dist;
        for (double along : OCCLUSION_DISTANCES) {
            if (along >= dist) {
                break;
            }
            double t = along * scale;
            double x = camX + dx * t;
            double y = camY + dy * t;
            double z = camZ + dz * t;
            OCCLUSION_POS.set(x, y, z);
            boolean loaded = level.hasChunkAt(OCCLUSION_POS);
            double height;
            double margin;
            if (loaded) {
                height = level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                        OCCLUSION_POS.getX(), OCCLUSION_POS.getZ());
                margin = 1.0D;
            } else {
                if (dhQueryBudget <= 0) {
                    continue;
                }
                
                
                --dhQueryBudget;
                height = DhCompat.lodSurfaceHeightAt(OCCLUSION_POS.getX(), OCCLUSION_POS.getZ());
                ++lastProbeDhQueries;
                margin = 2.0D;
            }
            if (!Double.isNaN(height) && y < height + margin) {
                if (!loaded) {
                    ++lastProbeDhOccluded;
                }
                return true;
            }
        }
        return false;
    }

    





    private static void updateDepthRemap(Minecraft mc) {
        double near = NEAR_EXTENDED;
        double farScene = Math.max(1.0D, (double) mc.options.getEffectiveRenderDistance() * 16.0D * 4.0D);
        double farWanted = FAR_EXTENDED;
        double a = (farScene + near) / (near - farScene);
        double b = 2.0D * farScene * near / (near - farScene);
        double aWanted = (farWanted + near) / (near - farWanted);
        double bWanted = 2.0D * farWanted * near / (near - farWanted);
        depthAlpha = bWanted / b;
        depthBeta = depthAlpha * a - aWanted;
    }

    private static void addPuff(double x, double y, double z, float half, double rotation, float alpha,
                                double camX, double camY, double camZ) {
        if (puffCount >= MAX_PUFFS || alpha <= 0.004F || half <= 1.0E-4F) {
            return;
        }
        PUFF_X[puffCount] = (float) x;
        PUFF_Y[puffCount] = (float) y;
        PUFF_Z[puffCount] = (float) z;
        PUFF_HALF[puffCount] = half;
        PUFF_ROT[puffCount] = (float) rotation;
        PUFF_ALPHA[puffCount] = alpha;
        ++puffCount;
    }

    







    private static void collectModelOccluders(Minecraft mc, double camX, double camY, double camZ,
            double pxPerBlockScale) {
        occluderCount = 0;
        try {
            if (mc.player != null && !mc.options.getCameraType().isFirstPerson()) {
                addOccluder(mc.player.getX(), mc.player.getY() + 0.9D, mc.player.getZ(), camX, camY, camZ,
                        pxPerBlockScale);
            }
            for (Driven driven : DRIVEN.values()) {
                if (!RemoteHeadSync.isFresh(driven.id) || driven.entity.isRemoved()
                        || driven.entity == mc.player) {
                    continue;
                }
                addOccluder(driven.entity.getX(), driven.entity.getY() + 0.9D, driven.entity.getZ(),
                        camX, camY, camZ, pxPerBlockScale);
            }
        } catch (Throwable t) {
            occluderCount = 0;
        }
    }

    private static void addOccluder(double x, double y, double z, double camX, double camY, double camZ,
            double pxPerBlockScale) {
        if (occluderCount >= MAX_OCCLUDERS) {
            return;
        }
        double relX = x - camX;
        double relY = y - camY;
        double relZ = z - camZ;
        mul4(VIEW_FLOATS, relX, relY, relZ, 1.0D, SCRATCH_A);
        double zView = -SCRATCH_A[2];
        if (zView < 0.5D) {
            return; 
        }
        mul4(PROJECTION_FLOATS, SCRATCH_A[0], SCRATCH_A[1], SCRATCH_A[2], SCRATCH_A[3], SCRATCH_B);
        if (SCRATCH_B[3] <= 0.1D) {
            return;
        }
        double ndcX = SCRATCH_B[0] / SCRATCH_B[3];
        double ndcY = SCRATCH_B[1] / SCRATCH_B[3];
        OCC_X[occluderCount] = (ndcX * 0.5D + 0.5D) * frameWidth;
        OCC_Y[occluderCount] = (0.5D - ndcY * 0.5D) * frameHeight;
        
        OCC_R[occluderCount] = Math.max(2.0D, 0.9D * pxPerBlockScale / zView);
        OCC_Z[occluderCount] = zView;
        ++occluderCount;
    }

    
    private static void mul4(float[] m, double x, double y, double z, double w, double[] out) {
        out[0] = m[0] * x + m[4] * y + m[8] * z + m[12] * w;
        out[1] = m[1] * x + m[5] * y + m[9] * z + m[13] * w;
        out[2] = m[2] * x + m[6] * y + m[10] * z + m[14] * w;
        out[3] = m[3] * x + m[7] * y + m[11] * z + m[15] * w;
    }

    private static final double[] SCRATCH_A = new double[4];
    private static final double[] SCRATCH_B = new double[4];

    private static int pushRawVertex(int write, double wx, double wy, double wz,
                                     float u, float v, float alpha) {
        mul4(VIEW_FLOATS, wx, wy, wz, 1.0D, SCRATCH_A);
        mul4(PROJECTION_FLOATS, SCRATCH_A[0], SCRATCH_A[1], SCRATCH_A[2], SCRATCH_A[3], SCRATCH_B);
        
        double clipZ = depthAlpha * SCRATCH_B[2] + depthBeta * SCRATCH_B[3];
        RAW[write++] = (float) SCRATCH_B[0];
        RAW[write++] = (float) SCRATCH_B[1];
        RAW[write++] = (float) clipZ;
        RAW[write++] = (float) SCRATCH_B[3];
        RAW[write++] = u;
        RAW[write++] = v;
        RAW[write++] = alpha;
        return write;
    }

    
    private static void drawRaw(Minecraft mc, int vertices) {
        if (!ensureProgram()) {
            return;
        }
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int previousTexture2 = 0;

        try {
            int fbWidth = Math.max(1, mc.getWindow().getWidth());
            int fbHeight = Math.max(1, mc.getWindow().getHeight());
            updateGpuDepth(mc, fbWidth, fbHeight);
            
            textureId = mc.getTextureManager().getTexture(TEXTURE).getId();
            
            
            
            
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_CULL_FACE);

            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, RAW, GL15.GL_DYNAMIC_DRAW);

            GL20.glUniform1f(uBrightness, brightness);
            GL20.glUniform1i(uDebug, 0);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
            GL20.glUniform1i(uTexture, 0);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, gpuDepthActive ? depthTex : 0);
            GL20.glUniform1i(uDepth, 1);
            GL20.glUniform2f(uScreen, (float) fbWidth, (float) fbHeight);
            GL20.glUniform1i(uUseDepth, gpuDepthActive ? 1 : 0);
            
            
            int pilotDepth = (mc.options == null || mc.options.getCameraType().isFirstPerson())
                    ? -1 : dev.local.elytraflightfx.client.AfterburnerFx.peekPilotDepth();
            lastPilotDepthId = pilotDepth;
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            previousTexture2 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (pilotDepth > 0) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, pilotDepth);
                GL20.glUniform1i(uPilotDepth, 2);
                GL20.glUniform1i(uPilotUse, 1);
                GL20.glUniform2f(uPilotScreen,
                        (float) Math.max(1, dev.local.elytraflightfx.client.AfterburnerFx.pilotDepthWidth()),
                        (float) Math.max(1, dev.local.elytraflightfx.client.AfterburnerFx.pilotDepthHeight()));
                pilotProjBuffer.clear();
                pilotProjBuffer.put(PROJECTION_FLOATS);
                pilotProjBuffer.flip();
                GL20.glUniformMatrix4fv(uProj, false, pilotProjBuffer);
            } else {
                GL20.glUniform1i(uPilotUse, 0);
            }

            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertices);
            lastDrawnVertices = vertices;
            lastGlError = GL11.glGetError();
            if (!loggedFirstDraw) {
                loggedFirstDraw = true;
                selfTestMarker(mc, vertices);
            }
        } finally {
            if (uPilotUse >= 0) {
                GL20.glUniform1i(uPilotUse, 0);
            }
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture2);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            GL11.glDepthMask(depthMask);
            if (depthWasEnabled) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            } else {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            if (blendWasEnabled) {
                GL11.glEnable(GL11.GL_BLEND);
            } else {
                GL11.glDisable(GL11.GL_BLEND);
            }
            if (cullWasEnabled) {
                GL11.glEnable(GL11.GL_CULL_FACE);
            } else {
                GL11.glDisable(GL11.GL_CULL_FACE);
            }
            
            RenderSystem.setShader(() -> null);
        }
    }

    







    public static int requestSceneDepth(Minecraft mc) {
        if (mc == null || mc.level == null) {
            return -1;
        }
        int width = mc.getWindow().getWidth();
        int height = mc.getWindow().getHeight();
        if (width <= 0 || height <= 0) {
            return -1;
        }
        try {
            updateGpuDepth(mc, width, height);
        } catch (Throwable t) {
            return -1;
        }
        return gpuDepthActive ? depthTex : -1;
    }

    
    private static long effectDepthCacheUntilNanos;
    private static long effectDepthLogMs;

    






    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public void onCaptureEffectDepth(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        try {
            int width = Math.max(1, mc.getWindow().getWidth());
            int height = Math.max(1, mc.getWindow().getHeight());
            updateGpuDepth(mc, width, height);
            
            effectDepthCacheUntilNanos = System.nanoTime() + 40_000_000L;
        } catch (Throwable ignored) {
            
        }
        if (System.currentTimeMillis() - effectDepthLogMs > 5000L) {
            effectDepthLogMs = System.currentTimeMillis();
            String grid = "";
            try {
                if (depthSourceFbo >= 0) {
                    grid = " vals=" + gridString(readDepthValues(depthSourceFbo,
                            Math.max(1, mc.getWindow().getWidth()), Math.max(1, mc.getWindow().getHeight())));
                }
            } catch (Throwable ignored) {
            }
            syncLog("effect_depth active=" + (gpuDepthActive ? 1 : 0) + " src=" + depthSourceFbo
                    + " size=" + depthW + "x" + depthH + " iris=" + (irisShaderPackInUse() ? 1 : 0)
                    + " blitErr=" + lastDepthBlitError + grid
                    + " " + probePilotDepthCopy(mc));
        }
    }

    
    public static boolean effectDepthActive() {
        return gpuDepthActive;
    }

    







    public static int requestEffectSceneDepth(Minecraft mc) {
        long now = System.nanoTime();
        if (now < effectDepthCacheUntilNanos) {
            return gpuDepthActive ? depthTex : -1;
        }
        int texture = requestSceneDepth(mc);
        effectDepthCacheUntilNanos = System.nanoTime() + 2_000_000L;
        return texture;
    }

    
    public static int effectDepthWidth() {
        return Math.max(1, depthW);
    }

    
    public static int effectDepthHeight() {
        return Math.max(1, depthH);
    }

    




    public static boolean lineOfSightBlocked(Minecraft mc, net.minecraft.world.phys.Vec3 from,
                                             net.minecraft.world.phys.Vec3 to) {
        if (mc == null || mc.level == null || mc.player == null || from == null || to == null) {
            return false;
        }
        net.minecraft.world.phys.Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 0.25D) {
            return false;
        }
        
        
        net.minecraft.world.phys.Vec3 end = to.subtract(delta.scale(Math.min(2.0D, length * 0.10D) / length));
        net.minecraft.world.phys.HitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(from, end,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
        return hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    
    
    
    
    
    
    private static int fxDepthFbo = -1;
    private static int fxDepthTex = -1;
    private static int fxDepthW;
    private static int fxDepthH;
    private static int fxScreenW;
    private static int fxScreenH;
    private static boolean fxDepthValid;
    private static boolean fxDepthKnownGood;
    private static int fxDepthCountdown;
    private static long fxDepthLogMs;

    private static void destroyFxDepthTarget() {
        if (fxDepthFbo != -1) {
            GL30.glDeleteFramebuffers(fxDepthFbo);
            fxDepthFbo = -1;
        }
        if (fxDepthTex != -1) {
            GL11.glDeleteTextures(fxDepthTex);
            fxDepthTex = -1;
        }
        fxDepthValid = false;
        fxDepthKnownGood = false;
        fxDepthW = 0;
        fxDepthH = 0;
    }

    private static boolean ensureFxDepthTarget(int width, int height) {
        if (fxDepthFbo != -1 && fxDepthW == width && fxDepthH == height) {
            return true;
        }
        destroyFxDepthTarget();
        fxDepthW = width;
        fxDepthH = height;
        fxDepthTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, fxDepthTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 0x884C, GL11.GL_NONE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        fxDepthFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fxDepthFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, fxDepthTex, 0);
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            LOG.error("[projectmach] effect depth target incomplete: {}", status);
            destroyFxDepthTarget();
            return false;
        }
        fxDepthCountdown = 0;
        return true;
    }

    
    private static float[] readDepthGrid(int framebuffer, int width, int height) {
        float[] values = new float[25];
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            int index = 0;
            for (int row = 0; row < 5; ++row) {
                int y = Math.max(0, Math.min(height - 1, (int) ((row + 0.5) * height / 5.0)));
                for (int column = 0; column < 5; ++column) {
                    int x = Math.max(0, Math.min(width - 1, (int) ((column + 0.5) * width / 5.0)));
                    depthPixelBuffer.clear();
                    GL11.glReadPixels(x, y, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT,
                            depthPixelBuffer);
                    values[index++] = depthPixelBuffer.get(0);
                }
            }
        } catch (Throwable t) {
            java.util.Arrays.fill(values, 1.0F);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        }
        return values;
    }

    






    public static void captureOcclusionDepth(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }
        try {
            int[] viewport = new int[4];
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            int width = viewport[2] > 0 ? viewport[2] : mc.getWindow().getWidth();
            int height = viewport[3] > 0 ? viewport[3] : mc.getWindow().getHeight();
            if (width <= 0 || height <= 0) {
                return;
            }
            int drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            if (drawFbo < 0) {
                fxDepthValid = false;
                return;
            }
            if (!ensureFxDepthTarget(width, height)) {
                return;
            }
            fxScreenW = width;
            fxScreenH = height;
            if (--fxDepthCountdown <= 0) {
                fxDepthCountdown = fxDepthValid ? 120 : 20;
                float[] values = readDepthGrid(drawFbo, width, height);
                int real = 0;
                boolean broken = false;
                for (float value : values) {
                    if (value < 0.9F) {
                        broken = true;
                    } else if (value < 0.99999F) {
                        ++real;
                    }
                }
                boolean wasValid = fxDepthValid;
                if (broken) {
                    fxDepthValid = false;
                    fxDepthKnownGood = false;
                } else if (real >= 2) {
                    
                    
                    boolean pilot = depthHoldsPilot(mc, drawFbo, width, height);
                    fxDepthValid = pilot;
                    fxDepthKnownGood = pilot;
                } else if (!fxDepthKnownGood) {
                    fxDepthValid = false;
                }
                long now = System.currentTimeMillis();
                if ((wasValid != fxDepthValid || real >= 2) && now - fxDepthLogMs > 15000L) {
                    fxDepthLogMs = now;
                    LOG.info("[projectmach] effect depth draw={} {}x{} valid={} pilot={} real={} vals={}",
                            drawFbo, width, height, fxDepthValid ? 1 : 0,
                            depthHoldsPilot(mc, drawFbo, width, height) ? 1 : 0, real,
                            gridString(values));
                }
            }
            if (!fxDepthValid) {
                return;
            }
            int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, drawFbo);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fxDepthFbo);
                GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height,
                        GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
                if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                    fxDepthValid = false;
                    fxDepthKnownGood = false;
                }
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
            }
        } catch (Throwable t) {
            fxDepthValid = false;
            fxDepthKnownGood = false;
        }
    }

    







    private static boolean depthHoldsPilot(Minecraft mc, int framebuffer, int width, int height) {
        try {
            net.minecraft.client.Camera camera = mc.gameRenderer.getMainCamera();
            net.minecraft.world.phys.Vec3 camPos = camera.getPosition();
            net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(1.0F);
            double bodyDistance = camPos.distanceTo(eye);
            if (bodyDistance < 0.5D || bodyDistance > 64.0D) {
                return false;
            }
            org.joml.Matrix4f projection = RenderSystem.getProjectionMatrix();
            float m22 = projection.m22();
            float m32 = projection.m32();
            if (Math.abs(m22) < 1.0e-4F || Math.abs(m32) < 1.0e-6F) {
                return false;
            }
            int hits = 0;
            int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
                for (int row = -1; row <= 1; ++row) {
                    for (int column = -1; column <= 1; ++column) {
                        int x = Math.max(0, Math.min(width - 1, width / 2 + column * width / 12));
                        int y = Math.max(0, Math.min(height - 1, height / 2 + row * height / 12));
                        depthPixelBuffer.clear();
                        GL11.glReadPixels(x, y, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT,
                                depthPixelBuffer);
                        float sample = depthPixelBuffer.get(0);
                        if (sample >= 0.99999F) {
                            continue;
                        }
                        float zNdc = sample * 2.0F - 1.0F;
                        float denominator = zNdc + m22;
                        if (Math.abs(denominator) < 1.0e-6F) {
                            continue;
                        }
                        double distance = m32 / denominator;
                        if (Math.abs(distance - bodyDistance) < 2.5D) {
                            ++hits;
                        }
                    }
                }
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            }
            return hits >= 2;
        } catch (Throwable t) {
            return false;
        }
    }

    
    public static int occlusionDepthTexture() {
        return fxDepthValid ? fxDepthTex : -1;
    }

    
    public static int occlusionScreenWidth() {
        return fxScreenW > 0 ? fxScreenW : 1;
    }

    public static int occlusionScreenHeight() {
        return fxScreenH > 0 ? fxScreenH : 1;
    }

    






    private static void updateGpuDepth(Minecraft mc, int width, int height) {
        boolean shaderPack = irisShaderPackInUse();
        if (shaderPack != depthSourceIris) {
            
            depthSourceIris = shaderPack;
            depthSourceFbo = -1;
            depthCheckCountdown = 0;
            allOneStreak = 0;
            depthKnownGood = false;
        }
        int mainFbo = -1;
        try {
            mainFbo = mc.getMainRenderTarget().frameBufferId;
        } catch (Throwable ignored) {
            mainFbo = -1;
        }

        if (depthFbo == -1 || depthW != width || depthH != height) {
            destroyDepthTarget();
            depthW = width;
            depthH = height;
            depthTex = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                    GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 0x884C, GL11.GL_NONE);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

            depthFbo = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, depthFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                    GL11.GL_TEXTURE_2D, depthTex, 0);
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                LOG.error("[projectmach] contrail depth target incomplete: {}", status);
                destroyDepthTarget();
                return;
            }
            depthCheckCountdown = 0;
        }

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        
        
        
        
        if (--depthCheckCountdown <= 0) {
            
            
            depthCheckCountdown = gpuDepthActive ? 120 : 40;
            int[] candidates = {previousDraw, mainFbo};
            int chosen = -1;
            boolean seenReal = false;
            boolean seenImplausible = false;
            boolean allOne = true;
            StringBuilder diag = new StringBuilder();
            for (int i = 0; i < candidates.length; ++i) {
                int candidate = candidates[i];
                if (candidate < 0 || (i == 1 && candidate == candidates[0])) {
                    continue;
                }
                float[] values = readDepthValues(candidate, width, height);
                int real = 0;
                boolean broken = false;
                for (float value : values) {
                    if (value < 0.9F) {
                        broken = true;
                    } else if (value < 0.99999F) {
                        ++real;
                    }
                }
                if (diag.length() > 0) {
                    diag.append(' ');
                }
                diag.append(candidate).append(':').append(gridString(values));
                if (!broken) {
                    allOne &= real == 0;
                    if (real > 0) {
                        seenReal = true;
                        if (chosen < 0) {
                            chosen = candidate;
                        }
                    }
                } else {
                    seenImplausible = true;
                }
            }
            diagnosticCountdown = (diagnosticCountdown + 1) % 600;
            if ((diagnosticCountdown == 0 || chosen != depthSourceFbo)
                    && (seenReal || seenImplausible || diag.length() > 0)) {
                LOG.info("[projectmach] contrail depth diag iris={} draw={} main={} candidates=[{}] chosen={}",
                        shaderPack ? 1 : 0, previousDraw, mainFbo, diag, chosen);
            }
            if (System.currentTimeMillis() - depthSyncLogMs > 10000L) {
                depthSyncLogMs = System.currentTimeMillis();
                syncLog("depth diag iris=" + (shaderPack ? 1 : 0) + " draw=" + previousDraw + " main=" + mainFbo
                        + " chosen=" + chosen + " dg=" + (gpuDepthActive ? 1 : 0) + " vals=" + diag);
            }
            if (chosen >= 0) {
                depthSourceFbo = chosen;
                gpuDepthActive = true;
                depthKnownGood = true;
                allOneStreak = 0;
            } else if (allOne && !seenImplausible) {
                if (depthKnownGood && depthSourceFbo >= 0) {
                    
                    
                    
                    allOneStreak = 0;
                } else {
                    allOneStreak = Math.min(8, allOneStreak + 1);
                    if (allOneStreak >= 3) {
                        depthSourceFbo = -1;
                        gpuDepthActive = false;
                    }
                }
            } else {
                depthSourceFbo = -1;
                gpuDepthActive = false;
                depthKnownGood = false;
            }
        }

        int sourceFbo = depthSourceFbo >= 0 ? depthSourceFbo : previousDraw;
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, sourceFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthFbo);
            
            
            
            while (GL11.glGetError() != GL11.GL_NO_ERROR) {
                
            }
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height,
                    GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            int blitError = GL11.glGetError();
            lastDepthBlitError = blitError;
            if (blitError != GL11.GL_NO_ERROR) {
                gpuDepthActive = false;
                depthSourceFbo = -1;
            }
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
        }
    }

    





    private static float[] readDepthValues(int framebuffer, int width, int height) {
        float[] values = new float[9];
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            int[] xs = {width / 2, width / 4, (3 * width) / 4, width / 2, width / 8, (7 * width) / 8,
                width / 8, width / 4, (3 * width) / 4};
            int[] ys = {height / 2, height / 2, height / 2, height / 4, height / 4, height / 4,
                height / 8, height / 8, height / 8};
            for (int i = 0; i < values.length; ++i) {
                depthPixelBuffer.clear();
                GL11.glReadPixels(xs[i], ys[i], 1, 1, GL11.GL_DEPTH_COMPONENT,
                        GL11.GL_FLOAT, depthPixelBuffer);
                values[i] = depthPixelBuffer.get(0);
            }
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        }
        return values;
    }

    private static String gridString(float[] values) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.length; ++i) {
            if (i > 0) {
                out.append('/');
            }
            out.append(String.format("%.4f", values[i]));
        }
        return out.toString();
    }

    




    private static String probePilotDepthCopy(Minecraft mc) {
        try {
            if (mc.player == null || mc.gameRenderer == null
                    || mc.options == null || !mc.options.getCameraType().isMirrored()) {
                return "pilot=cam";
            }
            int dfbo = depthSourceFbo;
            if (dfbo < 0) {
                return "pilot=nofbo";
            }
            org.joml.Matrix4f projection = RenderSystem.getProjectionMatrix();
            float m22 = projection.m22();
            float m32 = projection.m32();
            net.minecraft.world.phys.Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
            net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(1.0F);
            double expected = cameraPos.distanceTo(eye);
            org.joml.Matrix3f inverseView = new org.joml.Matrix3f(RenderSystem.getInverseViewRotationMatrix());
            org.joml.Vector3f forward = inverseView.transform(new org.joml.Vector3f(0.0F, 0.0F, -1.0F));
            org.joml.Vector3f camUp = inverseView.transform(new org.joml.Vector3f(0.0F, 1.0F, 0.0F));
            org.joml.Vector3f camRight = inverseView.transform(new org.joml.Vector3f(1.0F, 0.0F, 0.0F));
            net.minecraft.world.phys.Vec3 rel = eye.subtract(cameraPos);
            float alongForward = (float) (rel.x * forward.x + rel.y * forward.y + rel.z * forward.z);
            if (alongForward <= 0.2F) {
                return "pilot=behind";
            }
            org.joml.Vector4f clip = projection.transform(new org.joml.Vector4f(
                    (float) (rel.x * camRight.x + rel.y * camRight.y + rel.z * camRight.z),
                    (float) (rel.x * camUp.x + rel.y * camUp.y + rel.z * camUp.z),
                    -alongForward, 1.0F), new org.joml.Vector4f());
            if (clip.w <= 1.0e-4F) {
                return "pilot=clip";
            }
            int width = Math.max(1, mc.getWindow().getWidth());
            int height = Math.max(1, mc.getWindow().getHeight());
            int px = (int) (((clip.x / clip.w) * 0.5F + 0.5F) * width);
            int py = (int) (((clip.y / clip.w) * 0.5F + 0.5F) * height);
            int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            float best = Float.NaN;
            try {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, dfbo);
                int step = Math.max(1, width / 64);
                for (int row = -1; row <= 1; row++) {
                    for (int column = -1; column <= 1; column++) {
                        depthPixelBuffer.clear();
                        GL11.glReadPixels(Math.max(0, Math.min(width - 1, px + column * step)),
                                Math.max(0, Math.min(height - 1, py + row * step)), 1, 1,
                                GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depthPixelBuffer);
                        float sample = depthPixelBuffer.get(0);
                        if (sample >= 0.99999F) {
                            continue;
                        }
                        float zNdc = sample * 2.0F - 1.0F;
                        float denominator = zNdc + m22;
                        if (Math.abs(denominator) < 1.0e-6F) {
                            continue;
                        }
                        float distance = (float) (m32 / denominator);
                        if (Float.isNaN(best) || Math.abs(distance - expected) < Math.abs(best - expected)) {
                            best = distance;
                        }
                    }
                }
            } finally {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            }
            return "pilot=" + (Float.isNaN(best) ? "no" : String.format(java.util.Locale.ROOT, "%.2f", best))
                    + " eye=" + String.format(java.util.Locale.ROOT, "%.2f", expected);
        } catch (Throwable t) {
            return "pilot=err";
        }
    }

    private static void destroyDepthTarget() {
        if (depthFbo != -1) {
            GL30.glDeleteFramebuffers(depthFbo);
            depthFbo = -1;
        }
        if (depthTex != -1) {
            GL11.glDeleteTextures(depthTex);
            depthTex = -1;
        }
        depthW = -1;
        depthH = -1;
        depthSourceFbo = -1;
        gpuDepthActive = false;
    }

    




    private static void selfTestMarker(Minecraft mc, int mainVertices) {
        try {
            float[] marker = new float[]{
                    -0.9F, 0.7F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F,
                    -0.7F, 0.7F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F,
                    -0.7F, 0.9F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F,
                    -0.9F, 0.7F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F,
                    -0.7F, 0.9F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F,
                    -0.9F, 0.9F, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F,
            };
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, marker, GL15.GL_DYNAMIC_DRAW);
            GL20.glUniform1i(uDebug, 1);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            GL20.glUniform1i(uDebug, 0);
            int w = mc.getWindow().getWidth();
            int h = mc.getWindow().getHeight();
            int px = Math.max(0, Math.min(w - 1, (int) (0.1D * w)));
            int py = Math.max(0, Math.min(h - 1, (int) (0.9D * h)));
            readPixelBuffer.clear();
            GL11.glReadPixels(px, py, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, readPixelBuffer);
            int r = readPixelBuffer.get(0) & 0xFF;
            int g = readPixelBuffer.get(1) & 0xFF;
            int b = readPixelBuffer.get(2) & 0xFF;
            int a = readPixelBuffer.get(3) & 0xFF;
            lastGlError = GL11.glGetError();
            float ndcZ = RAW[3] != 0.0F ? RAW[2] / RAW[3] : 0.0F;
            
            String depthSample = readDepthProbe(mc, w, h);
            LOG.info("[projectmach] contrail raw first draw verts={} cam={} iris={} err={} selftest=({},{},{},{}) ndcZ={} depth={} pilotDepth={}",
                    mainVertices, mc.options.getCameraType().name(), irisShaderPackInUse() ? 1 : 0,
                    lastGlError, r, g, b, a, String.format("%.5f", ndcZ), depthSample, lastPilotDepthId);
        } catch (Throwable th) {
            LOG.error("[projectmach] contrail raw self test failed", th);
            lastGlError = -1;
        }
    }

    
    private static String readDepthProbe(Minecraft mc, int w, int h) {
        try {
            java.nio.FloatBuffer buffer = org.lwjgl.BufferUtils.createFloatBuffer(3);
            int[] xs = {w / 2, w / 2, w / 4};
            int[] ys = {h / 2, Math.max(1, h / 8), Math.max(1, h / 4)};
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < xs.length; ++i) {
                buffer.clear();
                GL11.glReadPixels(xs[i], ys[i], 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, buffer);
                if (i > 0) {
                    out.append('/');
                }
                out.append(String.format("%.5f", buffer.get(0)));
            }
            return out.toString();
        } catch (Throwable t) {
            return "err";
        }
    }

    private static boolean ensureProgram() {
        if (program != -1) {
            return true;
        }
        if (rawBroken) {
            return false;
        }
        try {
            int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SOURCE);
            int fragment = compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SOURCE);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "aClip");
            GL20.glBindAttribLocation(program, 1, "aUv");
            GL20.glBindAttribLocation(program, 2, "aAlpha");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
            }
            GL20.glDeleteShader(vertex);
            GL20.glDeleteShader(fragment);

            uTexture = GL20.glGetUniformLocation(program, "uTex");
            uBrightness = GL20.glGetUniformLocation(program, "uBrightness");
            uDebug = GL20.glGetUniformLocation(program, "uDebug");
            uDepth = GL20.glGetUniformLocation(program, "uDepth");
            uScreen = GL20.glGetUniformLocation(program, "uScreen");
            uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
            uPilotDepth = GL20.glGetUniformLocation(program, "uPilotDepth");
            uPilotUse = GL20.glGetUniformLocation(program, "uPilotUse");
            uPilotScreen = GL20.glGetUniformLocation(program, "uPilotScreen");
            uProj = GL20.glGetUniformLocation(program, "uProj");
            readPixelBuffer = org.lwjgl.BufferUtils.createByteBuffer(4);
            depthPixelBuffer = org.lwjgl.BufferUtils.createFloatBuffer(4);

            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            int stride = RAW_FLOATS_PER_VERTEX * Float.BYTES;
            GL20.glVertexAttribPointer(0, 4, GL11.GL_FLOAT, false, stride, 0L);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, stride, 4L * Float.BYTES);
            GL20.glEnableVertexAttribArray(1);
            GL20.glVertexAttribPointer(2, 1, GL11.GL_FLOAT, false, stride, 6L * Float.BYTES);
            GL20.glEnableVertexAttribArray(2);
            GL30.glBindVertexArray(0);

            textureId = Minecraft.getInstance().getTextureManager().getTexture(TEXTURE).getId();
            LOG.info("[projectmach] contrail raw shader compiled (program {}, texture {})", program, textureId);
            return true;
        } catch (Throwable t) {
            rawBroken = true;
            LOG.error("[projectmach] contrail raw shader failed", t);
            return false;
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private static double sizeAt(double base, double ageSec) {
        return base * Math.pow(1.0D + GROWTH * ageSec, GROW_POW);
    }

    








    private static double physicalFalloff(double distance, double reference, double range, double exponent) {
        if (distance <= reference) {
            return 1.0D;
        }
        double spread = reference / distance;
        double nearness = Math.max(0.0D, Math.min(1.0D, 1.0D - distance / range));
        
        
        double edge = smoothstep(0.0D, 0.25D, nearness);
        return Math.pow(spread, exponent) * edge;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private static float hash(int seed, int salt) {
        int h = seed * 0x9E3779B1 + salt * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (float) (h & 0xFFFFFF) / 16777216.0F;
    }

    private static boolean irisShaderPackInUse() {
        if (!irisLookedUp) {
            irisLookedUp = true;
            try {
                Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object api = apiClass.getMethod("getInstance").invoke(null);
                Method method = apiClass.getMethod("isShaderPackInUse");
                irisApiInstance = api;
                irisShaderPackInUse = method;
            } catch (Throwable ignored) {
                irisApiInstance = null;
                irisShaderPackInUse = null;
            }
        }
        if (irisApiInstance == null || irisShaderPackInUse == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(irisShaderPackInUse.invoke(irisApiInstance));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void probeIfDue(Minecraft mc, boolean emitting) {
        if (lastProbeTick >= 0L && tick - lastProbeTick < 100L) {
            return;
        }
        lastProbeTick = tick;
        LocalPlayer player = mc.player;
        String ralt = player == null ? "-" : String.format("%.0f", radarAltitude(player));
        String groundHeight = "-";
        if (player != null) {
            BlockPos camPos = BlockPos.containing(player.getX(), player.getY(), player.getZ());
            if (mc.level != null && mc.level.hasChunkAt(camPos)) {
                groundHeight = Integer.toString(mc.level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING, camPos.getX(), camPos.getZ()));
            }
        }
        MachProbe.event("contrail", "points=" + count
                + " length=" + String.format("%.0f", lastProbeLength)
                + " quads=" + lastProbeQuads
                + " drawMs=" + String.format("%.2f", lastProbeDrawMs)
                + " emit=" + (emitting ? 1 : 0)
                + " life=" + String.format("%.0f", lifetimeSeconds())
                + " gap=" + String.format("%.0f", FxConfig.CONTRAIL_START_GAP.get())
                + " minAlt=" + String.format("%.0f", FxConfig.CONTRAIL_MIN_ALTITUDE.get())
                + " occlOn=" + (frameOccludeTerrain ? 1 : 0)
                + " dg=" + (gpuDepthActive ? 1 : 0)
                + " occl=" + lastProbeOccluded
                + " rt=" + lastProbeRemotePoints
                + " dh=" + (DhCompat.isAvailable() ? 1 : 0)
                + " dhq=" + lastProbeDhQueries
                + " dho=" + lastProbeDhOccluded
                + " gy=" + (player == null ? "-" : String.format("%.0f", player.getY()))
                + " gh=" + groundHeight
                + " ralt=" + ralt
                + " iris=" + (irisShaderPackInUse() ? 1 : 0)
                + " cam=" + mc.options.getCameraType().name()
                + " drawn=" + lastDrawnVertices
                + " err=" + lastGlError
                + " fps=" + mc.getFps());
    }
}

