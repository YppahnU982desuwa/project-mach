package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;










public final class XaeroTrackedFeed {

    private static boolean initTried;
    private static Method minimapGetSession;
    private static Method minimapGetProcessor;
    private static Method minimapGetManager;
    private static Method mapGetSession;
    private static Method mapGetProcessor;
    private static Method mapGetManager;
    private static Method minimapUpdate;
    private static Method mapUpdate;
    private static boolean fedLogged;

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        init();
        if (minimapGetSession == null && mapGetSession == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        List<UUID> ids = ContrailRenderer.drivenPlayerIds();
        if (ids.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        ResourceKey<Level> dimension = mc.level.dimension();
        for (UUID id : ids) {
            double[] pose = ContrailRenderer.smoothedPose(id, now);
            if (pose == null) {
                continue;
            }
            feed(minimapGetSession, minimapGetProcessor, minimapGetManager, id, pose, dimension, true);
            feed(mapGetSession, mapGetProcessor, mapGetManager, id, pose, dimension, false);
        }
    }

    private static void feed(Method getSession, Method getProcessor, Method getManager,
                             UUID id, double[] pose, ResourceKey<Level> dimension, boolean minimap) {
        if (getSession == null || getProcessor == null || getManager == null) {
            return;
        }
        try {
            Object session = getSession.invoke(null);
            if (session == null) {
                return;
            }
            Object processor = getProcessor.invoke(session);
            if (processor == null) {
                return;
            }
            Object manager = getManager.invoke(processor);
            if (manager == null) {
                return;
            }
            Method update = minimap ? minimapUpdate : mapUpdate;
            if (update == null) {
                update = manager.getClass().getMethod("update",
                        UUID.class, double.class, double.class, double.class, ResourceKey.class);
                if (minimap) {
                    minimapUpdate = update;
                } else {
                    mapUpdate = update;
                }
            }
            update.invoke(manager, id, pose[0], pose[1], pose[2], dimension);
            if (!fedLogged) {
                fedLogged = true;
                ContrailRenderer.logSync("xaero tracked feed active (" + (minimap ? "minimap" : "worldmap") + ")");
            }
        } catch (Throwable ignored) {
            
        }
    }

    private static void init() {
        if (initTried) {
            return;
        }
        initTried = true;
        try {
            Class<?> sessionClass = Class.forName("xaero.common.XaeroMinimapSession");
            minimapGetSession = sessionClass.getMethod("getCurrentSession");
            minimapGetProcessor = sessionClass.getMethod("getMinimapProcessor");
            minimapGetManager = minimapGetProcessor.getReturnType()
                    .getMethod("getSyncedTrackedPlayerManager");
        } catch (Throwable ignored) {
            minimapGetSession = null;
            minimapGetProcessor = null;
            minimapGetManager = null;
        }
        try {
            Class<?> sessionClass = Class.forName("xaero.map.WorldMapSession");
            mapGetSession = sessionClass.getMethod("getCurrentSession");
            mapGetProcessor = sessionClass.getMethod("getMapProcessor");
            mapGetManager = mapGetProcessor.getReturnType()
                    .getMethod("getClientSyncedTrackedPlayerManager");
        } catch (Throwable ignored) {
            mapGetSession = null;
            mapGetProcessor = null;
            mapGetManager = null;
        }
    }
}
