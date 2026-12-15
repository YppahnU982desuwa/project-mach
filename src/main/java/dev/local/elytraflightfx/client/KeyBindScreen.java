package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;












public final class KeyBindScreen extends Screen {

    private static final int[] PRESS_OPTIONS = {2, 3, 4, 5};
    private static final int[] INTERVAL_OPTIONS = {150, 250, 400, 600};

    private final int action;
    private final Screen parent;
    
    private final boolean axisOnly;

    
    private int step;
    private int pendingType = -1;

    private int presses = 3;
    private int interval = 250;

    
    private final Set<Integer> comboDown = new LinkedHashSet<>();
    private final List<Integer> comboOrder = new ArrayList<>();

    public KeyBindScreen(int action, Screen parent) {
        super(Component.literal("Key Binding"));
        this.action = action;
        this.parent = parent;
        MachBinds.ensureLoaded();
        this.axisOnly = MachBinds.isAxisAction(action);
        if (axisOnly) {
            this.step = 1;
            this.pendingType = MachBinds.TYPE_SINGLE;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    

    private float cardX() {
        return width / 2.0F - 190.0F;
    }

    private float cardY() {
        return height / 2.0F - 96.0F;
    }

    private boolean inside(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    




    private boolean vanilla() {
        return UiSkin.vanilla();
    }

    private float textWidth(String text, float size) {
        if (vanilla()) {
            return this.font.width(text) * size / 8.0F;
        }
        return MsdfFont.width(text, size);
    }

    private void drawText(GuiGraphics graphics, String text, float x, float baseline, float size, int color) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (vanilla()) {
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

    private void drawButton(GuiGraphics graphics, float x, float y, float w, float h, String label,
                            boolean primary, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        if (vanilla()) {
            int fill = primary ? (hover ? 0xFF5EA34A : 0xFF4E8A3C)
                    : (hover ? 0xFFA0A0A0 : 0xFF8B8B8B);
            graphics.fill((int) x, (int) y, (int) (x + w), (int) (y + h), fill);
            int light = primary || hover ? 0xFFFFFFFF : 0xFFC0C0C0;
            int dark = 0xFF4A4A4A;
            graphics.fill((int) x, (int) y, (int) (x + w), (int) y + 1, light);
            graphics.fill((int) x, (int) y, (int) x + 1, (int) (y + h), light);
            graphics.fill((int) x, (int) (y + h) - 1, (int) (x + w), (int) (y + h), dark);
            graphics.fill((int) (x + w) - 1, (int) y, (int) (x + w), (int) (y + h), dark);
            outline(graphics, x, y, w, h, 0xFF000000);
            if (hover && !primary) {
                outline(graphics, x, y, w, h, 0xFFFFFFFF);
            }
            float textWidth = textWidth(label, 6.0F);
            drawText(graphics, label, x + w / 2.0F - textWidth / 2.0F, y + h / 2.0F + 5.0F, 6.0F,
                    0xFFFFFFFF);
            return;
        }
        int fill = primary || hover ? 0xFFEAF3FF : 0xFFFFFFFF;
        graphics.fill((int) x, (int) y, (int) (x + w), (int) (y + h), fill);
        graphics.fill((int) x, (int) y, (int) (x + w), (int) y + 1, 0xFF9FC0E0);
        graphics.fill((int) x, (int) (y + h) - 1, (int) (x + w), (int) (y + h), 0xFF9FC0E0);
        graphics.fill((int) x, (int) y, (int) x + 1, (int) (y + h), 0xFF9FC0E0);
        graphics.fill((int) (x + w) - 1, (int) y, (int) (x + w), (int) (y + h), 0xFF9FC0E0);
        drawText(graphics, label, x + w / 2.0F - textWidth(label, 6.0F) / 2.0F, y + h / 2.0F + 5.0F,
                6.0F, hover || primary ? accentColor() : 0xFF1F3347);
    }

    
    private static void outline(GuiGraphics graphics, float x, float y, float w, float h, int color) {
        graphics.fill((int) x, (int) y, (int) (x + w), (int) y + 1, color);
        graphics.fill((int) x, (int) (y + h) - 1, (int) (x + w), (int) (y + h), color);
        graphics.fill((int) x, (int) y, (int) x + 1, (int) (y + h), color);
        graphics.fill((int) (x + w) - 1, (int) y, (int) (x + w), (int) (y + h), color);
    }

    

    private int cardBackground() {
        return vanilla() ? 0xE0101010 : 0xFFF7FBFE;
    }

    private int cardBorder() {
        return vanilla() ? 0xFF000000 : 0xFF7EA6C8;
    }

    private int titleColor() {
        return vanilla() ? 0xFFE8E8E8 : 0xFF16324A;
    }

    private int subColor() {
        return vanilla() ? 0xFFB0B0B0 : 0xFF5A7590;
    }

    private int accentColor() {
        return vanilla() ? (0xFF000000 | (UiSkin.mainRgb() & 0xFFFFFF)) : 0xFF2456B8;
    }

    private int hintColor() {
        return vanilla() ? 0xFF8E8E8E : 0xFF7A93AA;
    }

    private int scrimColor() {
        return vanilla() ? 0xB0101010 : 0x66000000;
    }

    

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean vanilla = vanilla();
        graphics.fill(0, 0, width, height, scrimColor());
        float cx = cardX();
        float cy = cardY();
        graphics.fill((int) cx, (int) cy, (int) cx + 380, (int) cy + 192, cardBackground());
        if (vanilla) {
            graphics.fill((int) cx, (int) cy, (int) cx + 380, (int) cy + 1, 0xFF9A9A9A);
            graphics.fill((int) cx, (int) cy, (int) cx + 1, (int) cy + 192, 0xFF9A9A9A);
            graphics.fill((int) cx, (int) cy + 191, (int) cx + 380, (int) cy + 192, 0xFF3A3A3A);
            graphics.fill((int) cx + 379, (int) cy, (int) cx + 380, (int) cy + 192, 0xFF3A3A3A);
            outline(graphics, cx, cy, 380.0F, 192.0F, 0xFF000000);
        } else {
            graphics.fill((int) cx, (int) cy, (int) cx + 380, (int) cy + 1, cardBorder());
            graphics.fill((int) cx, (int) cy + 191, (int) cx + 380, (int) cy + 192, cardBorder());
            graphics.fill((int) cx, (int) cy, (int) cx + 1, (int) cy + 192, cardBorder());
            graphics.fill((int) cx + 379, (int) cy, (int) cx + 380, (int) cy + 192, cardBorder());
        }

        drawText(graphics, MachBinds.name(action), cx + 16.0F, cy + 22.0F, 8.0F, titleColor());
        drawText(graphics, PanelText.t("当前：", "NOW: ") + MachBinds.describe(action),
                cx + 16.0F, cy + 36.0F, 5.6F, subColor());

        switch (step) {
            case 0 -> renderChoose(graphics, cx, cy, mouseX, mouseY);
            case 2 -> renderMultiOptions(graphics, cx, cy, mouseX, mouseY);
            default -> renderCapture(graphics, cx, cy);
        }
        drawText(graphics, axisOnly
                        ? PanelText.t("DELETE 清除 · ESC 返回", "DELETE CLEAR · ESC BACK")
                        : PanelText.t("ESC 返回", "ESC BACK"),
                cx + 16.0F, cy + 184.0F, 5.0F, hintColor());
    }

    private void renderChoose(GuiGraphics graphics, float cx, float cy, int mouseX, int mouseY) {
        drawText(graphics, PanelText.t("先选类型，再录按键", "PICK A TYPE, THEN CAPTURE"),
                cx + 16.0F, cy + 56.0F, 5.4F, subColor());
        float x = cx + 16.0F;
        float w = 348.0F;
        float y = cy + 64.0F;
        drawButton(graphics, x, y, w, 22.0F, PanelText.t("单点按键", "SINGLE KEY"), false, mouseX, mouseY);
        drawButton(graphics, x, y + 26.0F, w, 22.0F, PanelText.t("组合键（同时按住多个键）", "COMBO (HOLD SEVERAL)"),
                false, mouseX, mouseY);
        drawButton(graphics, x, y + 52.0F, w, 22.0F, PanelText.t("连按（点几下 + 间隔）", "MULTI PRESS (COUNT + GAP)"),
                false, mouseX, mouseY);
        drawButton(graphics, x, y + 78.0F, w, 22.0F, PanelText.t("清除绑定", "CLEAR BINDING"), false, mouseX, mouseY);
    }

    private void renderMultiOptions(GuiGraphics graphics, float cx, float cy, int mouseX, int mouseY) {
        drawText(graphics, PanelText.t("连按设置", "MULTI PRESS SETUP"), cx + 16.0F, cy + 58.0F, 6.4F, accentColor());
        drawText(graphics, PanelText.t("点几下：", "PRESSES:"), cx + 16.0F, cy + 78.0F, 5.6F, subColor());
        for (int i = 0; i < PRESS_OPTIONS.length; i++) {
            float x = cx + 74.0F + i * 46.0F;
            boolean selected = presses == PRESS_OPTIONS[i];
            drawButton(graphics, x, cy + 66.0F, 40.0F, 16.0F, String.valueOf(PRESS_OPTIONS[i]), selected,
                    mouseX, mouseY);
        }
        drawText(graphics, PanelText.t("间隔：", "GAP:"), cx + 16.0F, cy + 106.0F, 5.6F, subColor());
        for (int i = 0; i < INTERVAL_OPTIONS.length; i++) {
            float x = cx + 74.0F + i * 62.0F;
            boolean selected = interval == INTERVAL_OPTIONS[i];
            drawButton(graphics, x, cy + 94.0F, 56.0F, 16.0F, INTERVAL_OPTIONS[i] + " ms", selected, mouseX, mouseY);
        }
        drawButton(graphics, cx + 16.0F, cy + 126.0F, 150.0F, 22.0F,
                PanelText.t("开始录制按键", "RECORD KEY"), true, mouseX, mouseY);
        drawButton(graphics, cx + 174.0F, cy + 126.0F, 90.0F, 22.0F,
                PanelText.t("返回", "BACK"), false, mouseX, mouseY);
    }

    private void renderCapture(GuiGraphics graphics, float cx, float cy) {
        String hint;
        if (pendingType == MachBinds.TYPE_SINGLE) {
            hint = PanelText.t("请按下一个按键 / 鼠标键 / 滚轮", "PRESS A KEY, MOUSE BUTTON OR WHEEL");
        } else if (pendingType == MachBinds.TYPE_MULTI) {
            hint = PanelText.t("请按一下要连按的按键", "PRESS THE KEY TO REPEAT");
        } else {
            hint = PanelText.t("请按住组合键，松开后保存", "HOLD THE COMBO, RELEASE TO SAVE");
        }
        drawText(graphics, hint, cx + 16.0F, cy + 74.0F, 6.4F, accentColor());
        if (pendingType == MachBinds.TYPE_COMBO) {
            StringBuilder held = new StringBuilder();
            for (int token : comboOrder) {
                if (held.length() > 0) {
                    held.append(" + ");
                }
                held.append(MachBinds.label(token));
            }
            drawText(graphics, held.length() == 0
                            ? PanelText.t("（还没有按键）", "(nothing held yet)")
                            : held.toString(),
                    cx + 16.0F, cy + 100.0F, 7.0F, titleColor());
        } else {
            drawText(graphics, PanelText.t("等待输入…", "WAITING..."), cx + 16.0F, cy + 100.0F, 6.0F, hintColor());
        }
        if (pendingType == MachBinds.TYPE_MULTI) {
            drawText(graphics, PanelText.t("当前设置：", "SETUP: ") + presses
                            + PanelText.t(" 下 / ", " x / ") + interval + " ms",
                    cx + 16.0F, cy + 120.0F, 5.4F, subColor());
        }
    }

    

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float cx = cardX();
        float cy = cardY();
        if (step == 0) {
            float x = cx + 16.0F;
            float w = 348.0F;
            float y = cy + 64.0F;
            if (inside(mouseX, mouseY, x, y, w, 22.0F)) {
                startCapture(MachBinds.TYPE_SINGLE);
                return true;
            }
            if (inside(mouseX, mouseY, x, y + 26.0F, w, 22.0F)) {
                startCapture(MachBinds.TYPE_COMBO);
                return true;
            }
            if (inside(mouseX, mouseY, x, y + 52.0F, w, 22.0F)) {
                step = 2;
                PanelSounds.click();
                return true;
            }
            if (inside(mouseX, mouseY, x, y + 78.0F, w, 22.0F)) {
                MachBinds.clear(action);
                PanelSounds.ok();
                onClose();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (step == 2) {
            for (int i = 0; i < PRESS_OPTIONS.length; i++) {
                if (inside(mouseX, mouseY, cx + 74.0F + i * 46.0F, cy + 66.0F, 40.0F, 16.0F)) {
                    presses = PRESS_OPTIONS[i];
                    PanelSounds.switchValue();
                    return true;
                }
            }
            for (int i = 0; i < INTERVAL_OPTIONS.length; i++) {
                if (inside(mouseX, mouseY, cx + 74.0F + i * 62.0F, cy + 94.0F, 56.0F, 16.0F)) {
                    interval = INTERVAL_OPTIONS[i];
                    PanelSounds.switchValue();
                    return true;
                }
            }
            if (inside(mouseX, mouseY, cx + 16.0F, cy + 126.0F, 150.0F, 22.0F)) {
                startCapture(MachBinds.TYPE_MULTI);
                return true;
            }
            if (inside(mouseX, mouseY, cx + 174.0F, cy + 126.0F, 90.0F, 22.0F)) {
                step = 0;
                PanelSounds.click();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        
        if (button >= 0) {
            int token = MachBinds.mouseToken(button);
            if (pendingType == MachBinds.TYPE_SINGLE) {
                MachBinds.bindSingle(action, token);
                finish();
                return true;
            }
            if (pendingType == MachBinds.TYPE_MULTI) {
                MachBinds.bindMulti(action, token, presses, interval);
                finish();
                return true;
            }
            if (!comboDown.contains(token)) {
                comboDown.add(token);
                comboOrder.add(token);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void startCapture(int type) {
        pendingType = type;
        step = 1;
        comboDown.clear();
        comboOrder.clear();
        PanelSounds.click();
    }

    private void finish() {
        PanelSounds.ok();
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (step == 1 && !axisOnly) {
                step = pendingType == MachBinds.TYPE_MULTI ? 2 : 0;
                pendingType = -1;
                comboDown.clear();
                comboOrder.clear();
                return true;
            }
            onClose();
            return true;
        }
        if (step != 1) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (axisOnly && (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE)) {
            MachBinds.clear(action);
            finish();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UNKNOWN) {
            return true;
        }
        int token = MachBinds.keyToken(keyCode);
        if (pendingType == MachBinds.TYPE_COMBO) {
            if (!comboDown.contains(token)) {
                comboDown.add(token);
                comboOrder.add(token);
            }
            return true;
        }
        if (pendingType == MachBinds.TYPE_MULTI) {
            MachBinds.bindMulti(action, token, presses, interval);
            finish();
            return true;
        }
        MachBinds.bindSingle(action, token);
        finish();
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (step == 1 && pendingType == MachBinds.TYPE_COMBO) {
            comboDown.remove(MachBinds.keyToken(keyCode));
            if (comboDown.isEmpty() && !comboOrder.isEmpty()) {
                int[] tokens = new int[comboOrder.size()];
                for (int i = 0; i < tokens.length; i++) {
                    tokens[i] = comboOrder.get(i);
                }
                MachBinds.bindCombo(action, tokens);
                finish();
            }
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (step == 1 && pendingType == MachBinds.TYPE_SINGLE && delta != 0.0D) {
            MachBinds.bindSingle(action, delta > 0.0D ? MachBinds.WHEEL_UP : MachBinds.WHEEL_DOWN);
            finish();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (step == 1 && pendingType == MachBinds.TYPE_COMBO) {
            comboDown.remove(MachBinds.mouseToken(button));
            if (comboDown.isEmpty() && !comboOrder.isEmpty()) {
                int[] tokens = new int[comboOrder.size()];
                for (int i = 0; i < tokens.length; i++) {
                    tokens[i] = comboOrder.get(i);
                }
                MachBinds.bindCombo(action, tokens);
                finish();
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
