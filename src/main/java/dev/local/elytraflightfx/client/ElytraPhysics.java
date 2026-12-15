package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

















public final class ElytraPhysics {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    private static boolean engagedLogged;

    
    public static volatile boolean probeNoPhysicsBefore;
    public static volatile boolean probeNoPhysicsAtMove;
    public static volatile double probeIntendedMove;
    public static volatile double probeActualMove;

    
    public static boolean wearingUnit(LocalPlayer player) {
        if (player == null) {
            return false;
        }
        
        
        if (!dev.local.elytraflightfx.api.ProjectMachApi.externalFlightAllowed(player)) {
            return false;
        }
        
        boolean unitRequired = !dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                || dev.local.elytraflightfx.FxConfig.REQUIRE_DRIVE_UNIT.get();
        if (!unitRequired) {
            return true;
        }
        
        
        return dev.local.elytraflightfx.item.MachDriveItem.isWorn(player);
    }

    










    private static boolean hoverActive;
    
    private static final double WATER_HOVER_SPEED = 40.0D / 72.0D;
    
    private static final double LAVA_HOVER_SPEED = 30.0D / 72.0D;
    
    private static final double HOVER_SPEED_DEFAULT = 1.04D;
    
    private static final double HOVER_SPRINT_MULTIPLIER = 120.0D / 75.0D;
    




    private static final double HOVER_INERTIA = 0.18D;
    
    private static boolean wasWearingUnit;
    
    private static boolean wasInWater;
    
    private static boolean wasInLava;
    
    private static int lastJumpPressTick = -1;
    
    private static int cruiseLaunchGrace;
    
    private static int cruiseLaunchReasserts;
    
    private static int strayGlideTicks;
    
    private static boolean wasDrawingBow;
    
