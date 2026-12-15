package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;














public final class FlightBinds {

    public static final int PITCH = 0;
    public static final int ROLL = 1;
    public static final int YAW = 2;
    public static final int THROTTLE = 3;
    public static final int AXIS_COUNT = 4;

    
    private static final float DIGITAL_IMPULSE = 7.0F;
    
    private static final float WHEEL_IMPULSE = 2.0F;
    
    private static final double YAW_MOUSE_GAIN = 0.20D;
    
    private static final float YAW_WHEEL_IMPULSE = 0.5F;
    
    private static final double THROTTLE_MOUSE_SCALE = 0.02D;
    
    private static final double THROTTLE_WHEEL_STEP = 0.10D;

    private static final double[] mouseAccum = new double[AXIS_COUNT];

    private FlightBinds() {
    }

    
    public static void routeMouse(double yawDelta, double pitchDelta) {
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            String spec = mouseSpec(axis);
            if (spec.isEmpty()) {
                continue;
            }
            double sign = spec.charAt(0) == '-' ? -1.0D : 1.0D;
            char mode = spec.charAt(spec.length() - 1);
            double delta = mode == 'X' ? yawDelta : pitchDelta;
            mouseAccum[axis] += delta * 0.15D * sign;
        }
    }

    
    public static float takeRoll() {
        float value = (float) mouseAccum[ROLL] + digital(ROLL) * DIGITAL_IMPULSE
                + (MachBinds.takeWheel(MachBinds.ROLL_POS) - MachBinds.takeWheel(MachBinds.ROLL_NEG)) * WHEEL_IMPULSE;
        mouseAccum[ROLL] = 0.0D;
        return value;
    }

    
    public static float takePitch() {
        float value = (float) mouseAccum[PITCH] + digital(PITCH) * DIGITAL_IMPULSE
                + (MachBinds.takeWheel(MachBinds.PITCH_POS) - MachBinds.takeWheel(MachBinds.PITCH_NEG)) * WHEEL_IMPULSE;
        mouseAccum[PITCH] = 0.0D;
        return value;
    }

    
    public static float takeYaw() {
        float value = digital(YAW)
                + (float) Math.max(-0.75D, Math.min(0.75D, mouseAccum[YAW] * YAW_MOUSE_GAIN))
                + (MachBinds.takeWheel(MachBinds.YAW_POS) - MachBinds.takeWheel(MachBinds.YAW_NEG)) * YAW_WHEEL_IMPULSE;
        mouseAccum[YAW] = 0.0D;
        return Math.max(-1.0F, Math.min(1.0F, value));
    }

    
    public static double takeThrottleNudge() {
        double nudge = mouseAccum[THROTTLE] * THROTTLE_MOUSE_SCALE
                + (MachBinds.takeWheel(MachBinds.THROTTLE_POS) - MachBinds.takeWheel(MachBinds.THROTTLE_NEG))
                * THROTTLE_WHEEL_STEP;
        mouseAccum[THROTTLE] = 0.0D;
        return nudge;
    }

    
    public static void discardThrottleNudge() {
        mouseAccum[THROTTLE] = 0.0D;
        MachBinds.discardWheel(MachBinds.THROTTLE_POS);
        MachBinds.discardWheel(MachBinds.THROTTLE_NEG);
    }

    
    public static boolean throttleUp() {
        return MachBinds.held(MachBinds.THROTTLE_POS);
    }

    
    public static boolean throttleDown() {
        return MachBinds.held(MachBinds.THROTTLE_NEG);
    }

    
    public static void resetMouse() {
        for (int axis = 0; axis < AXIS_COUNT; axis++) {
            mouseAccum[axis] = 0.0D;
        }
    }

    
    public static void reset() {
        resetMouse();
        MachBinds.clearAxisWheel();
    }

    private static float digital(int axis) {
        int pos;
        int neg;
        switch (axis) {
            case PITCH -> {
                pos = MachBinds.PITCH_POS;
                neg = MachBinds.PITCH_NEG;
            }
            case ROLL -> {
                pos = MachBinds.ROLL_POS;
                neg = MachBinds.ROLL_NEG;
            }
            case YAW -> {
                pos = MachBinds.YAW_POS;
                neg = MachBinds.YAW_NEG;
            }
            default -> {
                pos = MachBinds.THROTTLE_POS;
                neg = MachBinds.THROTTLE_NEG;
            }
        }
        return (MachBinds.held(pos) ? 1.0F : 0.0F) - (MachBinds.held(neg) ? 1.0F : 0.0F);
    }

    private static String mouseSpec(int axis) {
        if (!FxConfig.SPEC.isLoaded()) {
            return axis == PITCH ? "Y" : axis == ROLL ? "X" : "";
        }
        return switch (axis) {
            case PITCH -> FxConfig.BIND_PITCH_MOUSE.get();
            case ROLL -> FxConfig.BIND_ROLL_MOUSE.get();
            case YAW -> FxConfig.BIND_YAW_MOUSE.get();
            default -> FxConfig.BIND_THROTTLE_MOUSE.get();
        };
    }
}
