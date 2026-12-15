package dev.local.elytraflightfx.survival;

import net.minecraftforge.common.ForgeConfigSpec;







public final class SurvivalConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue SURVIVAL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue XP_COST_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FUEL_RATE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue HEAT_RATE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue COOLING_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue NATURAL_REFUEL_ENABLED;
    public static final ForgeConfigSpec.BooleanValue DROP_CORE_ON_DEATH;
    public static final ForgeConfigSpec.IntValue MAX_MK_LEVEL;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_BRANCH_LEVELS;
    public static final ForgeConfigSpec.BooleanValue PEER_CHUNK_SKIP;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Project MACH survival layer. Creative mode always uses the free flight rules.").push("survival");

        SURVIVAL_ENABLED = b.comment("Master switch: when false every player flies with the free (creative) rules.")
                .define("enabled", true);
        DROP_CORE_ON_DEATH = b.comment("Drop the worn core on death with its fuel cleared and heat reset.")
                .define("dropCoreOnDeath", true);
        MAX_MK_LEVEL = b.comment("Highest MK level a survival player may reach (1..6).")
                .defineInRange("maxMkLevel", 6, 1, 6);

        b.comment("Upgrade costs.").push("costs");
        XP_COST_MULTIPLIER = b.comment("Multiplier on MK experience-level costs.")
                .defineInRange("xpCostMultiplier", 1.0D, 0.0D, 10.0D);
        REQUIRE_BRANCH_LEVELS = b.comment("Require the heat/cooling/fuel branch levels for MK upgrades.")
                .define("requireBranchLevels", true);
        b.pop();

        b.comment("Consumption rates.").push("rates");
        FUEL_RATE_MULTIPLIER = b.comment("Multiplier on endurance burn while flying.")
                .defineInRange("fuelRateMultiplier", 1.0D, 0.0D, 20.0D);
        HEAT_RATE_MULTIPLIER = b.comment("Multiplier on heat build-up while flying.")
                .defineInRange("heatRateMultiplier", 1.0D, 0.0D, 20.0D);
        COOLING_MULTIPLIER = b.comment("Multiplier on passive cooling on the ground, in water and in powder snow.")
                .defineInRange("coolingMultiplier", 1.0D, 0.0D, 20.0D);
        NATURAL_REFUEL_ENABLED = b.comment("Trickle refuel on the ground (1 endurance point per 30 s by default).")
                .define("naturalRefuelEnabled", true);
        b.pop();

        b.comment("Multiplayer: how much of the server side the flight is allowed to borrow.")
                .push("multiplayer");
        PEER_CHUNK_SKIP = b.comment("Let a client on this server use the chunk skip (fast flight with the "
                        + "server side player re-anchored on landing). The client asks this server to move its "
                        + "player copy, generate and push landing chunks and sample the landing surface; "
                        + "the same operations the integrated server does for a single player. Turning it off "
                        + "keeps every connected client on the vanilla movement packet path.")
                .define("peerChunkSkip", true);
        b.pop();

        b.pop();
        SPEC = b.build();
    }

    private SurvivalConfig() {
    }

    private static boolean ready() {
        return SPEC.isLoaded();
    }

    public static boolean survivalEnabled() {
        return !ready() || SURVIVAL_ENABLED.get();
    }

    public static boolean dropCoreOnDeath() {
        return !ready() || DROP_CORE_ON_DEATH.get();
    }

    public static int maxMkLevel() {
        return ready() ? MAX_MK_LEVEL.get() : 6;
    }

    public static double xpCostMultiplier() {
        return ready() ? XP_COST_MULTIPLIER.get() : 1.0D;
    }

    public static boolean requireBranchLevels() {
        return !ready() || REQUIRE_BRANCH_LEVELS.get();
    }

    public static double fuelRateMultiplier() {
        return ready() ? FUEL_RATE_MULTIPLIER.get() : 1.0D;
    }

    public static double heatRateMultiplier() {
        return ready() ? HEAT_RATE_MULTIPLIER.get() : 1.0D;
    }

    public static double coolingMultiplier() {
        return ready() ? COOLING_MULTIPLIER.get() : 1.0D;
    }

    public static boolean naturalRefuelEnabled() {
        return !ready() || NATURAL_REFUEL_ENABLED.get();
    }

    
    public static boolean peerChunkSkip() {
        return !ready() || PEER_CHUNK_SKIP.get();
    }
}
