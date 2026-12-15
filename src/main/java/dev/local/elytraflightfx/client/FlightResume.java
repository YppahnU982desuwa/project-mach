package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
























public final class FlightResume {

    
    private static Path fileFor(java.util.UUID id) {
        return FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-resume-" + id + ".txt");
    }

    
    private static final Path LEGACY_FILE =
            FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-resume.txt");
    
    private static final long MAX_AGE_MS = 12L * 3600_000L;
    
    private static final long WRITE_INTERVAL_NS = 1_000_000_000L;
    
    private static final int RESTORE_TIMEOUT_TICKS = 400;
    
    private static final double MIN_RESTORE_DISTANCE = 32.0D;
    private static final String MAGIC = "v2";

    
    private enum Kind {
        
        SP,
        
        PEER
    }

    
    private static final class Saved {
        Kind kind;
        String worldKey;
        String dimension;
        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        long savedAt;
    }

    
    private boolean staleLastTick;
    private ClientLevel lastLevel;
    private long lastWriteNs;
    
    private Kind lastKind;
    private String lastWorldKey;
    
    private double lastWrittenX = Double.NaN;
    private double lastWrittenY = Double.NaN;
    private double lastWrittenZ = Double.NaN;

    
    private boolean checkedThisJoin;
    private Saved pending;
    private Path pendingFile;
    private int restoreTicks;

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        checkedThisJoin = false;
        staleLastTick = false;
        pending = null;
        pendingFile = null;
        lastLevel = null;
        LocalPlayer player = event.getPlayer();
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.level == null || !ChunkSkip.isPositionStale()) {
            return;
        }
        
        
        write(mc, player, true);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            staleLastTick = false;
        }
        if (player == null || mc.level == null) {
            return;
        }
        boolean stale = ChunkSkip.isPositionStale();
        if (stale) {
            staleLastTick = true;
            long now = System.nanoTime();
            if (now - lastWriteNs >= WRITE_INTERVAL_NS) {
                lastWriteNs = now;
                write(mc, player, false);
            }
        } else if (staleLastTick) {
            
            
            staleLastTick = false;
            deleteQuietly(fileFor(player.getUUID()));
            MachProbe.event("flight_resume", "cleared: the packet gate opened normally");
        }
        if (!checkedThisJoin) {
            checkedThisJoin = tryRestore(mc, player);
        }
    }

    

    
    private boolean write(Minecraft mc, LocalPlayer player, boolean flush) {
        if (player.level() == null) {
            return false;
        }
        Kind kind = null;
        String worldKey = null;
        if (mc.getSingleplayerServer() != null) {
            kind = Kind.SP;
            worldKey = mc.getSingleplayerServer().getWorldData().getLevelName();
        } else {
            int hash = PeerServerBridge.currentWorldHash();
            if (PeerServerBridge.active(mc) && hash != Integer.MIN_VALUE) {
                kind = Kind.PEER;
                worldKey = Integer.toString(hash);
            }
        }
        if (kind != null) {
            lastKind = kind;
            lastWorldKey = worldKey;
        } else if (flush) {
            
            kind = lastKind;
            worldKey = lastWorldKey;
        }
        if (kind == null || worldKey == null) {
            return false;
        }
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        if (!flush && !Double.isNaN(lastWrittenX)) {
            double dx = x - lastWrittenX;
            double dy = y - lastWrittenY;
            double dz = z - lastWrittenZ;
            if (dx * dx + dy * dy + dz * dz < 16.0D * 16.0D) {
                return true;
            }
        }
        lastWrittenX = x;
        lastWrittenY = y;
        lastWrittenZ = z;
        String dimension = player.level().dimension().location().toString();
        String text = MAGIC + System.lineSeparator() + kind.name() + System.lineSeparator()
                + worldKey.replace('\n', ' ').replace('\r', ' ') + System.lineSeparator()
                + dimension + System.lineSeparator()
                + x + System.lineSeparator() + y + System.lineSeparator() + z + System.lineSeparator()
                + player.getYRot() + System.lineSeparator() + player.getXRot() + System.lineSeparator()
                + System.currentTimeMillis() + System.lineSeparator();
        try {
            Files.writeString(fileFor(player.getUUID()), text, StandardCharsets.UTF_8);
            if (flush) {
                MachProbe.event("flight_resume", "snapshot flushed x=" + fmt(x) + " y=" + fmt(y)
                        + " z=" + fmt(z) + " kind=" + kind);
            }
            return true;
        } catch (Throwable ignored) {
            
            return false;
        }
    }

    

    
    private boolean tryRestore(Minecraft mc, LocalPlayer player) {
        if (pending == null && pendingFile == null) {
            Path own = fileFor(player.getUUID());
            Saved snapshot = null;
            if (Files.exists(own)) {
                snapshot = read(own);
                if (snapshot == null) {
                    deleteQuietly(own);
                }
            }
            pendingFile = snapshot != null ? own : null;
            if (snapshot == null && Files.exists(LEGACY_FILE)) {
                
                snapshot = read(LEGACY_FILE);
                pendingFile = LEGACY_FILE;
                if (snapshot == null) {
                    deleteQuietly(LEGACY_FILE);
                }
            }
            if (snapshot == null) {
                return true;
            }
            pending = snapshot;
            restoreTicks = 0;
            MachProbe.event("flight_resume", "snapshot found kind=" + pending.kind
                    + " dim=" + pending.dimension + " at " + fmt(pending.x) + "," + fmt(pending.y)
                    + "," + fmt(pending.z));
        }
        Saved saved = pending;
        if (saved == null) {
            return true;
        }
        if (++restoreTicks > RESTORE_TIMEOUT_TICKS) {
            finish("timed out waiting for the world or the peer bridge");
            return true;
        }
        if (System.currentTimeMillis() - saved.savedAt > MAX_AGE_MS) {
            finish("snapshot too old");
            return true;
        }
        if (mc.level == null || player.level() == null) {
            return false;
        }
        String dimension = player.level().dimension().location().toString();
        if (!dimension.equals(saved.dimension)) {
            finish("dimension changed");
            return true;
        }
        if (saved.kind == Kind.SP) {
            if (mc.getSingleplayerServer() == null) {
                finish("not the same single player world");
                return true;
            }
            if (!saved.worldKey.equals(mc.getSingleplayerServer().getWorldData().getLevelName())) {
                finish("world changed");
                return true;
            }
        } else {
            if (mc.getSingleplayerServer() != null) {
                finish("single player now");
                return true;
            }
            if (!PeerServerBridge.active(mc)) {
                
                return false;
            }
            int hash = PeerServerBridge.currentWorldHash();
            if (hash == Integer.MIN_VALUE) {
                return false;
            }
            if (!Integer.toString(hash).equals(saved.worldKey)) {
                finish("world changed");
                return true;
            }
        }
        double dx = player.getX() - saved.x;
        double dy = player.getY() - saved.y;
        double dz = player.getZ() - saved.z;
        if (dx * dx + dy * dy + dz * dz < MIN_RESTORE_DISTANCE * MIN_RESTORE_DISTANCE) {
            finish("already at the flight position");
            return true;
        }
        ServerBridge bridge = ServerBridge.current(mc);
        if (bridge != null && bridge.resumeFlightAt(player, saved.x, saved.y, saved.z, saved.yaw, saved.pitch)) {
            finish(null);
            MachProbe.event("flight_resume", "restore requested x=" + fmt(saved.x) + " y=" + fmt(saved.y)
                    + " z=" + fmt(saved.z));
            return true;
        }
        return false;
    }

    
    private void finish(String reason) {
        pending = null;
        if (pendingFile != null) {
            deleteQuietly(pendingFile);
            pendingFile = null;
        }
        if (reason != null) {
            MachProbe.event("flight_resume", "cleared: " + reason);
        }
    }

    private static Saved read(Path path) {
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            if (lines.isEmpty() || lines.get(0).trim().isEmpty()) {
                return null;
            }
            Saved saved = new Saved();
            if (MAGIC.equals(lines.get(0).trim())) {
                if (lines.size() < 10) {
                    return null;
                }
                saved.kind = Kind.valueOf(lines.get(1).trim());
                saved.worldKey = lines.get(2).trim();
                saved.dimension = lines.get(3).trim();
                saved.x = Double.parseDouble(lines.get(4).trim());
                saved.y = Double.parseDouble(lines.get(5).trim());
                saved.z = Double.parseDouble(lines.get(6).trim());
                saved.yaw = Float.parseFloat(lines.get(7).trim());
                saved.pitch = Float.parseFloat(lines.get(8).trim());
                saved.savedAt = Long.parseLong(lines.get(9).trim());
            } else {
                
                
                if (lines.size() < 6) {
                    return null;
                }
                saved.kind = Kind.SP;
                saved.worldKey = lines.get(0).trim();
                saved.dimension = lines.get(1).trim();
                saved.x = Double.parseDouble(lines.get(2).trim());
                saved.y = Double.parseDouble(lines.get(3).trim());
                saved.z = Double.parseDouble(lines.get(4).trim());
                saved.yaw = 0.0F;
                saved.pitch = 0.0F;
                saved.savedAt = Long.parseLong(lines.get(5).trim());
            }
            return saved;
        } catch (Throwable ignored) {
            
            return null;
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Throwable ignored) {
            
        }
    }

    private static String fmt(double value) {
        return String.format(java.util.Locale.ROOT, "%.0f", value);
    }
}
