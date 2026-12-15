package dev.local.elytraflightfx;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;











@Mod(ElytraFlightFx.MODID)
public class ElytraFlightFx {

    public static final String MODID = "projectmach";

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);

    public static final RegistryObject<SoundEvent> WIND_STAGE1 = register("wind_stage1");
    public static final RegistryObject<SoundEvent> WIND_STAGE2 = register("wind_stage2");
    public static final RegistryObject<SoundEvent> WIND_STAGE3 = register("wind_stage3");
    public static final RegistryObject<SoundEvent> BOOM_STAGE1 = register("boom_stage1");
    public static final RegistryObject<SoundEvent> BOOM_STAGE2 = register("boom_stage2");
    public static final RegistryObject<SoundEvent> BOOM_STAGE3 = register("boom_stage3");
    public static final RegistryObject<SoundEvent> COUNTDOWN_STAGE3 = register("countdown_stage3");
    
    public static final RegistryObject<SoundEvent> COUNTDOWN_CRACKLE = register("countdown_crackle");
    
    public static final RegistryObject<SoundEvent> COUNTDOWN_CHARGE = register("countdown_charge");
    
    public static final RegistryObject<SoundEvent> BOOM_CROSSING = register("boom_crossing");
    
    public static final RegistryObject<SoundEvent> BOOM_PASS_NEAR = register("boom_pass_near");
    
    
    public static final RegistryObject<SoundEvent> BOOM_PASS_MID = register("boom_pass_mid");
    
    
    public static final RegistryObject<SoundEvent> BOOM_PASS_FAR = register("boom_pass_far");
    
    
    public static final RegistryObject<SoundEvent> BOOM_PASS_VFAR = register("boom_pass_vfar");
    
    
    
    public static final RegistryObject<SoundEvent> FLIGHT_AIR_NEAR = register("flight_air_near");
    
    public static final RegistryObject<SoundEvent> FLIGHT_AIR_LOW = register("flight_air_low");
    
    public static final RegistryObject<SoundEvent> FLIGHT_AIR_MID = register("flight_air_mid");
    
    public static final RegistryObject<SoundEvent> FLIGHT_SUPER_NEAR = register("flight_super_near");
    
    public static final RegistryObject<SoundEvent> FLIGHT_SUPER_LOW = register("flight_super_low");
    
    public static final RegistryObject<SoundEvent> FLIGHT_SUPER_MID = register("flight_super_mid");
    
    public static final RegistryObject<SoundEvent> FLIGHT_SUPER_FAR = register("flight_super_far");
    
    public static final RegistryObject<SoundEvent> FLIGHT_SUPER_VFAR = register("flight_super_vfar");
    
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_NEAR = register("flight_od_near");
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_LOW = register("flight_od_low");
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_MID = register("flight_od_mid");
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_FAR = register("flight_od_far");
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_VFAR = register("flight_od_vfar");
    
    public static final RegistryObject<SoundEvent> FLIGHT_OD_VFAR2 = register("flight_od_vfar2");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST1_NEAR = register("cue_boost1_near");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST1_MID = register("cue_boost1_mid");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST1_FAR = register("cue_boost1_far");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST2_NEAR = register("cue_boost2_near");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST2_MID = register("cue_boost2_mid");
    
    public static final RegistryObject<SoundEvent> CUE_BOOST2_FAR = register("cue_boost2_far");
    
    public static final RegistryObject<SoundEvent> CUE_BOOM_NEAR = register("cue_boom_near");
    
    public static final RegistryObject<SoundEvent> CUE_BOOM_MID = register("cue_boom_mid");
    
    public static final RegistryObject<SoundEvent> CUE_BOOM_FAR = register("cue_boom_far");
    
    public static final RegistryObject<SoundEvent> CUE_OD_EXIT_NEAR = register("cue_od_exit_near");
    
    public static final RegistryObject<SoundEvent> CUE_OD_EXIT_MID = register("cue_od_exit_mid");
    
    public static final RegistryObject<SoundEvent> CUE_OD_EXIT_FAR = register("cue_od_exit_far");
    
    public static final RegistryObject<SoundEvent> COOLDOWN_READY = register("cooldown_ready");
    



    public static final RegistryObject<SoundEvent> OVERHEAT_ALARM = register("overheat_alarm");
    
    public static final RegistryObject<SoundEvent> FLAME_ROAR = register("flame_roar");
    
    public static final RegistryObject<SoundEvent> THRUSTER_DEPLOY = register("thruster_deploy");
    
    public static final RegistryObject<SoundEvent> THRUSTER_STOW = register("thruster_stow");
    
    public static final RegistryObject<SoundEvent> THRUSTER_DEPLOY_FAST = register("thruster_deploy_fast");
    



    public static final RegistryObject<SoundEvent> THRUSTER_ENGINE_CRUISE = register("thruster_engine_cruise");
    public static final RegistryObject<SoundEvent> THRUSTER_ENGINE_SMOOTH_UP = register("thruster_engine_smooth_up");
    public static final RegistryObject<SoundEvent> THRUSTER_ENGINE_SMOOTH_DOWN = register("thruster_engine_smooth_down");

    
    public static final RegistryObject<SoundEvent> VOICE_BINGO_FUEL = register("voice_bingo_fuel");
    public static final RegistryObject<SoundEvent> VOICE_FUEL_LOW = register("voice_fuel_low");
    public static final RegistryObject<SoundEvent> VOICE_FUEL_CRITICAL = register("voice_fuel_critical");
    public static final RegistryObject<SoundEvent> VOICE_REFUEL_COMPLETE = register("voice_refuel_complete");
    public static final RegistryObject<SoundEvent> VOICE_INITIATING_OVERDRIVE = register("voice_initiating_overdrive");
    public static final RegistryObject<SoundEvent> VOICE_OD_READY = register("voice_od_ready");
    public static final RegistryObject<SoundEvent> VOICE_SPEED_LOCK = register("voice_speed_lock");
    public static final RegistryObject<SoundEvent> VOICE_OVERDRIVE_CANCELLED = register("voice_overdrive_cancelled");
    public static final RegistryObject<SoundEvent> VOICE_WARP_JUMP = register("voice_warp_jump");
    public static final RegistryObject<SoundEvent> VOICE_BOUNDARY_REACHED = register("voice_boundary_reached");
    public static final RegistryObject<SoundEvent> VOICE_AUTOPILOT_ENGAGED = register("voice_autopilot_engaged");
    public static final RegistryObject<SoundEvent> VOICE_AUTOPILOT_WARNING = register("voice_autopilot_warning");
    public static final RegistryObject<SoundEvent> VOICE_PULL_UP = register("voice_pull_up");
    
    public static final RegistryObject<SoundEvent> VOICE_OVERHEAT_WARNING = register("voice_overheat_warning");
    public static final RegistryObject<SoundEvent> VOICE_OVERHEAT_LAND = register("voice_overheat_land");

    
    
    public static final RegistryObject<SoundEvent> CRUISE_ENTER = register("cruise_enter");
    public static final RegistryObject<SoundEvent> CRUISE_EXIT = register("cruise_exit");

    public static final RegistryObject<SoundEvent> PANEL_OPEN = register("panel_open");
    public static final RegistryObject<SoundEvent> PANEL_CLOSE = register("panel_close");
    public static final RegistryObject<SoundEvent> UI_HOVER = register("ui_hover");
    public static final RegistryObject<SoundEvent> UI_CLICK = register("ui_click");
    public static final RegistryObject<SoundEvent> UI_SWITCH = register("ui_switch");
    public static final RegistryObject<SoundEvent> UI_OK = register("ui_ok");
    public static final RegistryObject<SoundEvent> UI_DENY = register("ui_deny");

    private static RegistryObject<SoundEvent> register(String path) {
        return SOUNDS.register(path, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, path)));
    }

    public ElytraFlightFx() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, FxConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, dev.local.elytraflightfx.survival.SurvivalConfig.SPEC);
        dev.local.elytraflightfx.survival.SurvivalNetwork.register();
        dev.local.elytraflightfx.network.ContrailNetwork.register();
        SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        dev.local.elytraflightfx.item.ModItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        dev.local.elytraflightfx.item.ModItems.TABS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(FxConfig::onModConfigLoaded);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            dev.local.elytraflightfx.client.ClientSetup.init();
        }
    }
}
