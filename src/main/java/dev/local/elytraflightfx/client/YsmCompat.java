package dev.local.elytraflightfx.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;














public final class YsmCompat {

    private static final Path CLIENT_CONFIG = FMLPaths.CONFIGDIR.get().resolve("yes_steve_model-client.toml");
    
    private static final long REREAD_MS = 1000L;

    private static long lastCheckMs;
    private static long lastModified = -1L;
    private static boolean selfModelDisabled;
    private static boolean previousDisabled;

    private YsmCompat() {
    }

    



    public static boolean selfModelDisabled() {
        long now = System.currentTimeMillis();
        if (now - lastCheckMs < REREAD_MS) {
            return selfModelDisabled;
        }
        lastCheckMs = now;
        try {
            if (!Files.exists(CLIENT_CONFIG)) {
                selfModelDisabled = false;
                lastModified = -1L;
                return false;
            }
            long modified = Files.getLastModifiedTime(CLIENT_CONFIG).toMillis();
            if (modified == lastModified) {
                return selfModelDisabled;
            }
            lastModified = modified;
            boolean disabled = readGeneralBoolean(Files.readAllLines(CLIENT_CONFIG, StandardCharsets.UTF_8),
                    "DisableSelfModel");
            if (disabled != previousDisabled) {
                previousDisabled = disabled;
                MachProbe.event("ysm_self_model", disabled
                        ? "disabled - vanilla model is shown, YSM rotation compensation off"
                        : "enabled - YSM renders the local model again");
            }
            selfModelDisabled = disabled;
            return disabled;
        } catch (Throwable t) {
            
            return selfModelDisabled;
        }
    }

    
    private static boolean readGeneralBoolean(List<String> lines, String key) {
        boolean inGeneral = false;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("[")) {
                inGeneral = line.equals("[general]");
                continue;
            }
            if (!inGeneral) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) {
                continue;
            }
            if (!line.substring(0, eq).trim().equals(key)) {
                continue;
            }
            return Boolean.parseBoolean(line.substring(eq + 1).trim());
        }
        return false;
    }
}
