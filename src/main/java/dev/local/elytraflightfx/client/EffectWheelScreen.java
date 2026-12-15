package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;









public final class EffectWheelScreen extends Screen {

    private static final float RADIUS = 112.0F;
    private static final float DISC = RADIUS + 40.0F;
    private static final float LABEL_HIT = 34.0F;
    private final long openedAt = System.currentTimeMillis();

    public EffectWheelScreen() {
        super(Component.literal("Effect offsets"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        syncLanguage();
        PanelSounds.open();
    }

    @Override
    public void onClose() {
        PanelSounds.close();
        Minecraft.getInstance().setScreen(null);
    }

    
    private static void syncLanguage() {
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()) {
            PanelText.chinese = !dev.local.elytraflightfx.FxConfig.HUD_ENGLISH.get();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        syncLanguage();
        PanelDraw.begin(graphics, width, height, mouseX, mouseY, openedAt);
        try {
            float time = PanelDraw.animSeconds();
            float fade = Math.min(1.0F, time / 0.10F);
            
            graphics.fill(0, 0, width, height, PanelDraw.withAlpha(0x6602060B, fade));

            float cx = PanelDraw.PANEL_W * 0.5F;
            float cy = PanelDraw.PANEL_H * 0.5F;

            PanelRing.disc(graphics, PanelDraw.sx(cx), PanelDraw.sy(cy), PanelDraw.sl(DISC),
                    PanelDraw.tint(0x99101E2C), PanelDraw.tint(0x99142231),
                    PanelDraw.tint(0xCC4E9BD8), PanelDraw.sl(1.2F));
            PanelRing.ticks(graphics, PanelDraw.sx(cx), PanelDraw.sy(cy), PanelDraw.sl(RADIUS + 20.0F),
                    PanelDraw.sl(2.0F), 72, 0.6F, PanelDraw.tint(0xAA7FC8FF));

            List<EffectOffsets.Entry> effects = EffectOffsets.EFFECTS;
            int count = effects.size();
            float mx = PanelDraw.mouseX();
            float my = PanelDraw.mouseY();
            int hovered = -1;
            for (int i = 0; i < count; i++) {
                double angle = -Math.PI / 2.0D + Math.PI * 2.0D * i / count;
                float x = cx + (float) Math.cos(angle) * RADIUS;
                float y = cy + (float) Math.sin(angle) * RADIUS;
                double dx = mx - x;
                double dy = my - y;
                boolean hover = dx * dx + dy * dy <= LABEL_HIT * LABEL_HIT;
                if (hover) {
                    hovered = i;
                }
                EffectOffsets.Entry effect = effects.get(i);
                int colour = 0xFFEAF4FF;
                if (hover) {
                    colour = 0xFF8FE3FF;
                    PanelDraw.box(x - 47.0F, y - 13.0F, 94.0F, 20.0F, 4.0F,
                            PanelDraw.tint(0x553B7DB0), PanelDraw.tint(0xCC8FE3FF), 1.0F);
                }
                if (effect.id().equals(EffectOffsets.currentId())) {
                    colour = 0xFFFFD479;
                }
                PanelDraw.textCenter(name(effect), x, y + 4.0F, 9.5F, colour, 0.02F);
            }

            String current = EffectOffsets.currentId();
            PanelDraw.textCenter(name(entries().get(indexOf(current))), cx, cy - 8.0F, 12.0F,
                    0xFF8FE3FF, 0.02F);
            PanelDraw.textCenter(EffectOffsets.lines(current).get(0), cx, cy + 10.0F, 8.5F,
                    0xFFBFD8E8, 0.02F);

            PanelDraw.textCenter(PanelText.chinese ? "\u7279\u6548\u4f4d\u7f6e" : "Effect placement",
                    cx, cy - DISC - 18.0F, 12.0F, 0xFFEAF4FF, 0.02F);
            String hint = hovered >= 0
                    ? (PanelText.chinese ? "\u70b9\u51fb\u9009\u62e9" : "Click to select")
                    : (PanelText.chinese ? "\u9009\u62e9\u8981\u8c03\u6574\u7684\u7279\u6548"
                    : "Pick the effect to adjust");
            PanelDraw.textCenter(hint, cx, cy + DISC + 22.0F, 8.0F, 0xFFBFD8E8, 0.02F);
            PanelDraw.textCenter(PanelText.chinese
                            ? "Y / Esc \u5173\u95ed \u00b7 \u65b9\u5411\u952e X/Z \u00b7 PgUp/PgDn Y \u00b7 , / . \u5927\u5c0f \u00b7 [ / ] \u957f\u5ea6 \u00b7 Delete \u5f52\u96f6 \u00b7 Enter \u4fdd\u5b58"
                            : "Y / Esc close \u00b7 Arrows X/Z \u00b7 PgUp/PgDn Y \u00b7 , / . size \u00b7 [ / ] length \u00b7 Delete reset \u00b7 Enter save",
                    cx, cy + DISC + 38.0F, 7.5F, 0xFF8FA6B8, 0.02F);
        } finally {
            PanelDraw.end();
        }
    }

    private static List<EffectOffsets.Entry> entries() {
        return EffectOffsets.EFFECTS;
    }

    private static int indexOf(String id) {
        List<EffectOffsets.Entry> effects = entries();
        for (int i = 0; i < effects.size(); i++) {
            if (effects.get(i).id().equals(id)) {
                return i;
            }
        }
        return 0;
    }

    private static String name(EffectOffsets.Entry effect) {
        return PanelText.chinese ? effect.zh() : effect.en();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float cx = PanelDraw.PANEL_W * 0.5F;
        float cy = PanelDraw.PANEL_H * 0.5F;
        float mx = PanelDraw.logicalX(mouseX);
        float my = PanelDraw.logicalY(mouseY);
        List<EffectOffsets.Entry> effects = entries();
        int count = effects.size();
        for (int i = 0; i < count; i++) {
            double angle = -Math.PI / 2.0D + Math.PI * 2.0D * i / count;
            double x = cx + Math.cos(angle) * RADIUS;
            double y = cy + Math.sin(angle) * RADIUS;
            double dx = mx - x;
            double dy = my - y;
            if (dx * dx + dy * dy <= LABEL_HIT * LABEL_HIT) {
                EffectOffsets.select(effects.get(i).id());
                PanelSounds.open();
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= 49 && keyCode < 49 + entries().size()) {
            EffectOffsets.select(entries().get(keyCode - 49).id());
            PanelSounds.open();
            onClose();
            return true;
        }
        if (keyCode == 268) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
