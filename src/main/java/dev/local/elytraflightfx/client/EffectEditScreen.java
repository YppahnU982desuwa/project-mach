package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;











public final class EffectEditScreen extends Screen {

    private record Btn(float x, float y, float w, float h, String label, Runnable action) {
    }

    private record Slider(float x, float y, float w, float h, int component, double min, double span,
                          float trackLeft, float trackW) {
    }

    private record EffectBtn(String id, String label, float x, float y, float w, float h) {
    }

    
    private record SliderReset(float x, float y, float w, float h, int component) {
    }

    private static String pendingId = "afterburner";

    private final List<Btn> buttons = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private final List<EffectBtn> effectButtons = new ArrayList<>();
    private final List<SliderReset> sliderResets = new ArrayList<>();

    private String current = "afterburner";
    private int draggingComponent = -1;
    
    private boolean orbiting;
    private double orbitLastX;
    private double orbitLastY;
    
    private double dragLastX;

    public EffectEditScreen() {
        super(Component.literal("Edit Effect"));
    }

    
    public static void open(String effectId) {
        if (!CoreGate.allowPanel()) {
            return;
        }
        pendingId = effectId;
        Minecraft.getInstance().setScreen(new EffectEditScreen());
    }

    @Override
    public boolean isPauseScreen() {
        
        return false;
    }

    @Override
    protected void init() {
        super.init();
        current = pendingId;
        if (locked(current)) {
            for (EffectOffsets.Entry entry : EffectOffsets.EFFECTS) {
                if (!locked(entry.id())) {
                    current = entry.id();
                    break;
                }
            }
        }
        if (!EffectEditMode.isActive() || !current.equals(EffectEditMode.effectId())) {
            EffectEditMode.enter(current);
        }
    }

    private EffectOffsets.Entry entry(String id) {
        for (EffectOffsets.Entry entry : EffectOffsets.EFFECTS) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return EffectOffsets.EFFECTS.isEmpty() ? null : EffectOffsets.EFFECTS.get(0);
    }

    
    private static boolean locked(String id) {
        if (!"afterburner".equals(id) && !"thruster".equals(id)) {
            return false;
        }
        return FxConfig.SPEC.isLoaded() && !FxConfig.JETPACK_ENABLED.get();
    }

    private String name(String id) {
        EffectOffsets.Entry entry = entry(id);
        return entry == null ? id : PanelText.t(entry.zh(), entry.en());
    }

    
    private List<Integer> components(String id) {
        List<Integer> components = new ArrayList<>(6);
        components.add(0);
        components.add(1);
        components.add(2);
        if (EffectOffsets.scalable(id)) {
            components.add(3);
        }
        if (EffectOffsets.lengthAdjustable(id)) {
            components.add(4);
        }
        if (EffectOffsets.spacingAdjustable(id)) {
            components.add(5);
        }
        return components;
    }

    private static String componentLabel(int component) {
        return switch (component) {
            case 0 -> PanelText.t("左右", "LEFT / RIGHT");
            case 1 -> PanelText.t("前后", "FRONT / BACK");
            case 2 -> PanelText.t("上下", "UP / DOWN");
            case 3 -> PanelText.t("大小", "SIZE");
            case 4 -> PanelText.t("长度", "LENGTH");
            default -> PanelText.t("间距", "SPACING");
        };
    }

    private static boolean vanilla() {
        return UiSkin.vanilla();
    }

