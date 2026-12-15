package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;


public final class ControlPanelKey {

    public static final KeyMapping KEY = new KeyMapping("key.projectmach.panel",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.projectmach");

    




    private static InputConstants.Key lastVanillaKey = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R);

    




    private static int suppressPanelTicks;

    public ControlPanelKey() {
    }

    
    public static void suppressReopen() {
        KEY.consumeClick();
        suppressPanelTicks = 8;
    }

    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        syncFromVanilla();
        boolean vanillaPressed = KEY.consumeClick();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }
        if (suppressPanelTicks > 0) {
            suppressPanelTicks--;
            return;
        }
        if ((vanillaPressed || MachBinds.pressed(MachBinds.PANEL)) && CoreGate.allowPanel()) {
            minecraft.setScreen(new ControlPanelScreen());
        }
    }

    



    private static void syncFromVanilla() {
        InputConstants.Key current = KEY.getKey();
        if (current.equals(lastVanillaKey)) {
            return;
        }
        lastVanillaKey = current;
        int token = MachBinds.tokenOf(current);
        if (token != 0 && !MachBinds.isSingle(MachBinds.PANEL, token)) {
            MachBinds.bindSingle(MachBinds.PANEL, token);
        }
    }

    
    public static void applyMachBind() {
        int[] keys = MachBinds.keys(MachBinds.PANEL);
        if (keys.length == 0) {
            lastVanillaKey = KEY.getKey();
            return;
        }
        InputConstants.Key wanted = MachBinds.inputKey(keys[0]);
        lastVanillaKey = wanted;
        if (wanted.equals(KEY.getKey())) {
            return;
        }
        KEY.setKey(wanted);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.options != null) {
            minecraft.options.save();
        }
    }
}
