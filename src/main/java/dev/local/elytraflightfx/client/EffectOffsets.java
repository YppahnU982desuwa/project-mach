package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;














public final class EffectOffsets {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");

    
    public record Entry(String id, String zh, String en) {
    }

    public static final List<Entry> EFFECTS = List.of(
            new Entry("afterburner", "\u52a0\u529b\u5c3e\u7130", "Afterburner plume"),
            new Entry("thruster", "\u55b7\u6c14\u80cc\u5305", "Jetpack"),
            new Entry("airflow", "\u8d85\u97f3\u901f\u6c14\u6d41", "Supersonic airflow"),
            new Entry("vapour", "\u97f3\u7206\u4e91", "Condensation cloud"),
            new Entry("contrail", "\u822a\u8ff9\u4e91", "Contrail"),
            new Entry("odmeteor", "OD \u6d41\u661f", "OD meteor"),
            new Entry("orb", "\u84c4\u529b\u5149\u7403", "Charge orbs")
    );

    public static final KeyMapping WHEEL_KEY = new KeyMapping("key.projectmach.effect_wheel_y",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.projectmach");
    public static final KeyMapping RESET_KEY = new KeyMapping("key.projectmach.effect_reset",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DELETE, "key.categories.projectmach");

    private static final Map<String, double[]> VALUES = new LinkedHashMap<>();
    
    private static final Map<String, Boolean> VISIBLE = new LinkedHashMap<>();
    private static final double STEP = 0.02D;
    private static final double FINE = 0.005D;
    
    private static final double SCALE_STEP = 0.05D;
    private static final double SCALE_FINE = 0.01D;
    
    private static final double SCALE_MIN = 0.06D;
    private static final double SCALE_MAX = 2.50D;
    



    private static final double METEOR_SCALE_MIN = 0.05D;
    private static final double METEOR_SCALE_MAX = 6.00D;
    private static final double METEOR_SCALE_STEP = 0.10D;
    private static final double METEOR_SCALE_FINE = 0.02D;

    private static boolean meteor(String id) {
        return "odmeteor".equals(id);
    }

    
    private static double scaleMin(String id) {
        return meteor(id) ? METEOR_SCALE_MIN : SCALE_MIN;
    }

    private static double scaleMax(String id) {
        return meteor(id) ? METEOR_SCALE_MAX : SCALE_MAX;
    }
    
    private static final double LENGTH_STEP = 0.05D;
    private static final double LENGTH_FINE = 0.01D;
    private static final double LENGTH_MIN = 0.25D;
    private static final double LENGTH_MAX = 3.00D;
    
    private static final double THRUSTER_DEFAULT_SCALE = 0.85D;
    
    private static final double AFTERBURNER_DEFAULT_SCALE = 0.292D;
    
    private static final double METEOR_DEFAULT_SCALE = 0.402D;
    
    private static final double SPACING_STEP = 0.02D;
    private static final double SPACING_FINE = 0.005D;
    private static final double SPACING_MIN = 0.0D;
    private static final double SPACING_MAX = 2.50D;
    
    
    private static final double[] JETPACK_SHELL = {-0.011D, 0.888D, 0.109D};
    private static final double[] JETPACK_PLUME = {-0.011D, 0.648D, 0.348D};
    private static final double JETPACK_SPACING = 0.949D;
    
    private static final double[] AIRFLOW_DEFAULT = {0.0D, 0.949D, -0.197D};
    private static final double[] VAPOUR_DEFAULT = {0.0D, 0.0D, -0.607D};
    private static final double[] ORB_DEFAULT = {0.0D, -0.112D, -0.026D};

    private static Path file;
    private static boolean loaded;
    private static boolean editing;
    
    private static long previewUntil;
    private static String current = "afterburner";
    private static boolean dirty;

    static {
        for (Entry entry : EFFECTS) {
            VALUES.put(entry.id(), fresh(entry.id()));
        }
    }

    
    private static double[] fresh(String id) {
        double[] v = new double[]{0.0D, 0.0D, 0.0D, defaultScale(id), 1.0D, defaultSpacing(id)};
        if ("thruster".equals(id)) {
            v[0] = JETPACK_SHELL[0];
            v[1] = JETPACK_SHELL[1];
            v[2] = JETPACK_SHELL[2];
        } else if ("afterburner".equals(id)) {
            v[0] = JETPACK_PLUME[0];
            v[1] = JETPACK_PLUME[1];
            v[2] = JETPACK_PLUME[2];
        } else if ("airflow".equals(id)) {
            v[0] = AIRFLOW_DEFAULT[0];
            v[1] = AIRFLOW_DEFAULT[1];
            v[2] = AIRFLOW_DEFAULT[2];
        } else if ("vapour".equals(id)) {
            v[0] = VAPOUR_DEFAULT[0];
            v[1] = VAPOUR_DEFAULT[1];
            v[2] = VAPOUR_DEFAULT[2];
        } else if ("orb".equals(id)) {
            v[0] = ORB_DEFAULT[0];
            v[1] = ORB_DEFAULT[1];
            v[2] = ORB_DEFAULT[2];
        }
        return v;
    }

    private static double defaultScale(String id) {
        return switch (id) {
            case "thruster" -> THRUSTER_DEFAULT_SCALE;
            case "afterburner" -> AFTERBURNER_DEFAULT_SCALE;
            case "odmeteor" -> METEOR_DEFAULT_SCALE;
            default -> 1.0D;
        };
    }

    private static double defaultSpacing(String id) {
        return "afterburner".equals(id) ? JETPACK_SPACING : 0.0D;
    }

    
    public static boolean scalable(String id) {
        return !"odmeteor".equals(id);
    }

    
    public static boolean visible(String id) {
        ensureLoaded();
        return VISIBLE.getOrDefault(id, Boolean.TRUE);
    }

    
    public static boolean setVisible(String id, boolean on) {
        ensureLoaded();
        VISIBLE.put(id, on);
        save();
        return on;
    }

    public static boolean toggleVisible(String id) {
        return setVisible(id, !visible(id));
    }

    
    public static boolean lengthAdjustable(String id) {
        return "afterburner".equals(id);
    }

    
    private static double lengthMin(String id) {
        return meteor(id) ? 0.05D : LENGTH_MIN;
    }

    private static double lengthMax(String id) {
        return meteor(id) ? 8.00D : LENGTH_MAX;
    }

    
    public static boolean spacingAdjustable(String id) {
        return "afterburner".equals(id);
    }

    
    public static double spacing(String id) {
        double[] v = values(id);
        return Math.max(SPACING_MIN, Math.min(SPACING_MAX, v[5]));
    }

    
    public static double scale(String id) {
        double[] v = values(id);
        return Math.max(scaleMin(id), Math.min(scaleMax(id), v[3]));
    }

    
    public static double length(String id) {
        double[] v = values(id);
        return Math.max(lengthMin(id), Math.min(lengthMax(id), v[4]));
    }

    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(WHEEL_KEY);
        event.register(RESET_KEY);
    }

