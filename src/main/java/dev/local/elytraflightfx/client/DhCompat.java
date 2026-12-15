package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;












public final class DhCompat {

    private static boolean initialised;
    private static long nextInitRetryMs;
    private static long nextColumnRetryMs;
    private static boolean available;

    private static Object terrainRepo;
    private static Object worldProxy;
    private static Method getSinglePlayerLevel;
    private static Method getAllLoadedLevels;
    private static long nextPrimeLogMs;
    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("ProjectMach");
    private static Method raycast;
    private static Method createSoftCache;
    private static Field resultSuccess;
    private static Field resultPayload;
    private static Field hitPos;
    private static Object softCache;
    
    private static final ThreadLocal<Object> THREAD_SOFT_CACHE = new ThreadLocal<>();

    
    private static boolean columnTried;
    private static boolean columnReady;
    private static Method getColumnData;
    private static java.lang.reflect.Field blockStateWrapperField;
    private static Method isAirMethod;
    private static Field topYBlockPos;
    private static Field bottomYBlockPos;
    private static Object cachedLevelWrapper;
    private static long cachedLevelWrapperMs;
    private static Level cachedClientLevel;
    private static long dhBusyUntilMs;
    private static final int HEIGHT_CACHE_SIZE = 1 << 14;
    private static final long[] HEIGHT_KEYS = new long[HEIGHT_CACHE_SIZE];
    private static final double[] HEIGHT_VALUES = new double[HEIGHT_CACHE_SIZE];
    private static final byte[] HEIGHT_USED = new byte[HEIGHT_CACHE_SIZE];

    private DhCompat() {
    }

    
    public static Vec3 raycast(Minecraft mc, Vec3 eye, Vec3 direction, double maxDistance) {
        if (!init()) {
            return null;
        }
        try {
            Object level = cachedLevelWrapper;
            if (level == null) {
                
                return null;
            }
            Object result = raycast.invoke(terrainRepo, level, eye.x, eye.y, eye.z,
                    (float) direction.x, (float) direction.y, (float) direction.z,
                    (int) Math.max(16.0D, maxDistance), softCacheForThread());
            if (result == null || !resultSuccess.getBoolean(result)) {
                return null;
            }
            Object hit = resultPayload.get(result);
            if (hit == null) {
                return null;
            }
            Object pos = hitPos.get(hit);
            if (pos == null) {
                return null;
            }
            int x = pos.getClass().getField("x").getInt(pos);
            int y = pos.getClass().getField("y").getInt(pos);
            int z = pos.getClass().getField("z").getInt(pos);
            return new Vec3(x + 0.5D, y + 0.5D, z + 0.5D);
        } catch (Throwable t) {
            available = false;
            return null;
        }
    }

    
    public static boolean isAvailable() {
        return columnInit();
    }

    




