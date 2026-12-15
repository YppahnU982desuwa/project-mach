package dev.local.elytraflightfx.network;

import dev.local.elytraflightfx.ElytraFlightFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;














public final class ContrailNetwork {

    
































    private static final String VERSION = "18";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(ElytraFlightFx.MODID, "contrail"))
            .clientAcceptedVersions(VERSION::equals)
            .serverAcceptedVersions(VERSION::equals)
            .networkProtocolVersion(() -> VERSION)
            .simpleChannel();

    public static void register() {
        CHANNEL.messageBuilder(C2SSamples.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSamples::encode)
                .decoder(C2SSamples::decode)
                .consumerMainThread(C2SSamples::handle)
                .add();
        CHANNEL.messageBuilder(S2CSamples.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CSamples::encode)
                .decoder(S2CSamples::decode)
                .consumerMainThread(S2CSamples::handle)
                .add();
        CHANNEL.messageBuilder(C2SHead.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SHead::encode)
                .decoder(C2SHead::decode)
                .consumerMainThread(C2SHead::handle)
                .add();
        CHANNEL.messageBuilder(S2CHead.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CHead::encode)
                .decoder(S2CHead::decode)
                .consumerMainThread(S2CHead::handle)
                .add();
        CHANNEL.messageBuilder(C2SFxEvent.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SFxEvent::encode)
                .decoder(C2SFxEvent::decode)
                .consumerMainThread(C2SFxEvent::handle)
                .add();
        CHANNEL.messageBuilder(S2CFxEvent.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CFxEvent::encode)
                .decoder(S2CFxEvent::decode)
                .consumerMainThread(S2CFxEvent::handle)
                .add();
        CHANNEL.messageBuilder(C2SSonicBoom.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSonicBoom::encode)
                .decoder(C2SSonicBoom::decode)
                .consumerMainThread(C2SSonicBoom::handle)
                .add();
        CHANNEL.messageBuilder(S2CSonicBoom.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CSonicBoom::encode)
                .decoder(S2CSonicBoom::decode)
                .consumerMainThread(S2CSonicBoom::handle)
                .add();
        CHANNEL.messageBuilder(C2SAudioCue.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SAudioCue::encode)
                .decoder(C2SAudioCue::decode)
                .consumerMainThread(C2SAudioCue::handle)
                .add();
        CHANNEL.messageBuilder(S2CAudioCue.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CAudioCue::encode)
                .decoder(S2CAudioCue::decode)
                .consumerMainThread(S2CAudioCue::handle)
                .add();
        CHANNEL.messageBuilder(C2SPeerRequest.class, 10, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SPeerRequest::encode)
                .decoder(C2SPeerRequest::decode)
                .consumerMainThread(C2SPeerRequest::handle)
                .add();
        CHANNEL.messageBuilder(S2CPeerReply.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CPeerReply::encode)
                .decoder(S2CPeerReply::decode)
                .consumerMainThread(S2CPeerReply::handle)
                .add();
        CHANNEL.messageBuilder(C2SPathHeights.class, 12, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SPathHeights::encode)
                .decoder(C2SPathHeights::decode)
                .consumerMainThread(C2SPathHeights::handle)
                .add();
        CHANNEL.messageBuilder(S2CPathHeights.class, 13, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CPathHeights::encode)
                .decoder(S2CPathHeights::decode)
                .consumerMainThread(S2CPathHeights::handle)
                .add();
    }

    
    
    
    
    
    
    
    

    
    public static final int PEER_OP_HELLO = 0;
    
    public static final int PEER_OP_ANCHOR = 1;
    
    public static final int PEER_OP_CHUNK_PUSH = 2;
    
    public static final int PEER_OP_CHUNK_PREPARE = 3;
    
    public static final int PEER_OP_CHUNK_FORCE = 4;
    
    public static final int PEER_OP_CHUNK_UNFORCE = 5;
    
    public static final int PEER_OP_CHUNK_STATUS = 6;
    
    public static final int PEER_OP_CHUNK_DISK = 7;
    
    public static final int PEER_OP_SURFACE = 8;
    
    public static final int PEER_OP_ROTATION = 9;
    
    public static final int PEER_OP_CLEAR_GLIDE = 10;
    
    public static final int PEER_OP_CACHE_RADIUS = 11;
    
    public static final int PEER_OP_STATUS = 12;
    
    public static final int PEER_OP_PROTECT = 13;
    
    public static final int PEER_OP_RESUME = 14;
    
    public static final int PEER_OP_SURFACE_RESCUE = 15;

    
    public static final int PEER_STATUS_FAIL = 0;
    
    public static final int PEER_STATUS_OK = 1;

    
    public static void sendPeerRequest(int seq, int op, double x, double y, double z,
                                       float yaw, float pitch, int a, int b) {
        CHANNEL.sendToServer(new C2SPeerRequest(seq, op, x, y, z, yaw, pitch, a, b));
    }

    
    public static void sendPeerReply(ServerPlayer to, int seq, int op, int status, int i1, int i2, int i3) {
        if (to == null) {
            return;
        }
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> to),
                    new S2CPeerReply(seq, op, status, i1, i2, i3));
        } catch (Throwable ignored) {
            
        }
    }

    
    public static void requestPathHeights(int[] xs, int[] zs) {
        if (xs == null || zs == null || xs.length == 0) {
            return;
        }
        CHANNEL.sendToServer(new C2SPathHeights(xs, zs));
    }

    
    public static void sendPathHeights(ServerPlayer to, int[] xs, int[] zs, int[] hs) {
        if (to == null || xs == null || zs == null || hs == null || xs.length == 0) {
            return;
        }
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new S2CPathHeights(xs, zs, hs));
        } catch (Throwable ignored) {
            
        }
    }

    
    public static void sendPeerHello(ServerPlayer to, boolean allowed, int worldHash) {
        sendPeerReply(to, 0, PEER_OP_HELLO, allowed ? PEER_STATUS_OK : PEER_STATUS_FAIL, worldHash, 0, 0);
    }

    
    public static final int FXE_VAPOUR = 1;

    
    public static void sendSonicBoom(double x, double y, double z, float speed) {
        CHANNEL.sendToServer(new C2SSonicBoom(x, y, z, speed));
    }

    
    public static void sendAudioCue(int kind, double x, double y, double z) {
        CHANNEL.sendToServer(new C2SAudioCue(kind, x, y, z));
    }

    
    public static void sendFxEvent(int type, double x, double y, double z,
                                   float ax, float ay, float az, float a, float b, float c) {
        CHANNEL.sendToServer(new C2SFxEvent(type, x, y, z, ax, ay, az, a, b, c));
    }

    










    public static void sendHead(java.util.UUID playerId, double x, double y, double z, float yaw, float pitch,
                                float qx, float qy, float qz, float qw, int flags,
                                int fxFlags, int stage, float throttle, float plume, float reveal,
                                float countdownProgress, float odElapsed, float odScale, float odCamDist) {
        CHANNEL.sendToServer(new C2SHead(playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags,
                fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist));
    }

    
    public static final int HEAD_FLAG_REALISTIC = 1;
    
    public static final int HEAD_FLAG_FALL_FLYING = 2;
    
    public static final int HEAD_FLAG_HOVER = 4;

    
    public static final int FX_UNIT = 1;
    
    public static final int FX_BURNER = 2;
    
    public static final int FX_OVERDRIVE = 4;
    
    public static final int FX_COUNTDOWN = 8;
    
    public static final int FX_JETPACK = 16;

    



    public static void sendSamples(float[] points, float[] ages, int count, double senderTime,
                                   float lifetimeSeconds) {
        if (count <= 0) {
            return;
        }
        CHANNEL.sendToServer(new C2SSamples(count, points, ages, senderTime, lifetimeSeconds));
    }

    private static void writePoints(FriendlyByteBuf buf, int count, float[] points, float[] ages) {
        buf.writeVarInt(count);
        for (int i = 0; i < count; ++i) {
            buf.writeFloat(points[i * 3]);
            buf.writeFloat(points[i * 3 + 1]);
            buf.writeFloat(points[i * 3 + 2]);
            buf.writeFloat(ages == null ? 0.0F : ages[i]);
        }
    }

    
    private static final class Batch {
        final float[] points;
        final float[] ages;
        final int count;

        Batch(float[] points, float[] ages, int count) {
            this.points = points;
            this.ages = ages;
            this.count = count;
        }
    }

    private static Batch readPoints(FriendlyByteBuf buf) {
        int count = Math.max(0, Math.min(2048, buf.readVarInt()));
        float[] points = new float[count * 3];
        float[] ages = new float[count];
        for (int i = 0; i < count; ++i) {
            points[i * 3] = buf.readFloat();
            points[i * 3 + 1] = buf.readFloat();
            points[i * 3 + 2] = buf.readFloat();
            ages[i] = buf.readFloat();
        }
        return new Batch(points, ages, count);
    }

    private ContrailNetwork() {
    }

    
    public static final class C2SSamples {

        private final int count;
        private final float[] points;
        private final float[] ages;
        private final double senderTime;
        private final float lifetimeSeconds;

        public C2SSamples(int count, float[] points, float[] ages, double senderTime, float lifetimeSeconds) {
            this.count = count;
            this.points = points;
            this.ages = ages;
            this.senderTime = senderTime;
            this.lifetimeSeconds = lifetimeSeconds;
        }

        public void encode(FriendlyByteBuf buf) {
            writePoints(buf, count, points, ages);
            buf.writeDouble(senderTime);
            buf.writeFloat(lifetimeSeconds);
        }

        public static C2SSamples decode(FriendlyByteBuf buf) {
            Batch batch = readPoints(buf);
            double senderTime = buf.readDouble();
            float lifetimeSeconds = buf.readFloat();
            return new C2SSamples(batch.count, batch.points, batch.ages, senderTime, lifetimeSeconds);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null || count <= 0) {
                return;
            }
            ServerLevel level = from.serverLevel();
            S2CSamples forwarded = new S2CSamples(from.getId(), count, points, ages, senderTime, lifetimeSeconds);
            for (ServerPlayer other : level.players()) {
                if (other == from) {
                    continue;
                }
                try {
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), forwarded);
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }

    
    public static final class C2SHead {

        private final java.util.UUID playerId;
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;
        private final float qx;
        private final float qy;
        private final float qz;
        private final float qw;
        private final int flags;
        private final int fxFlags;
        private final int stage;
        private final float throttle;
        private final float plume;
        private final float reveal;
        private final float countdownProgress;
        private final float odElapsed;
        private final float odScale;
        private final float odCamDist;

        public C2SHead(java.util.UUID playerId, double x, double y, double z, float yaw, float pitch,
                       float qx, float qy, float qz, float qw, int flags,
                       int fxFlags, int stage, float throttle, float plume, float reveal,
                       float countdownProgress, float odElapsed, float odScale, float odCamDist) {
            this.playerId = playerId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.qx = qx;
            this.qy = qy;
            this.qz = qz;
            this.qw = qw;
            this.flags = flags;
            this.fxFlags = fxFlags;
            this.stage = stage;
            this.throttle = throttle;
            this.plume = plume;
            this.reveal = reveal;
            this.countdownProgress = countdownProgress;
            this.odElapsed = odElapsed;
            this.odScale = odScale;
            this.odCamDist = odCamDist;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(playerId);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(yaw);
            buf.writeFloat(pitch);
            buf.writeFloat(qx);
            buf.writeFloat(qy);
            buf.writeFloat(qz);
            buf.writeFloat(qw);
            buf.writeByte(flags);
            buf.writeByte(fxFlags);
            buf.writeByte(stage);
            buf.writeFloat(throttle);
            buf.writeFloat(plume);
            buf.writeFloat(reveal);
            buf.writeFloat(countdownProgress);
            buf.writeFloat(odElapsed);
            buf.writeFloat(odScale);
            buf.writeFloat(odCamDist);
        }

        public static C2SHead decode(FriendlyByteBuf buf) {
            java.util.UUID playerId = buf.readUUID();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float yaw = buf.readFloat();
            float pitch = buf.readFloat();
            float qx = buf.readFloat();
            float qy = buf.readFloat();
            float qz = buf.readFloat();
            float qw = buf.readFloat();
            int flags = buf.readByte() & 0xFF;
            int fxFlags = buf.readByte() & 0xFF;
            int stage = buf.readByte() & 0xFF;
            float throttle = buf.readFloat();
            float plume = buf.readFloat();
            float reveal = buf.readFloat();
            float countdownProgress = buf.readFloat();
            float odElapsed = buf.readFloat();
            float odScale = buf.readFloat();
            float odCamDist = buf.readFloat();
            return new C2SHead(playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags,
                    fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            ServerLevel level = from.serverLevel();
            S2CHead forwarded = new S2CHead(from.getId(), playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags,
                    fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist);
            for (ServerPlayer other : level.players()) {
                if (other == from) {
                    continue;
                }
                try {
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), forwarded);
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }

    
    public static final class S2CHead {

        private final int senderId;
        private final java.util.UUID playerId;
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;
        private final float qx;
        private final float qy;
        private final float qz;
        private final float qw;
        private final int flags;
        private final int fxFlags;
        private final int stage;
        private final float throttle;
        private final float plume;
        private final float reveal;
        private final float countdownProgress;
        private final float odElapsed;
        private final float odScale;
        private final float odCamDist;

        public S2CHead(int senderId, java.util.UUID playerId, double x, double y, double z, float yaw, float pitch,
                       float qx, float qy, float qz, float qw, int flags,
                       int fxFlags, int stage, float throttle, float plume, float reveal,
                       float countdownProgress, float odElapsed, float odScale, float odCamDist) {
            this.senderId = senderId;
            this.playerId = playerId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.qx = qx;
            this.qy = qy;
            this.qz = qz;
            this.qw = qw;
            this.flags = flags;
            this.fxFlags = fxFlags;
            this.stage = stage;
            this.throttle = throttle;
            this.plume = plume;
            this.reveal = reveal;
            this.countdownProgress = countdownProgress;
            this.odElapsed = odElapsed;
            this.odScale = odScale;
            this.odCamDist = odCamDist;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(senderId);
            buf.writeUUID(playerId);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(yaw);
            buf.writeFloat(pitch);
            buf.writeFloat(qx);
            buf.writeFloat(qy);
            buf.writeFloat(qz);
            buf.writeFloat(qw);
            buf.writeByte(flags);
            buf.writeByte(fxFlags);
            buf.writeByte(stage);
            buf.writeFloat(throttle);
            buf.writeFloat(plume);
            buf.writeFloat(reveal);
            buf.writeFloat(countdownProgress);
            buf.writeFloat(odElapsed);
            buf.writeFloat(odScale);
            buf.writeFloat(odCamDist);
        }

        public static S2CHead decode(FriendlyByteBuf buf) {
            int senderId = buf.readVarInt();
            java.util.UUID playerId = buf.readUUID();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float yaw = buf.readFloat();
            float pitch = buf.readFloat();
            float qx = buf.readFloat();
            float qy = buf.readFloat();
            float qz = buf.readFloat();
            float qw = buf.readFloat();
            int flags = buf.readByte() & 0xFF;
            int fxFlags = buf.readByte() & 0xFF;
            int stage = buf.readByte() & 0xFF;
            float throttle = buf.readFloat();
            float plume = buf.readFloat();
            float reveal = buf.readFloat();
            float countdownProgress = buf.readFloat();
            float odElapsed = buf.readFloat();
            float odScale = buf.readFloat();
            float odCamDist = buf.readFloat();
            return new S2CHead(senderId, playerId, x, y, z, yaw, pitch, qx, qy, qz, qw, flags,
                    fxFlags, stage, throttle, plume, reveal, countdownProgress, odElapsed, odScale, odCamDist);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            float fqx = qx;
            float fqy = qy;
            float fqz = qz;
            float fqw = qw;
            int fflags = flags;
            int ffxFlags = fxFlags;
            int fstage = stage;
            float fthrottle = throttle;
            float fplume = plume;
            float freveal = reveal;
            float fcd = countdownProgress;
            float fodElapsed = odElapsed;
            float fodScale = odScale;
            float fodCamDist = odCamDist;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptHead(senderId, playerId, x, y, z,
                            yaw, pitch, fqx, fqy, fqz, fqw, fflags,
                            ffxFlags, fstage, fthrottle, fplume, freveal, fcd, fodElapsed, fodScale, fodCamDist));
        }
    }

    
    public static final class S2CSamples {

        private final int senderId;
        private final int count;
        private final float[] points;
        private final float[] ages;
        private final double senderTime;
        private final float lifetimeSeconds;

        public S2CSamples(int senderId, int count, float[] points, float[] ages, double senderTime,
                          float lifetimeSeconds) {
            this.senderId = senderId;
            this.count = count;
            this.points = points;
            this.ages = ages;
            this.senderTime = senderTime;
            this.lifetimeSeconds = lifetimeSeconds;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(senderId);
            writePoints(buf, count, points, ages);
            buf.writeDouble(senderTime);
            buf.writeFloat(lifetimeSeconds);
        }

        public static S2CSamples decode(FriendlyByteBuf buf) {
            int senderId = buf.readVarInt();
            Batch batch = readPoints(buf);
            double senderTime = buf.readDouble();
            float lifetimeSeconds = buf.readFloat();
            return new S2CSamples(senderId, batch.count, batch.points, batch.ages, senderTime, lifetimeSeconds);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.accept(senderId, points, ages, count,
                            senderTime, lifetimeSeconds));
        }
    }

    
    public static final class C2SFxEvent {

        private final int type;
        private final double x;
        private final double y;
        private final double z;
        private final float ax;
        private final float ay;
        private final float az;
        private final float a;
        private final float b;
        private final float c;

        public C2SFxEvent(int type, double x, double y, double z,
                          float ax, float ay, float az, float a, float b, float c) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ax = ax;
            this.ay = ay;
            this.az = az;
            this.a = a;
            this.b = b;
            this.c = c;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeByte(type);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(ax);
            buf.writeFloat(ay);
            buf.writeFloat(az);
            buf.writeFloat(a);
            buf.writeFloat(b);
            buf.writeFloat(c);
        }

        public static C2SFxEvent decode(FriendlyByteBuf buf) {
            int type = buf.readByte() & 0xFF;
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float ax = buf.readFloat();
            float ay = buf.readFloat();
            float az = buf.readFloat();
            float a = buf.readFloat();
            float b = buf.readFloat();
            float c = buf.readFloat();
            return new C2SFxEvent(type, x, y, z, ax, ay, az, a, b, c);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            ServerLevel level = from.serverLevel();
            S2CFxEvent forwarded = new S2CFxEvent(from.getId(), type, x, y, z, ax, ay, az, a, b, c);
            for (ServerPlayer other : level.players()) {
                if (other == from) {
                    continue;
                }
                try {
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), forwarded);
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }

    
    public static final class S2CFxEvent {

        private final int senderId;
        private final int type;
        private final double x;
        private final double y;
        private final double z;
        private final float ax;
        private final float ay;
        private final float az;
        private final float a;
        private final float b;
        private final float c;

        public S2CFxEvent(int senderId, int type, double x, double y, double z,
                          float ax, float ay, float az, float a, float b, float c) {
            this.senderId = senderId;
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ax = ax;
            this.ay = ay;
            this.az = az;
            this.a = a;
            this.b = b;
            this.c = c;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(senderId);
            buf.writeByte(type);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(ax);
            buf.writeFloat(ay);
            buf.writeFloat(az);
            buf.writeFloat(a);
            buf.writeFloat(b);
            buf.writeFloat(c);
        }

        public static S2CFxEvent decode(FriendlyByteBuf buf) {
            int senderId = buf.readVarInt();
            int type = buf.readByte() & 0xFF;
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float ax = buf.readFloat();
            float ay = buf.readFloat();
            float az = buf.readFloat();
            float a = buf.readFloat();
            float b = buf.readFloat();
            float c = buf.readFloat();
            return new S2CFxEvent(senderId, type, x, y, z, ax, ay, az, a, b, c);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            int fsender = senderId;
            int ftype = type;
            double fx = x;
            double fy = y;
            double fz = z;
            float fax = ax;
            float fay = ay;
            float faz = az;
            float fa = a;
            float fb = b;
            float fc = c;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptFxEvent(fsender, ftype, fx, fy, fz,
                            fax, fay, faz, fa, fb, fc));
        }
    }
    
    public static final class C2SSonicBoom {

        private final double x;
        private final double y;
        private final double z;
        private final float speed;

        public C2SSonicBoom(double x, double y, double z, float speed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(speed);
        }

        public static C2SSonicBoom decode(FriendlyByteBuf buf) {
            return new C2SSonicBoom(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            ServerLevel level = from.serverLevel();
            S2CSonicBoom forwarded = new S2CSonicBoom(from.getId(), x, y, z, speed);
            for (ServerPlayer other : level.players()) {
                if (other == from) {
                    continue;
                }
                try {
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), forwarded);
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }

    
    public static final class S2CSonicBoom {

        private final int senderId;
        private final double x;
        private final double y;
        private final double z;
        private final float speed;

        public S2CSonicBoom(int senderId, double x, double y, double z, float speed) {
            this.senderId = senderId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(senderId);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(speed);
        }

        public static S2CSonicBoom decode(FriendlyByteBuf buf) {
            return new S2CSonicBoom(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            int fsender = senderId;
            double fx = x;
            double fy = y;
            double fz = z;
            float fspeed = speed;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptSonicBoom(fsender, fx, fy, fz, fspeed));
        }
    }
    
    public static final class C2SAudioCue {

        private final int kind;
        private final double x;
        private final double y;
        private final double z;

        public C2SAudioCue(int kind, double x, double y, double z) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeByte(kind);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
        }

        public static C2SAudioCue decode(FriendlyByteBuf buf) {
            return new C2SAudioCue(buf.readByte() & 0xFF, buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            ServerLevel level = from.serverLevel();
            S2CAudioCue forwarded = new S2CAudioCue(from.getId(), kind, x, y, z);
            for (ServerPlayer other : level.players()) {
                if (other == from) {
                    continue;
                }
                try {
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> other), forwarded);
                } catch (Throwable ignored) {
                    
                }
            }
        }
    }

    
    public static final class S2CAudioCue {

        private final int senderId;
        private final int kind;
        private final double x;
        private final double y;
        private final double z;

        public S2CAudioCue(int senderId, int kind, double x, double y, double z) {
            this.senderId = senderId;
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(senderId);
            buf.writeByte(kind);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
        }

        public static S2CAudioCue decode(FriendlyByteBuf buf) {
            return new S2CAudioCue(buf.readVarInt(), buf.readByte() & 0xFF, buf.readDouble(), buf.readDouble(),
                    buf.readDouble());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            int fs = senderId;
            int fk = kind;
            double fx = x;
            double fy = y;
            double fz = z;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptAudioCue(fs, fk, fx, fy, fz));
        }
    }

    




    public static final class C2SPeerRequest {

        private final int seq;
        private final int op;
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;
        private final int a;
        private final int b;

        public C2SPeerRequest(int seq, int op, double x, double y, double z,
                              float yaw, float pitch, int a, int b) {
            this.seq = seq;
            this.op = op;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.a = a;
            this.b = b;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(seq);
            buf.writeByte(op);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(yaw);
            buf.writeFloat(pitch);
            buf.writeVarInt(a);
            buf.writeVarInt(b);
        }

        public static C2SPeerRequest decode(FriendlyByteBuf buf) {
            return new C2SPeerRequest(buf.readVarInt(), buf.readByte() & 0xFF,
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            dev.local.elytraflightfx.network.PeerBridgeServer.handleRequest(from, seq, op,
                    x, y, z, yaw, pitch, a, b);
        }
    }

    



    public static final class S2CPeerReply {

        private final int seq;
        private final int op;
        private final int status;
        private final int i1;
        private final int i2;
        private final int i3;

        public S2CPeerReply(int seq, int op, int status, int i1, int i2, int i3) {
            this.seq = seq;
            this.op = op;
            this.status = status;
            this.i1 = i1;
            this.i2 = i2;
            this.i3 = i3;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(seq);
            buf.writeByte(op);
            buf.writeByte(status);
            buf.writeVarInt(i1);
            buf.writeVarInt(i2);
            buf.writeVarInt(i3);
        }

        public static S2CPeerReply decode(FriendlyByteBuf buf) {
            return new S2CPeerReply(buf.readVarInt(), buf.readByte() & 0xFF, buf.readByte() & 0xFF,
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            int fseq = seq;
            int fop = op;
            int fstatus = status;
            int fi1 = i1;
            int fi2 = i2;
            int fi3 = i3;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptPeerReply(
                            fseq, fop, fstatus, fi1, fi2, fi3));
        }
    }

    




    public static final class C2SPathHeights {

        private final int count;
        private final int[] xs;
        private final int[] zs;

        public C2SPathHeights(int[] xs, int[] zs) {
            this.count = Math.min(xs.length, zs.length);
            this.xs = java.util.Arrays.copyOf(xs, count);
            this.zs = java.util.Arrays.copyOf(zs, count);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(count);
            for (int i = 0; i < count; ++i) {
                buf.writeVarInt(xs[i]);
                buf.writeVarInt(zs[i]);
            }
        }

        public static C2SPathHeights decode(FriendlyByteBuf buf) {
            int count = Math.min(32, Math.max(0, buf.readVarInt()));
            int[] xs = new int[count];
            int[] zs = new int[count];
            for (int i = 0; i < count; ++i) {
                xs[i] = buf.readVarInt();
                zs[i] = buf.readVarInt();
            }
            return new C2SPathHeights(xs, zs);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            ServerPlayer from = context.getSender();
            if (from == null) {
                return;
            }
            PeerBridgeServer.handlePathHeights(from, xs, zs);
        }
    }

    
    public static final class S2CPathHeights {

        private final int count;
        private final int[] xs;
        private final int[] zs;
        private final int[] hs;

        public S2CPathHeights(int[] xs, int[] zs, int[] hs) {
            this.count = Math.min(Math.min(xs.length, zs.length), hs.length);
            this.xs = java.util.Arrays.copyOf(xs, count);
            this.zs = java.util.Arrays.copyOf(zs, count);
            this.hs = java.util.Arrays.copyOf(hs, count);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(count);
            for (int i = 0; i < count; ++i) {
                buf.writeVarInt(xs[i]);
                buf.writeVarInt(zs[i]);
                buf.writeVarInt(hs[i]);
            }
        }

        public static S2CPathHeights decode(FriendlyByteBuf buf) {
            int count = Math.min(32, Math.max(0, buf.readVarInt()));
            int[] xs = new int[count];
            int[] zs = new int[count];
            int[] hs = new int[count];
            for (int i = 0; i < count; ++i) {
                xs[i] = buf.readVarInt();
                zs[i] = buf.readVarInt();
                hs[i] = buf.readVarInt();
            }
            return new S2CPathHeights(xs, zs, hs);
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.setPacketHandled(true);
            int[] fxs = xs;
            int[] fzs = zs;
            int[] fhs = hs;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    dev.local.elytraflightfx.client.ClientContrailSync.acceptPathHeights(fxs, fzs, fhs));
        }
    }
}
