package dev.local.elytraflightfx.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.List;







public final class SurvivalEngine {

    public record UpgradeResult(boolean success, SurvivalFeedback feedback) {
    }

    private SurvivalEngine() {
    }

    
    public static void tick(ServerPlayer player) {
        if (!SurvivalConfig.survivalEnabled() || player.isCreative() || player.isSpectator()) {
            return;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            MachPlayerData.clearLastPos(player);
            return;
        }
        MachCoreData.initialise(core, player);
        
        
        boolean logFlight = MachPlayerData.logEnabled(player);

        int heatLevel = MachPlayerData.track(player, SurvivalRules.TRACK_HEAT);
        int coolLevel = MachPlayerData.track(player, SurvivalRules.TRACK_COOL);
        int fuelLevel = MachPlayerData.track(player, SurvivalRules.TRACK_FUEL);
        double tank = SurvivalRules.tankMax(fuelLevel);
        double cap = SurvivalRules.heatCap(heatLevel);
        double fuel = MachCoreData.fuel(core);
        double heat = MachCoreData.heat(core);
        boolean offline = MachCoreData.offline(core);
        double fuelBefore = fuel;

        SurvivalReports.Report report = SurvivalReports.get(player);
        boolean flying = report != null ? report.flying() : player.isFallFlying();
        boolean hovering = report != null && report.hover();
        
        
        
        
        
        boolean engineWorking = report != null && report.thrust() && !offline && fuel > 0.0D;
        int reportedStage = report != null ? report.stage() : -1;
        double reportSpeed = report != null ? report.speed() : player.getDeltaMovement().length();

        if (flying || hovering) {
            
            
            int stage = reportedStage >= 0 ? reportedStage : SurvivalRules.inferredStage(reportSpeed);
            
            
            
            
            boolean throttled = hovering || engineWorking;
            double burnSpeed = throttled ? reportSpeed : 0.0D;
            double costPerMinute = SurvivalRules.fuelPerMinute(burnSpeed, hovering, stage);
            double perTick = 1.0D / 1200.0D;
            fuel = Math.max(0.0D, fuel - costPerMinute * perTick * SurvivalConfig.fuelRateMultiplier());
            
            
            double machFactor = Math.max(1.0D, burnSpeed / SurvivalRules.MACH1_SPEED);
            
            
            heat = Math.min(cap, heat + costPerMinute * perTick * SurvivalConfig.heatRateMultiplier()
                    * SurvivalRules.HEAT_PER_FUEL * machFactor * heatEnvironment(player));
            if (flying && report != null && SurvivalReports.consumeJump(player)) {
                
                
                
                SurvivalReports.consumeIgnition(player);
                MachCoreData.addBurst(core, SurvivalRules.JUMP_FUEL, SurvivalRules.JUMP_HEAT);
                if (logFlight) {
                    MachPlayerData.count(player, MachPlayerData.Counter.BORDER_JUMP);
                }
            } else if (flying && report != null && SurvivalReports.consumeIgnition(player)) {
                MachCoreData.addBurst(core, SurvivalRules.OVERDRIVE_FUEL, SurvivalRules.OVERDRIVE_HEAT);
                if (logFlight) {
                    MachPlayerData.count(player, MachPlayerData.Counter.OVERDRIVE);
                }
            }
            if (flying && report != null && SurvivalReports.consumeBoost(player)) {
                
                MachCoreData.addBurst(core, SurvivalRules.BOOST_FUEL, SurvivalRules.BOOST_HEAT);
            }
            if (logFlight) {
                MachPlayerData.addFlightTick(player);
                if (MachPlayerData.sessionTicks(player) == 0L) {
                    MachPlayerData.count(player, MachPlayerData.Counter.FLIGHT);
                }
                MachPlayerData.addSessionTick(player);
                MachPlayerData.addStageTick(player, displayStage(flying, hovering, reportedStage, player));
                
                
                double reportKmh = reportSpeed * 20.0D * 3.6D;
                MachPlayerData.recordSpeed(player, reportKmh);
                MachPlayerData.recordAltitude(player, report != null ? report.altitude() : player.getY());
                if (report != null) {
                    
                    MachPlayerData.addMileageKm(player, Math.max(0.0D, reportSpeed) / 1000.0D);
                } else {
                    sampleMileage(player);
                }
            }
        } else {
            MachPlayerData.resetSession(player);
            if (SurvivalConfig.naturalRefuelEnabled() && player.onGround()) {
                fuel = Math.min(tank, fuel + SurvivalRules.NATURAL_REFUEL_PER_MINUTE / 1200.0D);
            }
            MachPlayerData.clearLastPos(player);
        }

        
        
        if (!engineWorking) {
            heat = Math.max(0.0D, heat - idleCoolingPerTick(player, coolLevel));
        }

        
        
        
        double burstFuel = MachCoreData.burstFuel(core);
        double burstHeat = MachCoreData.burstHeat(core);
        if (burstFuel > 0.0D || burstHeat > 0.0D) {
            double fuelStep = Math.min(burstFuel, SurvivalRules.BURST_FUEL_PER_TICK);
            double heatStep = Math.min(burstHeat, SurvivalRules.BURST_HEAT_PER_TICK);
            fuel = Math.max(0.0D, fuel - fuelStep);
            heat = Math.min(cap, heat + heatStep);
            MachCoreData.setBurst(core, burstFuel - fuelStep, burstHeat - heatStep);
        }

        if (!offline && heat >= cap - 1.0E-6D) {
            offline = true;
            if (logFlight) {
            MachPlayerData.count(player, MachPlayerData.Counter.OVERHEAT);
        }
        } else if (offline && heat <= SurvivalRules.OFFLINE_RECOVERY_PERCENT / 100.0D * cap) {
            offline = false;
        }

        MachPlayerData.addFuelBurned(player, Math.max(0.0D, fuelBefore - fuel));
        MachCoreData.setFuel(core, fuel);
        MachCoreData.setHeat(core, heat);
        MachCoreData.setOffline(core, offline);
    }

    



