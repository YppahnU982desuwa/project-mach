package dev.local.elytraflightfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;















public final class FxPrefs {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-preferences.json");

    
    private static final String[] FIELDS = {
            "hudEnglish",
            "uiStyle",
            "bindPanel", "bindBoost", "bindAutopilot", "bindSpeedLock", "bindCameraDistance",
            "bindPitchPos", "bindPitchNeg", "bindRollPos", "bindRollNeg",
            "bindYawPos", "bindYawNeg", "bindThrottlePos", "bindThrottleNeg",
            "mousePitch", "mouseRoll", "mouseYaw", "mouseThrottle",
            "camZoomLevel", "camZoomStep"
    };

    private FxPrefs() {
    }

    private static String read(String field) {
        return switch (field) {
            case "hudEnglish" -> Boolean.toString(FxConfig.HUD_ENGLISH.get());
            case "uiStyle" -> FxConfig.uiStyle().name();
            case "bindPanel" -> FxConfig.BIND_PANEL.get();
            case "bindBoost" -> FxConfig.BIND_BOOST.get();
            case "bindAutopilot" -> FxConfig.BIND_AUTOPILOT.get();
            case "bindSpeedLock" -> FxConfig.BIND_SPEED_LOCK.get();
            case "bindCameraDistance" -> FxConfig.BIND_CAM_DISTANCE.get();
            case "bindPitchPos" -> FxConfig.BIND_PITCH_POS.get();
            case "bindPitchNeg" -> FxConfig.BIND_PITCH_NEG.get();
            case "bindRollPos" -> FxConfig.BIND_ROLL_POS.get();
            case "bindRollNeg" -> FxConfig.BIND_ROLL_NEG.get();
            case "bindYawPos" -> FxConfig.BIND_YAW_POS.get();
            case "bindYawNeg" -> FxConfig.BIND_YAW_NEG.get();
            case "bindThrottlePos" -> FxConfig.BIND_THROTTLE_POS.get();
            case "bindThrottleNeg" -> FxConfig.BIND_THROTTLE_NEG.get();
            case "mousePitch" -> FxConfig.BIND_PITCH_MOUSE.get();
            case "mouseRoll" -> FxConfig.BIND_ROLL_MOUSE.get();
            case "mouseYaw" -> FxConfig.BIND_YAW_MOUSE.get();
            case "mouseThrottle" -> FxConfig.BIND_THROTTLE_MOUSE.get();
            case "camZoomLevel" -> Double.toString(FxConfig.CAMERA_ZOOM_LEVEL.get());
            case "camZoomStep" -> Double.toString(FxConfig.CAMERA_ZOOM_STEP.get());
            default -> "";
        };
    }

    
    private static volatile boolean writeFailed;

    
    private static boolean apply(String field, String value) {
        if (value == null) {
            return false;
        }
        String current = read(field);
        if (java.util.Objects.equals(current, value)) {
            return false;
        }
        boolean ok;
        switch (field) {
            case "hudEnglish" -> ok = FxConfig.setValue(FxConfig.HUD_ENGLISH, Boolean.parseBoolean(value));
            case "uiStyle" -> {
                FxConfig.UiStyle style;
                try {
                    style = FxConfig.UiStyle.valueOf(value);
                } catch (IllegalArgumentException unknown) {
                    return false;
                }
                ok = FxConfig.setValue(FxConfig.UI_STYLE, style);
            }
            case "bindPanel" -> ok = FxConfig.setValue(FxConfig.BIND_PANEL, value);
            case "bindBoost" -> ok = FxConfig.setValue(FxConfig.BIND_BOOST, value);
            case "bindAutopilot" -> ok = FxConfig.setValue(FxConfig.BIND_AUTOPILOT, value);
            case "bindSpeedLock" -> ok = FxConfig.setValue(FxConfig.BIND_SPEED_LOCK, value);
            case "bindCameraDistance" -> ok = FxConfig.setValue(FxConfig.BIND_CAM_DISTANCE, value);
            case "bindPitchPos" -> ok = FxConfig.setValue(FxConfig.BIND_PITCH_POS, value);
            case "bindPitchNeg" -> ok = FxConfig.setValue(FxConfig.BIND_PITCH_NEG, value);
            case "bindRollPos" -> ok = FxConfig.setValue(FxConfig.BIND_ROLL_POS, value);
            case "bindRollNeg" -> ok = FxConfig.setValue(FxConfig.BIND_ROLL_NEG, value);
            case "bindYawPos" -> ok = FxConfig.setValue(FxConfig.BIND_YAW_POS, value);
            case "bindYawNeg" -> ok = FxConfig.setValue(FxConfig.BIND_YAW_NEG, value);
            case "bindThrottlePos" -> ok = FxConfig.setValue(FxConfig.BIND_THROTTLE_POS, value);
            case "bindThrottleNeg" -> ok = FxConfig.setValue(FxConfig.BIND_THROTTLE_NEG, value);
            case "mousePitch" -> ok = FxConfig.setValue(FxConfig.BIND_PITCH_MOUSE, value);
            case "mouseRoll" -> ok = FxConfig.setValue(FxConfig.BIND_ROLL_MOUSE, value);
            case "mouseYaw" -> ok = FxConfig.setValue(FxConfig.BIND_YAW_MOUSE, value);
            case "mouseThrottle" -> ok = FxConfig.setValue(FxConfig.BIND_THROTTLE_MOUSE, value);
            case "camZoomLevel" -> {
                try {
                    ok = FxConfig.setValue(FxConfig.CAMERA_ZOOM_LEVEL, Double.parseDouble(value));
                } catch (NumberFormatException bad) {
                    return false;
                }
            }
            case "camZoomStep" -> {
                try {
                    ok = FxConfig.setValue(FxConfig.CAMERA_ZOOM_STEP, Double.parseDouble(value));
                } catch (NumberFormatException bad) {
                    return false;
                }
            }
            default -> {
                return false;
            }
        }
        if (!ok) {
            
            
            writeFailed = true;
            return false;
        }
        LOG.info("[projectmach] preference restored: {} {} -> {}", field, current, value);
        return true;
    }