    private static final java.util.Set<Integer> seenArrows = new java.util.HashSet<>();

    
    public static void tickHoverState(LocalPlayer player) {
        if (player == null || !wearingUnit(player)) {
            hoverActive = false;
            wasInWater = false;
            wasInLava = false;
            lastJumpPressTick = -1;
            Autopilot.disengage("no unit");
            return;
        }

        
        
        if (player.isPassenger() || player.getVehicle() != null) {
            hoverActive = false;
            wasInWater = false;
            wasInLava = false;
            lastJumpPressTick = -1;
            Autopilot.disengage("riding");
            if (player.isFallFlying()) {
                stopGlideBilateral(player);
            }
            return;
        }
        
        
        
        
        
        if (player.isNoGravity() && !player.isFallFlying() && !hoverActive && !ChunkSkip.isSkipping()) {
            player.setNoGravity(false);
            MachProbe.event("no_gravity_cleared", "y=" + player.getY());
        }
        tickAimProbe(player);
        tickArrowProbe(player);
        ShoulderAim.tick(player);
        if (player.isFallFlying()) {
            glideReasserts = 0;
        }
        
        
        
        if (player.isFallFlying() || hoverActive) {
            ServerBridge bridge = ServerBridge.current(net.minecraft.client.Minecraft.getInstance());
            if (bridge != null) {
                bridge.syncRotation(player);
            }
        }
        
        
        
        if (player.isSpectator()) {
            hoverActive = false;
            wasInWater = false;
            wasInLava = false;
            lastJumpPressTick = -1;
            Autopilot.disengage("spectator");
            if (player.isFallFlying()) {
                stopGlideBilateral(player);
            }
            return;
        }
        
        
        
        if (SurvivalGate.offline()) {
            if (hoverActive) {
                hoverActive = false;
                MachProbe.event("hover", "core offline");
            }
            lastJumpPressTick = -1;
            Autopilot.disengage("core offline");
            if (player.isFallFlying()) {
                stopGlideBilateral(player);
                MachProbe.event("flight_end", "core offline");
            }
            return;
        }
        
        
        boolean dry = FuelGauge.empty();
        if (dry && hoverActive) {
            hoverActive = false;
            MachProbe.event("hover", "fuel out");
        }
        
        
        
        
        boolean inLava = player.isInLava();
        boolean lavaEntry = inLava && !wasInLava;
        wasInLava = inLava;
        if (inLava) {
            if ((lavaEntry && (player.isFallFlying() || hoverActive)) || player.isFallFlying()) {
                Autopilot.disengage("lava");
                endFlight(player, "lava contact");
                Vec3 motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x * 0.3D, Math.max(-0.3D, motion.y * 0.3D), motion.z * 0.3D);
                lastJumpPressTick = -1;
            }
        }
        
        
        
        
        boolean inWater = player.isInWater();
        boolean waterEntry = inWater && !wasInWater;
        wasInWater = inWater;
        if (waterEntry && (player.isFallFlying() || hoverActive)) {
            Autopilot.disengage("water");
            endFlight(player, "water landing");
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x * 0.25D, Math.min(0.0D, motion.y * 0.25D), motion.z * 0.25D);
            lastJumpPressTick = -1;
            return;
        }
        if (inWater && player.isFallFlying()) {
            
            endFlight(player, "water landing");
            lastJumpPressTick = -1;
            return;
        }
        
        
        
        Autopilot.tickGesture(player);
        Autopilot.tick(player);
        
        
        
        
        
        boolean touchingDown = player.verticalCollisionBelow
                || (player.onGround() && !player.isInWater() && !player.isInLava());
        
        
        if (touchingDown && cruiseLaunchGrace <= 0 && (player.isFallFlying() || hoverActive)) {
            endFlight(player, "ground contact");
        }
        if (cruiseLaunchGrace > 0) {
            cruiseLaunchGrace--;
            if (!player.isFallFlying() && !hoverActive && cruiseLaunchReasserts > 0
                    && !player.onGround() && !player.isInWater() && !player.isInLava()) {
                
                
                cruiseLaunchReasserts--;
                player.startFallFlying();
                try {
                    player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(
                            player, net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action
                                    .START_FALL_FLYING));
                } catch (Throwable ignored) {
                    
                }
                MachProbe.event("cruise_launch_reassert", "");
                LOG.info("[projectmach] cruise launch re-asserted after a flag sync");
            }
        }
        
        
        
        
        if (hoverActive && player.isFallFlying()) {
            if (++strayGlideTicks >= 2) {
                strayGlideTicks = 0;
                stopGlideBilateral(player);
                MachProbe.event("hover", "stray glide flag cleared");
                LOG.info("[projectmach] hover: cleared a stray glide flag (flag sync while hovering)");
            }
        } else {
            strayGlideTicks = 0;
        }
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (!ClientKeys.pressed(mc.options.keyJump)) {
            return;
        }
        if (BorderDash.isLocked()) {
            
            return;
        }
        
        
        int tick = player.tickCount;
        int window = cfgInt(FxConfig.MANEUVER_HOVER_DOUBLE_TAP_TICKS, 6);
        if (lastJumpPressTick >= 0 && tick - lastJumpPressTick <= window) {
            lastJumpPressTick = -1;
            if (player.isFallFlying()) {
                
                
                
                if (DabrBoost.getStage() < DabrBoost.STAGE2) {
                    stopGlideBilateral(player);
                    hoverActive = true;
                    
                    
                    
                    ChunkSkip.onHoverEntered(player);
                    MachProbe.event("hover", "back from stage=" + DabrBoost.getStage());
                    LOG.info("[projectmach] hover: switched back from subsonic stage {}", DabrBoost.getStage());
                } else {
                    MachProbe.event("hover", "blocked stage=" + DabrBoost.getStage());
                    LOG.info("[projectmach] hover ignored - only stages below supersonic hand back (stage {})",
                            DabrBoost.getStage());
                }
            } else if (hoverActive) {
                
                hoverActive = false;
                MachProbe.event("hover", "off - ground mode");
                LOG.info("[projectmach] hover: released to the ground state");
            } else if (dry) {
                
                MachProbe.event("hover", "no fuel");
            } else {
                hoverActive = true;
                ChunkSkip.onHoverEntered(player);
                if (player.onGround()) {
                    
                    
                    Vec3 motion = player.getDeltaMovement();
                    player.setDeltaMovement(motion.x, 0.42D, motion.z);
                }
                MachProbe.event("hover", "on");
            }
        } else {
            lastJumpPressTick = tick;
        }
    }

    



    public static boolean isHovering(LocalPlayer player) {
        return player != null && wearingUnit(player) && hoverActive && !FuelGauge.empty()
                && (!player.onGround() || player.isInWater() || player.isInLava())
                && !player.isFallFlying() && !player.getAbilities().flying;
    }

    









    public static boolean ownsLimbAnimation(LocalPlayer player) {
        if (player == null || !wearingUnit(player)) {
            return false;
        }
        return isHovering(player) || player.isFallFlying() || (cruiseLaunchGrace > 0 && !player.onGround());
    }

    
    public static boolean isHoverActive() {
        return hoverActive;
    }

    




    public static boolean suppressSneak(LocalPlayer player) {
        if (player == null || player.isSpectator() || !wearingUnit(player)) {
            return false;
        }
        return hoverActive || player.isFallFlying();
    }

    
    




    public static void tickUnitPresence(LocalPlayer player) {
        if (player == null) {
            wasWearingUnit = false;
            hoverActive = false;
            return;
        }
        boolean worn = wearingUnit(player);
        if (wasWearingUnit && !worn && player.isFallFlying()) {
            hoverActive = false;
            stopGlideBilateral(player);
            player.setDeltaMovement(player.getDeltaMovement().scale(0.5D));
            MachProbe.event("unit", "removed in flight: glide stopped");
        }
        wasWearingUnit = worn;
    }


    




    public static void suppressCreativeFlight(LocalPlayer player) {
        if (player == null || player.isSpectator() || !wearingUnit(player)) {
            return;
        }
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }
    
    public static boolean hoverAvailable() {
        return !SurvivalGate.offline() && !FuelGauge.empty();
    }

    
    public static void requestHover() {
        
        if (!hoverAvailable()) {
            return;
        }
        hoverActive = true;
    }

    
    public static void noteCruiseLaunch() {
        cruiseLaunchGrace = 12;
        cruiseLaunchReasserts = 2;
        strayGlideTicks = 0;
    }

    




    public static void stopGlideBilateral(LocalPlayer player) {
        player.stopFallFlying();
        ServerBridge bridge = ServerBridge.current(net.minecraft.client.Minecraft.getInstance());
        if (bridge != null) {
            bridge.clearServerGlide(player);
        }
    }

    
    private static int glideReasserts;
    
    private static final int GLIDE_REASSERT_LIMIT = 200;
    
    private static final double REASSERT_MIN_SPEED = 1.5D;

    







    




    public static boolean flyingForEffects(LocalPlayer player) {
        if (player == null || player.isSpectator() || player.onGround()
                || player.isInWater() || player.isInLava()) {
            return false;
        }
        if (!wearingUnit(player) || hoverActive || SurvivalGate.offline()) {
            return false;
        }
        return player.isFallFlying() || player.getDeltaMovement().length() >= REASSERT_MIN_SPEED;
    }

    public static boolean reassertFlight(LocalPlayer player) {
        if (player == null || !wearingUnit(player) || player.isSpectator() || player.onGround()
                || player.isInWater() || player.isInLava() || SurvivalGate.offline()
                
                
                
                
                
                || hoverActive
                
                
                || player.getDeltaMovement().length() < REASSERT_MIN_SPEED) {
            glideReasserts = 0;
            return false;
        }
        if (glideReasserts >= GLIDE_REASSERT_LIMIT) {
            glideReasserts = 0;
            return false;
        }
        boolean first = glideReasserts++ == 0;
        player.startFallFlying();
        try {
            player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(
                    player, net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action
                            .START_FALL_FLYING));
        } catch (Throwable ignored) {
            
        }
        if (first) {
            MachProbe.event("glide_reassert", "stage=" + DabrBoost.getStage());
            LOG.info("[projectmach] glide re-asserted after a stale flag sync (stage {})", DabrBoost.getStage());
        }
        return true;
    }

    
    public static void clearHover() {
        hoverActive = false;
        lastJumpPressTick = -1;
    }

    




    public static void endFlight(LocalPlayer player, String reason) {
        if (player == null) {
            return;
        }
        boolean wasFlying = player.isFallFlying();
        boolean wasHovering = hoverActive;
        hoverActive = false;
        lastJumpPressTick = -1;
        Autopilot.disengage("flight end");
        if (wasFlying) {
            stopGlideBilateral(player);
        }
        if (wasFlying || wasHovering) {
            MachProbe.event("flight_end", reason + (wasHovering ? " hover" : " cruise"));
        }
    }

    public static boolean enabled(LocalPlayer player) {
        if (player == null || !wearingUnit(player) || player.isSpectator()) {
            return false;
        }
        
        
        if (SurvivalGate.offline()) {
            return false;
        }
        
        if (!player.isFallFlying() && FuelGauge.empty()) {
            return false;
        }
        
        
        
        if ((player.isInWater() || player.isInLava()) && !hoverActive) {
            return false;
        }
        if (!player.isFallFlying()) {
            
            
            
            
            boolean grounded = player.onGround() && !player.isInWater() && !player.isInLava();
            if (player.getAbilities().flying || !hoverActive || grounded) {
                return false;
            }
        }
        if (!engagedLogged) {
            engagedLogged = true;
            LOG.info("[projectmach] own flight physics engaged (vanilla elytra branch replaced)");
            MachProbe.event("physics", "engaged");
        }
        return true;
    }

    
    public static void travel(LocalPlayer player) {
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_FLIGHT_PHYSICS.get()) {
            
            
            
            
            
            
            return;
        }
        if (player.isFallFlying() && RealisticFlight.isActive(player)) {
            RealisticFlight.travel(player);
            return;
        }
        if (!player.isFallFlying()) {
            travelHover(player);
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (!Double.isFinite(speed)) {
            player.setDeltaMovement(Vec3.ZERO);
            motion = Vec3.ZERO;
            speed = 0.0D;
        }
        double rawSpeed = speed;
        Vec3 heading = rawSpeed > 0.05D ? motion.scale(1.0D / rawSpeed) : player.getLookAngle();
        if (speed < 0.05D) {
            speed = 0.05D;
        }

        int stage = DabrBoost.getStage();
        double ceiling = DabrBoost.getStageCeiling(stage);
        double k = DabrBoost.dragCoefficient();
        double gravity = cfg(FxConfig.GRAVITY_MS, 9.81D) * 0.0025D;

        
        double pitchUp = -Math.sin(Math.toRadians(player.getXRot()));

        
        
        
        
        boolean countingDown = stage == DabrBoost.STAGE3
                && Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN;
        
        
        
        
        
        double throttle = Throttle.value();
        boolean throttled = !FuelGauge.empty() && stage != DabrBoost.OFF && !countingDown && throttle > 0.005D;
        double gravityAlong = -gravity * pitchUp;
        if (DabrBoost.isOverdriveBurning()) {
            
            
            
            speed += DabrBoost.overdriveAccelPerTick();
        } else {
            
            
            double thrustAccel = throttled
                    ? (stage == DabrBoost.OFF ? DabrBoost.cruiseAccel() : DabrBoost.thrustAccelPerTickSq(stage))
                            * throttle
                    : 0.0D;
            double drag = k * speed * speed;
            
            
            
            if (stage != DabrBoost.OFF && speed > ceiling) {
                drag = Math.min(drag, DabrBoost.overloadFallbackPerTick());
            }
            
            
            if (throttled) {
                DabrBoost.noteThrottleHeld();
            } else if (DabrBoost.coastDelayActive()) {
                drag = 0.0D;
            }
            speed = Math.max(0.0D, speed + thrustAccel - drag + gravityAlong);
        }
        
        
        if (stage == DabrBoost.STAGE2 && speed > ceiling) {
            speed = Math.max(ceiling, speed - DabrBoost.overloadFallbackPerTick());
        }

        
        
        
        if (stage != DabrBoost.STAGE3) {
            double limit = cfg(FxConfig.ABSOLUTE_SPEED_LIMIT, 200.0D);
            if (stage != DabrBoost.OFF) {
                
                
                double slack = (stage == DabrBoost.STAGE1 && !SurvivalGate.supersonicAllowed()) ? 1.0D : 1.05D;
                limit = Math.min(limit, ceiling * slack);
            } else {
                
                limit = Math.min(limit, DabrBoost.cruiseMax());
            }
            speed = Math.min(speed, limit);
        }

        
        

        
        
        
        
        
        Vec3 look = player.getLookAngle();
        double dot = Math.max(-1.0D, Math.min(1.0D, heading.dot(look)));
        double turned = Math.acos(dot);
        if (cfgBool(FxConfig.ENABLE_TURN_ASSIST, true)) {
            double cost = cfg(FxConfig.TURN_SPEED_COST, 0.18D) * (turned / Math.PI);
            speed *= 1.0D - Math.max(0.0D, Math.min(0.9D, cost));
        }
        if (FlightFeel.isManeuverMode()) {
            
            
            double maxTurn = 0.05D;
            if (turned > maxTurn) {
                Vec3 axis = heading.cross(look);
                heading = axis.lengthSqr() < 1.0E-8D ? look : rotateAround(heading, axis.normalize(), maxTurn).normalize();
            } else {
                heading = look;
            }
        } else {
            heading = look;
        }

        probe(player, stage, speed, heading, look, turned);

        Vec3 next = heading.scale(speed);
        
        
        
        double glideSpeed = cfg(FxConfig.STALL_SPEED, 0.5D);
        if (speed < glideSpeed) {
            double deficit = (glideSpeed - speed) / glideSpeed;
            double sink = Math.max(0.0D, Math.min(1.0D, deficit)) * cfg(FxConfig.STALL_SINK, 0.2D);
            next = next.add(0.0D, -sink, 0.0D);
        }
        
        
        
        
        double horizontalSpeed = Math.sqrt(next.x * next.x + next.z * next.z);
        probeNoPhysicsBefore = player.noPhysics;
        boolean skipCollision = ChunkSkip.shouldSkipCollision(player, horizontalSpeed);
        if (!skipCollision) {
            
            next = ChunkSkip.landingFlare(player, next);
        }
        
        
        
        next = Autopilot.apply(player, next);
        player.noPhysics = skipCollision;
        probeNoPhysicsAtMove = player.noPhysics;
        probeIntendedMove = next.length();
        player.setDeltaMovement(next);
        player.move(MoverType.SELF, next);
        probeActualMove = player.getDeltaMovement().length();

        
        if (player.onGround()) {
            stopGlideBilateral(player);
        }
    }

    



    
    private static Vec3 rotateAround(Vec3 vector, Vec3 axis, double angleRad) {
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        return vector.scale(cos).add(axis.cross(vector).scale(sin)).add(axis.scale(axis.dot(vector) * (1.0D - cos)));
    }

    private static void travelHover(LocalPlayer player) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        double speed = cfg(FxConfig.HOVER_SPEED, HOVER_SPEED_DEFAULT);
        
        if (!player.isInWater() && !player.isInLava() && mc.options != null && mc.options.keySprint.isDown()) {
            speed *= HOVER_SPRINT_MULTIPLIER;
        }
        
        
        if (player.isInWater()) {
            speed = Math.min(speed, WATER_HOVER_SPEED);
        }
        
        if (player.isInLava()) {
            speed = Math.min(speed, LAVA_HOVER_SPEED);
        }
        
        double forward = (mc.options.keyUp.isDown() ? 1.0D : 0.0D) - (mc.options.keyDown.isDown() ? 1.0D : 0.0D);
        
        double strafe = (mc.options.keyLeft.isDown() ? 1.0D : 0.0D) - (mc.options.keyRight.isDown() ? 1.0D : 0.0D);
        double vertical = (mc.options.keyJump.isDown() ? 1.0D : 0.0D)
                - (mc.options.keyShift.isDown() ? 1.0D : 0.0D);
        
        
        
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        Vec3 target = new Vec3(
                (strafe * cos - forward * sin) * speed,
                vertical * speed,
                (forward * cos + strafe * sin) * speed);
        
        if (target.lengthSqr() > speed * speed) {
            target = target.normalize().scale(speed);
        }
        
        
        
        Vec3 current = player.getDeltaMovement();
        Vec3 velocity = current.lerp(target, HOVER_INERTIA);
        if (current.length() <= speed && velocity.lengthSqr() > speed * speed) {
            velocity = velocity.normalize().scale(speed);
        }
        if (velocity.lengthSqr() < 1.0E-6D) {
            velocity = Vec3.ZERO;
        }
        player.setDeltaMovement(velocity);
        probeNoPhysicsBefore = player.noPhysics;
        player.noPhysics = false;
        probeNoPhysicsAtMove = false;
        probeIntendedMove = velocity.length();
        player.move(MoverType.SELF, velocity);
        probeActualMove = player.getDeltaMovement().length();
    }

    
    private static void probe(LocalPlayer player, int stage, double speed, Vec3 heading, Vec3 look, double angle) {
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_DEBUG.get()) {
            return;
        }
        if (player.tickCount % 10 != 0) {
            return;
        }
        LOG.info("[projectmach] flight: stage={} speed={}/t mach={} pitch={} heading=({},{},{}) look=({},{},{}) angle={}",
                stage, f(speed), f(speed / 17.15D), f(player.getXRot()),
                f(heading.x), f(heading.y), f(heading.z),
                f(look.x), f(look.y), f(look.z), f(Math.toDegrees(angle)));
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }

    





    private static void tickAimProbe(LocalPlayer player) {
        boolean drawingBow = player.isUsingItem()
                && player.getUseItem().is(net.minecraft.world.item.Items.BOW);
        if (wasDrawingBow && !drawingBow) {
            try {
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
                net.minecraft.server.level.ServerPlayer sp = server == null ? null
                        : server.getPlayerList().getPlayer(player.getUUID());
                if (sp == null) {
                    MachProbe.event("aim_release", "no integrated server player");
                } else {
                    MachProbe.event("aim_release", String.format(java.util.Locale.ROOT,                            "client yaw=%.2f pitch=%.2f pos=(%.2f,%.2f,%.2f) | server yaw=%.2f pitch=%.2f"
                                    + " pos=(%.2f,%.2f,%.2f) | stale=%s hover=%s glide=%s",
                            player.getYRot(), player.getXRot(), player.getX(), player.getY(), player.getZ(),
                            sp.getYRot(), sp.getXRot(), sp.getX(), sp.getY(), sp.getZ(),
                            ChunkSkip.isPositionStale(), isHovering(player), player.isFallFlying()));
                }
            } catch (Throwable t) {
                MachProbe.event("aim_release", "probe failed: " + t);
            }
        }
        wasDrawingBow = drawingBow;
    }

    




    private static void tickArrowProbe(LocalPlayer player) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) {
            seenArrows.clear();
            return;
        }
        try {
            java.util.List<net.minecraft.world.entity.projectile.AbstractArrow> arrows =
                    mc.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class,
                            player.getBoundingBox().inflate(24.0D),
                            arrow -> arrow.getOwner() == player);
            for (net.minecraft.world.entity.projectile.AbstractArrow arrow : arrows) {
                if (!seenArrows.add(arrow.getId())) {
                    continue;
                }
                net.minecraft.world.phys.Vec3 pos = arrow.position();
                net.minecraft.world.phys.Vec3 velocity = arrow.getDeltaMovement();
                MachProbe.event("arrow_spawn", String.format(java.util.Locale.ROOT,
                        "pos=(%.2f,%.2f,%.2f) eye=(%.2f,%.2f,%.2f) vel=(%.2f,%.2f,%.2f)"
                                + " | player pitch=%.2f yaw=%.2f",
                        pos.x, pos.y, pos.z, player.getX(), player.getEyeY(), player.getZ(),
                        velocity.x, velocity.y, velocity.z, player.getXRot(), player.getYRot()));
            }
            if (seenArrows.size() > 128) {
                seenArrows.clear();
            }
        } catch (Throwable ignored) {
            
        }
    }

    
    private static boolean thrustHeld() {
        return Throttle.engaged();
    }

    private static double cfg(net.minecraftforge.common.ForgeConfigSpec.DoubleValue value, double fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static boolean cfgBool(net.minecraftforge.common.ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static int cfgInt(net.minecraftforge.common.ForgeConfigSpec.IntValue value, int fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private ElytraPhysics() {
    }
}