    public static void openWheel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        
        if (!CoreGate.allowPanel()) {
            return;
        }
        mc.setScreen(new EffectWheelScreen());
    }

    
    private static final long PREVIEW_MS = 15000L;

    
    public static boolean previewHeld() {
        
        
        return false;
    }

    
    public static void select(String id) {
        current = id;
        editing = true;
    }

    public static String currentId() {
        return current;
    }

    
    public static final double COMPONENT_MIN = -8.0D;
    public static final double COMPONENT_MAX = 8.0D;

    
    public static double component(String id, int index) {
        double[] v = values(id);
        if (index < 0 || index > 5) {
            return 0.0D;
        }
        return v[index];
    }

    
    public static double componentMin(String id, int index) {
        return switch (index) {
            case 3 -> scaleMin(id);
            case 4 -> lengthMin(id);
            case 5 -> SPACING_MIN;
            default -> COMPONENT_MIN;
        };
    }

    public static double componentMax(String id, int index) {
        return switch (index) {
            case 3 -> scaleMax(id);
            case 4 -> lengthMax(id);
            case 5 -> SPACING_MAX;
            default -> COMPONENT_MAX;
        };
    }

    
    public static double componentDefault(String id, int index) {
        double[] d = fresh(id);
        return index >= 0 && index <= 5 ? d[index] : 0.0D;
    }

    
    public static void setComponent(String id, int index, double value) {
        if (index < 0 || index > 5) {
            return;
        }
        double[] v = values(id);
        v[index] = Math.max(componentMin(id, index), Math.min(componentMax(id, index), value));
        dirty = true;
    }

    
    public static void flush() {
        if (dirty) {
            dirty = false;
            save();
        }
    }

    public static boolean editing() {
        return editing;
    }

    
    public static Vec3 raw(String id) {
        double[] v = values(id);
        return new Vec3(v[0], v[1], v[2]);
    }

    
    public static Vec3 worldOffset(LocalPlayer player, String id) {
        Vec3 local = raw(id);
        if (local.lengthSqr() < 1.0E-8D || player == null) {
            return Vec3.ZERO;
        }
        if (EffectSpace.active(player)) {
            return EffectSpace.toWorld(EffectSpace.rotation(), local);
        }
        return EffectAnchor.local(player, local);
    }

    private static double[] values(String id) {
        ensureLoaded();
        return VALUES.computeIfAbsent(id, EffectOffsets::fresh);
    }

    public static String zhName(String id) {
        for (Entry entry : EFFECTS) {
            if (entry.id().equals(id)) {
                return entry.zh();
            }
        }
        return id;
    }

    public static void reset(String id) {
        double[] v = values(id);
        
        
        double[] defaults = fresh(id);
        System.arraycopy(defaults, 0, v, 0, defaults.length);
        save();
        announce(Minecraft.getInstance(), zhName(id) + (scalable(id)
                ? "\uff1a\u4f4d\u7f6e\u3001\u5927\u5c0f\u4e0e\u957f\u5ea6\u5df2\u56de\u5230\u9ed8\u8ba4"
                : "\uff1a\u4f4d\u7f6e\u5df2\u5f52\u96f6"));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options == null) {
            editing = false;
            return;
        }
        while (WHEEL_KEY.consumeClick()) {
            if (mc.screen == null) {
                openWheel();
            }
            break;
        }
        if (mc.screen != null) {
            return;
        }
        while (RESET_KEY.consumeClick()) {
            reset(current);
        }
        if (!editing) {
            return;
        }

        long window = mc.getWindow().getWindow();
        boolean fine = isDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || isDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
        double step = fine ? FINE : STEP;
        double[] v = values(current);
        boolean moved = false;
        if (isDown(window, GLFW.GLFW_KEY_LEFT)) {
            v[0] -= step;
            moved = true;
        }
        if (isDown(window, GLFW.GLFW_KEY_RIGHT)) {
            v[0] += step;
            moved = true;
        }
        if (isDown(window, GLFW.GLFW_KEY_PAGE_UP)) {
            v[1] += step;
            moved = true;
        }
        if (isDown(window, GLFW.GLFW_KEY_PAGE_DOWN)) {
            v[1] -= step;
            moved = true;
        }
        if (isDown(window, GLFW.GLFW_KEY_UP)) {
            v[2] += step;
            moved = true;
        }
        if (isDown(window, GLFW.GLFW_KEY_DOWN)) {
            v[2] -= step;
            moved = true;
        }
        if (scalable(current)) {
            double sizeStep = meteor(current)
                    ? (fine ? METEOR_SCALE_FINE : METEOR_SCALE_STEP)
                    : (fine ? SCALE_FINE : SCALE_STEP);
            if (isDown(window, GLFW.GLFW_KEY_COMMA)) {
                v[3] = Math.max(scaleMin(current), v[3] - sizeStep);
                moved = true;
            }
            if (isDown(window, GLFW.GLFW_KEY_PERIOD)) {
                v[3] = Math.min(scaleMax(current), v[3] + sizeStep);
                moved = true;
            }
        }
        if (lengthAdjustable(current)) {
            double lengthStep = fine ? LENGTH_FINE : LENGTH_STEP;
            if (isDown(window, GLFW.GLFW_KEY_LEFT_BRACKET)) {
                v[4] = Math.max(lengthMin(current), v[4] - lengthStep);
                moved = true;
            }
            if (isDown(window, GLFW.GLFW_KEY_RIGHT_BRACKET)) {
                v[4] = Math.min(lengthMax(current), v[4] + lengthStep);
                moved = true;
            }
        }
        if (spacingAdjustable(current)) {
            double gapStep = fine ? SPACING_FINE : SPACING_STEP;
            if (isDown(window, GLFW.GLFW_KEY_SEMICOLON)) {
                v[5] = Math.max(SPACING_MIN, v[5] - gapStep);
                moved = true;
            }
            if (isDown(window, GLFW.GLFW_KEY_APOSTROPHE)) {
                v[5] = Math.min(SPACING_MAX, v[5] + gapStep);
                moved = true;
            }
        }
        if (pressed(window, GLFW.GLFW_KEY_ENTER)) {
            save();
            announce(mc, zhName(current) + " saved  X=" + f(v[0]) + "  Y=" + f(v[1]) + "  Z=" + f(v[2])
                    + (scalable(current) ? "  \u5927\u5c0f=" + String.format(Locale.ROOT, "%.2f", v[3]) : "")
                    + (lengthAdjustable(current) ? "  \u957f\u5ea6=" + String.format(Locale.ROOT, "%.2f", v[4]) : "")
                    + (spacingAdjustable(current) ? "  \u95f4\u8ddd=" + String.format(Locale.ROOT, "%.2f", v[5]) : ""));
            LOG.info("[projectmach] effect offset {} saved: x={} y={} z={} scale={} length={} spacing={}",
                    current, f(v[0]), f(v[1]), f(v[2]), String.format(Locale.ROOT, "%.2f", v[3]),
                    String.format(Locale.ROOT, "%.2f", v[4]), String.format(Locale.ROOT, "%.2f", v[5]));
        }
        if (pressed(window, GLFW.GLFW_KEY_F9)) {
            editing = false;
            save();
            announce(mc, "\u4f4d\u7f6e\u7f16\u8f91\u5df2\u5173\u95ed");
        }
        if (moved) {
            dirty = true;
        }
        if (moved || player.tickCount % 10 == 0) {
            mc.gui.setOverlayMessage(Component.literal("\u300c" + zhName(current) + "\u300d X " + f(v[0])
                    + "   Y " + f(v[1]) + "   Z " + f(v[2])
                    + (scalable(current) ? "   \u5927\u5c0f " + String.format(Locale.ROOT, "%.2f", v[3]) : "")
                    + (lengthAdjustable(current) ? "   \u957f\u5ea6 " + String.format(Locale.ROOT, "%.2f", v[4]) : "")
                    + (spacingAdjustable(current) ? "   \u95f4\u8ddd " + String.format(Locale.ROOT, "%.2f", v[5]) : "")
                    + "   [Enter \u4fdd\u5b58 / Delete \u5f52\u96f6 / F9 \u9000\u51fa]"), false);
        }
        if (dirty && player.tickCount % 20 == 0) {
            save();
            dirty = false;
        }
    }

    private static boolean isDown(long window, int key) {
        return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private static final Map<Integer, Boolean> WAS_DOWN = new java.util.HashMap<>();

    private static boolean pressed(long window, int key) {
        boolean down = isDown(window, key);
        boolean was = WAS_DOWN.getOrDefault(key, false);
        WAS_DOWN.put(key, down);
        return down && !was;
    }

    private static void announce(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(text), false);
        }
    }

    private static String f(double value) {
        return String.format(Locale.ROOT, "%+.2f", value);
    }

    
    private static final String LAYOUT_MARKER =
            "# layout 2: x lateral, y towards the head, z out of the back";

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            file = FMLPaths.CONFIGDIR.get().resolve("projectmach-effect-offsets.txt");
            if (Files.exists(file)) {
                boolean layout2 = false;
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (line.startsWith("#")) {
                        layout2 = layout2 || line.contains("layout 2");
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    String id = line.substring(0, eq).trim();
                    String[] parts = line.substring(eq + 1).split(",");
                    if (parts.length < 3 || parts.length > 7) {
                        continue;
                    }
                    double[] v = VALUES.computeIfAbsent(id, EffectOffsets::fresh);
                    v[0] = Double.parseDouble(parts[0].trim());
                    v[1] = Double.parseDouble(parts[1].trim());
                    v[2] = Double.parseDouble(parts[2].trim());
                    if (parts.length >= 4) {
                        v[3] = Double.parseDouble(parts[3].trim());
                    }
                    if (parts.length >= 5) {
                        v[4] = Double.parseDouble(parts[4].trim());
                    }
                    if (parts.length >= 6) {
                        v[5] = Double.parseDouble(parts[5].trim());
                    }
                    if (parts.length >= 7) {
                        VISIBLE.put(id, !"0".equals(parts[6].trim()));
                    }
                    
                    
                    if (parts.length < 6) {
                        double[] fresh = fresh(id);
                        v[0] = fresh[0];
                        v[1] = fresh[1];
                        v[2] = fresh[2];
                        v[5] = fresh[5];
                    }
                }
                
                
                
                if (!layout2) {
                    for (String id : new String[]{"thruster", "afterburner"}) {
                        double[] v = VALUES.computeIfAbsent(id, EffectOffsets::fresh);
                        double[] defaults = fresh(id);
                        v[0] = defaults[0];
                        v[1] = defaults[1];
                        v[2] = defaults[2];
                    }
                    save();
                }
            } else {
                migrateOldEditorFile();
            }
        } catch (Throwable t) {
            LOG.warn("[projectmach] could not read effect offset file", t);
        }
    }

    
    private static void migrateOldEditorFile() {
        try {
            Path old = FMLPaths.CONFIGDIR.get().resolve("projectmach-afterburner-offset.txt");
            if (!Files.exists(old)) {
                return;
            }
            double[] v = VALUES.get("afterburner");
            for (String line : Files.readAllLines(old, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                double value = Double.parseDouble(line.substring(eq + 1).trim());
                switch (line.substring(0, eq).trim()) {
                    case "x" -> v[0] = value;
                    case "y" -> v[1] = value;
                    case "z" -> v[2] = value;
                    default -> {
                    }
                }
            }
            save();
        } catch (Throwable ignored) {
            
        }
    }

    public static void save() {
        ensureLoaded();
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            StringBuilder text = new StringBuilder(LAYOUT_MARKER).append('\n');
            for (Entry entry : EFFECTS) {
                double[] v = VALUES.get(entry.id());
                text.append(entry.id()).append('=')
                        .append(String.format(Locale.ROOT, "%.3f", v[0])).append(',')
                        .append(String.format(Locale.ROOT, "%.3f", v[1])).append(',')
                        .append(String.format(Locale.ROOT, "%.3f", v[2])).append(',')
                        .append(String.format(Locale.ROOT, "%.3f", v[3])).append(',')
                        .append(String.format(Locale.ROOT, "%.3f", v[4])).append(',')
                        .append(String.format(Locale.ROOT, "%.3f", v[5]))
                        .append(VISIBLE.getOrDefault(entry.id(), Boolean.TRUE) ? ",1" : ",0")
                        .append('\n');
            }
            Files.writeString(file, text.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("[projectmach] could not write effect offset file", e);
        }
    }

    
    public static List<String> lines(String id) {
        double[] v = values(id);
        List<String> out = new ArrayList<>(1);
        out.add("X " + f(v[0]) + "  Y " + f(v[1]) + "  Z " + f(v[2])
                + (scalable(id) ? "  \u5927\u5c0f " + String.format(Locale.ROOT, "%.2f", v[3]) : "")
                + (lengthAdjustable(id) ? "  \u957f\u5ea6 " + String.format(Locale.ROOT, "%.2f", v[4]) : "")
                + (spacingAdjustable(id) ? "  \u95f4\u8ddd " + String.format(Locale.ROOT, "%.2f", v[5]) : ""));
        return out;
    }

    public EffectOffsets() {
    }
}
