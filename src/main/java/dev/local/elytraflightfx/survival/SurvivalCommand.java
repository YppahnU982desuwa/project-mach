package dev.local.elytraflightfx.survival;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;







@Mod.EventBusSubscriber(modid = ElytraFlightFx.MODID)
public final class SurvivalCommand {

    private SurvivalCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("projectmach")
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("charge").executes(ctx -> charge(ctx.getSource())))
                .then(Commands.literal("fill")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> fill(ctx.getSource())))
                .then(Commands.literal("upgrade")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("mk").executes(ctx -> upgradeMk(ctx.getSource())))
                        .then(Commands.literal("heatcap").executes(ctx -> upgradeTrack(ctx.getSource(), SurvivalRules.TRACK_HEAT)))
                        .then(Commands.literal("cool").executes(ctx -> upgradeTrack(ctx.getSource(), SurvivalRules.TRACK_COOL)))
                        .then(Commands.literal("fuel").executes(ctx -> upgradeTrack(ctx.getSource(), SurvivalRules.TRACK_FUEL))))
                
                .then(Commands.literal("skip")
                        .then(Commands.argument("dim", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("state", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                                        .executes(ctx -> setSkip(ctx.getSource(),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "dim"),
                                                com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "state"))))))
                .then(Commands.literal("set")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("mk")
                                .then(Commands.argument("value", IntegerArgumentType.integer(1, SurvivalRules.MAX_MK))
                                        .executes(ctx -> setMk(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "value")))))
                        .then(Commands.literal("heatcap")
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, SurvivalRules.MAX_TRACK_LEVEL))
                                        .executes(ctx -> setTrack(ctx.getSource(), SurvivalRules.TRACK_HEAT, IntegerArgumentType.getInteger(ctx, "value")))))
                        .then(Commands.literal("cool")
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, SurvivalRules.MAX_TRACK_LEVEL))
                                        .executes(ctx -> setTrack(ctx.getSource(), SurvivalRules.TRACK_COOL, IntegerArgumentType.getInteger(ctx, "value")))))
                        .then(Commands.literal("fuel")
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, SurvivalRules.MAX_TRACK_LEVEL))
                                        .executes(ctx -> setTrack(ctx.getSource(), SurvivalRules.TRACK_FUEL, IntegerArgumentType.getInteger(ctx, "value")))))
                        .then(Commands.literal("all")
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, SurvivalRules.MAX_TRACK_LEVEL))
                                        .executes(ctx -> setAllTracks(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "level")))))
                        .then(Commands.literal("mileage")
                                .then(Commands.argument("km", DoubleArgumentType.doubleArg(0.0D, 1000000.0D))
                                        .executes(ctx -> setMileage(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "km")))))
                        
                        
                        
                        .then(Commands.literal("heat")
                                .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                        .executes(ctx -> setHeatPercent(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "percent")))))
                        .then(Commands.literal("fuelpct")
                                .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                        .executes(ctx -> setFuelPercent(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "percent")))))));
    }

    
    private static int setSkip(CommandSourceStack source, String dim, boolean enabled) {
        if (!FxConfig.SPEC.isLoaded()) {
            source.sendFailure(Component.literal("config not loaded"));
            return 0;
        }
        switch (dim.toLowerCase(java.util.Locale.ROOT)) {
            case "overworld" -> FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_OVERWORLD, enabled);
            case "nether" -> FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_NETHER, enabled);
            case "end" -> FxConfig.setValue(FxConfig.ENABLE_CHUNK_SKIP_END, enabled);
            case "all" -> FxConfig.setChunkSkipForAll(enabled);
            default -> {
                source.sendFailure(Component.literal("dimension must be overworld / nether / end / all"));
                return 0;
            }
        }
        FxConfig.saveClient();
        reply(source, "chunk skip " + dim + " = " + (enabled ? "ON" : "OFF"));
        return Command.SINGLE_SUCCESS;
    }

    
    private static int setHeatPercent(CommandSourceStack source, int percent) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
        }
        double cap = SurvivalRules.heatCap(MachPlayerData.track(player, SurvivalRules.TRACK_HEAT));
        MachCoreData.setHeat(core, cap * percent / 100.0D);
        MachCoreData.setOffline(core, false);
        SurvivalNetwork.send(player);
        reply(source, "Heat set to " + percent + " % (" + String.format("%.1f / %.0f", MachCoreData.heat(core), cap) + ")");
        return Command.SINGLE_SUCCESS;
    }

    
    private static int setFuelPercent(CommandSourceStack source, int percent) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
        }
        double tank = SurvivalRules.tankMax(MachPlayerData.track(player, SurvivalRules.TRACK_FUEL));
        MachCoreData.setFuel(core, tank * percent / 100.0D);
        SurvivalNetwork.send(player);
        reply(source, "Fuel set to " + percent + " % (" + String.format("%.1f / %.0f", MachCoreData.fuel(core), tank) + ")");
        return Command.SINGLE_SUCCESS;
    }

    
    private static int setAllTracks(CommandSourceStack source, int level) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        MachPlayerData.setTrack(player, SurvivalRules.TRACK_HEAT, level);
        MachPlayerData.setTrack(player, SurvivalRules.TRACK_COOL, level);
        MachPlayerData.setTrack(player, SurvivalRules.TRACK_FUEL, level);
        reply(source, "All three lines set to " + level);
        return Command.SINGLE_SUCCESS;
    }

    private static int status(CommandSourceStack source) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        reply(source, "MK " + MachPlayerData.mk(player) + " / " + SurvivalRules.MAX_MK
                + " | XP " + player.experienceLevel);
        reply(source, "Mode " + (player.isCreative() ? "CREATIVE (free rules, model paused)" : "SURVIVAL")
                + " | enabled " + SurvivalConfig.survivalEnabled()
                + " | core " + (MachCoreData.hasCore(player) ? "worn" : "none")
                + " | fallFlying " + player.isFallFlying());
        reply(source, "Lines: heat cap " + MachPlayerData.track(player, SurvivalRules.TRACK_HEAT)
                + ", cooling " + MachPlayerData.track(player, SurvivalRules.TRACK_COOL)
                + ", fuel tank " + MachPlayerData.track(player, SurvivalRules.TRACK_FUEL));
        reply(source, "Mileage " + String.format("%.2f", MachPlayerData.mileageKm(player)) + " km"
                + " | logged " + MachPlayerData.flightTicks(player) + " ticks");
        SurvivalReports.Report report = SurvivalReports.get(player);
        reply(source, "Report " + (report == null ? "none"
                : "stage " + report.stage() + (report.flying() ? " flying" : "") + (report.hover() ? " hover" : "")));
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            reply(source, "Core: not worn");
        } else {
            double tank = SurvivalRules.tankMax(MachPlayerData.track(player, SurvivalRules.TRACK_FUEL));
            double cap = SurvivalRules.heatCap(MachPlayerData.track(player, SurvivalRules.TRACK_HEAT));
            reply(source, "Core: fuel " + String.format("%.1f", MachCoreData.fuel(core)) + " / " + String.format("%.0f", tank)
                    + ", heat " + String.format("%.1f", MachCoreData.heat(core)) + " / " + String.format("%.0f", cap)
                    + (MachCoreData.offline(core) ? ", OFFLINE" : ""));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int charge(CommandSourceStack source) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        SurvivalFeedback result = SurvivalEngine.chargeFromInventory(player);
        if (!result.success()) {
            source.sendFailure(SurvivalEngine.message(result.english()));
            return 0;
        }
        reply(source, result.english());
        return Command.SINGLE_SUCCESS;
    }

    private static int fill(CommandSourceStack source) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        ItemStack core = MachCoreData.wornCore(player);
        if (core.isEmpty()) {
            source.sendFailure(SurvivalEngine.message("Wear a Mach core first"));
            return 0;
        }
        MachCoreData.setFuel(core, SurvivalRules.tankMax(MachPlayerData.track(player, SurvivalRules.TRACK_FUEL)));
        MachCoreData.setHeat(core, 0.0D);
        MachCoreData.setOffline(core, false);
        reply(source, "Core force-refilled and cooled");
        return Command.SINGLE_SUCCESS;
    }

    private static int upgradeMk(CommandSourceStack source) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        SurvivalEngine.UpgradeResult result = SurvivalEngine.upgradeMk(player);
        if (result.success()) {
            reply(source, result.feedback().english());
            return Command.SINGLE_SUCCESS;
        }
        source.sendFailure(SurvivalEngine.message(result.feedback().english()));
        return 0;
    }

    private static int upgradeTrack(CommandSourceStack source, int track) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        SurvivalEngine.UpgradeResult result = SurvivalEngine.upgradeTrack(player, track);
        if (result.success()) {
            reply(source, result.feedback().english());
            return Command.SINGLE_SUCCESS;
        }
        source.sendFailure(SurvivalEngine.message(result.feedback().english()));
        return 0;
    }

    private static int setMk(CommandSourceStack source, int value) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        MachPlayerData.setMk(player, value);
        reply(source, "MK set to " + value);
        return Command.SINGLE_SUCCESS;
    }

    private static int setTrack(CommandSourceStack source, int track, int value) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        MachPlayerData.setTrack(player, track, value);
        reply(source, SurvivalEngine.trackName(track) + " set to " + value);
        return Command.SINGLE_SUCCESS;
    }

    private static int setMileage(CommandSourceStack source, double km) {
        ServerPlayer player = player(source);
        if (player == null) {
            return 0;
        }
        double current = MachPlayerData.mileageKm(player);
        MachPlayerData.addMileageKm(player, Math.max(0.0D, km - current));
        reply(source, String.format("Mileage set to %.1f km", km));
        return Command.SINGLE_SUCCESS;
    }

    private static ServerPlayer player(CommandSourceStack source) {
        try {
            return source.getPlayerOrException();
        } catch (Exception e) {
            source.sendFailure(Component.literal("Project MACH: run this as a player"));
            return null;
        }
    }

    private static void reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> SurvivalEngine.message(text), false);
    }
}
