
























package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.client.ChunkSkip;
import dev.local.elytraflightfx.client.DabrBoost;
import dev.local.elytraflightfx.client.ElytraPhysics;
import dev.local.elytraflightfx.client.MachProbe;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

public final class RealisticFlight {
    private static final float MAX_PITCH_RATE = 0.09f;
    private static final float MAX_YAW_RATE = 0.032f;
    private static final float MAX_ROLL_RATE = 0.15f;
    private static final float STICK_SENSITIVITY = 0.22f;
    private static final float STICK_CENTER_RATE = 0.012f;
    private static final float RATE_RESPONSE = 0.32f;
    private static final float RATE_DAMPING = 0.96f;
    private static final float ROLL_DEADZONE = 0.45f;
    private static final float PITCH_DEADZONE = 0.4f;
    private static final float ROLL_SENSITIVITY = 1.0f;
    private static final float CROSS_DEADZONE_BAND = 0.1f;
    private static final float CROSS_DEADZONE_MUTE = 0.96f;
    private static final float STICK_CURVE = 1.35f;
    private static final float STICK_ATTACK = 0.5f;
    private static final float STICK_RELEASE = 0.22f;
    private static final double VELOCITY_ALIGN = 0.2;
    
    private static final double BRAKE_STEER_SCALE = 0.7;
    private static final double BRAKE_DECAY = 0.95;
    private static final double BRAKE_LINEAR = 0.05;
    private static final float PITCH_SIGN = 1.0f;
    private static final float YAW_SIGN = 1.0f;
    private static final float ROLL_SIGN = 1.0f;
    private static final Quaternionf ATTITUDE = new Quaternionf();
    private static final Quaternionf PREV_ATTITUDE = new Quaternionf();
    private static final Vector3f OMEGA = new Vector3f();
    
    private static final Quaternionf HOLD_ATTITUDE = new Quaternionf();
    private static boolean wasActive;
    private static int lastTravelTick;
    private static int travelCalls;
    private static double lastGuardX;
    private static double lastGuardY;
    private static double lastGuardZ;
    private static int probeActive;
    private static int probeFlying;
    
    private static double probeThrust;
    
    private static double probeVIn;
    
    private static double probeVOut;
    private static float probeYawInput;
    private static float stickPitch;
    private static float stickRoll;
    private static float camYawDeg;
    private static float camPitchDeg;
    private static float camRollDeg;
    private static float rollContinuous;
    private static float lastRawRoll;
    private static float playerYawCont;
    private static float playerPitchCont;
    private static float lastFlipRawYaw;
    private static boolean playerFlipped;
    private static boolean hasPlayerAngles;
    private static float prevTickYaw;
    private static float prevTickPitch;
    private static boolean flippedEuler;
    private static boolean hasRawYaw;
    private static float lastRawYaw;
    private static float renderYawDeg;
    private static float renderPitchDeg;
    private static float renderRollDeg;
    










    private static float frozenBodyYaw = Float.NaN;
    public static final KeyMapping HIDE_HAND_KEY;
    private static boolean handHidden;
    private static int handFlipHideTicks;
    private static boolean rollOff;
    private static float lastCameraRollDeg;
    private static float lastCamFrameYaw;
    private static float lastCamFramePitch;
    private static float lastCamFrameRoll;
    
    private static float previousPolePitch;
    private static boolean poleInitialised;
    
    private static float frontPreviousPolePitch;
    private static boolean frontPoleInitialised;
    private static long lastCameraJitterEventNanos;
    private static final Quaternionf RENDER_ATTITUDE;
    private static boolean renderAttitudeInit;
    
    private static boolean renderAttitudeAdvanced;
    private static long lastCameraFrameNanos;
    private static float prevYawDeg;
    private static float prevPitchDeg;
    private static float prevRollDeg;

    