    private void layout() {
        buttons.clear();
        sliders.clear();
        effectButtons.clear();
        sliderResets.clear();
        float cardW = 306.0F;
        float cardX = width - cardW - 8.0F;
        float cardY = 10.0F;

        float bw = (cardW - 22.0F) * 0.5F;
        for (int i = 0; i < EffectOffsets.EFFECTS.size(); i++) {
            EffectOffsets.Entry entry = EffectOffsets.EFFECTS.get(i);
            float x = cardX + 8.0F + (i % 2) * (bw + 6.0F);
            float y = cardY + 54.0F + (i / 2) * 21.0F;
            effectButtons.add(new EffectBtn(entry.id(), name(entry.id()), x, y, bw, 18.0F));
        }

        List<Integer> components = components(current);
        float rowY = cardY + 54.0F + ((EffectOffsets.EFFECTS.size() + 1) / 2) * 21.0F + 8.0F;
        for (int component : components) {
            float min = (float) EffectOffsets.componentMin(current, component);
            float max = (float) EffectOffsets.componentMax(current, component);
            float trackLeft = cardX + 96.0F;
            float trackW = cardW - 96.0F - 54.0F;
            sliders.add(new Slider(trackLeft - 4.0F, rowY - 2.0F, trackW + 8.0F, 16.0F, component,
                    min, Math.max(0.0001F, max - min), trackLeft, trackW));
            sliderResets.add(new SliderReset(cardX + 8.0F, rowY, 24.0F, 13.0F, component));
            rowY += 19.0F;
        }
        if ("odmeteor".equals(current)) {
            
            rowY += 24.0F;
        }
        
        buttons.add(new Btn(cardX + 8.0F, rowY + 6.0F, 100.0F, 18.0F,
                PanelText.t("退出编辑", "EXIT EDIT"), this::exitEditing));
    }

    private void select(String id) {
        current = id;
        EffectEditMode.setEffect(id);
        layout();
        PanelSounds.click();
    }

    private void exitEditing() {
        EffectEditMode.exit();
        Minecraft.getInstance().setScreen(null);
    }

    

    private float textWidth(String text, float size) {
        
        
        if (vanilla() || !MsdfFont.supports(text, size)) {
            return this.font.width(text) * size / 8.0F;
        }
        return MsdfFont.width(text, size);
    }

