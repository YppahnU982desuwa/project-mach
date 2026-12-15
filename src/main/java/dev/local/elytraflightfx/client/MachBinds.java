package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;













public final class MachBinds {

    public static final int PANEL = 0;
    public static final int BOOST = 1;
    public static final int AUTOPILOT = 2;
    public static final int SPEED_LOCK = 3;
    
    public static final int CAM_DISTANCE = 4;
    
    public static final int PITCH_POS = 5;
    public static final int PITCH_NEG = 6;
    public static final int ROLL_POS = 7;
    public static final int ROLL_NEG = 8;
    public static final int YAW_POS = 9;
    public static final int YAW_NEG = 10;
    public static final int THROTTLE_POS = 11;
    public static final int THROTTLE_NEG = 12;
    public static final int COUNT = 13;
    
    public static final int FIRST_AXIS_ACTION = PITCH_POS;

    public static final int TYPE_SINGLE = 0;
    public static final int TYPE_COMBO = 1;
    public static final int TYPE_MULTI = 2;

    
    private static final int MOUSE_BASE = 1000;
    
    public static final int WHEEL_UP = 2000;
    public static final int WHEEL_DOWN = 2001;

    private static final int[] TYPE = new int[COUNT];
    private static final int[][] KEYS = new int[COUNT][];
    private static final int[] PRESSES = new int[COUNT];
    private static final int[] INTERVAL = new int[COUNT];
    
    private static final boolean[] WAS_ALL_DOWN = new boolean[COUNT];
    private static final boolean[] WAS_KEY_DOWN = new boolean[COUNT];
    private static final int[] MULTI_HITS = new int[COUNT];
    private static final long[] MULTI_LAST_MS = new long[COUNT];
    
    private static final int[] WHEEL_HITS = new int[COUNT];
    private static boolean loaded;

    private MachBinds() {
    }

    

    public static void ensureLoaded() {
        if (!loaded) {
            reload();
        }
    }

    
    public static void reload() {
        loaded = true;
        for (int i = 0; i < COUNT; i++) {
            parse(i, spec(i));
        }
    }

    private static String spec(int action) {
        if (!FxConfig.SPEC.isLoaded()) {
            return action == PANEL ? "S:k82" : (action == BOOST ? "S:k86" : "");
        }
        return switch (action) {
            case PANEL -> FxConfig.BIND_PANEL.get();
            case BOOST -> FxConfig.BIND_BOOST.get();
            case AUTOPILOT -> FxConfig.BIND_AUTOPILOT.get();
            case CAM_DISTANCE -> FxConfig.BIND_CAM_DISTANCE.get();
            case PITCH_POS -> FxConfig.BIND_PITCH_POS.get();
            case PITCH_NEG -> FxConfig.BIND_PITCH_NEG.get();
            case ROLL_POS -> FxConfig.BIND_ROLL_POS.get();
            case ROLL_NEG -> FxConfig.BIND_ROLL_NEG.get();
            case YAW_POS -> FxConfig.BIND_YAW_POS.get();
            case YAW_NEG -> FxConfig.BIND_YAW_NEG.get();
            case THROTTLE_POS -> FxConfig.BIND_THROTTLE_POS.get();
            case THROTTLE_NEG -> FxConfig.BIND_THROTTLE_NEG.get();
            default -> FxConfig.BIND_SPEED_LOCK.get();
        };
    }

