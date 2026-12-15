package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

















public class DabrBoost {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    



    private static java.nio.file.Path telemetryPath() {
        return net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath()
                .resolve("logs").resolve("elytra-telemetry.csv");
    }

    public static final int OFF = 0;
    public static final int STAGE1 = 1;
    public static final int STAGE2 = 2;
    public static final int STAGE3 = 3;

    private static volatile int stage = OFF;
    
    private static volatile int ignitePulseTicks;
    
    private static final long DOUBLE_PRESS_MS = 300L;
    private static long lastBoostPressMs;
    
    private static long lastThrottleTick = Long.MIN_VALUE / 4;

    
    private static double stageTarget;
    
    private static int underFloorTicks;
    
    private static int stage3TicksLeft;
    
    private static final int BURNOUT_DECEL_TICKS = 5 * 20;
    private static int burnoutDecelTicks;
    
    private static double burnoutDecelFrom;
    
    private static int cooldownTicks;
    
    private static boolean brakeWasDown;
    



    private static boolean supersonicBoostPending;

    
    public static final int DENY_NONE = 0;
    
    public static final int DENY_FUEL = 1;
    
    public static final int DENY_HEAT = 2;
    
    private static final int DENY_PULSE_TICKS = 24;
    
    private static volatile int denyPulseTicks;
    
    private static volatile int denyReason;

    
    private static int readyFlashTicks;
    private static final int COOLDOWN_TICKS = 400;

    
    private static final double MACH1_SPEED = 17.15D;

    




    private static final double STAGE2_FALLBACK_SPEED = MACH1_SPEED * 0.95D;

    
    private static final int CANCEL_COOLDOWN_TICKS = 100;
    
    private static final int DEFAULT_COOLDOWN_TICKS = 1200;
    
    private static final double STAGE3_ARM_MACH = 4.75D;

    
    public static double mach1Speed() {
        return MACH1_SPEED;
    }

    
    public static double overdriveArmSpeed() {
        
        
        return MACH1_SPEED * STAGE3_ARM_MACH;
    }

    
    public static boolean consumeSupersonicBoost() {
        boolean pending = supersonicBoostPending;
        supersonicBoostPending = false;
        return pending;
    }

    
    public static boolean hasSupersonicBoost() {
        return supersonicBoostPending;
    }

    
    public static int getDenyPulseTicks() {
        return denyPulseTicks;
    }

    
    public static int getDenyReason() {
        return denyReason;
    }


    
    public static int denyPulseLength() {
        return DENY_PULSE_TICKS;
    }

    






    public static boolean affordable(double fuelCost, double heatCost) {
        if (!SurvivalClientState.survivalActive() || !SurvivalClientState.hasCore()) {
            return true;   
        }
        if (SurvivalClientState.offline()) {
            return false;
        }
        double margin = 1.0D;
        if (SurvivalClientState.fuel() < fuelCost + margin) {
            return false;
        }
        
        return SurvivalClientState.heat() + heatCost + margin < SurvivalClientState.cap();
    }

    





    public static boolean canAffordOverdrive() {
        return affordable(SurvivalRules.OVERDRIVE_FUEL, SurvivalRules.OVERDRIVE_HEAT);
    }

    




    public static boolean overdriveAvailable() {
        return SurvivalGate.stageAllowed(STAGE3) && cooldownTicks <= 0 && canAffordOverdrive();
    }

    



