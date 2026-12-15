package dev.local.elytraflightfx.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.world.entity.player.Player;



































public final class ProjectMachApi {

    private static final List<Predicate<Player>> FLIGHT_GATES = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> TIER_PROVIDERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Player>> FLIGHT_START = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Player>> FLIGHT_STOP = new CopyOnWriteArrayList<>();
    private static final List<BiConsumer<Player, Integer>> STAGE_CHANGE = new CopyOnWriteArrayList<>();

    private ProjectMachApi() {
    }

    

    
    public static void registerFlightGate(Predicate<Player> gate) {
        if (gate != null) {
            FLIGHT_GATES.add(gate);
        }
    }

    
    public static void clearFlightGates() {
        FLIGHT_GATES.clear();
    }

    
    public static void registerFlightTierProvider(ToIntFunction<Player> provider) {
        if (provider != null) {
            TIER_PROVIDERS.add(provider);
        }
    }

    
    public static void clearFlightTierProviders() {
        TIER_PROVIDERS.clear();
    }

    
    public static void registerFlightStartListener(Consumer<Player> listener) {
        if (listener != null) {
            FLIGHT_START.add(listener);
        }
    }

    
    public static void registerFlightStopListener(Consumer<Player> listener) {
        if (listener != null) {
            FLIGHT_STOP.add(listener);
        }
    }

    
    public static void registerStageChangeListener(BiConsumer<Player, Integer> listener) {
        if (listener != null) {
            STAGE_CHANGE.add(listener);
        }
    }

    
    public static void clearListeners() {
        FLIGHT_START.clear();
        FLIGHT_STOP.clear();
        STAGE_CHANGE.clear();
    }

    

    
    public static boolean externalFlightAllowed(Player player) {
        if (player == null) {
            return true;
        }
        for (Predicate<Player> gate : FLIGHT_GATES) {
            try {
                if (!gate.test(player)) {
                    return false;
                }
            } catch (Throwable ignored) {
                
            }
        }
        return true;
    }

    
    public static int externalTierCap(Player player) {
        if (player == null || TIER_PROVIDERS.isEmpty()) {
            return -1;
        }
        int cap = -1;
        for (ToIntFunction<Player> provider : TIER_PROVIDERS) {
            int value;
            try {
                value = provider.applyAsInt(player);
            } catch (Throwable ignored) {
                continue;
            }
            if (value < 0) {
                continue;
            }
            cap = cap < 0 ? value : Math.min(cap, value);
        }
        return cap;
    }

    
    public static boolean visualOnlyMode() {
        try {
            return dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                    && !dev.local.elytraflightfx.FxConfig.ENABLE_FLIGHT_PHYSICS.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    

    
    public static void notifyFlightStart(Player player) {
        for (Consumer<Player> listener : FLIGHT_START) {
            try {
                listener.accept(player);
            } catch (Throwable ignored) {
            }
        }
    }

    
    public static void notifyFlightStop(Player player) {
        for (Consumer<Player> listener : FLIGHT_STOP) {
            try {
                listener.accept(player);
            } catch (Throwable ignored) {
            }
        }
    }

    
    public static void notifyStageChange(Player player, int stage) {
        for (BiConsumer<Player, Integer> listener : STAGE_CHANGE) {
            try {
                listener.accept(player, stage);
            } catch (Throwable ignored) {
            }
        }
    }
}
