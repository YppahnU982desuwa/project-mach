package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;












public class SafeLanding {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static int cooldown;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!FxConfig.SPEC.isLoaded() || !FxConfig.ENABLE_SAFE_LANDING.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        MinecraftServer server = mc.getSingleplayerServer();
        if (player == null || server == null || mc.level == null) {
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        BlockPos pos = player.blockPosition();
        if (mc.level.hasChunkAt(pos)) {
            return;
        }
        cooldown = 10;
        
        
        
        
        ServerBridge bridge = ServerBridge.current(mc);
        bridge.requestChunk(player, pos);
        LOG.info("[projectmach] safe landing: chunk missing at {} {} - background generation requested",
                pos.getX(), pos.getZ());
    }
}
