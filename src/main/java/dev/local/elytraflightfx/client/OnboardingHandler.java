package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;










public final class OnboardingHandler {

    private static boolean shownThisLaunch;

    @SubscribeEvent
    public void onScreenInit(ScreenEvent.Init.Post event) {
        if (shownThisLaunch) {
            return;
        }
        if (!(event.getScreen() instanceof TitleScreen) || event.getScreen() instanceof OnboardingScreen) {
            return;
        }
        shownThisLaunch = true;
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_ONBOARDING.get()) {
            return;
        }
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_ONBOARDING.get()) {
            return;
        }
        if (alreadyCompleted()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        
        
        mc.execute(() -> mc.setScreen(new OnboardingScreen()));
    }

    
    public static void markCompleted() {
        try {
            net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                    .resolve("projectmach-onboarding.done")
                    .toFile().createNewFile();
            MachProbe.event("onboarding", "completed");
        } catch (Throwable t) {
            
        }
    }

    
    public static boolean alreadyCompleted() {
        try {
            return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                    .resolve("projectmach-onboarding.done").toFile().exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public OnboardingHandler() {
    }
}