    public static void toggleControlMode(LocalPlayer player) {
        MachProbe.toast("\u0041\u0049\u004d \u6a21\u5f0f\u5df2\u79fb\u9664\uff0c\u53ea\u4fdd\u7559\u673a\u52a8\u98de\u884c");
    }

    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(HIDE_HAND_KEY);
    }

    public static boolean isRollDisabled() {
        return rollOff;
    }

    
    public static boolean isHandFlipHidden() {
        return handFlipHideTicks > 0;
    }

    



    public static boolean isHandHidden() {
        if (!RealisticFlight.isRealisticFlying((Entity)Minecraft.getInstance().player)) {
            return false;
        }
        boolean configHide = !FxConfig.SPEC.isLoaded() || FxConfig.HIDE_HAND_FIRST_PERSON.get();
        return configHide != handHidden;
    }

    
    private static boolean realisticMode() {
        return true;
    }

    public static boolean isActive(LocalPlayer player) {
        if (player == null || !FxConfig.SPEC.isLoaded()) {
            return false;
        }
        return ElytraPhysics.wearingUnit(player) && player.isFallFlying();
    }

    public static boolean isRealisticFlying(Entity entity) {
        LocalPlayer player;
        return entity instanceof LocalPlayer && RealisticFlight.isActive(player = (LocalPlayer)entity);
    }

    public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
        LocalPlayer player;
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof LocalPlayer) || (player = (LocalPlayer)entity) != mc.player || !RealisticFlight.isActive(player)) {
            return false;
        }
        
        if (BorderDash.isLocked()) {
            return true;
        }
        
        if (Autopilot.isActive()) {
            Autopilot.notePilotInput(Math.abs(yawDelta) + Math.abs(pitchDelta) > 0.35D);
        }
        FlightBinds.routeMouse(yawDelta, pitchDelta);
        return true;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            prevYawDeg = camYawDeg;
            prevPitchDeg = camPitchDeg;
            prevRollDeg = camRollDeg;
            PREV_ATTITUDE.set((Quaternionfc)ATTITUDE);
            return;
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            RealisticFlight.reset();
            return;
        }
        
        
        if (FxConfig.SPEC.isLoaded() && FxConfig.FLIGHT_CONTROL_MODE.get() != FxConfig.FlightControlMode.REALISTIC) {
            FxConfig.setValue(FxConfig.FLIGHT_CONTROL_MODE, FxConfig.FlightControlMode.REALISTIC);
            FxConfig.saveClient();
            MachProbe.event("flight_mode", "AIM removed - config migrated to REALISTIC");
        }
        ElytraPhysics.suppressCreativeFlight((LocalPlayer)player);
        if (ClientKeys.pressed(HIDE_HAND_KEY)) {
            handHidden = !handHidden;
            MachProbe.toast((String)(RealisticFlight.isHandHidden() ? "F9 \u624b\u9690\u85cf\uff1a\u5f00" : "F9 \u624b\u9690\u85cf\uff1a\u5173"));
        }
        boolean active = RealisticFlight.isActive(player);
        if (handFlipHideTicks > 0) {
            --handFlipHideTicks;
        }
        if (!active) {
            flippedEuler = false;
            renderAttitudeInit = false;
            hasRawYaw = false;
            lastRawYaw = 0.0f;
            wasActive = false;
            FlightBinds.reset();
            OMEGA.set(0.0f, 0.0f, 0.0f);
            
            
            if (!Float.isNaN(frozenBodyYaw)) {
                frozenBodyYaw = Float.NaN;
                player.yBodyRot = player.getYRot();
                player.yBodyRotO = player.yBodyRot;
            }
            return;
        }
        if (!wasActive) {
            RealisticFlight.beginFromPlayer(player);
            wasActive = true;
        }
        
        
        
        if (Float.isNaN(frozenBodyYaw)) {
            frozenBodyYaw = player.yBodyRot;
        }
        player.yBodyRot = frozenBodyYaw;
        player.yBodyRotO = frozenBodyYaw;
    }

    public static void travel(LocalPlayer player) {
        ++travelCalls;
        probeActive = RealisticFlight.isActive(player) ? 1 : 0;
        int n = probeFlying = player.isFallFlying() ? 1 : 0;
        if (!RealisticFlight.realisticMode()) {
            return;
        }
        if (!wasActive) {
            RealisticFlight.beginFromPlayer(player);
            wasActive = true;
        }
        RealisticFlight.tickAttitude(player);
        lastTravelTick = player.tickCount;
        RealisticFlight.applyThrust(player);
    }

    private static void beginFromPlayer(LocalPlayer player) {
        ATTITUDE.rotationYXZ((float)Math.toRadians(-player.getYRot()), (float)Math.toRadians(player.getXRot()), 0.0f);
        OMEGA.set(0.0f, 0.0f, 0.0f);
        stickPitch = 0.0f;
        stickRoll = 0.0f;
        camYawDeg = player.getYRot();
        camPitchDeg = player.getXRot();
        camRollDeg = 0.0f;
        renderYawDeg = camYawDeg;
        renderPitchDeg = camPitchDeg;
        renderRollDeg = 0.0f;
        prevYawDeg = camYawDeg;
        prevPitchDeg = camPitchDeg;
        prevRollDeg = camRollDeg;
        PREV_ATTITUDE.set((Quaternionfc)ATTITUDE);
        poleInitialised = false;
        frontPoleInitialised = false;
        playerYawCont = player.getYRot();
        playerPitchCont = player.getXRot();
        playerFlipped = false;
        hasPlayerAngles = false;
        handFlipHideTicks = 0;
        renderAttitudeInit = false;
        lastCameraFrameNanos = 0L;
        lastGuardX = Double.NaN;
    }

    private static void tickAttitude(LocalPlayer player) {
        float absPitch;
        float fade = 0.0f;
        Minecraft mc = Minecraft.getInstance();
        
        float yawInput = FlightBinds.takeYaw();
        float dx = FlightBinds.takeRoll();
        float dy = FlightBinds.takePitch();
        
        
        
        
        boolean warpLock = BorderDash.isLocked();
        boolean apLock = !warpLock && Autopilot.isActive();
        if (warpLock || apLock) {
            yawInput = 0.0f;
            dx = 0.0f;
            dy = 0.0f;
            if (warpLock) {
                OMEGA.set(0.0f, 0.0f, 0.0f);
            } else {
                
                OMEGA.mul(0.35f);
            }
        }
        float rollDeadzone = RealisticFlight.cfgFloat(FxConfig.MANEUVER_ROLL_DEADZONE, ROLL_DEADZONE);
        float pitchDeadzone = RealisticFlight.cfgFloat(FxConfig.MANEUVER_PITCH_DEADZONE, PITCH_DEADZONE);
        dx = RealisticFlight.deadzone(dx, rollDeadzone);
        dy = RealisticFlight.deadzone(dy, pitchDeadzone);
        float stickSensitivity = RealisticFlight.cfgFloat(FxConfig.MANEUVER_STICK_SENSITIVITY, STICK_SENSITIVITY);
        float rollSensitivity = RealisticFlight.cfgFloat(FxConfig.MANEUVER_ROLL_SENSITIVITY, ROLL_SENSITIVITY);
        float curveExponent = RealisticFlight.cfgFloat(FxConfig.MANEUVER_STICK_CURVE, STICK_CURVE);
        float targetStickRoll = RealisticFlight.clamp(RealisticFlight.curve(dx * stickSensitivity * rollSensitivity, curveExponent), -1.0f, 1.0f);
        float targetStickPitch = RealisticFlight.clamp(RealisticFlight.curve(dy * stickSensitivity, curveExponent), -1.0f, 1.0f);
        float absRoll = Math.abs(targetStickRoll);
        float sum = absRoll + (absPitch = Math.abs(targetStickPitch));
        float crossBand = RealisticFlight.cfgFloat(FxConfig.MANEUVER_CROSS_BAND, CROSS_DEADZONE_BAND);
        float crossMute = RealisticFlight.cfgFloat(FxConfig.MANEUVER_CROSS_MUTE, CROSS_DEADZONE_MUTE);
        if (sum > 1.0E-4f && crossBand > 1.0E-4f) {
            float rollShare = absRoll / sum;
            float high = 0.5f + crossBand;
            float low = 0.5f - crossBand;
            if (rollShare > high) {
                fade = (rollShare - high) / crossBand;
                targetStickPitch *= 1.0f - Math.min(1.0f, fade) * crossMute;
            } else if (rollShare < low) {
                fade = (low - rollShare) / crossBand;
                targetStickRoll *= 1.0f - Math.min(1.0f, fade) * crossMute;
            }
        }
        if (RealisticFlight.cfgBool(FxConfig.MANEUVER_AXIS_EXCLUSIVE, false)) {
            
            if (Math.abs(targetStickRoll) >= Math.abs(targetStickPitch)) {
                targetStickPitch = 0.0f;
            } else {
                targetStickRoll = 0.0f;
            }
        }
        float stickAttack = RealisticFlight.cfgFloat(FxConfig.MANEUVER_STICK_ATTACK, STICK_ATTACK);
        float stickRelease = RealisticFlight.cfgFloat(FxConfig.MANEUVER_STICK_RELEASE, STICK_RELEASE);
        stickRoll += (targetStickRoll - stickRoll) * (Math.abs(targetStickRoll) > Math.abs(stickRoll) ? stickAttack : stickRelease);
        stickPitch += (targetStickPitch - stickPitch) * (Math.abs(targetStickPitch) > Math.abs(stickPitch) ? stickAttack : stickRelease);
        probeYawInput = yawInput;
        float maxPitchRate = RealisticFlight.cfgFloat(FxConfig.MANEUVER_PITCH_RATE, MAX_PITCH_RATE);
        float maxYawRate = RealisticFlight.cfgFloat(FxConfig.MANEUVER_YAW_RATE, MAX_YAW_RATE);
        float maxRollRate = RealisticFlight.cfgFloat(FxConfig.MANEUVER_ROLL_RATE, MAX_ROLL_RATE);
        float targetPitch = stickPitch * maxPitchRate;
        float targetYaw = yawInput * maxYawRate;
        float targetRoll = stickRoll * maxRollRate;
        float rateResponse = RealisticFlight.cfgFloat(FxConfig.MANEUVER_RATE_RESPONSE, RATE_RESPONSE);
        float rateDamping = RealisticFlight.cfgFloat(FxConfig.MANEUVER_RATE_DAMPING, RATE_DAMPING);
        RealisticFlight.OMEGA.x += (targetPitch - RealisticFlight.OMEGA.x) * rateResponse;
        RealisticFlight.OMEGA.y += (targetYaw - RealisticFlight.OMEGA.y) * rateResponse;
        RealisticFlight.OMEGA.z += (targetRoll - RealisticFlight.OMEGA.z) * rateResponse;
        if (targetPitch == 0.0f) {
            RealisticFlight.OMEGA.x *= rateDamping;
        }
        if (targetYaw == 0.0f) {
            RealisticFlight.OMEGA.y *= rateDamping;
        }
        if (targetRoll == 0.0f) {
            RealisticFlight.OMEGA.z *= rateDamping;
        }
        Quaternionf delta = new Quaternionf().rotationXYZ(RealisticFlight.OMEGA.x, RealisticFlight.OMEGA.y, RealisticFlight.OMEGA.z);
        ATTITUDE.mul((Quaternionfc)delta).normalize();
        if (warpLock) {
            
            
            ATTITUDE.rotationYXZ((float) Math.toRadians(-BorderDash.lockedYaw()), 0.0f, 0.0f);
        } else if (apLock) {
            
            
            
            HOLD_ATTITUDE.rotationYXZ((float) Math.toRadians(-Autopilot.targetYaw()), 0.0f, 0.0f);
            ATTITUDE.slerp((Quaternionfc)HOLD_ATTITUDE, 0.35f).normalize();
        }
        Vector3f forward = ATTITUDE.transform(new Vector3f(0.0f, 0.0f, 1.0f)).normalize();
        Vector3f right = ATTITUDE.transform(new Vector3f(1.0f, 0.0f, 0.0f)).normalize();
        Vector3f up = ATTITUDE.transform(new Vector3f(0.0f, 1.0f, 0.0f)).normalize();
        float rawYaw = RealisticFlight.wrapDegrees((float)Math.toDegrees(Math.atan2(forward.x, -forward.z)) - 180.0f);
        float rawPitch = (float)Math.toDegrees(-Math.asin(Math.max(-1.0f, Math.min(1.0f, forward.y))));
        float rawRoll = (float)Math.toDegrees(Math.atan2(right.y, up.y));
        camYawDeg = rawYaw;
        camPitchDeg = rawPitch;
        camRollDeg = rawRoll;
        float newPitch = Math.max(-89.9f, Math.min(89.9f, rawPitch));
        if (!hasPlayerAngles) {
            prevTickYaw = rawYaw;
            prevTickPitch = newPitch;
        }
        hasPlayerAngles = true;
        player.setYRot(rawYaw);
        player.setXRot(newPitch);
        
        
        
        
        player.yRotO = prevTickYaw;
        player.xRotO = prevTickPitch;
        prevTickYaw = rawYaw;
        prevTickPitch = newPitch;
    }

    private static void applyThrust(LocalPlayer player) {
        double plausible;
        double step;
        double horizontalSpeed;
        boolean skipCollision;
        double limit;
        double speed;
        Vector3f forward = ATTITUDE.transform(new Vector3f(0.0f, 0.0f, 1.0f)).normalize();
        Vec3 bodyForward = new Vec3((double)forward.x, (double)forward.y, (double)forward.z);
        int stage = DabrBoost.getStage();
        
        
        
        boolean countingDown = stage == DabrBoost.STAGE3
                && Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN;
        
        
        
        
        double throttle = Throttle.value();
        double thrust = 0.0;
        boolean engineLive = !FuelGauge.empty() && throttle > 0.005D;
        if (engineLive && stage != 0 && !countingDown) {
            thrust = DabrBoost.thrustAccelPerTickSq((int)stage) * throttle;
        } else if (engineLive) {
            thrust = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_ACCEL.get() : 0.025) * throttle;
        }
        double gravity = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.GRAVITY_MS.get() : 9.81) * 0.0025;
        Vec3 velocity = player.getDeltaMovement();
        probeVIn = velocity.length();
        probeThrust = thrust;
        boolean braking = FlightBinds.throttleDown() && Throttle.atZero();
        double brakeDecay = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_BRAKE_DECAY.get() : BRAKE_DECAY;
        double brakeLinear = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_BRAKE_LINEAR.get() : BRAKE_LINEAR;
        if (braking) {
            double brakeSpeed = velocity.length();
            
            
            
            double speedBrake = Math.min(0.06D, Math.max(0.0D, brakeSpeed) * 0.002D);
            double braked = Math.max(0.0, brakeSpeed * (brakeDecay - speedBrake) - brakeLinear);
            Vec3 vec3 = velocity = brakeSpeed > 1.0E-4 ? velocity.scale(braked / brakeSpeed) : Vec3.ZERO;
            
            
            
            double steerSpeed = velocity.length();
            if (steerSpeed > 0.05) {
                double brakeAlign = (FxConfig.SPEC.isLoaded()
                        ? (Double) FxConfig.MANEUVER_VELOCITY_ALIGN.get() : VELOCITY_ALIGN) * BRAKE_STEER_SCALE;
                Vec3 aligned = bodyForward.scale(steerSpeed);
                velocity = velocity.add(aligned.subtract(velocity).scale(brakeAlign));
            }
            if (braked < 0.05) {
                
                ElytraPhysics.stopGlideBilateral(player);
                ElytraPhysics.requestHover();
                player.setDeltaMovement(Vec3.ZERO);
                return;
            }
        } else {
            
            
            
            boolean boosting = DabrBoost.isOverdriveBurning();
            double accel = boosting ? DabrBoost.overdriveAccelPerTick() : thrust;
            double gravityTerm = boosting ? 0.0D : -gravity;
            double alignSpeed = (velocity = velocity.add(bodyForward.scale(accel)).add(0.0, gravityTerm, 0.0)).length();
            if (alignSpeed > 0.05) {
                double velocityAlign = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_VELOCITY_ALIGN.get() : VELOCITY_ALIGN;
                Vec3 aligned = bodyForward.scale(alignSpeed);
                velocity = velocity.add(aligned.subtract(velocity).scale(velocityAlign));
            }
        }
        if (!DabrBoost.isOverdriveBurning() && (speed = velocity.length()) > 1.0E-4) {
            double drag = DabrBoost.dragCoefficient() * speed;
            double keep = Math.max(0.0, 1.0 - drag);
            
            
            if (stage != 0 && speed > DabrBoost.getStageCeiling(stage)) {
                keep = Math.max(keep, Math.max(0.0, 1.0 - DabrBoost.overloadFallbackPerTick() / speed));
            }
            
            if (thrust > 0.0D) {
                DabrBoost.noteThrottleHeld();
            } else if (DabrBoost.coastDelayActive()) {
                keep = 1.0D;
            }
            velocity = velocity.scale(keep);
        }
        
        if (stage == DabrBoost.STAGE2) {
            double ceiling = DabrBoost.getStageCeiling(stage);
            double now = velocity.length();
            if (now > ceiling) {
                double next = Math.max(ceiling, now - DabrBoost.overloadFallbackPerTick());
                velocity = velocity.scale(next / now);
            }
        }
        speed = velocity.length();
        
        if (stage != DabrBoost.STAGE3) {
            double d = limit = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.ABSOLUTE_SPEED_LIMIT.get() : 140.0;
            if (stage != 0) {
                limit = Math.max(limit, DabrBoost.getStageCeiling((int)stage) * 1.6);
            }
            if (speed > limit && speed > 0.05) {
                velocity = velocity.scale(limit / speed);
            }
        }
        
        
        speed = velocity.length();
        if (stage == 0 && !DabrBoost.isOverdriveBurning()) {
            double cruise = DabrBoost.cruiseMax();
            if (speed > cruise) {
                velocity = velocity.scale(cruise / speed);
                speed = cruise;
            }
        } else if (stage == DabrBoost.STAGE1 && !SurvivalGate.supersonicAllowed()) {
            double cap = DabrBoost.getStageCeiling(DabrBoost.STAGE1);
            if (speed > cap) {
                velocity = velocity.scale(cap / speed);
                speed = cap;
            }
        }
        
        
        if (!(skipCollision = ChunkSkip.shouldSkipCollision((LocalPlayer)player, (double)(horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z))))) {
            velocity = ChunkSkip.landingFlare((LocalPlayer)player, (Vec3)velocity);
        }
        
        
        
        velocity = Autopilot.apply((LocalPlayer)player, velocity);
        player.noPhysics = skipCollision;
        probeVOut = velocity.length();
        player.setDeltaMovement(velocity);
        player.move(MoverType.SELF, velocity);
        double gx = player.getX();
        double gy = player.getY();
        double gz = player.getZ();
        if (!Double.isNaN(lastGuardX) && (step = Math.sqrt((gx - lastGuardX) * (gx - lastGuardX) + (gy - lastGuardY) * (gy - lastGuardY) + (gz - lastGuardZ) * (gz - lastGuardZ))) > (plausible = Math.max(6.0, velocity.length() * 3.0 + 2.0))) {
            player.xo = gx;
            player.yo = gy;
            player.zo = gz;
            MachProbe.event((String)"teleport_guard", (String)("step=" + String.format("%.1f", step) + " speed=" + String.format("%.1f", velocity.length())));
        }
        lastGuardX = gx;
        lastGuardY = gy;
        lastGuardZ = gz;
        if (player.onGround()) {
            ElytraPhysics.stopGlideBilateral(player);
        }
    }

    public static Quaternionf getCameraRotation() {
        float partial = Minecraft.getInstance().getFrameTime();
        Quaternionf interpolated = new Quaternionf((Quaternionfc)PREV_ATTITUDE).slerp((Quaternionfc)ATTITUDE, Math.max(0.0f, Math.min(1.0f, partial)));
        return interpolated.mul((Quaternionfc)new Quaternionf().rotationY((float)Math.PI));
    }

    public static Quaternionf getModelRotation() {
        Quaternionf q = new Quaternionf((Quaternionfc)ATTITUDE);
        q.mul((Quaternionfc)new Quaternionf().rotationY((float)Math.PI));
        return q;
    }

    
    public static Quaternionf getModelRotation(float partialTicks) {
        float t = Math.max(0.0f, Math.min(1.0f, partialTicks));
        Quaternionf q = new Quaternionf((Quaternionfc)PREV_ATTITUDE).slerp((Quaternionfc)ATTITUDE, t);
        q.mul((Quaternionfc)new Quaternionf().rotationY((float)Math.PI));
        return q;
    }

    







    public static Quaternionf getRenderModelRotation() {
        Quaternionf q = new Quaternionf((Quaternionfc)RENDER_ATTITUDE);
        q.mul((Quaternionfc)new Quaternionf().rotationY((float)Math.PI));
        return q;
    }

    
    public static Quaternionf getRenderAttitude() {
        return new Quaternionf((Quaternionfc) RENDER_ATTITUDE);
    }

    










    public static Quaternionf getYsmModelRotation(float bodyYaw) {
        Quaternionf q = new Quaternionf((Quaternionfc)RENDER_ATTITUDE);
        q.mul((Quaternionfc)new Quaternionf().rotationY((float)Math.toRadians((double)bodyYaw)));
        return q;
    }

    
    public static boolean isYsmModelHandled() {
        
        
        
        
        return RealisticFlight.ysmModelFlip() && !YsmCompat.selfModelDisabled();
    }

    
    public static boolean isYsmPronePose() {
        return RealisticFlight.isYsmAnimMuted() && RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_PRONE, true);
    }

    
    public static boolean isYsmAnimMuted() {
        return RealisticFlight.isYsmModelHandled()
                && RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_MUTE_ANIM, false)
                && RealisticFlight.isRealisticFlying(Minecraft.getInstance().player);
    }

    







    public static boolean isYsmGlideVarsNeutralized() {
        if (!RealisticFlight.isYsmModelHandled()
                || !RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_NEUTRAL_GLIDE, true)) {
            return false;
        }
        return RealisticFlight.isRealisticFlying(Minecraft.getInstance().player);
    }

    
    private static boolean ysmModelFlip() {
        if (!RealisticFlight.cfgBool(FxConfig.MANEUVER_YSM_MODEL_FLIP, true)) {
            return false;
        }
        return net.minecraftforge.fml.ModList.get().isLoaded("yes_steve_model")
                || net.minecraftforge.fml.ModList.get().isLoaded("ysm");
    }

    public static float getCamYaw(float partialTicks) {
        float t = Math.max(0.0f, Math.min(1.0f, partialTicks));
        return prevYawDeg + RealisticFlight.wrapDegrees(camYawDeg - prevYawDeg) * t;
    }

    public static float getCamPitch(float partialTicks) {
        float t = Math.max(0.0f, Math.min(1.0f, partialTicks));
        return prevPitchDeg + (camPitchDeg - prevPitchDeg) * t;
    }

    public static double probeThrustAccel() {
        return probeThrust;
    }

    public static double probeVelocityIn() {
        return probeVIn;
    }

    public static double probeVelocityOut() {
        return probeVOut;
    }
    public static int probeTravelRan() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.tickCount == lastTravelTick ? 1 : 0;
    }

    public static float probeYawInput() {
        return probeYawInput;
    }

    public static float probeYaw() {
        return camYawDeg;
    }

    public static float probePitch() {
        return camPitchDeg;
    }

    public static float probeRoll() {
        return camRollDeg;
    }

    public static float probeOmega(int axis) {
        return axis == 0 ? RealisticFlight.OMEGA.x : (axis == 1 ? RealisticFlight.OMEGA.y : RealisticFlight.OMEGA.z);
    }

    










    public static void ensureRenderAttitude() {
        if (renderAttitudeAdvanced) {
            return;
        }
        renderAttitudeAdvanced = true;
        advanceRenderAttitude();
    }

    private static void advanceRenderAttitude() {
        long now = System.nanoTime();
        float dt = lastCameraFrameNanos == 0L ? 0.016f : (float)(now - lastCameraFrameNanos) / 1.0E9f;
        lastCameraFrameNanos = now;
        dt = Math.max(0.001f, Math.min(0.1f, dt));
        float smoothing = RealisticFlight.cfgFloat(FxConfig.MANEUVER_CAMERA_SMOOTHING, 16.0f);
        float alpha = 1.0f - (float)Math.exp(-(double)smoothing * (double)dt);
        float partial = Math.max(0.0f, Math.min(1.0f, Minecraft.getInstance().getFrameTime()));
        Quaternionf target = new Quaternionf((Quaternionfc)PREV_ATTITUDE).slerp((Quaternionfc)ATTITUDE, partial);
        if (!renderAttitudeInit) {
            RENDER_ATTITUDE.set((Quaternionfc)target);
            renderAttitudeInit = true;
        }
        RENDER_ATTITUDE.slerp((Quaternionfc)target, alpha);
    }

    
    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            renderAttitudeAdvanced = false;
        }
    }

    public static float[] smoothedCameraAngles() {
        ensureRenderAttitude();
        Vector3f forward = RENDER_ATTITUDE.transform(new Vector3f(0.0f, 0.0f, 1.0f)).normalize();
        Vector3f right = RENDER_ATTITUDE.transform(new Vector3f(1.0f, 0.0f, 0.0f)).normalize();
        Vector3f up = RENDER_ATTITUDE.transform(new Vector3f(0.0f, 1.0f, 0.0f)).normalize();
        
        
        
        
        
        float[] angles = RealisticFlight.continuousAngles(RENDER_ATTITUDE, false);
        float yaw = angles[0];
        float pitch = angles[1];
        float roll = angles[2];
        renderYawDeg = yaw;
        renderPitchDeg = pitch;
        renderRollDeg = roll;
        lastCameraRollDeg = roll;
        float yawDelta = Math.abs(RealisticFlight.wrapDegrees(yaw - lastCamFrameYaw));
        float pitchDelta = Math.abs(pitch - lastCamFramePitch);
        float rollDelta = Math.abs(RealisticFlight.wrapDegrees(roll - lastCamFrameRoll));
        if ((yawDelta > 3.0f || pitchDelta > 3.0f || rollDelta > 3.0f) && System.nanoTime() - lastCameraJitterEventNanos > 400000000L) {
            lastCameraJitterEventNanos = System.nanoTime();
            MachProbe.event((String)"cam_jitter", (String)("dy=" + String.format("%.1f", Float.valueOf(yawDelta)) + " dp=" + String.format("%.1f", Float.valueOf(pitchDelta)) + " dr=" + String.format("%.1f", Float.valueOf(rollDelta)) + " pitch=" + String.format("%.1f", Float.valueOf(pitch)) + " roll=" + String.format("%.1f", Float.valueOf(roll)) + " fy=" + String.format("%.3f", Float.valueOf(forward.y))));
        }
        lastCamFrameYaw = yaw;
        lastCamFramePitch = pitch;
        lastCamFrameRoll = roll;
        return new float[]{yaw, pitch, roll};
    }


    




    public static float[] frontCameraAngles() {
        Quaternionf flipped = new Quaternionf((Quaternionfc) RENDER_ATTITUDE)
                .mul(new Quaternionf().rotationY((float) Math.PI));
        return RealisticFlight.continuousAngles(flipped, true);
    }

    








    private static float[] continuousAngles(Quaternionf attitude, boolean front) {
        Vector3f forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
        Vector3f right = attitude.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
        Vector3f up = attitude.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
        float yaw = RealisticFlight.wrapDegrees((float) Math.toDegrees(Math.atan2(forward.x, -forward.z)) - 180.0F);
        float pitch = (float) Math.toDegrees(-Math.asin(Math.max(-1.0F, Math.min(1.0F, forward.y))));
        float roll = RealisticFlight.wrapDegrees((float) Math.toDegrees(Math.atan2(right.y, up.y)));
        boolean initialised = front ? frontPoleInitialised : poleInitialised;
        float previous = front ? frontPreviousPolePitch : previousPolePitch;
        float beyond = pitch >= 0.0F ? 180.0F - pitch : -180.0F - pitch;
        if (initialised && Math.abs(RealisticFlight.wrapDegrees(beyond - previous))
                < Math.abs(RealisticFlight.wrapDegrees(pitch - previous))) {
            yaw = RealisticFlight.wrapDegrees(yaw + 180.0F);
            pitch = beyond;
            roll = RealisticFlight.wrapDegrees(roll + 180.0F);
        }
        if (front) {
            frontPreviousPolePitch = pitch;
            frontPoleInitialised = true;
        } else {
            previousPolePitch = pitch;
            poleInitialised = true;
        }
        return new float[]{yaw, pitch, roll};
    }

    
    public static float getAppliedCameraRoll() {
        if (RealisticFlight.isRollDisabled()) {
            return 0.0f;
        }
        return RealisticFlight.lastCameraRollDeg * RealisticFlight.cameraRollGain();
    }

    
    private static float lastViewRollDeg;

    public static void noteViewRoll(float roll) {
        lastViewRollDeg = roll;
    }

    
    public static float getViewRoll() {
        return lastViewRollDeg;
    }

    public static float getRenderRoll() {
        return lastCameraRollDeg;
    }

    








    public static net.minecraft.world.phys.Vec3 getAircraftForward() {
        Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(0.0f, 0.0f, 1.0f)).normalize();
        return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
    }

    public static net.minecraft.world.phys.Vec3 getAircraftUp() {
        Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(0.0f, 1.0f, 0.0f)).normalize();
        return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
    }

    public static net.minecraft.world.phys.Vec3 getAircraftRight() {
        Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(1.0f, 0.0f, 0.0f)).normalize();
        return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
    }

    





    public static net.minecraft.world.phys.Vec3 getPhysicsForward() {
        Vector3f v = ATTITUDE.transform(new Vector3f(0.0f, 0.0f, 1.0f)).normalize();
        return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
    }

    public static net.minecraft.world.phys.Vec3 getPhysicsUp() {
        Vector3f v = ATTITUDE.transform(new Vector3f(0.0f, 1.0f, 0.0f)).normalize();
        return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
    }

    public static float getCamRoll() {
        return camRollDeg;
    }

    public static float getCamRoll(float partialTicks) {
        float t = Math.max(0.0f, Math.min(1.0f, partialTicks));
        float delta = RealisticFlight.wrapDegrees(camRollDeg - prevRollDeg);
        return prevRollDeg + delta * t;
    }

    public static int probeTravelCalls() {
        return travelCalls;
    }

    public static int probeActiveFlag() {
        return probeActive;
    }

    public static int probeFlyingFlag() {
        return probeFlying;
    }

    public static int probeWearingFlag(LocalPlayer player) {
        return player != null && ElytraPhysics.wearingUnit((LocalPlayer)player) ? 1 : 0;
    }

    public static float getStickPitch() {
        return stickPitch;
    }

    public static float getStickRoll() {
        return stickRoll;
    }

    private static float wrapDegrees(float angle) {
        while (angle > 180.0f) {
            angle -= 360.0f;
        }
        while (angle < -180.0f) {
            angle += 360.0f;
        }
        return angle;
    }

    private static float deadzone(float value, float threshold) {
        float magnitude = Math.abs(value);
        return magnitude <= threshold ? 0.0f : Math.signum(value) * (magnitude - threshold);
    }

    
    private static float cfgFloat(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, float fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get().floatValue() : fallback;
    }

    
    private static int cfgInt(net.minecraftforge.common.ForgeConfigSpec.IntValue value, int fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get().intValue() : fallback;
    }

    
    public static boolean cfgBool(net.minecraftforge.common.ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get().booleanValue() : fallback;
    }

    
    public static float cameraRollGain() {
        return RealisticFlight.cfgFloat(FxConfig.MANEUVER_CAMERA_ROLL_GAIN, 1.0f);
    }

    private static float curve(float value, float exponent) {
        float magnitude = Math.min(1.0f, Math.abs(value));
        return Math.signum(value) * (float)Math.pow(magnitude, (double)exponent);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void reset() {
        ATTITUDE.identity();
        OMEGA.set(0.0f, 0.0f, 0.0f);
        FlightBinds.reset();
        camYawDeg = 0.0f;
        camPitchDeg = 0.0f;
        camRollDeg = 0.0f;
        prevYawDeg = 0.0f;
        prevPitchDeg = 0.0f;
        prevRollDeg = 0.0f;
        renderYawDeg = 0.0f;
        renderPitchDeg = 0.0f;
        renderRollDeg = 0.0f;
        lastCameraFrameNanos = 0L;
        poleInitialised = false;
        frontPoleInitialised = false;
        wasActive = false;
        frozenBodyYaw = Float.NaN;
    }

    static {
        lastTravelTick = Integer.MIN_VALUE;
        lastGuardX = Double.NaN;
        HIDE_HAND_KEY = new KeyMapping("key.projectmach.hide_hand", InputConstants.Type.KEYSYM, 298, "key.categories.projectmach");
        RENDER_ATTITUDE = new Quaternionf();
    }
}
