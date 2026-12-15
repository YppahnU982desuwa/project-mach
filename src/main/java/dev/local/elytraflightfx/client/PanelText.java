package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalFeedback;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;





final class PanelText {

    static boolean chinese = true;

    static final String[] STAGE_ZH = {"悬浮", "巡航", "推进", "超音速", "超限推进", "边界跃迁"};
    static final String[] STAGE_EN = {"HOVER", "CRUISE", "PUSH", "SUPERSONIC", "OVERDRIVE", "BORDER JUMP"};
    static final String[] SPEED_ZH = {"75 km/h", "420 km/h", "约 1 340 km/h", "6 174 km/h", "37 044 km/h", "30M 格"};
    static final String[] SPEED_EN = {"75 KM/H", "420 KM/H", "~1,340 KM/H", "6,174 KM/H", "37,044 KM/H", "30M BLOCKS"};

    private PanelText() {
    }

    static String t(String zh, String en) {
        return chinese ? zh : en;
    }

    static String stage(int index) {
        if (index < 0 || index >= 6) {
            return "";
        }
        return chinese ? STAGE_ZH[index] : STAGE_EN[index];
    }

    static String speed(int index) {
        if (index < 0 || index >= 6) {
            return "";
        }
        return chinese ? SPEED_ZH[index] : SPEED_EN[index];
    }

    
    static String num(double value) {
        double rounded = Math.round(value * 10.0D) / 10.0D;
        String text = Math.abs(rounded - Math.rint(rounded)) < 0.05D
                ? String.valueOf((long) Math.rint(rounded))
                : String.format("%.1f", rounded);
        int dot = text.indexOf('.');
        String head = dot < 0 ? text : text.substring(0, dot);
        String tail = dot < 0 ? "" : text.substring(dot);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < head.length(); i++) {
            if (i > 0 && (head.length() - i) % 3 == 0) {
                out.append(' ');
            }
            out.append(head.charAt(i));
        }
        return out + tail;
    }

    static String roman(int level) {
        String[] romans = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return level >= 1 && level <= romans.length ? romans[level - 1] : String.valueOf(level);
    }

    static String mk(int level) {
        return "MK-" + roman(level);
    }

    static String percent(double value) {
        return String.format("%.0f%%", Math.max(0.0D, Math.min(100.0D, value)));
    }

    
    static String trackName(int track) {
        return switch (track) {
            case SurvivalRules.TRACK_HEAT -> t("热上限", "heat cap");
            case SurvivalRules.TRACK_COOL -> t("散热", "cooling");
            case SurvivalRules.TRACK_FUEL -> t("油箱", "fuel tank");
            default -> "?";
        };
    }

    private static String itemName(String id) {
        try {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item != null) {
                return new ItemStack(item).getHoverName().getString();
            }
        } catch (RuntimeException ignored) {
        }
        return id;
    }

    
    static String feedback(SurvivalFeedback result) {
        if (result == null) {
            return "";
        }
        return switch (result.code()) {
            case SurvivalFeedback.RULES_DISABLED -> t("生存规则未启用", "Survival rules are disabled");
            case SurvivalFeedback.LAND_FIRST -> t("需要先落地", "Land before upgrading");
            case SurvivalFeedback.NEED_CORE -> t("需要先穿马赫核心", "Wear a Mach core first");
            case SurvivalFeedback.MK_CAP -> t("本服 MK 上限 " + num(result.b()),
                    "MK-" + num(result.b()) + " is the cap on this server");
            case SurvivalFeedback.NEED_XP -> t("需要 " + num(result.a()) + " 级经验，当前 " + num(result.b()) + " 级",
                    "Need " + num(result.a()) + " XP levels, have " + num(result.b()));
            case SurvivalFeedback.NEED_MILEAGE -> t("需要飞行 " + num(result.a()) + " km，当前 " + num(result.b()) + " km",
                    "Need " + num(result.a()) + " km flown, have " + num(result.b()) + " km");
            case SurvivalFeedback.NEED_BRANCH -> t("需要" + trackName(result.index()) + " " + num(result.a())
                            + " 级，当前 " + num(result.b()) + " 级",
                    "Requires " + trackName(result.index()) + " level " + num(result.a())
                            + ", have " + num(result.b()));
            case SurvivalFeedback.NEED_MATERIALS -> t("缺少 " + itemName(result.itemId()) + " ×" + num(result.a())
                            + "（背包 " + num(result.b()) + "）",
                    "Missing " + itemName(result.itemId()) + " ×" + num(result.a())
                            + " (have " + num(result.b()) + ")");
            case SurvivalFeedback.MK_UPGRADED -> t("已升级到 MK-" + roman((int) Math.round(result.b())),
                    "Upgraded to MK-" + roman((int) Math.round(result.b())));
            case SurvivalFeedback.TRACK_MAXED -> t(trackName(result.index()) + "已满级",
                    trackName(result.index()) + " is already maxed");
            case SurvivalFeedback.TRACK_UPGRADED -> t(trackName(result.index()) + "升到 " + num(result.a()) + " 级",
                    trackName(result.index()) + " reached level " + num(result.a()));
            case SurvivalFeedback.CHARGE_OK -> t("充能 +" + num(result.a()) + " 续航分",
                    "Charged +" + num(result.a()) + " endurance");
            case SurvivalFeedback.CHARGE_FULL -> t("油箱已满", "Tank already full");
            case SurvivalFeedback.CHARGE_NO_FUEL -> t("背包里没有可用燃料", "No usable fuel in the inventory");
            case SurvivalFeedback.NEED_DRAGON_EGG -> t("需要带着龙蛋（不消耗）", "Carry a dragon egg (not consumed)");
            case SurvivalFeedback.NEED_ELYTRA -> t("巡航升级需要携带鞘翅（不消耗）",
                    "Carry an elytra for the cruise upgrade (not consumed)");
            default -> t("未知操作", "Unknown action");
        };
    }
}