    private static boolean airborne(ServerPlayer player) {
        SurvivalReports.Report report = SurvivalReports.get(player);
        if (report != null) {
            return report.flying() || report.hover();
        }
        return player.isFallFlying();
    }

    
    private static boolean hasElytra(ServerPlayer player) {
        if (player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                .is(net.minecraft.world.item.Items.ELYTRA)) {
            return true;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(net.minecraft.world.item.Items.ELYTRA)) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(net.minecraft.world.item.Items.ELYTRA)) {
                return true;
            }
        }
        return false;
    }

    
    private static boolean hasDragonEgg(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(net.minecraft.world.item.Items.DRAGON_EGG)) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(net.minecraft.world.item.Items.DRAGON_EGG)) {
                return true;
            }
        }
        return false;
    }

    
    private static int displayStage(boolean flying, boolean hovering, int reportedStage, ServerPlayer player) {
        if (hovering) {
            return 0;
        }
        if (!flying) {
            return 1;
        }
        if (reportedStage >= 4) {
            return 5;
        }
        if (reportedStage >= 0) {
            return Math.min(4, reportedStage + 1);
        }
        
        return Math.min(4, SurvivalRules.inferredStage(player.getDeltaMovement().length()) + 1);
    }

    



    private static double heatEnvironment(ServerPlayer player) {
        double environment = 1.0D;
        if (player.level().dimension() == net.minecraft.world.level.Level.NETHER) {
            environment *= SurvivalRules.HEAT_NETHER;
        }
        if (player.getY() < SurvivalRules.LOW_ALTITUDE_Y) {
            environment *= SurvivalRules.HEAT_LOW_ALTITUDE;
        }
        return environment;
    }

    






    private static double idleCoolingPerTick(ServerPlayer player, int coolLevel) {
        double environment = 1.0D;
        if (player.isInWater()) {
            environment *= SurvivalRules.COOLING_WATER;
        } else if (inPowderSnow(player)) {
            environment *= SurvivalRules.COOLING_POWDER_SNOW;
        }
        boolean cold = coldBiome(player);
        BlockPos pos = player.blockPosition();
        if (player.level().isRaining() && player.level().canSeeSky(pos)) {
            environment *= cold ? SurvivalRules.COOL_SNOW : SurvivalRules.COOL_RAIN;
        }
        if (cold) {
            environment *= SurvivalRules.COOL_COLD_BIOME;
        }
        double rate = SurvivalRules.coolingRate(coolLevel) * SurvivalConfig.coolingMultiplier();
        return rate * environment / 20.0D;
    }

    
    private static boolean coldBiome(ServerPlayer player) {
        return player.level().getBiome(player.blockPosition()).value().getBaseTemperature() < 0.15F;
    }

    private static boolean inPowderSnow(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        return player.level().getBlockState(pos).is(Blocks.POWDER_SNOW)
                || player.level().getBlockState(pos.above()).is(Blocks.POWDER_SNOW);
    }

    private static void sampleMileage(ServerPlayer player) {
        double x = player.getX();
        double z = player.getZ();
        String dimension = player.level().dimension().location().toString();
        if (MachPlayerData.hasLastPos(player) && dimension.equals(MachPlayerData.lastDimension(player))) {
            double dx = x - MachPlayerData.lastX(player);
            double dz = z - MachPlayerData.lastZ(player);
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > 0.0D && distance < 256.0D) {
                MachPlayerData.addMileageKm(player, distance / 1000.0D);
            }
        }
        MachPlayerData.setLastPos(player, x, z, dimension);
    }

    
    
    public static SurvivalFeedback chargeFromInventory(ServerPlayer player) {
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            return SurvivalFeedback.fail(SurvivalFeedback.NEED_CORE);
        }
        if (airborne(player)) {
            return SurvivalFeedback.fail(SurvivalFeedback.LAND_FIRST);
        }
        MachCoreData.initialise(core, player);
        double tank = SurvivalRules.tankMax(MachPlayerData.track(player, SurvivalRules.TRACK_FUEL));
        double fuel = Math.max(0.0D, MachCoreData.fuel(core));
        double needed = tank - fuel;
        if (needed <= 1.0E-6D) {
            return SurvivalFeedback.fail(SurvivalFeedback.CHARGE_FULL);
        }

        double gained = 0.0D;
        for (ItemStack stack : player.getInventory().items) {
            if (gained >= needed) {
                break;
            }
            gained += drain(stack, needed - gained);
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (gained >= needed) {
                break;
            }
            gained += drain(stack, needed - gained);
        }
        if (gained <= 0.0D) {
            return SurvivalFeedback.fail(SurvivalFeedback.CHARGE_NO_FUEL);
        }
        MachCoreData.setFuel(core, Math.min(tank, fuel + gained));
        MachPlayerData.addFuelCharged(player, gained);
        return SurvivalFeedback.success(SurvivalFeedback.CHARGE_OK, gained, 0.0D, -1);
    }

    
    private static double drain(ItemStack stack, double remaining) {
        if (stack.isEmpty()) {
            return 0.0D;
        }
        double value = SurvivalRules.fuelValue(stack);
        if (value <= 0.0D) {
            return 0.0D;
        }
        int used = (int) Math.min(stack.getCount(), Math.ceil(remaining / value));
        stack.shrink(used);
        return used * value;
    }

    
    public static UpgradeResult upgradeMk(ServerPlayer player) {
        if (!SurvivalConfig.survivalEnabled() || player.isCreative()) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.RULES_DISABLED));
        }
        if (airborne(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.LAND_FIRST));
        }
        if (!MachCoreData.hasCore(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.NEED_CORE));
        }
        int current = MachPlayerData.mk(player);
        int cap = Math.min(SurvivalRules.MAX_MK, SurvivalConfig.maxMkLevel());
        if (current >= cap) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.MK_CAP, 0.0D, cap));
        }
        if (current >= SurvivalRules.MAX_MK - 1 && !hasDragonEgg(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.NEED_DRAGON_EGG));
        }
        
        
        if (current == 1 && !hasElytra(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.NEED_ELYTRA));
        }

        int xpCost = (int) Math.max(0L, Math.round(SurvivalRules.MK_XP[current] * SurvivalConfig.xpCostMultiplier()));
        if (player.experienceLevel < xpCost) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.NEED_XP, xpCost, player.experienceLevel));
        }
        if (SurvivalConfig.requireBranchLevels()) {
            int[] tracks = SurvivalRules.MK_BRANCH_TRACKS[current];
            int[] levels = SurvivalRules.MK_BRANCH_LEVELS[current];
            for (int i = 0; i < tracks.length; i++) {
                int have = MachPlayerData.track(player, tracks[i]);
                if (have < levels[i]) {
                    return new UpgradeResult(false, SurvivalFeedback.branch(tracks[i], levels[i], have));
                }
            }
        }
        List<MachCosts.ItemCost> bill = MachCosts.mkBill(current);
        for (MachCosts.ItemCost cost : bill) {
            if (count(player, cost.item()) < cost.count()) {
                return new UpgradeResult(false, SurvivalFeedback.materials(
                        net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(cost.item()).toString(),
                        cost.count(), count(player, cost.item())));
            }
        }

        
        player.giveExperienceLevels(-xpCost);
        for (MachCosts.ItemCost cost : bill) {
            consume(player, cost.item(), cost.count());
        }
        MachPlayerData.setMk(player, current + 1);
        if (MachPlayerData.logEnabled(player)) {
            MachPlayerData.count(player, MachPlayerData.Counter.UPGRADE);
        }
        return new UpgradeResult(true, SurvivalFeedback.success(SurvivalFeedback.MK_UPGRADED, 0.0D, current + 1, -1));
    }

    public static UpgradeResult upgradeTrack(ServerPlayer player, int track) {
        if (!SurvivalConfig.survivalEnabled() || player.isCreative()) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.RULES_DISABLED));
        }
        if (airborne(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.LAND_FIRST));
        }
        if (!MachCoreData.hasCore(player)) {
            return new UpgradeResult(false, SurvivalFeedback.fail(SurvivalFeedback.NEED_CORE));
        }
        int level = MachPlayerData.track(player, track);
        if (level >= SurvivalRules.MAX_TRACK_LEVEL) {
            return new UpgradeResult(false, new SurvivalFeedback(SurvivalFeedback.TRACK_MAXED, 0.0D, 0.0D, track, "", false));
        }
        List<MachCosts.ItemCost> bill = MachCosts.trackBill(track, level);
        for (MachCosts.ItemCost cost : bill) {
            if (count(player, cost.item()) < cost.count()) {
                return new UpgradeResult(false, SurvivalFeedback.materials(
                        net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(cost.item()).toString(),
                        cost.count(), count(player, cost.item())));
            }
        }
        for (MachCosts.ItemCost cost : bill) {
            consume(player, cost.item(), cost.count());
        }
        MachPlayerData.setTrack(player, track, level + 1);
        if (MachPlayerData.logEnabled(player)) {
            MachPlayerData.count(player, MachPlayerData.Counter.UPGRADE);
        }
        return new UpgradeResult(true, SurvivalFeedback.success(SurvivalFeedback.TRACK_UPGRADED, level + 1, 0.0D, track));
    }

    
    public static int count(ServerPlayer player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(item)) {
                count += stack.getCount();
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void consume(ServerPlayer player, Item item, int amount) {
        int left = amount;
        for (ItemStack stack : player.getInventory().items) {
            if (left <= 0) {
                return;
            }
            if (!stack.isEmpty() && stack.is(item)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (left <= 0) {
                return;
            }
            if (!stack.isEmpty() && stack.is(item)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
    }

    public static String trackName(int track) {
        return switch (track) {
            case SurvivalRules.TRACK_HEAT -> "heat cap";
            case SurvivalRules.TRACK_COOL -> "cooling";
            case SurvivalRules.TRACK_FUEL -> "fuel tank";
            default -> "unknown";
        };
    }

    
    public static Component message(String text) {
        return Component.literal("Project MACH | " + text);
    }
}
