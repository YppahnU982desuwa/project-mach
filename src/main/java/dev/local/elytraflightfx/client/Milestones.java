package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;












public final class Milestones {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final String SONIC_BARRIER = "break_sound_barrier";
    private static final String BECOME_A_METEOR = "become_a_meteor";
    private static final String TRANSCEND_TIME = "transcend_time";

    public Milestones() {
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !FxConfig.SPEC.isLoaded()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return;
        }
        int stage = DabrBoost.getStage();
        
        if (stage >= DabrBoost.STAGE2 && !FxConfig.MILESTONE_SONIC_BARRIER.get()) {
            grant(mc, SONIC_BARRIER, FxConfig.MILESTONE_SONIC_BARRIER);
        }
        if (stage >= DabrBoost.STAGE3 && !FxConfig.MILESTONE_OVERDRIVE.get()) {
            grant(mc, BECOME_A_METEOR, FxConfig.MILESTONE_OVERDRIVE);
        }
        
        if (BorderDash.leapStarts() > 0 && !FxConfig.MILESTONE_BORDER_LEAP.get()) {
            grant(mc, TRANSCEND_TIME, FxConfig.MILESTONE_BORDER_LEAP);
        }
    }

    private static void grant(Minecraft mc, String id, ForgeConfigSpec.BooleanValue flag) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            
            
            return;
        }
        ServerPlayer serverPlayer = null;
        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(mc.player.getUUID())) {
                serverPlayer = candidate;
                break;
            }
        }
        if (serverPlayer == null) {
            return;
        }
        Advancement advancement = server.getAdvancements()
                .getAdvancement(new ResourceLocation("projectmach", id));
        if (advancement == null) {
            return;
        }
        
        
        flag.set(true);
        FxConfig.saveClient();
        boolean granted = serverPlayer.getAdvancements().award(advancement, "code");
        MachProbe.event("milestone", id + " granted=" + granted);
        LOG.info("[projectmach] milestone advancement {} {}", id, granted ? "granted" : "already had it");
    }
}