    public static boolean canAffordBurst(double fuelCost, double heatCost) {
        if (affordable(fuelCost, heatCost)) {
            return true;
        }
        if (!SurvivalClientState.survivalActive() || !SurvivalClientState.hasCore()
                || SurvivalClientState.offline()) {
            return false;   
        }
        boolean fuelShort = SurvivalClientState.fuel() < fuelCost + 1.0D;
        refuse(fuelShort ? DENY_FUEL : DENY_HEAT);
        return false;
    }

    
    private static void refuse(int reason) {
        denyReason = reason;
        denyPulseTicks = DENY_PULSE_TICKS;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (!dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                    || dev.local.elytraflightfx.FxConfig.ENABLE_SOUND.get()) {
                float gain = dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                        ? (float) dev.local.elytraflightfx.FxConfig.MASTER_VOLUME.get().doubleValue() : 1.0F;
                EffectEditMode.playSound(mc.getSoundManager(), net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        dev.local.elytraflightfx.ElytraFlightFx.UI_DENY.get(), 1.0F, gain));
            }
        }
        LOG.info("[projectmach] supersonic boost refused ({}): fuel {} / tank {}, heat {} / cap {}",
                reason == DENY_FUEL ? "fuel" : "heat",
                String.format("%.1f", SurvivalClientState.fuel()),
                String.format("%.0f", SurvivalClientState.tank()),
                String.format("%.1f", SurvivalClientState.heat()),
                String.format("%.0f", SurvivalClientState.cap()));
    }

    public static boolean isActive() {
        return stage != OFF;
    }

    public static int getCooldownTicks() {
        return cooldownTicks;
    }

    public static int getReadyFlashTicks() {
        return readyFlashTicks;
    }

    
    public static boolean isOverdriveReady() {
        return cooldownTicks <= 0;
    }

    public static int getStage() {
        return stage;
    }

    
    public static int getIgnitePulseTicks() {
        return ignitePulseTicks;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (ignitePulseTicks > 0) {
            ignitePulseTicks--;
        }

        if (readyFlashTicks > 0) {
            readyFlashTicks--;
        }

        if (denyPulseTicks > 0) {
            denyPulseTicks--;
        }

        if (cooldownTicks > 0) {
            cooldownTicks--;
            if (cooldownTicks == 0) {
                readyFlashTicks = 60;
                ClientFxHandler.playCooldownReady();
                LOG.info("[projectmach] overdrive cooldown finished");
            }
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        FuelGauge.tick();
        
        
        if (player != null && player.isSpectator()) {
            if (stage != OFF) {
                leave("spectator");
            }
            ElytraPhysics.clearHover();
            return;
        }
        if (player != null && FuelGauge.empty() && stage != OFF) {
            leave("out of fuel");
        }
        
        
        boolean brakeNow = FlightBinds.throttleDown() && Throttle.atZero();
        if (brakeNow && !brakeWasDown && player != null && stage == STAGE3) {
            cancelStage3(player);
        }
        brakeWasDown = brakeNow;
        ElytraPhysics.tickHoverState(player);

        if (MachBinds.pressed(MachBinds.BOOST)) {
            if (player != null && (player.isPassenger() || player.getVehicle() != null)) {
                
                
                
                LOG.info("[projectmach] boost ignored while riding a seat/vehicle");
            } else if (!ElytraPhysics.wearingUnit(player)) {
                
                LOG.info("[projectmach] overdrive ignored - no Mach Drive Unit equipped");
            } else if (player.onGround() && !player.isFallFlying()) {
                
                
                LOG.info("[projectmach] boost ignored on the ground - double jump to hover first");
            } else if (!player.isFallFlying()) {
                
                launchIntoCruise(player);
            } else if (stage == OFF) {
                enter(STAGE1, player);
            } else if (stage == STAGE1) {
                if (!SurvivalGate.supersonicAllowed()) {
                    
                    
                    LOG.info("[projectmach] supersonic boost ignored - SUPERSONIC stage not licensed");
                } else if (canAffordBurst(SurvivalRules.BOOST_FUEL, SurvivalRules.BOOST_HEAT)) {
                    enter(STAGE2, player);
                }
            } else if (stage == STAGE2) {
                double speed = player.getDeltaMovement().length();
                double armSpeed = overdriveArmSpeed();
                if (speed < armSpeed) {
                    
                    LOG.info("[projectmach] overdrive needs the red band to arm (speed {} < {})",
                            String.format("%.2f", speed), String.format("%.2f", armSpeed));
                } else if (cooldownTicks > 0) {
                    LOG.info("[projectmach] overdrive cooling down ({} ticks left)", cooldownTicks);
                } else if (!overdriveAvailable()) {
                    
                    
                    
                    LOG.info("[projectmach] overdrive not ready - fuel or heat headroom short (fuel {}, heat {} / cap {})",
                            String.format("%.1f", SurvivalClientState.fuel()),
                            String.format("%.1f", SurvivalClientState.heat()),
                            String.format("%.0f", SurvivalClientState.cap()));
                } else if (System.currentTimeMillis() - lastBoostPressMs <= DOUBLE_PRESS_MS) {
                    
                    lastBoostPressMs = 0L;
                    enter(STAGE3, player);
                } else {
                    lastBoostPressMs = System.currentTimeMillis();
                    LOG.info("[projectmach] overdrive armed - double tap the boost key to fire");
                }
            } else if (stage == STAGE3) {
                
                LOG.info("[projectmach] overdrive is irreversible - the burn cannot be cancelled");
            } else {
                LOG.info("[projectmach] overdrive already at max stage");
            }
        }

        if (stage != OFF) {
            tickActive(player);
        }
        
        
        clampAbsoluteSpeed(player);

        
        
        FxConfig.tickMigration();

        
        if (player != null && mc.level != null) {
            double ceiling = stage == OFF ? cruiseMax() : getStageCeiling(stage);
            recordTelemetry(mc.level.getGameTime(), stage, player.getDeltaMovement(), ceiling);
        }
    }

    








    private static void clampAbsoluteSpeed(LocalPlayer player) {
        if (player == null || !player.isFallFlying()) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (!Double.isFinite(speed)) {
            player.setDeltaMovement(Vec3.ZERO);
            return;
        }
        double limit = FxConfig.SPEC.isLoaded()
                ? FxConfig.ABSOLUTE_SPEED_LIMIT.get()
                : 140.0D;
        
        
        if (stage == STAGE3) {
            return;
        }
        
        
        
        if (stage != OFF) {
            double ceiling = getStageCeiling(stage);
            
            
            double slack = (stage == STAGE1 && !SurvivalGate.supersonicAllowed()) ? 1.0D : 1.05D;
            limit = Math.min(limit, ceiling * slack);
            if (burnoutDecelTicks > 0 && burnoutDecelFrom > limit) {
                
                
                double k = burnoutDecelTicks / (double) BURNOUT_DECEL_TICKS;
                limit = Math.max(limit, limit + (burnoutDecelFrom - limit) * k);
            }
        } else {
            
            limit = Math.min(limit, cruiseMax());
        }
        if (speed > limit && speed > 0.05D) {
            player.setDeltaMovement(motion.scale(limit / speed));
        }
    }

    




    public static double cruiseAccel() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.CRUISE_ACCEL.get() : 0.0175D;
    }

    
    public static double cruiseMax() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.CRUISE_MAX.get() : 4.4444D;
    }

    
    public static boolean isThrustHeld() {
        return Throttle.engaged();
    }

    






    private static void recordTelemetry(long tick, int stage, Vec3 motion, double ceiling) {
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.TELEMETRY_LOG.get()) {
            return;
        }
        try {
            java.nio.file.Path path = telemetryPath();
            boolean fresh = !java.nio.file.Files.exists(path);
            StringBuilder sb = new StringBuilder();
            if (fresh) {
                sb.append("tick,stage,speed,thrust,ceiling,vx,vy,vz\n");
            }
            sb.append(String.format(java.util.Locale.ROOT, "%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
                    tick, stage, motion.length(), Throttle.value(), ceiling,
                    motion.x, motion.y, motion.z));
            java.nio.file.Files.writeString(path, sb.toString(),
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            
        }
    }

    




    private static void launchIntoCruise(LocalPlayer player) {
        if (player != null && (player.isPassenger() || player.getVehicle() != null)) {
            LOG.info("[projectmach] cruise launch ignored - riding a seat/vehicle");
            return;
        }
        if (player == null || player.onGround() || player.isSpectator()) {
            LOG.info("[projectmach] launch ignored - jump and press jump again to hover first");
            return;
        }
        if (player.isInWater() || player.isInLava()) {
            
            LOG.info("[projectmach] cruise launch ignored - in fluid ({})",
                    player.isInWater() ? "water" : "lava");
            return;
        }
        if (!FuelGauge.canEngage()) {
            
            
            LOG.info("[projectmach] cruise launch ignored - not enough fuel ({})", FuelGauge.percentText());
            return;
        }
        if (!SurvivalGate.canCruise()) {
            LOG.info("[projectmach] cruise launch ignored - survival licence (needs MK-II)");
            return;
        }
        double launch = FxConfig.SPEC.isLoaded() ? FxConfig.CRUISE_LAUNCH_SPEED.get() : 3.0D;
        player.setDeltaMovement(player.getLookAngle().scale(launch));
        player.startFallFlying();
        
        
        
        
        
        try {
            player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(
                    player, net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        } catch (Throwable ignored) {
            
        }
        
        ElytraPhysics.clearHover();
        
        ElytraPhysics.noteCruiseLaunch();
        MachProbe.event("cruise_launch", "v=" + String.format("%.2f", launch));
        LOG.info("[projectmach] launched into cruise at {} blocks/tick", String.format("%.2f", launch));
    }

    private void tickActive(LocalPlayer player) {
        if (player == null) {
            leave("stopped gliding");
            return;
        }
        if (!player.isFallFlying()) {
            
            
            
            
            if (ElytraPhysics.reassertFlight(player)) {
                return;
            }
            leave("stopped gliding");
            return;
        }
        if (!ElytraPhysics.wearingUnit(player)) {
            leave("Mach Drive Unit removed");
            return;
        }
        if (SurvivalGate.offline()) {
            dropToLicenceStage(player);
            return;
        }
        if (!SurvivalGate.stageAllowed(stage)) {
            dropToLicenceStage(player);
            return;
        }
        if (stage == OFF && player.isFallFlying() && !SurvivalGate.canCruise()) {
            
            dropToLicenceStage(player);
            return;
        }

        
        if (stage == STAGE3) {
            Stage3Sequence.tick();
            
            
            Stage3Sequence.maybeLayerStage2Wind(stage3TicksLeft);
            if (stage3TicksLeft <= 0) {
                revertToStage2();
            } else {
                stage3TicksLeft--;
            }
        }

        double min = stageMin(stage);
        double max = stageMax(stage);
        double speed = player.getDeltaMovement().length();

        
        
        
        double throttle = Throttle.value();
        boolean thrusting = throttle > 0.005D;

        
        boolean countingDown = stage == STAGE3 && Stage3Sequence.getState() == Stage3Sequence.COUNTDOWN;

        
        
        
        Vec3 motion = player.getDeltaMovement();

        if (stageTarget > max) {
            stageTarget = Math.max(max, stageTarget - stage3Unwind());
        } else if (thrusting && !countingDown) {
            stageTarget = Math.min(max, Math.max(stageTarget, min) + thrustAccelPerTickSq(stage) * throttle);
        }
        if (!thrusting && !countingDown) {
            stageTarget = Math.min(stageTarget, speed);
        }
        motion = player.getDeltaMovement();
        speed = motion.length();

        
        
        
        if (stage == STAGE1 && speed >= MACH1_SPEED && !countingDown) {
            LOG.info("[projectmach] stage 1 broke Mach 1 - handing over to stage 2 (no ignition)");
            enter(STAGE2, player, true);
            return;
        }

        
        
        
        
        double floor = stage == STAGE2 ? Math.max(min * 0.9D, STAGE2_FALLBACK_SPEED) : min * 0.9D;
        if (stage != STAGE3 && !countingDown && speed < floor) {
            underFloorTicks++;
            if (underFloorTicks > 10) {
                if (stage == STAGE2) {
                    
                    
                    
                    LOG.info("[projectmach] stage 2 fell below {} - handing back to stage 1",
                            String.format("%.2f", floor));
                    enter(STAGE1, player, true);
                } else {
                    leave("slowed below " + String.format("%.2f", min));
                }
            }
        } else {
            underFloorTicks = 0;
        }
    }

    private static void enter(int newStage, LocalPlayer player) {
        
        int apiCap = dev.local.elytraflightfx.api.ProjectMachApi.externalTierCap(player);
        if (apiCap >= 0 && newStage > apiCap) {
            return;
        }
        enter(newStage, player, false);
    }

    





    private static void enter(int newStage, LocalPlayer player, boolean silent) {
        if (!FuelGauge.canEngage()) {
            LOG.info("[projectmach] boost unavailable - not enough fuel ({})", FuelGauge.percentText());
            return;
        }
        if (!SurvivalGate.stageAllowed(newStage)) {
            LOG.info("[projectmach] stage {} blocked by survival licence", newStage);
            return;
        }
        int previousStage = stage;
        stage = newStage;
        if (!silent && newStage == STAGE2 && previousStage == STAGE1) {
            
            supersonicBoostPending = true;
        }
        underFloorTicks = 0;
        stage3TicksLeft = newStage == STAGE3 ? stage3Duration() : 0;

        double min = stageMin(newStage);
        double max = stageMax(newStage);
        double speed = player.getDeltaMovement().length();
        if (silent) {
            
            stageTarget = speed;
        } else if (newStage == STAGE3) {
            
            stageTarget = speed;
        } else if (newStage == STAGE2) {
            
            
            double kick = Math.min(max, 1.1D * MACH1_SPEED);
            stageTarget = Math.max(speed, kick);
            if (stageTarget > speed) {
                push(player, stageTarget - speed);
            }
        } else if (newStage == STAGE1) {
            
            stageTarget = Math.max(speed, Math.min(max, 6.9444D));   
            if (stageTarget > speed) {
                push(player, stageTarget - speed);
            }
        } else {
            stageTarget = Math.max(speed, min);
        }

        if (!silent) {
            if (newStage != STAGE3) {
                
                ignitePulseTicks = 15;
            }
            if (newStage == STAGE2) {
                if (AfterburnerFx.jetpackVisualsEnabled()) {
                    
                    
                    
                    AfterburnerFx.onBoostKeyPress();
                    ClientFxHandler.suppressMachCrossing(50);
                } else {
                    
                    
                    ClientFxHandler.triggerBoom(newStage);
                }
            } else {
                ClientFxHandler.triggerBoom(newStage);
            }
            if (newStage == STAGE3) {
                
                
                BorderDash.arm(player);
                Stage3Sequence.begin();
            }
            ElytraSoundMute.silenceCurrent();
        }

        LOG.info("[projectmach] overdrive stage {}{} (speed {} -> {}, ceiling {})",
                newStage, silent ? " (silent hand over)" : "",
                String.format("%.2f", speed), String.format("%.2f", stageTarget), String.format("%.1f", max));
        MachProbe.event("stage", "stage=" + newStage + (silent ? " silent" : ""));
    }

    




    static void kickStage3() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || stage != STAGE3) {
            return;
        }
        double min = stageMin(STAGE3);
        double max = stageMax(STAGE3);
        double speed = player.getDeltaMovement().length();
        
        
        double ignition = Math.min(max, 2.05D * MACH1_SPEED);
        stageTarget = Math.max(speed, ignition);
        if (stageTarget > speed) {
            push(player, stageTarget - speed);
        }
        underFloorTicks = 0;
        ignitePulseTicks = 15;
        LOG.info("[projectmach] stage 3 kick: {} -> {}", String.format("%.2f", speed),
                String.format("%.2f", stageTarget));
        
        
        BorderDash.begin(player, stage3TicksLeft);
    }

    
    private static void clampToStageSpeed(int targetStage) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        double ceiling = stageMax(targetStage);
        if (speed > ceiling) {
            
            
            stageTarget = ceiling;
        }
    }

    







    private static void cancelStage3(LocalPlayer player) {
        if (stage != STAGE3) {
            return;
        }
        LOG.info("[projectmach] stage 3 cancelled by the pilot at {}/t",
                String.format("%.2f", player.getDeltaMovement().length()));
        BorderDash.finish("overdrive cancelled", false);
        stage = STAGE2;
        stage3TicksLeft = 0;
        underFloorTicks = 0;
        Stage3Sequence.stop();
        cooldownTicks = configuredCooldown();
        VoiceCallout.overdriveCancelled();
    }

    
    public static boolean burnoutDecelActive() {
        
        
        if (burnoutDecelTicks > 0) {
            burnoutDecelTicks--;
        }
        return burnoutDecelTicks > 0;
    }

    
    public static float burnoutDecelProgress() {
        return 1.0F - Math.max(0, burnoutDecelTicks) / (float) BURNOUT_DECEL_TICKS;
    }

    private static void revertToStage2() {
        LocalPlayer glider = Minecraft.getInstance().player;
        burnoutDecelFrom = glider == null ? 0.0D : glider.getDeltaMovement().length();
        burnoutDecelTicks = BURNOUT_DECEL_TICKS;
        stage = STAGE2;
        cooldownTicks = configuredCooldown();
        stage3TicksLeft = 0;
        underFloorTicks = 0;
        
        
        WindLoopSound carried = Stage3Sequence.revertToStage2();
        if (carried != null) {
            ClientFxHandler.adoptWindLoop(carried);
        }
        
        
        
        
        LocalPlayer burnedOut = Minecraft.getInstance().player;
        BorderDash.finish("overdrive burned out", false);
        
        
        
        MachProbe.event("od_end", "burnout ticks=" + stage3Duration()
                + " cooldown=" + cooldownTicks);
        LOG.info("[projectmach] stage 3 burned out at speed {} - back to stage 2, unwinding target {} to {}",
                burnedOut == null ? "?" : String.format("%.2f", burnedOut.getDeltaMovement().length()),
                String.format("%.2f", stageTarget), String.format("%.2f", stageMax(STAGE2)));
    }

    
    private static int configuredCooldown() {
        
        
        
        return FxConfig.SPEC.isLoaded()
                ? Math.max(0, FxConfig.STAGE3_COOLDOWN.get())
                : DEFAULT_COOLDOWN_TICKS;
    }

    
    private static int configuredCancelCooldown() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.STAGE3_CANCEL_COOLDOWN.get() : CANCEL_COOLDOWN_TICKS;
    }

    
    public static int stage3TicksLeftNow() {
        return stage3TicksLeft;
    }

    
    public static int stage3WindowTicks() {
        return stage3Duration();
    }

    private static int stage3Duration() {
        int fallback = Stage3Sequence.COUNTDOWN_TICKS + Stage3Sequence.BOOM_TICKS + Stage3Sequence.WIND_TICKS;
        return FxConfig.SPEC.isLoaded() ? FxConfig.STAGE3_DURATION.get() : fallback;
    }

    




    private static void dropToLicenceStage(LocalPlayer player) {
        if (SurvivalGate.offline()) {
            leave("core offline");
            ElytraPhysics.endFlight(player, "core offline");
            return;
        }
        int allowed = SurvivalGate.maxAllowedStage();
        if (allowed >= STAGE1) {
            if (stage > allowed) {
                enter(allowed, player, true);
                LOG.info("[projectmach] flight clamped to stage {} by survival licence", allowed);
            }
            return;
        }
        if (SurvivalGate.canCruise()) {
            leave("survival licence");
            return;
        }
        leave("survival licence");
        ElytraPhysics.stopGlideBilateral(player);
        ElytraPhysics.requestHover();
        LOG.info("[projectmach] licence fallback: gliding ended, back to hover");
    }

    private static void leave(String reason) {
        int previous = stage;
        if (previous == STAGE3) {
            cooldownTicks = configuredCooldown();
            
            clampToStageSpeed(STAGE1);
        }
        stage = OFF;
        stage3TicksLeft = 0;
        Stage3Sequence.stop();
        BorderDash.finish("overdrive off", false);
        LOG.info("[projectmach] overdrive OFF from stage {} ({})", previous, reason);
        MachProbe.event("stage", "stage=0 from=" + previous + " " + reason);

        
        
        playVanillaElytraSound();
    }

    private static void playVanillaElytraSound() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isFallFlying() || stage != OFF) {
            return;
        }
        try {
            mc.getSoundManager().play(
                    new net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance(mc.player));
        } catch (Throwable ignored) {
            
        }
    }

    private static void push(LocalPlayer player, double add) {
        Vec3 velocity = player.getDeltaMovement();
        double speed = velocity.length();
        Vec3 direction = speed > 0.05D ? player.getDeltaMovement().scale(1.0D / speed)
                            : player.getLookAngle();
        player.setDeltaMovement(velocity.add(direction.scale(add)));
    }

    private static double stageMin(int s) {
        boolean loaded = FxConfig.SPEC.isLoaded();
        if (s == STAGE3) {
            return loaded ? FxConfig.STAGE3_MIN.get() : 18.0D;
        }
        if (s == STAGE2) {
            return loaded ? FxConfig.STAGE2_MIN.get() : 10.0D;
        }
        return loaded ? FxConfig.STAGE1_MIN.get() : 5.0D;
    }

    










    public static double getStageCeiling(int s) {
        double ceiling = stageMax(s);
        if (s == STAGE1 && !SurvivalGate.supersonicAllowed()) {
            
            
            ceiling = Math.min(ceiling, SUBSONIC_CEILING);
        }
        return ceiling;
    }

    
    private static final double SUBSONIC_CEILING = 16.9785D;

    
    private static final double AIR_DENSITY = 1.225D;

    
    private static double mass() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.MASS_KG.get() : 45.0D;
    }

    






    public static double dragCoefficient() {
        double cda = FxConfig.SPEC.isLoaded() ? FxConfig.DRAG_AREA_M2.get() : 0.006D;
        return 0.5D * AIR_DENSITY * cda / mass();
    }

    
    public static double thrustForStage(int s) {
        if (!FxConfig.SPEC.isLoaded()) {
            return s == STAGE3 ? 3974.0D : s == STAGE2 ? 972.0D : 508.0D;
        }
        if (s == STAGE3) {
            return FxConfig.THRUST_OVERDRIVE_N.get();
        }
        if (s == STAGE2) {
            return FxConfig.THRUST_MAX_N.get();
        }
        return FxConfig.THRUST_PUSH_N.get();
    }

    
    public static double thrustAccelPerTickSq(int s) {
        return thrustForStage(s) / mass() * 0.0025D;
    }

    




    private static double stageMax(int s) {
        double k = dragCoefficient();
        if (k < 1.0E-9D) {
            return 60.0D;
        }
        double derived = Math.sqrt(thrustAccelPerTickSq(s) / k);
        
        
        
        if (s == STAGE1) {   
            return Math.min(derived, 17.5D);
        }
        return derived;
    }

    
    public static void noteThrottleHeld() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            lastThrottleTick = mc.level.getGameTime();
        }
    }

    
    public static boolean coastDelayActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        int delay = FxConfig.SPEC.isLoaded() ? FxConfig.DRAG_DELAY_TICKS.get() : 40;
        return mc.level.getGameTime() - lastThrottleTick <= delay;
    }

    
    private static double stage3Unwind() {
        return FxConfig.SPEC.isLoaded() ? FxConfig.STAGE3_UNWIND.get() : 0.22D;
    }

    






    public static double overdriveAccelPerTick() {
        
        double dash = BorderDash.accelOverride();
        if (dash > 0.0D) {
            return dash;
        }
        double kmhPerSecond = FxConfig.SPEC.isLoaded() ? FxConfig.STAGE3_ACCEL_KMH_PER_SEC.get() : 500.0D;
        return kmhPerSecond / 20.0D / 72.0D;
    }

    
    public static double overloadFallbackPerTick() {
        double kmhPerSecond = FxConfig.SPEC.isLoaded() ? FxConfig.STAGE3_FALLBACK_KMH_PER_SEC.get() : 720.0D;
        return kmhPerSecond / 20.0D / 72.0D;
    }

    
    public static boolean isOverdriveBurning() {
        return stage == STAGE3 && Stage3Sequence.getState() == Stage3Sequence.BURNING;
    }
}
