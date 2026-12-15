package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;










public class ClientFxHandler {

    
    private static boolean apiFlyingLast;
    private static int apiStageLast;


    
    private static int decelVapourDelay = -1;
    private static int decelVapourStep = -1;
    private static int lastStage;
    
    private static int transonicDelay = -1;
    private static int transonicStep = -1;

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    
    private static final java.util.Random CLOUD_RANDOM = new java.util.Random();
    
    private static WindLoopSound flameRoar;


    private static volatile float fovMultiplier = 1.0F;
    
    private static volatile float fovMultiplierPrev = 1.0F;
    private static volatile float shakeAmplitude = 0.0F;
    
    private static final int OD_FOV_TICKS = 5 * 20;
    





    private static final double OD_FOV_PEAK = 2.10D;
    
    private static final float OD_BUZZ_MULT = 2.20F;
    private static boolean wasBurningFov;
    private static float odFovFrom = 1.0F;
    private static volatile float shakePunch = 0.0F;
    
    private static volatile float odReleaseShake = 0.0F;
    private static int odReleaseShakeTicks;
    private static final int OD_RELEASE_SHAKE_TICKS = 60;
    private static final float OD_RELEASE_SHAKE_HIGH = 2.40F;
    private static final float OD_RELEASE_SHAKE_LOW = 0.45F;
    
    private static volatile float crossingPunch = 0.0F;
    private static volatile float shakeSpeed = 1.0F;
    private static volatile float intensityNow = 0.0F;
    private static volatile boolean overStartNow = false;
    private static volatile long boomTick = -1L;

    
    private int fovReleaseTick = -1;
    
    private float fovSpeed;
    
    private float fovReleaseFrom;
    
    private int lastStageForFov;

    private WindLoopSound windSound;
    private int windPitchVersion = -1;
    private int windDelayTicks = 0;
    private int lastTier = -1;

    





    public static float getChargeProgress() {
        if (Stage3Sequence.getState() != Stage3Sequence.COUNTDOWN) {
            return 0.0F;
        }
        int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
        int left = Stage3Sequence.countdownTicksLeft();
        return Math.max(0.0F, Math.min(1.0F, 1.0F - left / (float) total));
    }
    public static float getFovMultiplier() {        return fovMultiplier;
    }

    
    public static float getFovMultiplierPrev() {
        return fovMultiplierPrev;
    }

    public static float getShakeAmplitude() {
        return shakeAmplitude;
    }


    
    public static float getShakePunch() {
        return shakePunch;
    }

    




