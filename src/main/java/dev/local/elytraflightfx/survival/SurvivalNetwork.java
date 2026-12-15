package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;


public final class SurvivalNetwork {

    private static final String VERSION = "6";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(ElytraFlightFx.MODID, "survival"))
            .clientAcceptedVersions(VERSION::equals)
            .serverAcceptedVersions(VERSION::equals)
            .networkProtocolVersion(() -> VERSION)
            .simpleChannel();

    public static void register() {
        CHANNEL.messageBuilder(StateMessage.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StateMessage::encode)
                .decoder(StateMessage::decode)
                .consumerMainThread(StateMessage::handle)
                .add();
        CHANNEL.messageBuilder(FlightReport.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FlightReport::encode)
                .decoder(FlightReport::decode)
                .consumerMainThread(FlightReport::handle)
                .add();
        CHANNEL.messageBuilder(Action.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Action::encode)
                .decoder(Action::decode)
                .consumerMainThread(Action::handle)
                .add();
        CHANNEL.messageBuilder(Feedback.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Feedback::encode)
                .decoder(Feedback::decode)
                .consumerMainThread(Feedback::handle)
                .add();
    }

    public static void sendAction(int action) {
        CHANNEL.sendToServer(new Action(action));
    }

    public static void sendFeedback(ServerPlayer player, SurvivalFeedback feedback) {
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Feedback(feedback));
        } catch (Throwable ignored) {
        }
    }

    public static void sendReport(int stage, boolean flying, boolean hover, double speed, double altitude,
                                  boolean thrust, boolean jumpIgnition, boolean boostIgnition) {
        CHANNEL.sendToServer(new FlightReport(stage, flying, hover, speed, altitude, thrust, jumpIgnition,
                boostIgnition));
    }

    public static void send(ServerPlayer player) {
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), StateMessage.of(player));
        } catch (Throwable ignored) {
            
        }
    }

    private SurvivalNetwork() {
    }

    
    public static final class FlightReport {

        private final int stage;
        private final boolean flying;
        private final boolean hover;
        private final double speed;
        private final double altitude;
        
        private final boolean thrust;
        private final boolean jumpIgnition;
        private final boolean boostIgnition;

        private FlightReport(int stage, boolean flying, boolean hover, double speed, double altitude,
                             boolean thrust, boolean jumpIgnition, boolean boostIgnition) {
            this.stage = stage;
            this.flying = flying;
            this.hover = hover;
            this.speed = speed;
            this.altitude = altitude;
            this.thrust = thrust;
            this.jumpIgnition = jumpIgnition;
            this.boostIgnition = boostIgnition;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(stage);
            buf.writeBoolean(flying);
            buf.writeBoolean(hover);
            buf.writeDouble(speed);
            buf.writeDouble(altitude);
            buf.writeBoolean(thrust);
            buf.writeBoolean(jumpIgnition);
            buf.writeBoolean(boostIgnition);
        }

        public static FlightReport decode(FriendlyByteBuf buf) {
            return new FlightReport(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readDouble(),
                    buf.readDouble(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }

        public static void handle(FlightReport message, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> {
                ServerPlayer player = context.get().getSender();
                if (player != null) {
                    SurvivalReports.update(player, message.stage, message.flying, message.hover, message.speed,
                            message.altitude, message.thrust, message.jumpIgnition, message.boostIgnition);
                }
            });
            context.get().setPacketHandled(true);
        }
    }

    
    public static final class Action {

        private final int action;

        private Action(int action) {
            this.action = action;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(action);
        }

        public static Action decode(FriendlyByteBuf buf) {
            return new Action(buf.readVarInt());
        }

        public static void handle(Action message, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> {
                ServerPlayer player = context.get().getSender();
                if (player == null) {
                    return;
                }
                SurvivalFeedback feedback;
                if (!SurvivalConfig.survivalEnabled()) {
                    feedback = SurvivalFeedback.fail(SurvivalFeedback.RULES_DISABLED);
                } else {
                    feedback = switch (message.action) {
                        case 0 -> SurvivalEngine.upgradeMk(player).feedback();
                        case 1, 2, 3 -> SurvivalEngine.upgradeTrack(player, message.action - 1).feedback();
                        case 4 -> SurvivalEngine.chargeFromInventory(player);
                        default -> SurvivalFeedback.fail(SurvivalFeedback.UNKNOWN_ACTION);
                    };
                }
                SurvivalNetwork.sendFeedback(player, feedback);
                SurvivalNetwork.send(player);
            });
            context.get().setPacketHandled(true);
        }
    }

    
    public static final class Feedback {

        private final SurvivalFeedback feedback;

        private Feedback(SurvivalFeedback feedback) {
            this.feedback = feedback;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(feedback.code());
            buf.writeDouble(feedback.a());
            buf.writeDouble(feedback.b());
            buf.writeVarInt(feedback.index());
            buf.writeUtf(feedback.itemId(), 128);
            buf.writeBoolean(feedback.success());
        }

        public static Feedback decode(FriendlyByteBuf buf) {
            return new Feedback(new SurvivalFeedback(buf.readVarInt(), buf.readDouble(), buf.readDouble(),
                    buf.readVarInt(), buf.readUtf(128), buf.readBoolean()));
        }

        public static void handle(Feedback message, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> ClientFeedback.set(message.feedback));
            context.get().setPacketHandled(true);
        }
    }

    public static final class StateMessage {

        private final boolean active;
        private final boolean creative;
        private final int mk;
        private final int heatLevel;
        private final int coolLevel;
        private final int fuelLevel;
        private final double mileageKm;
        private final boolean hasCore;
        private final double fuel;
        private final double heat;
        private final double tank;
        private final double cap;
        private final boolean offline;
        private final long flightTicks;
        private final double distanceKm;
        private final double maxSpeedKmh;
        private final double maxAltitude;
        private final double fuelCharged;
        private final long firstFlightDay;
        private final long maxSessionTicks;
        private final double fuelBurned;
        private final long[] stageTicks;
        private final long[] counters;

        private StateMessage(boolean active, boolean creative, int mk, int heatLevel, int coolLevel, int fuelLevel,
                             double mileageKm, boolean hasCore, double fuel, double heat, double tank, double cap,
                             boolean offline, long flightTicks, double distanceKm, double maxSpeedKmh,
                             double maxAltitude, double fuelCharged, long firstFlightDay, long maxSessionTicks,
                             double fuelBurned, long[] stageTicks, long[] counters) {
            this.active = active;
            this.creative = creative;
            this.mk = mk;
            this.heatLevel = heatLevel;
            this.coolLevel = coolLevel;
            this.fuelLevel = fuelLevel;
            this.mileageKm = mileageKm;
            this.hasCore = hasCore;
            this.fuel = fuel;
            this.heat = heat;
            this.tank = tank;
            this.cap = cap;
            this.offline = offline;
            this.flightTicks = flightTicks;
            this.distanceKm = distanceKm;
            this.maxSpeedKmh = maxSpeedKmh;
            this.maxAltitude = maxAltitude;
            this.fuelCharged = fuelCharged;
            this.firstFlightDay = firstFlightDay;
            this.maxSessionTicks = maxSessionTicks;
            this.fuelBurned = fuelBurned;
            this.stageTicks = stageTicks;
            this.counters = counters;
        }

        public static StateMessage of(ServerPlayer player) {
            ItemStack core = MachCoreData.wornCore(player);
            int fuelLevel = MachPlayerData.track(player, SurvivalRules.TRACK_FUEL);
            int heatLevel = MachPlayerData.track(player, SurvivalRules.TRACK_HEAT);
            int coolLevel = MachPlayerData.track(player, SurvivalRules.TRACK_COOL);
            boolean worn = !core.isEmpty();
            if (worn) {
                MachCoreData.initialise(core, player);
            }
            
            
            
            boolean free = player.isCreative() || player.isSpectator();
            long[] stageTicks = new long[6];
            for (int i = 0; i < stageTicks.length; i++) {
                stageTicks[i] = MachPlayerData.stageTicks(player, i);
            }
            long[] counters = new long[8];
            counters[0] = MachPlayerData.counter(player, MachPlayerData.Counter.OVERDRIVE);
            counters[1] = MachPlayerData.counter(player, MachPlayerData.Counter.BORDER_JUMP);
            counters[2] = MachPlayerData.counter(player, MachPlayerData.Counter.OVERHEAT);
            counters[3] = MachPlayerData.counter(player, MachPlayerData.Counter.CRASH);
            counters[4] = MachPlayerData.counter(player, MachPlayerData.Counter.UPGRADE);
            counters[5] = MachPlayerData.counter(player, MachPlayerData.Counter.CORE_LOST);
            counters[6] = MachPlayerData.counter(player, MachPlayerData.Counter.CHARGE);
            counters[7] = MachPlayerData.counter(player, MachPlayerData.Counter.FLIGHT);
            return new StateMessage(
                    SurvivalConfig.survivalEnabled() && !player.isCreative() && !player.isSpectator(),
                    player.isCreative(),
                    MachPlayerData.mk(player),
                    heatLevel,
                    coolLevel,
                    fuelLevel,
                    MachPlayerData.mileageKm(player),
                    worn,
                    free ? SurvivalRules.tankMax(fuelLevel) : (worn ? MachCoreData.fuel(core) : 0.0D),
                    free ? 0.0D : (worn ? MachCoreData.heat(core) : 0.0D),
                    SurvivalRules.tankMax(fuelLevel),
                    SurvivalRules.heatCap(heatLevel),
                    !free && worn && MachCoreData.offline(core),
                    MachPlayerData.flightTicks(player),
                    MachPlayerData.distanceKm(player),
                    MachPlayerData.maxSpeedKmh(player),
                    MachPlayerData.maxAltitude(player),
                    MachPlayerData.fuelCharged(player),
                    MachPlayerData.firstFlightDay(player),
                    MachPlayerData.maxSessionTicks(player),
                    MachPlayerData.fuelBurned(player),
                    stageTicks,
                    counters);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(active);
            buf.writeBoolean(creative);
            buf.writeVarInt(mk);
            buf.writeVarInt(heatLevel);
            buf.writeVarInt(coolLevel);
            buf.writeVarInt(fuelLevel);
            buf.writeDouble(mileageKm);
            buf.writeBoolean(hasCore);
            buf.writeDouble(fuel);
            buf.writeDouble(heat);
            buf.writeDouble(tank);
            buf.writeDouble(cap);
            buf.writeBoolean(offline);
            buf.writeLong(flightTicks);
            buf.writeDouble(distanceKm);
            buf.writeDouble(maxSpeedKmh);
            buf.writeDouble(maxAltitude);
            buf.writeDouble(fuelCharged);
            buf.writeLong(firstFlightDay);
            buf.writeLong(maxSessionTicks);
            buf.writeDouble(fuelBurned);
            for (long ticks : stageTicks) {
                buf.writeLong(ticks);
            }
            for (long counter : counters) {
                buf.writeLong(counter);
            }
        }

        public static StateMessage decode(FriendlyByteBuf buf) {
            return new StateMessage(
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readLong(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readLong(),
                    buf.readLong(),
                    buf.readDouble(),
                    readLongs(buf, 6),
                    readLongs(buf, 8));
        }

        private static long[] readLongs(FriendlyByteBuf buf, int count) {
            long[] values = new long[count];
            for (int i = 0; i < count; i++) {
                values[i] = buf.readLong();
            }
            return values;
        }

        public static void handle(StateMessage message, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> SurvivalClientState.update(
                    message.active, message.creative, message.mk, message.heatLevel, message.coolLevel,
                    message.fuelLevel, message.mileageKm, message.hasCore, message.fuel, message.heat,
                    message.tank, message.cap, message.offline, message.flightTicks, message.distanceKm,
                    message.maxSpeedKmh, message.maxAltitude, message.fuelCharged, message.firstFlightDay,
                    message.maxSessionTicks, message.fuelBurned, message.stageTicks, message.counters));
            context.get().setPacketHandled(true);
        }
    }
}