    private static void store(int action, String value) {
        if (!FxConfig.SPEC.isLoaded()) {
            return;
        }
        switch (action) {
            case PANEL -> FxConfig.setValue(FxConfig.BIND_PANEL, value);
            case BOOST -> FxConfig.setValue(FxConfig.BIND_BOOST, value);
            case AUTOPILOT -> FxConfig.setValue(FxConfig.BIND_AUTOPILOT, value);
            case CAM_DISTANCE -> FxConfig.setValue(FxConfig.BIND_CAM_DISTANCE, value);
            case PITCH_POS -> FxConfig.setValue(FxConfig.BIND_PITCH_POS, value);
            case PITCH_NEG -> FxConfig.setValue(FxConfig.BIND_PITCH_NEG, value);
            case ROLL_POS -> FxConfig.setValue(FxConfig.BIND_ROLL_POS, value);
            case ROLL_NEG -> FxConfig.setValue(FxConfig.BIND_ROLL_NEG, value);
            case YAW_POS -> FxConfig.setValue(FxConfig.BIND_YAW_POS, value);
            case YAW_NEG -> FxConfig.setValue(FxConfig.BIND_YAW_NEG, value);
            case THROTTLE_POS -> FxConfig.setValue(FxConfig.BIND_THROTTLE_POS, value);
            case THROTTLE_NEG -> FxConfig.setValue(FxConfig.BIND_THROTTLE_NEG, value);
            default -> FxConfig.setValue(FxConfig.BIND_SPEED_LOCK, value);
        }
        
        
        dev.local.elytraflightfx.FxPrefs.capture(prefField(action));
        FxConfig.saveClient();
        reload();
        
        
        if (action == PANEL) {
            ControlPanelKey.applyMachBind();
        }
    }

    
    private static String prefField(int action) {
        return switch (action) {
            case PANEL -> "bindPanel";
            case BOOST -> "bindBoost";
            case AUTOPILOT -> "bindAutopilot";
            case SPEED_LOCK -> "bindSpeedLock";
            case CAM_DISTANCE -> "bindCameraDistance";
            case PITCH_POS -> "bindPitchPos";
            case PITCH_NEG -> "bindPitchNeg";
            case ROLL_POS -> "bindRollPos";
            case ROLL_NEG -> "bindRollNeg";
            case YAW_POS -> "bindYawPos";
            case YAW_NEG -> "bindYawNeg";
            case THROTTLE_POS -> "bindThrottlePos";
            case THROTTLE_NEG -> "bindThrottleNeg";
            default -> "bindSpeedLock";
        };
    }

    private static void parse(int action, String value) {
        TYPE[action] = TYPE_SINGLE;
        KEYS[action] = new int[0];
        PRESSES[action] = 3;
        INTERVAL[action] = 250;
        WAS_ALL_DOWN[action] = false;
        WAS_KEY_DOWN[action] = false;
        MULTI_HITS[action] = 0;
        MULTI_LAST_MS[action] = 0L;
        if (value == null || value.isEmpty() || value.length() < 2) {
            return;
        }
        try {
            char kind = value.charAt(0);
            String body = value.substring(2);
            switch (kind) {
                case 'C' -> {
                    String[] parts = body.split("\\+");
                    int[] keys = new int[parts.length];
                    for (int i = 0; i < parts.length; i++) {
                        keys[i] = parseToken(parts[i]);
                    }
                    TYPE[action] = TYPE_COMBO;
                    KEYS[action] = keys;
                }
                case 'M' -> {
                    int x = body.indexOf('x');
                    int at = body.indexOf('@');
                    if (x < 0 || at < 0 || at < x) {
                        return;
                    }
                    TYPE[action] = TYPE_MULTI;
                    KEYS[action] = new int[]{parseToken(body.substring(0, x))};
                    PRESSES[action] = Math.max(2, Math.min(5, Integer.parseInt(body.substring(x + 1, at))));
                    INTERVAL[action] = Math.max(80, Math.min(1000, Integer.parseInt(body.substring(at + 1))));
                }
                default -> {
                    TYPE[action] = TYPE_SINGLE;
                    KEYS[action] = new int[]{parseToken(body)};
                }
            }
        } catch (RuntimeException malformed) {
            TYPE[action] = TYPE_SINGLE;
            KEYS[action] = new int[0];
        }
    }

    private static int parseToken(String token) {
        if (token.equals("wu")) {
            return WHEEL_UP;
        }
        if (token.equals("wd")) {
            return WHEEL_DOWN;
        }
        char type = token.charAt(0);
        int code = Integer.parseInt(token.substring(1));
        return type == 'm' ? MOUSE_BASE + code : code;
    }

    

    public static void bindSingle(int action, int token) {
        store(action, "S:" + formatToken(token));
    }

