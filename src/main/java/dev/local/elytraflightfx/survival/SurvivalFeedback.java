package dev.local.elytraflightfx.survival;








public record SurvivalFeedback(int code, double a, double b, int index, String itemId, boolean success) {

    public static final int RULES_DISABLED = 0;
    public static final int LAND_FIRST = 1;
    public static final int NEED_CORE = 2;
    
    public static final int MK_CAP = 3;
    
    public static final int NEED_XP = 4;
    
    public static final int NEED_MILEAGE = 5;
    
    public static final int NEED_BRANCH = 6;
    
    public static final int NEED_MATERIALS = 7;
    
    public static final int MK_UPGRADED = 8;
    
    public static final int TRACK_MAXED = 9;
    
    public static final int TRACK_UPGRADED = 10;
    
    public static final int CHARGE_OK = 11;
    public static final int CHARGE_FULL = 12;
    public static final int CHARGE_NO_FUEL = 13;
    public static final int UNKNOWN_ACTION = 14;
    public static final int NEED_DRAGON_EGG = 15;
    
    public static final int NEED_ELYTRA = 16;

    public static SurvivalFeedback success(int code, double a, double b, int index) {
        return new SurvivalFeedback(code, a, b, index, "", true);
    }

    public static SurvivalFeedback fail(int code) {
        return new SurvivalFeedback(code, 0.0D, 0.0D, -1, "", false);
    }

    public static SurvivalFeedback fail(int code, double a, double b) {
        return new SurvivalFeedback(code, a, b, -1, "", false);
    }

    public static SurvivalFeedback branch(int track, double required, double have) {
        return new SurvivalFeedback(NEED_BRANCH, required, have, track, "", false);
    }

    public static SurvivalFeedback materials(String itemId, double required, double have) {
        return new SurvivalFeedback(NEED_MATERIALS, required, have, -1, itemId == null ? "" : itemId, false);
    }

    public static String trackName(int track) {
        return switch (track) {
            case SurvivalRules.TRACK_HEAT -> "heat cap";
            case SurvivalRules.TRACK_COOL -> "cooling";
            case SurvivalRules.TRACK_FUEL -> "fuel tank";
            default -> "unknown";
        };
    }

    
    public String english() {
        return switch (code) {
            case RULES_DISABLED -> "Survival rules are disabled";
            case LAND_FIRST -> "Land first";
            case NEED_CORE -> "Wear a Mach core first";
            case MK_CAP -> "MK-" + Math.round(b) + " is the cap on this server";
            case NEED_XP -> "Need " + Math.round(a) + " XP levels, have " + Math.round(b);
            case NEED_MILEAGE -> String.format("Need %.0f km flown, have %.1f km", a, b);
            case NEED_BRANCH -> "Requires " + trackName(index) + " level " + Math.round(a)
                    + ", have " + Math.round(b);
            case NEED_MATERIALS -> "Missing " + itemId + " x" + Math.round(a) + " (have " + Math.round(b) + ")";
            case MK_UPGRADED -> "Upgraded to MK-" + Math.round(b);
            case TRACK_MAXED -> trackName(index) + " is already maxed";
            case TRACK_UPGRADED -> trackName(index) + " reached level " + Math.round(a);
            case CHARGE_OK -> String.format("Charged +%.1f endurance from the inventory", a);
            case CHARGE_FULL -> "Tank already full";
            case CHARGE_NO_FUEL -> "No usable fuel in the inventory";
            case NEED_DRAGON_EGG -> "Carry a dragon egg (it is not consumed)";
            case NEED_ELYTRA -> "Carry an elytra for the cruise upgrade (it is not consumed)";
            default -> "Unknown action";
        };
    }
}