    private static JsonObject loadFile() {
        try {
            if (!Files.exists(FILE)) {
                return null;
            }
            JsonElement parsed = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8));
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (Throwable t) {
            LOG.warn("[projectmach] could not read {}: {}", FILE, t.toString());
            return null;
        }
    }

    private static boolean saveFile(JsonObject data) {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(data), StandardCharsets.UTF_8);
            return true;
        } catch (Throwable t) {
            writeFailed = true;
            LOG.warn("[projectmach] could not write {}: {}", FILE, t.toString());
            return false;
        }
    }

    






    public static boolean restore() {
        if (!FxConfig.SPEC.isLoaded()) {
            return true;
        }
        writeFailed = false;
        JsonObject data = loadFile();
        if (data == null) {
            
            return captureAll();
        }
        boolean changed = false;
        for (String field : FIELDS) {
            if (data.has(field)) {
                changed |= apply(field, data.get(field).getAsString());
            }
        }
        if (changed) {
            if (!FxConfig.saveClient()) {
                writeFailed = true;
            }
            LOG.info("[projectmach] client preferences were corrected away by Forge, restored from {}", FILE);
        }
        return !writeFailed;
    }

    
    public static boolean captureAll() {
        if (!FxConfig.SPEC.isLoaded()) {
            return true;
        }
        JsonObject data = new JsonObject();
        for (String field : FIELDS) {
            data.addProperty(field, read(field));
        }
        return saveFile(data);
    }

    
    public static boolean capture(String field) {
        if (!FxConfig.SPEC.isLoaded()) {
            return true;
        }
        JsonObject data = loadFile();
        if (data == null) {
            return captureAll();
        }
        data.addProperty(field, read(field));
        return saveFile(data);
    }
}