    public static float getOverdriveBuzz() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || DabrBoost.getStage() != DabrBoost.STAGE3) {
            return 0.0F;
        }
        if (!odShakeEnabled()) {
            return 0.0F;
        }
        return 0.055F;
    }

    





    public static float getOdReleaseShake() {
        return odReleaseShake;
    }

    




    public static boolean odShakeEnabled() {
        return FxConfig.SPEC.isLoaded() && cfgBool(FxConfig.OD_SHAKE, false);
    }

    
    public static float getCrossingPunch() {
        return crossingPunch;
    }
    public static float getShakeSpeed() {
        return shakeSpeed;
    }

    public static float getIntensity() {
        return intensityNow;
    }

    public static boolean isOverStart() {
        return overStartNow;
    }

    public static float getSecondsSinceBoom() {
        if (boomTick < 0L) {
            return -1.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return -1.0F;
        }
        return (mc.level.getGameTime() - boomTick) / 20.0F;
    }

    
    public static void triggerBoom(int stage) {
        ClientFxHandler handler = INSTANCE;
        if (handler != null) {
            handler.doBoom(stage);
        }
    }

    



    public static void triggerBoostBoom() {
        ClientFxHandler handler = INSTANCE;
        if (handler != null) {
            handler.doBoom(DabrBoost.STAGE2);
        }
    }

    



    private static int crossingSuppressTicks;

    public static void suppressMachCrossing(int ticks) {
        crossingSuppressTicks = Math.max(crossingSuppressTicks, ticks);
    }

    
    public static void adoptWindLoop(WindLoopSound loop) {
        if (INSTANCE != null) {
            INSTANCE.windSound = loop;
        }
    }

    
    private static double lastSpeed;
    private static boolean machArmed = true;
    private static long lastMachBoomTick = Long.MIN_VALUE;
    private static long lastPreFlashTick = Long.MIN_VALUE;
    








    private static final float IGNITION_CROSSING_GUARD = 0.5F;

    private static volatile ClientFxHandler INSTANCE;

    public ClientFxHandler() {
        INSTANCE = this;
    }

    
    private static float crossingBoomGain() {
        return (float) cfgDouble(FxConfig.CROSSING_BOOM_VOLUME, 1.0D)
                * (float) cfgDouble(FxConfig.MASTER_VOLUME, 1.0D);
    }
    private void doBoom(int stage) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        
        if (stage >= DabrBoost.STAGE3) {
            return;
        }

        if (stage == DabrBoost.STAGE2) {
            
            
            RawMeteorRenderer.triggerVapour(0.85F, 0.22F, 1.0F);
        }

        if (cfgBool(FxConfig.ENABLE_SONIC_BOOM, true) && cfgBool(FxConfig.ENABLE_SOUND, true)) {
            
            
            float master = (float) cfgDouble(FxConfig.MASTER_VOLUME, 1.0D);
            if (stage >= DabrBoost.STAGE3) {
                playBoom(ElytraFlightFx.BOOM_STAGE3.get(),
                        (float) cfgDouble(FxConfig.STAGE3_BOOM_VOLUME, 8.0D) * master, 0.85F);
            } else if (stage >= DabrBoost.STAGE2) {
                
                playBoom(ElytraFlightFx.BOOM_STAGE2.get(),
                        (float) cfgDouble(FxConfig.BOOM_VOLUME_STAGE2, 6.0D) * master
                                * (float) cfgDouble(FxConfig.BOOST_BOOM_VOLUME, 1.0D), 1.0F);
                sendObserverCue(2);
            } else {
                playBoom(ElytraFlightFx.BOOM_STAGE1.get(),
                        (float) cfgDouble(FxConfig.BOOM_VOLUME_STAGE1, 2.0D) * master
                                * (float) cfgDouble(FxConfig.BOOST_BOOM_VOLUME, 1.0D), 1.0F);
                sendObserverCue(1);
            }
        }

        boomTick = mc.level == null ? -1L : mc.level.getGameTime();

        
        
        if (stage >= DabrBoost.STAGE3) {
            shakePunch = odShakeEnabled() ? (float) cfgDouble(FxConfig.PUNCH_STAGE3, 12.0D) : 0.0F;
        } else if (stage >= DabrBoost.STAGE2) {
            shakePunch = (float) cfgDouble(FxConfig.PUNCH_STAGE2, 5.0D);
        } else {
            shakePunch = (float) cfgDouble(FxConfig.PUNCH_STAGE1, 2.5D);
        }

        
        
        
        if (stage == DabrBoost.STAGE1) {
            RawMeteorRenderer.triggerVapour(0.75F, 0.20F, 0.75F);
        }

        
        if (stage >= DabrBoost.STAGE2) {
            if (windSound != null) {
                windSound.fadeOutQuick();
                windSound = null;
            }
            windDelayTicks = stage >= DabrBoost.STAGE3
                    ? cfgInt(FxConfig.STAGE3_WIND_DELAY, 45)
                    : cfgInt(FxConfig.STAGE2_WIND_DELAY, 40);
        }
    }

    
    private static void tickApiBridge(LocalPlayer player, int stage) {
        boolean flying = player != null && RealisticFlight.isRealisticFlying(player);
        if (flying != apiFlyingLast) {
            apiFlyingLast = flying;
            if (player != null) {
                if (flying) {
                    dev.local.elytraflightfx.api.ProjectMachApi.notifyFlightStart(player);
                } else {
                    dev.local.elytraflightfx.api.ProjectMachApi.notifyFlightStop(player);
                }
            }
        }
        if (stage != apiStageLast) {
            apiStageLast = stage;
            if (player != null) {
                dev.local.elytraflightfx.api.ProjectMachApi.notifyStageChange(player, stage);
            }
        }
    }

    




    private static void traceFlight(Minecraft mc, LocalPlayer player, int stage, double speed) {
        if (player == null || mc.level == null || !player.isFallFlying()
                || !cfgBool(FxConfig.ENABLE_DEBUG, false) || mc.level.getGameTime() % 5L != 0L) {
            return;
        }
        LOG.info("[projectmach] flight_trace stage={} spd={} fov={}/{} want={} shake={} roll={} zoom={} cam={}",
                stage,
                String.format(java.util.Locale.ROOT, "%.2f", speed),
                String.format(java.util.Locale.ROOT, "%.3f", fovMultiplierPrev),
                String.format(java.util.Locale.ROOT, "%.3f", fovMultiplier),
                String.format(java.util.Locale.ROOT, "%.3f", fovAtSpeed(speed)),
                String.format(java.util.Locale.ROOT, "%.3f", shakeAmplitude),
                String.format(java.util.Locale.ROOT, "%.2f", FlightFeel.getCameraRoll(0.0F)),
                String.format(java.util.Locale.ROOT, "%.2f", CameraController.distanceZoom()),
                CameraController.getMode());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        
        if (Minecraft.getInstance().player != null) {
            LocalPlayer tickPlayer = Minecraft.getInstance().player;
            int nowStage = DabrBoost.getStage();
            if (lastStage == DabrBoost.STAGE3 && nowStage != DabrBoost.STAGE3 && decelVapourDelay < 0) {
                decelVapourDelay = 10;
                decelVapourStep = 0;
            }
            lastStage = nowStage;
            tickTransonic(Minecraft.getInstance(), tickPlayer);
            tickDecelVapour(tickPlayer);
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        int stage = DabrBoost.getStage();
        tickApiBridge(player, stage);

        tickCountdownClouds(mc, player);
        updateFlameRoar(mc);

        boolean active = player != null && mc.level != null && player.isFallFlying() && !mc.isPaused()
                && stage != DabrBoost.OFF;
        
        
        
        boolean fovActive = player != null && mc.level != null && !mc.isPaused()
                && ElytraPhysics.wearingUnit(player) && ElytraPhysics.flyingForEffects(player);

        double speed = 0.0D;
        if (active && player != null) {
            Vec3 motion = player.getDeltaMovement();
            speed = motion.length();
        }

        double start = active ? stageStart(stage) : 0.0D;
        double full = active ? Math.max(start + 0.05D, stageFull(stage)) : 0.0D;
        double span = full - start;

        float intensity = active && span > 0.0D ? (float) clamp01((speed - start) / span) : 0.0F;
        boolean overStart = active && speed >= start;

        intensityNow = overStart ? intensity : 0.0F;
        overStartNow = overStart;

        int tier = !active ? 0 : (stage >= DabrBoost.STAGE2 ? 3 : (overStart ? 2 : 1));
        if (tier != lastTier && cfgBool(FxConfig.ENABLE_DEBUG, false)) {
            LOG.debug("[projectmach] tier {} stage {} speed={} intensity={}",
                    tier, stage, String.format("%.3f", speed), String.format("%.2f", intensity));
            lastTier = tier;
        }

        
        
        if (lastStageForFov == DabrBoost.STAGE3 && stage != DabrBoost.STAGE3) {
            fovReleaseFrom = fovMultiplier;
            fovReleaseTick = 0;
        }
        lastStageForFov = stage;

        updateFov(fovActive, overStart, intensity, stage, speed);
        updateShake(active, overStart, intensity, stage, speed);
        traceFlight(mc, player, stage, speed);
        updateSound(mc, overStart, intensity, stage, speed);
        if (!RawShockwaveRenderer.available()) {
            RawShockwaveRenderer.warmUp();
        }
        detectMachCrossing(mc, player);
        
        
    }

    







    



    public static void onStage3Ignition() {
        ClientFxHandler handler = INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (handler == null || player == null) {
            return;
        }

        
        
        double bonus = odShakeEnabled() ? cfgDouble(FxConfig.BOOM_SHAKE_BONUS, 5.0D) : 0.0D;
        handler.shakePunch = (float) (bonus * 2.4D);
        
        
        odReleaseShakeTicks = OD_RELEASE_SHAKE_TICKS;

        
        
        MachProbe.event("stage3_ignition", "countdown done");
        boomTick = mc.level == null ? -1L : mc.level.getGameTime();
    }

    



    






    private static void detectMachCrossing(Minecraft mc, LocalPlayer player) {
        if (player == null || mc.level == null || !player.isFallFlying()) {
            machArmed = true;
            return;
        }

        double speed = player.getDeltaMovement().length();
        double previous = lastSpeed;
        lastSpeed = speed;

        int stage = DabrBoost.getStage();
        boolean inScope = stage == DabrBoost.STAGE1 || stage == DabrBoost.STAGE2;

        
        
        if (!SurvivalGate.supersonicAllowed()) {
            machArmed = true;
            return;
        }

        
        final double machOne = 17.15D;
        final double releaseBelow = 15.5D;

        if (speed < releaseBelow) {
            machArmed = true;
        }

        long now = mc.level.getGameTime();

        
        
        if (crossingSuppressTicks > 0) {
            crossingSuppressTicks--;
            machArmed = false;
            lastMachBoomTick = now;
            return;
        }

        
        
        
        final double machPre = machOne * 0.99D;
        if (inScope && machArmed && previous < machPre && speed >= machPre) {
            float sinceIgnition = getSecondsSinceBoom();
            boolean quiet = sinceIgnition < 0.0F || sinceIgnition >= IGNITION_CROSSING_GUARD;
            boolean ready = lastPreFlashTick == Long.MIN_VALUE || now - lastPreFlashTick >= 60L;
            if (quiet && ready) {
                lastPreFlashTick = now;
                
                
                machArmed = false;
                lastMachBoomTick = now;
                transonicStep = 1;
                transonicDelay = 1;
                
                
                RawMeteorRenderer.triggerVapour(0.40F, 0.15F, 0.52F);
                crossingPunch = Math.max(crossingPunch,
                        (float) (cfgDouble(FxConfig.PUNCH_CROSSING, 2.25D) * 0.25D));
                LOG.debug("[projectmach] mach 0.99 pre-flash at {}", String.format("%.2f", speed));
                MachProbe.event("mach_preflash", String.format("speed=%.2f", speed));
            }
        }

        if (!inScope || !machArmed || previous >= machOne || speed < machOne) {
            return;
        }

        
        
        
        float sinceBoom = getSecondsSinceBoom();
        if (sinceBoom >= 0.0F && sinceBoom < IGNITION_CROSSING_GUARD) {
            return;
        }

        
        if (lastMachBoomTick != Long.MIN_VALUE && now - lastMachBoomTick < 60L) {
            return;
        }
        machArmed = false;
        lastMachBoomTick = now;

        Vec3 look = player.getLookAngle();
        Vec3 origin = player.position().add(0.0D, 0.35D, 0.0D).add(look.scale(2.5D));

        
        RawMeteorRenderer.triggerVapour(1.0F, 0.22F, 1.0F);
        if (cfgBool(FxConfig.ENABLE_SOUND, true)) {
            playBoom(ElytraFlightFx.BOOM_CROSSING.get(), (float) cfgDouble(FxConfig.BOOM_VOLUME_CROSSING, 2.2D)
                    * crossingBoomGain(), 1.0F);
        }
        sendObserverCue(3);

        
        
        crossingPunch = Math.max(crossingPunch, (float) cfgDouble(FxConfig.PUNCH_CROSSING, 2.25D));

        LOG.info("[projectmach] cruise mach 1 crossing - boom cloud + camera hit");
        MachProbe.event("mach_crossing", String.format("speed=%.2f", speed));
    }

    



    
    private static void tickTransonic(Minecraft mc, LocalPlayer player) {
        if (transonicDelay < 0) {
            return;
        }
        if (transonicDelay > 0) {
            transonicDelay--;
            return;
        }
        if (transonicStep == 1) {
            RawMeteorRenderer.triggerVapour(0.40F, 0.15F, 0.52F);
            shakePunch = Math.max(shakePunch,
                    (float) (cfgDouble(FxConfig.PUNCH_CROSSING, 2.25D) * 0.25D));
            transonicStep = 2;
            transonicDelay = 2;
            return;
        }
        RawMeteorRenderer.triggerVapour(1.0F, 0.22F, 1.0F);
        playBoom(ElytraFlightFx.BOOM_CROSSING.get(),
                (float) cfgDouble(FxConfig.BOOM_VOLUME_CROSSING, 2.2D), 1.0F);
        sendObserverCue(3);
        crossingPunch = Math.max(crossingPunch, (float) cfgDouble(FxConfig.PUNCH_CROSSING, 2.25D));
        transonicStep = -1;
        transonicDelay = -1;
        LOG.info("[projectmach] transonic sequence finished");
        MachProbe.event("mach_sequence", "finished");
    }

    



    private static void tickDecelVapour(LocalPlayer player) {
        if (decelVapourDelay < 0) {
            return;
        }
        if (decelVapourDelay == 0) {
            float sizeMul = (float) cfgDouble(FxConfig.DECEL_CLOUD_SIZE, 1.0D);
            float volMul = (float) cfgDouble(FxConfig.DECEL_CLOUD_VOLUME, 1.0D);
            float base = (float) cfgDouble(FxConfig.BOOM_VOLUME_CROSSING, 2.2D);
            if (decelVapourStep == 0) {
                RawMeteorRenderer.triggerVapour(0.55F, 0.45F, 0.50F * sizeMul);
                
                
                playBoom(ElytraFlightFx.BOOM_CROSSING.get(), base * 0.30F * volMul, 0.78F);
                decelVapourStep = 1;
                decelVapourDelay = 2;
                return;
            }
            RawMeteorRenderer.triggerVapour(0.40F, 0.35F, 0.30F * sizeMul);
            
            playBoom(ElytraFlightFx.BOOM_CROSSING.get(), base * 0.20F * volMul, 0.64F);
            decelVapourDelay = -1;
            decelVapourStep = -1;
            return;
        }
        decelVapourDelay--;
    }

    






    private static void tickCountdownClouds(Minecraft mc, LocalPlayer player) {
        if (player == null || mc.level == null) {
            return;
        }
        if (Stage3Sequence.getState() != Stage3Sequence.COUNTDOWN) {
            return;
        }
        if (Stage3Sequence.countdownTicksLeft() > 20) {
            return;
        }
        if (!cfgBool(FxConfig.ENABLE_VAPOUR, true)) {
            return;
        }
        if (CLOUD_RANDOM.nextFloat() > 0.45F) {
            return;
        }
        float size = 0.14F + CLOUD_RANDOM.nextFloat() * 0.20F;
        RawMeteorRenderer.triggerVapourAround(0.55F, 0.26F, size, 1.7D);
    }

    


    



    private static void updateFlameRoar(Minecraft mc) {
        float ramp = RawMeteorRenderer.getStage3Ramp();
        boolean want = ramp > 0.02F && cfgBool(FxConfig.ENABLE_SOUND, true);
        if (!want) {
            if (flameRoar != null) {
                flameRoar.fadeOut();
                if (flameRoar.isStopped()) {
                    flameRoar = null;
                }
            }
            return;
        }
        if (flameRoar == null) {
            flameRoar = new WindLoopSound(ElytraFlightFx.FLAME_ROAR.get());
            EffectEditMode.playSound(mc.getSoundManager(), flameRoar);
            LOG.info("[projectmach] flame roar started");
        }
        
        
        float roarGain = (float) (cfgDouble(FxConfig.MASTER_VOLUME, 1.0D)
                * cfgDouble(FxConfig.WIND_OD_VOLUME_MULT, 1.0D));
        flameRoar.setTarget(0.30F * ramp * roarGain, 1.0F);
    }


    
    private static final double MACH_ONE = 17.15D;

    







    private static double fovAtSpeed(double speed) {
        double start = cfgDouble(FxConfig.START_SPEED, 5.0D);
        double pushTop = DabrBoost.getStageCeiling(DabrBoost.STAGE1);
        double maxTop = Math.max(pushTop + 0.05D, DabrBoost.getStageCeiling(DabrBoost.STAGE2));
        double overTop = Math.max(maxTop + 0.05D, DabrBoost.getStageCeiling(DabrBoost.STAGE3));
        if (speed <= start || pushTop <= start + 0.05D) {
            return 1.0D;
        }
        if (speed < pushTop) {
            return lerp(1.0D, cfgDouble(FxConfig.PUSH_FOV, 1.45D), (speed - start) / (pushTop - start));
        }
        if (speed < maxTop) {
            return lerp(cfgDouble(FxConfig.PUSH_FOV, 1.45D), cfgDouble(FxConfig.MAX_FOV, 1.75D),
                    (speed - pushTop) / (maxTop - pushTop));
        }
        if (speed < overTop) {
            return lerp(cfgDouble(FxConfig.MAX_FOV, 1.75D), cfgDouble(FxConfig.OVERDRIVE_FOV, 2.42D),
                    (speed - maxTop) / (overTop - maxTop));
        }
        return cfgDouble(FxConfig.OVERDRIVE_FOV, 2.42D);
    }

    
    private static double buzzAtSpeed(double speed) {
        double start = cfgDouble(FxConfig.START_SPEED, 5.0D);
        double pushTop = DabrBoost.getStageCeiling(DabrBoost.STAGE1);
        double maxTop = Math.max(pushTop + 0.05D, DabrBoost.getStageCeiling(DabrBoost.STAGE2));
        double overTop = Math.max(maxTop + 0.05D, DabrBoost.getStageCeiling(DabrBoost.STAGE3));
        if (speed <= start || pushTop <= start + 0.05D) {
            return 0.0D;
        }
        if (speed < pushTop) {
            return lerp(0.0D, cfgDouble(FxConfig.PUSH_BUZZ_DEG, 0.50D), (speed - start) / (pushTop - start));
        }
        if (speed < maxTop) {
            return lerp(cfgDouble(FxConfig.PUSH_BUZZ_DEG, 0.50D), cfgDouble(FxConfig.MAX_BUZZ_DEG, 0.83D),
                    (speed - pushTop) / (maxTop - pushTop));
        }
        if (speed < overTop) {
            return lerp(cfgDouble(FxConfig.MAX_BUZZ_DEG, 0.83D), cfgDouble(FxConfig.OVERDRIVE_BUZZ_DEG, 1.60D),
                    (speed - maxTop) / (overTop - maxTop));
        }
        return cfgDouble(FxConfig.OVERDRIVE_BUZZ_DEG, 1.60D);
    }

    private static double lerp(double a, double b, double t) {
        double clamped = Math.max(0.0D, Math.min(1.0D, t));
        return a + (b - a) * clamped;
    }

    
    private static double stageFraction(int stage, double speed) {
        double start = stageStart(stage);
        double full = Math.max(start + 0.05D, DabrBoost.getStageCeiling(stage));
        return clamp01((Math.min(speed, full) - start) / (full - start));
    }

    
    private static double stageFov(int stage) {
        if (stage >= DabrBoost.STAGE3) {
            return cfgDouble(FxConfig.OVERDRIVE_FOV, 2.42D);
        }
        if (stage >= DabrBoost.STAGE2) {
            return cfgDouble(FxConfig.MAX_FOV, 1.75D);
        }
        return cfgDouble(FxConfig.PUSH_FOV, 1.45D);
    }

    
    private static double stageBuzzDegrees(int stage) {
        if (stage >= DabrBoost.STAGE3) {
            return cfgDouble(FxConfig.OVERDRIVE_BUZZ_DEG, 1.60D);
        }
        if (stage >= DabrBoost.STAGE2) {
            return cfgDouble(FxConfig.MAX_BUZZ_DEG, 0.83D);
        }
        return cfgDouble(FxConfig.PUSH_BUZZ_DEG, 0.50D);
    }

    
    private static double stageBuzzFrequency(int stage) {
        if (stage >= DabrBoost.STAGE3) {
            return cfgDouble(FxConfig.OVERDRIVE_BUZZ_FREQ, 2.22D);
        }
        if (stage >= DabrBoost.STAGE2) {
            return cfgDouble(FxConfig.MAX_BUZZ_FREQ, 1.70D);
        }
        return cfgDouble(FxConfig.PUSH_BUZZ_FREQ, 1.70D);
    }

    private void updateFov(boolean active, boolean overStart, float intensity, int stage, double speed) {
        fovMultiplierPrev = fovMultiplier;
        
        
        if (active) {
            fovSpeed += (float) (speed - fovSpeed) * 0.35F;
        } else {
            fovSpeed += (0.0F - fovSpeed) * 0.35F;
        }
        double fovSpeedValue = fovSpeed;
        float target = 1.0F;
        if (active && cfgBool(FxConfig.ENABLE_FOV, true)) {
            
            
            
            target = (float) fovAtSpeed(fovSpeedValue);
        }
        
        
        if (Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN) {
            int totalTicks = Math.max(1, Stage3Sequence.totalCountdownTicks());
            float charge = 1.0F - Math.min(1.0F,
                    Stage3Sequence.countdownTicksLeft() / (float) totalTicks);
            target *= 1.0F - (float) cfgDouble(FxConfig.CHARGE_FOV_PULL, 0.45D) * charge;
        }

        
        
        
        if (Stage3Sequence.isBurning()) {
            int burn = Math.max(0, Stage3Sequence.burnTicks());
            if (!wasBurningFov) {
                
                
                wasBurningFov = true;
                odFovFrom = fovMultiplier;
            }
            float progress = Math.min(1.0F, burn / (float) OD_FOV_TICKS);
            
            
            float curve = progress;
            
            
            float peak = (float) Math.min(OD_FOV_PEAK, cfgDouble(FxConfig.OVERDRIVE_FOV, 2.10D));
            target = odFovFrom + (peak - odFovFrom) * curve;
            fovMultiplierPrev = fovMultiplier;
            fovMultiplier = target;
            fovReleaseTick = -1;
            return;
        }
        if (DabrBoost.burnoutDecelActive()) {
            
            
            
            
            wasBurningFov = false;
            float p = DabrBoost.burnoutDecelProgress();
            float peak = (float) Math.min(OD_FOV_PEAK, cfgDouble(FxConfig.OVERDRIVE_FOV, 2.10D));
            float bonus = (float) cfgDouble(FxConfig.BURNOUT_FOV_BONUS, 0.06D);
            target = peak + (target - peak) * (p * p) + bonus * (float) Math.sin(Math.PI * p);
            fovMultiplierPrev = fovMultiplier;
            fovMultiplier = target;
            fovReleaseTick = -1;
            return;
        }
        if (wasBurningFov) {
            wasBurningFov = false;
        }

        
        
        
        
        int releaseTicks = cfgInt(FxConfig.FOV_RELEASE_TICKS, 24);
        if (fovReleaseTick >= 0) {
            if (releaseTicks <= 0) {
                fovMultiplier = target;
                fovReleaseTick = -1;
                return;
            }
            fovReleaseTick++;
            float t = Math.min(1.0F, fovReleaseTick / (float) releaseTicks);
            
            
            
            float a = 1.0F - (1.0F - t) * (1.0F - t);
            fovMultiplier = fovReleaseFrom + (target - fovReleaseFrom) * a;
            if (a >= 1.0F) {
                fovReleaseTick = -1;
            }
            return;
        }

        fovMultiplier += (target - fovMultiplier) * 0.22F;

        
        
        if (cfgBool(FxConfig.ENABLE_DEBUG, false) && Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getGameTime() % 20L == 0L) {
            LOG.info("[projectmach] fov: active={} stage={} speed={} target={} mult={}",
                    active, stage, String.format("%.2f", speed),
                    String.format("%.3f", target), String.format("%.3f", fovMultiplier));
        }
    }

    private void updateShake(boolean active, boolean overStart, float intensity, int stage, double speed) {
        float target = 0.0F;
        if (active && overStart && cfgBool(FxConfig.ENABLE_SHAKE, true)) {
            
            target = (float) buzzAtSpeed(speed);
            if (stage >= DabrBoost.STAGE3) {
                
                
                target = odShakeEnabled() ? target * OD_BUZZ_MULT : 0.0F;
            }
        }
        
        target += shakePunch;
        shakePunch *= 0.86F;
        if (shakePunch < 0.01F) {
            shakePunch = 0.0F;
        }
        
        
        if (odReleaseShakeTicks > 0) {
            odReleaseShakeTicks--;
            float settle = odReleaseShakeTicks / (float) OD_RELEASE_SHAKE_TICKS;
            float eased = (float) Math.sqrt(1.0F - settle);
            odReleaseShake = OD_RELEASE_SHAKE_HIGH + (OD_RELEASE_SHAKE_LOW - OD_RELEASE_SHAKE_HIGH) * eased;
        } else if (stage >= DabrBoost.STAGE3) {
            odReleaseShake = OD_RELEASE_SHAKE_LOW;
        } else {
            odReleaseShake = 0.0F;
        }
        crossingPunch *= 0.72F;
        if (crossingPunch < 0.01F) {
            crossingPunch = 0.0F;
        }
        shakeAmplitude += (target - shakeAmplitude) * 0.35F;

        
        
        float wanted = (float) stageBuzzFrequency(stage);
        shakeSpeed += (wanted - shakeSpeed) * 0.30F;
    }

    private void updateSound(Minecraft mc, boolean overStart, float intensity, int stage, double speed) {
        
        if (stage >= DabrBoost.STAGE3) {
            windDelayTicks = 0;
            if (windSound != null) {
                windSound.fadeOutQuick();
                windSound = null;
            }
            return;
        }
        if (windDelayTicks > 0) {
            windDelayTicks--;
            if (windSound != null) {
                windSound.fadeOutQuick();
                windSound = null;
            }
            return;
        }
        if (overStart && cfgBool(FxConfig.ENABLE_SOUND, true)) {
            float minVolume = (float) cfgDouble(FxConfig.WIND_MIN_VOLUME, 0.75D);
            float maxVolume = (float) cfgDouble(FxConfig.WIND_MAX_VOLUME, 1.8D);
            float volume = minVolume + (maxVolume - minVolume) * intensity;
            
            volume *= (float) cfgDouble(FxConfig.MASTER_VOLUME, 1.0D);
            float pitch = 0.95F + 0.25F * intensity;
            if (stage >= DabrBoost.STAGE3) {
                volume *= (float) cfgDouble(FxConfig.STAGE3_WIND_VOLUME, 0.6D)
                        * (float) cfgDouble(FxConfig.WIND_OD_VOLUME_MULT, 1.0D);
                pitch += (float) cfgDouble(FxConfig.STAGE3_WIND_PITCH, 0.60D);
            } else if (stage >= DabrBoost.STAGE2) {
                
                
                volume *= 0.70F * (float) cfgDouble(FxConfig.STAGE2_WIND_VOLUME, 0.75D)
                        * (float) cfgDouble(FxConfig.WIND_MAX_VOLUME_MULT, 1.0D);
                pitch += (float) cfgDouble(FxConfig.STAGE2_WIND_PITCH, 0.35D);
                
                
                double mach = speed / DabrBoost.mach1Speed();
                double topMach = Math.max(1.05D,
                        DabrBoost.getStageCeiling(DabrBoost.STAGE2) / DabrBoost.mach1Speed());
                double ramp = clamp01((mach - 1.0D) / (topMach - 1.0D));
                ramp = ramp * ramp * (3.0D - 2.0D * ramp);
                volume *= (float) (1.0D + cfgDouble(FxConfig.STAGE2_WIND_CURVE, 1.0D) * ramp);
            }

            if (stage < DabrBoost.STAGE2) {
                
                volume *= (float) cfgDouble(FxConfig.WIND_PUSH_VOLUME, 1.0D);
            }

            net.minecraft.sounds.SoundEvent desired = stage >= DabrBoost.STAGE3
                    ? ElytraFlightFx.WIND_STAGE3.get()
                    : (stage >= DabrBoost.STAGE2
                            ? ElytraFlightFx.WIND_STAGE2.get()
                            : ElytraFlightFx.WIND_STAGE1.get());

            if (windSound != null && !windSound.matches(desired)) {
                
                windSound.fadeOut();
                windSound = null;
            }
            if (windSound == null) {
                windSound = new WindLoopSound(desired);
                mc.getSoundManager().play(windSound);
                LOG.info("[projectmach] wind loop started (stage {}, event {})",
                        stage, desired.getLocation());
            }
            windSound.setTarget(volume, pitch);
        } else if (windSound != null) {
            windSound.fadeOut();
            if (windSound.isStopped()) {
                windSound = null;
            }
        }
    }

    
    public static void playCooldownReady() {
        playBoom(dev.local.elytraflightfx.ElytraFlightFx.COOLDOWN_READY.get(),
                (float) cfgDouble(FxConfig.VOLUME_COOLDOWN, 0.95D)
                        * (float) cfgDouble(FxConfig.COOLDOWN_VOLUME, 1.0D), 1.0F);
    }

    



    private static void sendSonicBoomToOthers(LocalPlayer player, double speed) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.getConnection() == null
                || mc.getConnection().getOnlinePlayers().size() <= 1) {
            return;
        }
        if (cfgBool(FxConfig.ENABLE_SOUND, true) == false) {
            return;
        }
        try {
            dev.local.elytraflightfx.network.ContrailNetwork.sendSonicBoom(
                    player.getX(), player.getY() + 0.35D, player.getZ(), (float) speed);
        } catch (Throwable ignored) {
            
        }
    }
    
    private static void sendObserverCue(int kind) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null
                || mc.getConnection().getOnlinePlayers().size() <= 1) {
            return;
        }
        if (cfgBool(FxConfig.ENABLE_SOUND, true) == false) {
            return;
        }
        try {
            dev.local.elytraflightfx.network.ContrailNetwork.sendAudioCue(kind,
                    mc.player.getX(), mc.player.getY() + 0.35D, mc.player.getZ());
        } catch (Throwable ignored) {
            
        }
    }

    private static void playBoom(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        
        if (cfgBool(FxConfig.ENABLE_SOUND, true) == false) {
            return;
        }
        net.minecraft.client.resources.sounds.SimpleSoundInstance instance =
                new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                        event.getLocation(),
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        volume, pitch,
                        net.minecraft.util.RandomSource.create(),
                        false, 0,
                        net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,
                        0.0D, 0.0D, 0.0D,
                        true);
        mc.getSoundManager().play(instance);
    }

    private static double stageStart(int stage) {
        if (stage >= DabrBoost.STAGE2) {
            return cfgDouble(FxConfig.STAGE2_MIN, 10.0D);
        }
        return cfgDouble(FxConfig.START_SPEED, 5.0D);
    }

    private static double stageFull(int stage) {
        
        return DabrBoost.getStageCeiling(stage);
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static boolean cfgBool(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static double cfgDouble(ForgeConfigSpec.DoubleValue value, double fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static int cfgInt(ForgeConfigSpec.IntValue value, int fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }
}
