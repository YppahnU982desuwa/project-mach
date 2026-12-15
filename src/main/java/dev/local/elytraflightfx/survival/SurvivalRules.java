package dev.local.elytraflightfx.survival;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;






public final class SurvivalRules {

    public static final int TRACK_HEAT = 0;
    public static final int TRACK_COOL = 1;
    public static final int TRACK_FUEL = 2;
    public static final int TRACK_COUNT = 3;
    public static final int MAX_MK = 6;
    public static final int MAX_TRACK_LEVEL = 10;

    public static final int[] MK_XP = {0, 15, 25, 35, 50, 75};

    



    public static final int[][] MK_BRANCH_TRACKS = {{}, {}, {TRACK_COOL}, {TRACK_HEAT, TRACK_COOL}, {TRACK_HEAT, TRACK_FUEL}, {TRACK_HEAT, TRACK_COOL, TRACK_FUEL}};
    public static final int[][] MK_BRANCH_LEVELS = {{}, {}, {3}, {5, 5}, {8, 8}, {10, 10, 10}};

    
    
    public static final double[] TANK_LEVELS = {40.0D, 43.0D, 46.0D, 50.0D, 55.0D, 61.0D, 70.0D, 82.0D, 96.0D, 110.0D, 120.0D};
    





    public static final double[] HEAT_CAP_LEVELS = {80.0D, 95.0D, 115.0D, 145.0D, 185.0D, 240.0D, 400.0D, 700.0D, 1100.0D, 1500.0D, 2000.0D};
    public static final double COOLING_BASE = 0.40D;
    public static final double COOLING_PER_LEVEL = 0.04D;
    public static final double COOLING_WATER = 10.0D;
    public static final double COOLING_POWDER_SNOW = 20.0D;
    
    public static final double COOL_RAIN = 5.0D;
    public static final double COOL_SNOW = 8.0D;
    
    public static final double COOL_COLD_BIOME = 1.5D;
    
    public static final double HEAT_NETHER = 1.5D;
    




    public static final double LOW_ALTITUDE_Y = 1000.0D;
    public static final double HEAT_LOW_ALTITUDE = 1.25D;
    




    public static final double OFFLINE_RECOVERY_PERCENT = 50.0D;

    





    public static final double HEAT_PER_FUEL = 3.0D;

    
    public static final double COST_HOVER = 0.30D;
    public static final double COST_CRUISE = 0.75D;
    public static final double COST_PUSH = 0.50D;
    public static final double COST_SUPERSONIC = 1.00D;
    public static final double OVERDRIVE_FUEL = 30.0D;
    
    public static final double OVERDRIVE_HEAT = 30.0D;
    public static final double JUMP_FUEL = 30.0D;
    public static final double JUMP_HEAT = 30.0D;
    



    public static final double BOOST_FUEL = 3.0D;
    public static final double BOOST_HEAT = 3.0D;

    





    public static final double MACH1_SPEED = 17.15D;
    
    public static final double SUPERSONIC_TOP_SPEED = MACH1_SPEED * 5.0D;

    



    public static final double BURST_DRAIN_SECONDS = 2.5D;
    public static final double BURST_FUEL_PER_TICK = OVERDRIVE_FUEL / (BURST_DRAIN_SECONDS * 20.0D);
    public static final double BURST_HEAT_PER_TICK = OVERDRIVE_HEAT / (BURST_DRAIN_SECONDS * 20.0D);

    



    public static double stageFloor(int stage) {
        return switch (stage) {
            case 1 -> COST_PUSH;
            case 2 -> COST_SUPERSONIC;
            case 3 -> 0.0D;
            default -> COST_CRUISE;
        };
    }

    




    public static double fuelPerMinute(double speedBpt, boolean hover, int stage) {
        if (hover) {
            return COST_HOVER;
        }
        if (stage >= 3) {
            return 0.0D;
        }
        return Math.max(stageFloor(stage), Math.max(0.0D, speedBpt) / MACH1_SPEED);
    }

    
    public static int inferredStage(double speedBpt) {
        if (speedBpt >= MACH1_SPEED) {
            return 2;
        }
        return speedBpt >= 5.0D ? 1 : 0;
    }

    
    public static final double NATURAL_REFUEL_PER_MINUTE = 2.0D;

    public static double tankMax(int fuelLevel) {
        return TANK_LEVELS[clampTrack(fuelLevel)];
    }

    public static double heatCap(int heatLevel) {
        return HEAT_CAP_LEVELS[clampTrack(heatLevel)];
    }

    public static double coolingRate(int coolLevel) {
        return COOLING_BASE + COOLING_PER_LEVEL * clampTrack(coolLevel);
    }

    private static int clampTrack(int level) {
        return Math.max(0, Math.min(MAX_TRACK_LEVEL, level));
    }

    
    
    public static final double ENDURANCE_PER_COAL_BLOCK = 290.0D / 64.0D;
    private static final double TICKS_PER_COAL_BLOCK = 16000.0D;

    public static double fuelValue(ItemStack stack) {
        return stack.isEmpty() ? 0.0D : fuelValue(stack.getItem());
    }

    
    public static double fuelValue(Item item) {
        double ticks;
        if (item == Items.COAL_BLOCK) {
            ticks = 16000.0D;
        } else if (item == Items.LAVA_BUCKET) {
            ticks = 20000.0D;
        } else if (item == Items.DRIED_KELP_BLOCK) {
            ticks = 4000.0D;
        } else if (item == Items.BLAZE_ROD) {
            ticks = 2400.0D;
        } else if (item == Items.COAL || item == Items.CHARCOAL) {
            ticks = 1600.0D;
        } else if (item == Items.BLAZE_POWDER) {
            ticks = 1200.0D;
        } else {
            return 0.0D;
        }
        return ticks / TICKS_PER_COAL_BLOCK * ENDURANCE_PER_COAL_BLOCK;
    }

    private SurvivalRules() {
    }
}

