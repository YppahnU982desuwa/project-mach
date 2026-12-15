package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;





public class HudEditScreen extends Screen {

    public static final KeyMapping HUD_EDIT_KEY = new KeyMapping("key.projectmach.hud_edit",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.projectmach");

    private static HudLayout.Element dragging;
    private static double lastMouseX;
    private static double lastMouseY;
    private static HudLayout.Element hovered;

    public HudEditScreen() {
        super(Component.literal("HUD Layout"));
    }

    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(HUD_EDIT_KEY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
                if (mc.player == null || mc.level == null) {
            return;
        }
        
        
        HudLayout.ensureLoaded(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        HudLayout.reloadIfChanged();
        if (mc.screen != null) {
            return;
        }
        if (ClientKeys.pressed(HUD_EDIT_KEY) && CoreGate.allowPanel()) {
            mc.setScreen(new HudEditScreen());
            HudLayout.save();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int w = this.width;
        int h = this.height;
        HudLayout.ensureLoaded(w, h);
        hovered = elementAt(mouseX, mouseY);
        
        g.fill(0, 0, w, h, 0x30000000);

        for (HudLayout.Element element : HudLayout.Element.values()) {
            float[] b = HudLayout.bounds(element, w, h);
            boolean visible = HudLayout.visible(element);
            boolean hover = element == hovered || element == dragging;
            int colour = hover ? 0xFF38BDF8 : (visible ? 0x995A7FA8 : 0x66FF5555);
            g.renderOutline((int) b[0], (int) b[1], (int) (b[2] - b[0]), (int) (b[3] - b[1]), colour);
            String label = name(element) + "  x" + String.format("%.2f", HudLayout.scale(element));
            g.drawString(this.font, label, (int) b[0], (int) b[1] - 10, visible ? 0xFFCFE8FF : 0xFFFF9999, true);
        }

        int boxW = 360;
        int boxH = 54;
        int x = (w - boxW) / 2;
        int y = h - 70;
        g.fill(x, y, x + boxW, y + boxH, 0xB00B1220);
        g.renderOutline(x, y, boxW, boxH, 0xFF38BDF8);
        g.drawString(this.font, "拖动 = 移动   滚轮 = 缩放   右键 = 显示/隐藏", x + 10, y + 10, 0xFFE8F2FF, true);
        g.drawString(this.font, "R = 重置   ESC = 保存并关闭", x + 10, y + 28, 0xFF9CB8D8, true);

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        HudLayout.Element element = elementAt(mouseX, mouseY);
        if (element == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 1) {
            HudLayout.setVisible(element, !HudLayout.visible(element));
            return true;
        }
        if (button == 0) {
            dragging = element;
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging != null) {
            float[] centre = HudLayout.centre(dragging, this.width, this.height);
            HudLayout.setCentre(dragging, (float) (centre[0] + mouseX - lastMouseX),
                    (float) (centre[1] + mouseY - lastMouseY), this.width, this.height);
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != null) {
            dragging = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        HudLayout.Element element = elementAt(mouseX, mouseY);
        if (element != null) {
            HudLayout.setScale(element, HudLayout.scale(element) + (float) delta * 0.05F);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) {
            HudLayout.resetAll(this.width, this.height);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            HudLayout.save();
            this.minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        HudLayout.save();
        super.onClose();
    }

    private static HudLayout.Element elementAt(double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        for (HudLayout.Element element : HudLayout.Element.values()) {
            float[] b = HudLayout.bounds(element, w, h);
            if (mouseX >= b[0] && mouseX <= b[2] && mouseY >= b[1] && mouseY <= b[3]) {
                return element;
            }
        }
        return null;
    }

    private static String name(HudLayout.Element element) {
        return switch (element) {
            case SPEED -> "\u901f\u5ea6";
            case ALTITUDE -> "\u9ad8\u5ea6";
            case CHUNK -> "\u533a\u5757\u72b6\u6001";
            case CHARGE -> "\u84c4\u529b / \u8fc7\u70ed";
            case STICK -> "\u6746\u91cf";
        };
    }
}