    private void drawText(GuiGraphics graphics, String text, float x, float baseline, float size, int color) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (vanilla() || !MsdfFont.supports(text, size)) {
            
            
            float glyphScale = size / 8.0F;
            graphics.pose().pushPose();
            graphics.pose().translate(x, baseline - size * 0.82F, 0.0F);
            graphics.pose().scale(glyphScale, glyphScale, 1.0F);
            graphics.drawString(this.font, text, 0, 0, color, true);
            graphics.pose().popPose();
            return;
        }
        MsdfFont.draw(graphics, text, x, baseline, size, color);
    }

    
    private static void outline(GuiGraphics graphics, float x, float y, float w, float h, int color) {
        graphics.fill((int) x, (int) y, (int) (x + w), (int) y + 1, color);
        graphics.fill((int) x, (int) (y + h) - 1, (int) (x + w), (int) (y + h), color);
        graphics.fill((int) x, (int) y, (int) x + 1, (int) (y + h), color);
        graphics.fill((int) (x + w) - 1, (int) y, (int) (x + w), (int) (y + h), color);
    }

    private int titleColor() {
        return vanilla() ? 0xFFE8E8E8 : 0xFFEAF4FF;
    }

    private int subColor() {
        return vanilla() ? 0xFFB0B0B0 : 0xFF8FB6D0;
    }

    private int accentColor() {
        return vanilla() ? (0xFF000000 | (UiSkin.mainRgb() & 0xFFFFFF)) : 0xFF38BDF8;
    }

    private int buttonTextColor() {
        return vanilla() ? 0xFFFFFFFF : 0xFF7DD3FC;
    }

    
    private static void vanillaButton(GuiGraphics graphics, float x, float y, float w, float h, boolean hover,
                                      boolean active) {
        int fill = active ? 0xFF8B8B8B : (hover ? 0xFFA0A0A0 : 0xFF6E6E6E);
        graphics.fill((int) x, (int) y, (int) (x + w), (int) (y + h), fill);
        int light = hover || active ? 0xFFFFFFFF : 0xFFC0C0C0;
        graphics.fill((int) x, (int) y, (int) (x + w), (int) y + 1, light);
        graphics.fill((int) x, (int) y, (int) x + 1, (int) (y + h), light);
        graphics.fill((int) x, (int) (y + h) - 1, (int) (x + w), (int) (y + h), 0xFF4A4A4A);
        graphics.fill((int) (x + w) - 1, (int) y, (int) (x + w), (int) (y + h), 0xFF4A4A4A);
        outline(graphics, x, y, w, h, 0xFF000000);
        if (active) {
            outline(graphics, x, y, w, h, 0xFFFFFFFF);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        layout();
        boolean vanilla = vanilla();
        float cardW = 306.0F;
        float cardX = width - cardW - 8.0F;
        float cardY = 10.0F;
        float cardH = height - 20.0F;
        if (vanilla) {
            graphics.fill((int) cardX, (int) cardY, (int) (cardX + cardW), (int) (cardY + cardH), 0xE0101010);
            outline(graphics, cardX, cardY, cardW, cardH, 0xFF000000);
        } else {
            graphics.fill((int) cardX, (int) cardY, (int) (cardX + cardW), (int) (cardY + cardH), 0xE60B1622);
            graphics.fill((int) cardX, (int) cardY, (int) cardX + 1, (int) (cardY + cardH), 0x7738BDF8);
        }

        drawText(graphics, PanelText.t("编辑特效", "EDIT EFFECT"), cardX + 10.0F, cardY + 26.0F, 10.0F,
                titleColor());
        if ("odmeteor".equals(current)) {
            
            
            float noteX = cardX + 10.0F;
            float noteY = sliders.isEmpty()
                    ? (buttons.isEmpty() ? cardY + 240.0F : buttons.get(0).y() - 20.0F)
                    : sliders.get(sliders.size() - 1).y() + 24.0F;
            drawText(graphics, PanelText.t("为演出考虑，OD 状态将隐藏玩家模型，", "FOR PRESENTATION, OD HIDES THE PLAYER MODEL,"),
                    noteX, noteY, 6.0F, subColor());
            drawText(graphics, PanelText.t("遂不予特效显示，仅保存锚点用以对准模型。", "SO NO EFFECT IS SHOWN; ONLY THE ANCHOR IS SAVED."),
                    noteX, noteY + 13.0F, 6.0F, subColor());
        }

        for (EffectBtn btn : effectButtons) {
            boolean locked = locked(btn.id());
            boolean hot = !locked && btn.id().equals(current);
            boolean hover = !locked && inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h());
            
            
            boolean hidden = !EffectOffsets.visible(btn.id());
            if (vanilla) {
                vanillaButton(graphics, btn.x(), btn.y(), btn.w(), btn.h(), hover, hot);
                drawText(graphics, btn.label(), btn.x() + 7.0F, btn.y() + 12.5F, 5.6F,
                        locked ? 0xFF5A5A5A : (hidden ? 0xFF8A8A8A : 0xFFFFFFFF));
            } else {
                graphics.fill((int) btn.x(), (int) btn.y(), (int) (btn.x() + btn.w()), (int) (btn.y() + btn.h()),
                        locked ? 0xFF10161C : (hot ? 0xFF1D3B57 : (hover ? 0xFF18303F : 0xFF12232F)));
                if (hot) {
                    graphics.fill((int) btn.x(), (int) btn.y(), (int) btn.x() + 2, (int) (btn.y() + btn.h()),
                            0xFF38BDF8);
                }
                MsdfFont.draw(graphics, btn.label(), btn.x() + 7.0F, btn.y() + 12.5F, 5.6F,
                        locked ? 0xFF44505C : (hidden ? 0xFF5A6B78 : (hot ? 0xFF7DD3FC : 0xFFB9D2E4)));
            }
            if (locked) {
                float lockX = btn.x() + btn.w() - 6.0F;
                float lockY = btn.y() + btn.h() * 0.5F;
                graphics.fill((int) lockX, (int) lockY - 1, (int) lockX + 3, (int) lockY + 2, 0xFF808080);
            } else if (hidden) {
                float dotX = btn.x() + btn.w() - 6.0F;
                float dotY = btn.y() + btn.h() * 0.5F;
                graphics.fill((int) dotX, (int) dotY - 1, (int) dotX + 3, (int) dotY + 2, 0xFFFF5A4A);
            }
        }

        for (SliderReset reset : sliderResets) {
            boolean resetHover = inside(mouseX, mouseY, reset.x(), reset.y(), reset.w(), reset.h());
            int chipBg = resetHover ? (vanilla ? 0xFF4A4A4A : 0xFF1D3B57) : (vanilla ? 0xFF2A2A2A : 0xFF12232F);
            graphics.fill((int) reset.x(), (int) reset.y(), (int) (reset.x() + reset.w()),
                    (int) (reset.y() + reset.h()), chipBg);
            if (vanilla) {
                drawText(graphics, PanelText.t("默认", "DEF"), reset.x() + 4.0F, reset.y() + 9.5F, 4.4F,
                        0xFFC4C4C4);
            } else {
                MsdfFont.draw(graphics, PanelText.t("默认", "DEF"), reset.x() + 4.0F, reset.y() + 9.5F, 4.4F,
                        0xFF7DD3FC);
            }
        }
        for (Slider slider : sliders) {
            double value = EffectOffsets.component(current, slider.component());
            double ratio = Math.max(0.0D, Math.min(1.0D, (value - slider.min()) / slider.span()));
            float trackY = slider.y() + 7.0F;
            float knobX = slider.trackLeft() + slider.trackW() * (float) ratio;
            if (vanilla) {
                drawText(graphics, componentLabel(slider.component()), cardX + 36.0F, slider.y() + 12.0F, 5.6F,
                        0xFFC4C4C4);
                graphics.fill((int) slider.trackLeft() - 1, (int) trackY - 1,
                        (int) (slider.trackLeft() + slider.trackW()) + 1, (int) trackY + 3, 0xFF000000);
                graphics.fill((int) slider.trackLeft(), (int) trackY,
                        (int) (slider.trackLeft() + slider.trackW()), (int) trackY + 2, 0xFF3A3A3A);
                int fillColor = accentColor();
                graphics.fill((int) slider.trackLeft(), (int) trackY, (int) knobX, (int) trackY + 2, fillColor);
                graphics.fill((int) slider.trackLeft(), (int) trackY, (int) knobX, (int) trackY + 1,
                        0x55FFFFFF);
                graphics.fill((int) knobX - 4, (int) trackY - 3, (int) knobX + 4, (int) trackY + 5, 0xFFC6C6C6);
                graphics.fill((int) knobX - 4, (int) trackY - 3, (int) knobX + 4, (int) trackY - 2, 0xFFFFFFFF);
                graphics.fill((int) knobX - 4, (int) trackY + 4, (int) knobX + 4, (int) trackY + 5, 0xFF4A4A4A);
                outline(graphics, knobX - 4, trackY - 3, 8, 8, 0xFF000000);
            } else {
                MsdfFont.draw(graphics, componentLabel(slider.component()), cardX + 36.0F, slider.y() + 12.0F, 5.6F,
                        0xFFC4D8E8);
                graphics.fill((int) slider.trackLeft(), (int) trackY, (int) (slider.trackLeft() + slider.trackW()),
                        (int) trackY + 2, 0xFF284357);
                graphics.fill((int) slider.trackLeft(), (int) trackY, (int) knobX, (int) trackY + 2, 0xFF38BDF8);
                graphics.fill((int) knobX - 4, (int) trackY - 3, (int) knobX + 4, (int) trackY + 5, 0xFFFFFFFF);
            }
            String text = slider.component() <= 2
                    ? String.format("%+.2f", value) : String.format("%.2f", value);
            drawText(graphics, text, cardX + cardW - 8.0F - textWidth(text, 5.6F),
                    slider.y() + 12.0F, 5.6F, titleColor());
        }

        for (Btn btn : buttons) {
            boolean hover = inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h());
            if (vanilla) {
                vanillaButton(graphics, btn.x(), btn.y(), btn.w(), btn.h(), hover, false);
                float labelWidth = textWidth(btn.label(), 6.0F);
                drawText(graphics, btn.label(), btn.x() + btn.w() / 2.0F - labelWidth / 2.0F,
                        btn.y() + btn.h() / 2.0F + 5.0F, 6.0F, 0xFFFFFFFF);
            } else {
                graphics.fill((int) btn.x(), (int) btn.y(), (int) (btn.x() + btn.w()), (int) (btn.y() + btn.h()),
                        hover ? 0xFF1D3B57 : 0xFF12232F);
                graphics.fill((int) btn.x(), (int) btn.y(), (int) (btn.x() + btn.w()), (int) btn.y() + 1, 0xFF3F6C8C);
                MsdfFont.draw(graphics, btn.label(), btn.x() + 7.0F, btn.y() + 12.5F, 5.4F, buttonTextColor());
            }
        }
        drawText(graphics, PanelText.t("ESC 退出 · 拖动滑杆实时生效", "ESC EXIT · DRAG TO TUNE"),
                cardX + 10.0F, cardY + cardH - 10.0F, 4.6F, subColor());
    }

    private static boolean inside(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    private boolean buttonClicked(double mouseX, double mouseY) {
        for (Btn btn : buttons) {
            if (inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h())) {
                btn.action().run();
                return true;
            }
        }
        for (EffectBtn btn : effectButtons) {
            if (inside(mouseX, mouseY, btn.x(), btn.y(), btn.w(), btn.h())) {
                if (locked(btn.id())) {
                    PanelSounds.deny();
                    return true;
                }
                select(btn.id());
                return true;
            }
        }
        for (SliderReset reset : sliderResets) {
            if (inside(mouseX, mouseY, reset.x(), reset.y(), reset.w(), reset.h())) {
                EffectOffsets.setComponent(current, reset.component(),
                        EffectOffsets.componentDefault(current, reset.component()));
                EffectOffsets.flush();
                PanelSounds.ok();
                return true;
            }
        }
        for (int i = 0; i < sliders.size(); i++) {
            Slider slider = sliders.get(i);
            if (inside(mouseX, mouseY, slider.x(), slider.y(), slider.w(), slider.h())) {
                draggingComponent = i;
                dragLastX = mouseX;
                return true;
            }
        }
        return false;
    }

    private void dragTo(double mouseX) {
        if (draggingComponent < 0 || draggingComponent >= sliders.size()) {
            return;
        }
        Slider slider = sliders.get(draggingComponent);
        
        
        double delta = (mouseX - dragLastX) / Math.max(1.0F, slider.trackW()) * slider.span() * 0.25D;
        dragLastX = mouseX;
        if (delta == 0.0D) {
            return;
        }
        EffectOffsets.setComponent(current, slider.component(),
                EffectOffsets.component(current, slider.component()) + delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && buttonClicked(mouseX, mouseY)) {
            return true;
        }
        if (button == 0) {
            orbiting = true;
            orbitLastX = mouseX;
            orbitLastY = mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingComponent >= 0) {
            dragTo(mouseX);
            return true;
        }
        if (orbiting) {
            CameraController.nudgeEditOrbit((float) (mouseX - orbitLastX) * 0.45F,
                    (float) (mouseY - orbitLastY) * 0.45F);
            orbitLastX = mouseX;
            orbitLastY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingComponent >= 0) {
            draggingComponent = -1;
            EffectOffsets.flush();
            return true;
        }
        if (orbiting) {
            orbiting = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            exitEditing();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        exitEditing();
    }
}
