package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;














public final class UiSkin {

    
    public static final int DEFAULT_VANILLA_ACCENT = 0x7CFC7C;
    
    public static final int DEFAULT_VANILLA_TEXT = 0xFFFFFF;

    private UiSkin() {
    }

    
    public static boolean vanilla() {
        return FxConfig.vanillaUi();
    }

    
    public static String label() {
        return vanilla() ? PanelText.t("原版", "VANILLA") : PanelText.t("现代", "MACH");
    }

    
    public static void toggle() {
        FxConfig.setUiStyle(vanilla() ? FxConfig.UiStyle.MACH : FxConfig.UiStyle.VANILLA);
    }

    
    public static void set(boolean vanilla) {
        FxConfig.setUiStyle(vanilla ? FxConfig.UiStyle.VANILLA : FxConfig.UiStyle.MACH);
    }

    

    
    public static int mainRgb() {
        if (vanilla()) {
            return FxConfig.SPEC.isLoaded() && FxConfig.VANILLA_ACCENT_COLOR.get() != 0
                    ? FxConfig.VANILLA_ACCENT_COLOR.get() : DEFAULT_VANILLA_ACCENT;
        }
        return FxTheme.rgb();
    }

    
    public static int textRgb() {
        if (vanilla()) {
            return FxConfig.SPEC.isLoaded() ? FxConfig.VANILLA_TEXT_COLOR.get() : DEFAULT_VANILLA_TEXT;
        }
        return FxTheme.textRgb();
    }

    
    public static void setHsv(boolean textTarget, float hueDegrees, float saturation, float value) {
        if (!FxConfig.SPEC.isLoaded()) {
            return;
        }
        int rgb = FxTheme.hsvRgb(hueDegrees, saturation, value);
        if (vanilla()) {
            FxConfig.setValue(textTarget ? FxConfig.VANILLA_TEXT_COLOR : FxConfig.VANILLA_ACCENT_COLOR, rgb);
        } else {
            FxTheme.setHsv(textTarget, hueDegrees, saturation, value);
        }
    }

    
    public static void resetColors() {
        if (!FxConfig.SPEC.isLoaded()) {
            return;
        }
        if (vanilla()) {
            FxConfig.setValue(FxConfig.VANILLA_ACCENT_COLOR, DEFAULT_VANILLA_ACCENT);
            FxConfig.setValue(FxConfig.VANILLA_TEXT_COLOR, DEFAULT_VANILLA_TEXT);
        } else {
            FxConfig.setValue(FxConfig.THEME_COLOR, FxTheme.DEFAULT);
            FxConfig.setValue(FxConfig.THEME_TEXT_COLOR, FxTheme.DEFAULT_TEXT);
        }
        save();
    }

    
    public static void save() {
        FxConfig.saveClient();
    }
}