    public static void bindCombo(int action, int[] tokens) {
        StringBuilder text = new StringBuilder("C:");
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                text.append('+');
            }
            text.append(formatToken(tokens[i]));
        }
        store(action, text.toString());
    }

    public static void bindMulti(int action, int token, int presses, int intervalMs) {
        store(action, "M:" + formatToken(token) + "x" + presses + "@" + intervalMs);
    }

    public static void clear(int action) {
        store(action, "");
    }

    public static boolean isBound(int action) {
        ensureLoaded();
        return KEYS[action].length > 0;
    }

    public static int type(int action) {
        ensureLoaded();
        return TYPE[action];
    }

    public static int presses(int action) {
        ensureLoaded();
        return PRESSES[action];
    }

    public static int interval(int action) {
        ensureLoaded();
        return INTERVAL[action];
    }

    public static int[] keys(int action) {
        ensureLoaded();
        return KEYS[action].clone();
    }

    
    public static int keyToken(int keyCode) {
        return keyCode;
    }

    
    public static int mouseToken(int button) {
        return MOUSE_BASE + button;
    }

    private static String formatToken(int token) {
        if (token == WHEEL_UP) {
            return "wu";
        }
        if (token == WHEEL_DOWN) {
            return "wd";
        }
        return token >= MOUSE_BASE ? "m" + (token - MOUSE_BASE) : "k" + token;
    }

    
    public static InputConstants.Key inputKey(int token) {
        if (token >= WHEEL_BASE_START) {
            return InputConstants.UNKNOWN;
        }
        return token >= MOUSE_BASE
                ? InputConstants.Type.MOUSE.getOrCreate(token - MOUSE_BASE)
                : InputConstants.Type.KEYSYM.getOrCreate(token);
    }

    private static final int WHEEL_BASE_START = 2000;

    
    public static int tokenOf(InputConstants.Key key) {
        if (key == null) {
            return 0;
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return mouseToken(key.getValue());
        }
        return keyToken(key.getValue());
    }

    
    public static boolean isSingle(int action, int token) {
        ensureLoaded();
        return TYPE[action] == TYPE_SINGLE && KEYS[action].length == 1 && KEYS[action][0] == token;
    }

    
    public static String label(int token) {
        if (token == WHEEL_UP) {
            return PanelText.t("滚轮上", "WHEEL UP");
        }
        if (token == WHEEL_DOWN) {
            return PanelText.t("滚轮下", "WHEEL DOWN");
        }
        if (token >= MOUSE_BASE && token < WHEEL_BASE_START) {
            int button = token - MOUSE_BASE;
            return switch (button) {
                case 0 -> PanelText.t("鼠标左键", "MOUSE LEFT");
                case 1 -> PanelText.t("鼠标右键", "MOUSE RIGHT");
                case 2 -> PanelText.t("鼠标中键", "MOUSE MIDDLE");
                default -> PanelText.t("鼠标键 " + (button + 1), "MOUSE " + (button + 1));
            };
        }
        try {
            return InputConstants.Type.KEYSYM.getOrCreate(token).getDisplayName().getString();
        } catch (RuntimeException ignored) {
            return "?";
        }
    }

    
    public static String describe(int action) {
        ensureLoaded();
        int[] keys = KEYS[action];
        if (keys.length == 0) {
            return PanelText.t("未指定", "UNBOUND");
        }
        return switch (TYPE[action]) {
            case TYPE_COMBO -> {
                StringBuilder text = new StringBuilder();
                for (int i = 0; i < keys.length; i++) {
                    if (i > 0) {
                        text.append(" + ");
                    }
                    text.append(label(keys[i]));
                }
                yield text.toString();
            }
            case TYPE_MULTI -> label(keys[0]) + " \u00D7" + PRESSES[action] + " / " + INTERVAL[action] + "ms";
            default -> label(keys[0]);
        };
    }

    public static String name(int action) {
        return switch (action) {
            case PANEL -> PanelText.t("控制面板", "PANEL");
            case BOOST -> PanelText.t("BOOST 键", "BOOST");
            case AUTOPILOT -> PanelText.t("A/P 自动驾驶", "AUTOPILOT");
            case CAM_DISTANCE -> PanelText.t("相机距离调整", "CAMERA DISTANCE");
            case SPEED_LOCK -> PanelText.t("S-LOCK 速度锁", "SPEED LOCK");
            case PITCH_POS -> PanelText.t("俯仰 +（低头）", "PITCH + (NOSE DOWN)");
            case PITCH_NEG -> PanelText.t("俯仰 -（抬头）", "PITCH - (NOSE UP)");
            case ROLL_POS -> PanelText.t("滚转 +（右滚）", "ROLL + (RIGHT)");
            case ROLL_NEG -> PanelText.t("滚转 -（左滚）", "ROLL - (LEFT)");
            case YAW_POS -> PanelText.t("偏航 +（左偏）", "YAW + (LEFT)");
            case YAW_NEG -> PanelText.t("偏航 -（右偏）", "YAW - (RIGHT)");
            case THROTTLE_POS -> PanelText.t("油门 +（加油）", "THROTTLE +");
            case THROTTLE_NEG -> PanelText.t("油门 -（收油/刹车）", "THROTTLE - / BRAKE");
            default -> PanelText.t("按键", "BINDING");
        };
    }

    
    public static boolean isAxisAction(int action) {
        return action >= FIRST_AXIS_ACTION && action < COUNT;
    }

    
    public static boolean wheelBound() {
        ensureLoaded();
        for (int action = 0; action < COUNT; action++) {
            if (TYPE[action] == TYPE_SINGLE && KEYS[action].length == 1
                    && (KEYS[action][0] == WHEEL_UP || KEYS[action][0] == WHEEL_DOWN)) {
                return true;
            }
        }
        return false;
    }

    




    public static boolean onWheel(double delta) {
        ensureLoaded();
        if (delta == 0.0D) {
            return false;
        }
        int token = delta > 0.0D ? WHEEL_UP : WHEEL_DOWN;
        int notches = Math.max(1, (int) Math.round(Math.abs(delta)));
        boolean matched = false;
        for (int action = 0; action < COUNT; action++) {
            if (TYPE[action] == TYPE_SINGLE && KEYS[action].length == 1 && KEYS[action][0] == token) {
                WHEEL_HITS[action] += notches;
                matched = true;
            }
        }
        return matched;
    }

    
    public static int takeWheel(int action) {
        ensureLoaded();
        int hits = WHEEL_HITS[action];
        WHEEL_HITS[action] = 0;
        return hits;
    }

    
    public static void discardWheel(int action) {
        if (action >= 0 && action < COUNT) {
            WHEEL_HITS[action] = 0;
        }
    }

    
    public static void clearAxisWheel() {
        for (int action = FIRST_AXIS_ACTION; action < COUNT; action++) {
            WHEEL_HITS[action] = 0;
        }
    }

    

    




    public static boolean held(int action) {
        ensureLoaded();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.getWindow() == null) {
            return false;
        }
        int[] keys = KEYS[action];
        if (keys.length == 0 || TYPE[action] == TYPE_MULTI) {
            return false;
        }
        long window = mc.getWindow().getWindow();
        for (int key : keys) {
            if (!down(window, key)) {
                return false;
            }
        }
        return true;
    }

    



    public static boolean pressed(int action) {        ensureLoaded();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.getWindow() == null) {
            WAS_ALL_DOWN[action] = false;
            WAS_KEY_DOWN[action] = false;
            return false;
        }
        int[] keys = KEYS[action];
        if (keys.length == 0) {
            return false;
        }
        if (TYPE[action] == TYPE_SINGLE && keys.length == 1
                && (keys[0] == WHEEL_UP || keys[0] == WHEEL_DOWN)) {
            if (WHEEL_HITS[action] > 0) {
                --WHEEL_HITS[action];
                return true;
            }
            return false;
        }
        long window = mc.getWindow().getWindow();
        if (TYPE[action] == TYPE_MULTI) {
            boolean down = down(window, keys[0]);
            boolean was = WAS_KEY_DOWN[action];
            WAS_KEY_DOWN[action] = down;
            if (!down || was) {
                return false;
            }
            long now = System.currentTimeMillis();
            boolean insideWindow = MULTI_HITS[action] > 0 && now - MULTI_LAST_MS[action] <= INTERVAL[action];
            MULTI_HITS[action] = insideWindow ? MULTI_HITS[action] + 1 : 1;
            MULTI_LAST_MS[action] = now;
            if (MULTI_HITS[action] >= PRESSES[action]) {
                MULTI_HITS[action] = 0;
                return true;
            }
            return false;
        }
        boolean all = true;
        for (int key : keys) {
            if (!down(window, key)) {
                all = false;
                break;
            }
        }
        boolean was = WAS_ALL_DOWN[action];
        WAS_ALL_DOWN[action] = all;
        return all && !was;
    }

    private static boolean down(long window, int token) {
        if (token >= WHEEL_BASE_START) {
            return false;
        }
        if (token >= MOUSE_BASE) {
            return GLFW.glfwGetMouseButton(window, token - MOUSE_BASE) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, token);
    }

    
    public static void reset() {
        for (int i = 0; i < COUNT; i++) {
            WAS_ALL_DOWN[i] = false;
            WAS_KEY_DOWN[i] = false;
            MULTI_HITS[i] = 0;
            MULTI_LAST_MS[i] = 0L;
            WHEEL_HITS[i] = 0;
        }
    }
}