    public static double lodSurfaceHeightAt(int x, int z) {
        if (!columnInit()) {
            return Double.NaN;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return Double.NaN;
        }
        if (level != cachedClientLevel) {
            cachedClientLevel = level;
            cachedLevelWrapper = null;
            clearHeightCache();
        }
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        int slot = findHeightSlot(key);
        if (slot >= 0) {
            return HEIGHT_VALUES[slot];
        }
        long now = System.currentTimeMillis();
        if (now < dhBusyUntilMs) {
            return Double.NaN;
        }
        double height = Double.NaN;
        try {
            Object levelWrapper = resolveLevelWrapper(now);
            if (levelWrapper != null) {
                Object result = getColumnData.invoke(terrainRepo, levelWrapper, x, z, softCacheForThread());
                if (result != null && resultSuccess.getBoolean(result)) {
                    Object payload = resultPayload.get(result);
                    if (payload instanceof Object[] dataPoints) {
                        int topSolid = Integer.MIN_VALUE;
                        
                        
                        
                        
                        int topAirBottom = Integer.MIN_VALUE;
                        for (Object point : dataPoints) {
                            if (point == null) {
                                continue;
                            }
                            int top = topYBlockPos.getInt(point);
                            int bottom = bottomYBlockPos.getInt(point);
                            boolean air = false;
                            try {
                                Object wrapper = blockStateWrapperField.get(point);
                                air = wrapper != null && isAirMethod != null
                                        && Boolean.TRUE.equals(isAirMethod.invoke(wrapper));
                            } catch (Throwable ignored) {
                                
                            }
                            if (air) {
                                if (bottom > topAirBottom) {
                                    topAirBottom = bottom;
                                }
                            } else if (top > topSolid) {
                                topSolid = top;
                            }
                        }
                        if (topAirBottom != Integer.MIN_VALUE) {
                            height = topAirBottom;
                        } else if (topSolid != Integer.MIN_VALUE) {
                            height = topSolid + 1.0D;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            
            dhBusyUntilMs = now + 2000L;
            return Double.NaN;
        }
        putHeight(key, height);
        return height;
    }

    




    public static void primeLevelWrapper() {
        if (!columnInit()) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.level == null || !mc.isSameThread()) {
                return;
            }
            Object wrapper = null;
            try {
                wrapper = getSinglePlayerLevel.invoke(worldProxy);
            } catch (Throwable singleFail) {
                wrapper = null;
            }
            if (wrapper == null && getAllLoadedLevels != null) {
                try {
                    Object all = getAllLoadedLevels.invoke(worldProxy);
                    if (all instanceof Iterable<?> iterable) {
                        for (Object candidate : iterable) {
                            if (candidate != null) {
                                wrapper = candidate;
                                break;
                            }
                        }
                    }
                } catch (Throwable ignored) {
                    
                }
            }
            cachedLevelWrapper = wrapper;
            cachedLevelWrapperMs = System.currentTimeMillis();
            long stamp = System.currentTimeMillis();
            if (stamp >= nextPrimeLogMs) {
                nextPrimeLogMs = stamp + 5000L;
                LOG.info("[projectmach] dh prime wrapper={} loadedLevels={}",
                        wrapper == null ? "null" : wrapper.getClass().getSimpleName(),
                        wrapper == null && getAllLoadedLevels == null ? "no-api" : "queried");
            }
        } catch (Throwable t) {
            long stamp = System.currentTimeMillis();
            if (stamp >= nextPrimeLogMs) {
                nextPrimeLogMs = stamp + 5000L;
                LOG.info("[projectmach] dh prime failed: {}", t.toString());
            }
        }
    }

    




    public static String describeColumn(int x, int z) {
        if (!columnInit()) {
            return "dh-unavailable";
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            net.minecraft.world.level.Level level = mc.level;
            if (level == null) {
                return "no-level";
            }
            Object levelWrapper = resolveLevelWrapper(System.currentTimeMillis());
            if (levelWrapper == null) {
                return "no-wrapper";
            }
            Object result = getColumnData.invoke(terrainRepo, levelWrapper, x, z, softCacheForThread());
            if (result == null || !resultSuccess.getBoolean(result)) {
                return "no-data";
            }
            Object payload = resultPayload.get(result);
            if (!(payload instanceof Object[] dataPoints)) {
                return "no-points";
            }
            StringBuilder b = new StringBuilder();
            int n = 0;
            for (Object point : dataPoints) {
                if (point == null || n >= 8) {
                    continue;
                }
                int top = topYBlockPos.getInt(point);
                int bottom = bottomYBlockPos.getInt(point);
                boolean air = false;
                try {
                    Object wrapper = blockStateWrapperField.get(point);
                    air = wrapper != null && isAirMethod != null
                            && Boolean.TRUE.equals(isAirMethod.invoke(wrapper));
                } catch (Throwable ignored) {
                    
                }
                b.append(n == 0 ? "" : " ").append(bottom).append("..").append(top).append(air ? "a" : "s");
                n++;
            }
            return b.length() == 0 ? "empty" : b.toString();
        } catch (Throwable t) {
            return "error-" + t.getClass().getSimpleName();
        }
    }

    private static Object resolveLevelWrapper(long now) throws Exception {
        if (cachedLevelWrapper != null) {
            return cachedLevelWrapper;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isSameThread()) {
            
            return null;
        }
        cachedLevelWrapper = getSinglePlayerLevel.invoke(worldProxy);
        cachedLevelWrapperMs = now;
        return cachedLevelWrapper;
    }

    private static int findHeightSlot(long key) {
        int slot = heightSlot(key);
        for (int i = 0; i < 8; ++i) {
            int index = (slot + i) & (HEIGHT_CACHE_SIZE - 1);
            if (HEIGHT_USED[index] == 0) {
                return -1;
            }
            if (HEIGHT_KEYS[index] == key) {
                return index;
            }
        }
        return -1;
    }

    private static void putHeight(long key, double value) {
        int slot = heightSlot(key);
        for (int i = 0; i < 8; ++i) {
            int index = (slot + i) & (HEIGHT_CACHE_SIZE - 1);
            if (HEIGHT_USED[index] == 0 || HEIGHT_KEYS[index] == key) {
                HEIGHT_USED[index] = 1;
                HEIGHT_KEYS[index] = key;
                HEIGHT_VALUES[index] = value;
                return;
            }
        }
        
        int index = slot & (HEIGHT_CACHE_SIZE - 1);
        HEIGHT_USED[index] = 1;
        HEIGHT_KEYS[index] = key;
        HEIGHT_VALUES[index] = value;
    }

    private static int heightSlot(long key) {
        long hash = key * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 29;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 32;
        return (int) (hash & (HEIGHT_CACHE_SIZE - 1));
    }

    private static void clearHeightCache() {
        java.util.Arrays.fill(HEIGHT_USED, (byte) 0);
    }

    private static synchronized boolean columnInit() {
        if (columnReady) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (now < nextColumnRetryMs) {
            return false;
        }
        nextColumnRetryMs = now + 1000L;
        columnTried = true;
        try {
            if (!init()) {
                return false;
            }
            Class<?> repo = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataRepo");
            Class<?> levelWrapper = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper");
            Class<?> cacheClass = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache");
            getColumnData = repo.getMethod("getColumnDataAtBlockPos", levelWrapper, int.class, int.class,
                    cacheClass);
            Class<?> pointClass = Class.forName(
                    "com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint");
            topYBlockPos = pointClass.getField("topYBlockPos");
            bottomYBlockPos = pointClass.getField("bottomYBlockPos");
            blockStateWrapperField = pointClass.getField("blockStateWrapper");
            Class<?> wrapperClass = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper");
            isAirMethod = wrapperClass.getMethod("isAir");
            columnReady = true;
        } catch (Throwable t) {
            columnReady = false;
        }
        return columnReady;
    }

    
    private static Object softCacheForThread() {
        Object cache = THREAD_SOFT_CACHE.get();
        if (cache != null) {
            return cache;
        }
        try {
            if (createSoftCache != null) {
                cache = createSoftCache.invoke(terrainRepo);
                if (cache != null) {
                    THREAD_SOFT_CACHE.set(cache);
                    return cache;
                }
            }
        } catch (Throwable ignored) {
            
        }
        return softCache;
    }

    private static synchronized boolean init() {
        if (initialised && available) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (now < nextInitRetryMs) {
            return available;
        }
        nextInitRetryMs = now + 1000L;
        initialised = true;
        try {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("distanthorizons")) {
                return false;
            }
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            terrainRepo = delayed.getField("terrainRepo").get(null);
            worldProxy = delayed.getField("worldProxy").get(null);
            if (terrainRepo == null || worldProxy == null) {
                return false;
            }
            Class<?> levelWrapper = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper");
            Class<?> cacheClass = Class.forName(
                    "com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache");
            getSinglePlayerLevel = worldProxy.getClass()
                    .getMethod("getSinglePlayerLevel");
            try {
                getAllLoadedLevels = worldProxy.getClass()
                        .getMethod("getAllLoadedLevelWrappers");
            } catch (Throwable ignored) {
                getAllLoadedLevels = null;
            }
            createSoftCache = terrainRepo.getClass().getMethod("createSoftCache");
            softCache = createSoftCache.invoke(terrainRepo);
            Class<?> resultClass = Class.forName("com.seibel.distanthorizons.api.objects.DhApiResult");
            resultSuccess = resultClass.getField("success");
            resultPayload = resultClass.getField("payload");
            Class<?> hitClass = Class.forName("com.seibel.distanthorizons.api.objects.data.DhApiRaycastResult");
            hitPos = hitClass.getField("pos");
            raycast = terrainRepo.getClass().getMethod("raycast", levelWrapper,
                    double.class, double.class, double.class,
                    float.class, float.class, float.class, int.class, cacheClass);
            available = true;
        } catch (Throwable t) {
            available = false;
        }
        return available;
    }
}
