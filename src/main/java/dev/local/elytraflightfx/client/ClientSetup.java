package dev.local.elytraflightfx.client;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public final class ClientSetup {

    public static void init() {
        
        MinecraftForge.EVENT_BUS.register(new Throttle());
        MinecraftForge.EVENT_BUS.register(new ClientFxHandler());
        MinecraftForge.EVENT_BUS.register(new FovHandler());
        MinecraftForge.EVENT_BUS.register(new CameraHandler());
        MinecraftForge.EVENT_BUS.register(new PostFxHandler());
        MinecraftForge.EVENT_BUS.register(new DabrBoost());
        MinecraftForge.EVENT_BUS.register(new HudRenderer());
        MinecraftForge.EVENT_BUS.register(new TerrainLoadOverlay());
        MinecraftForge.EVENT_BUS.register(new PreloadMarkerRenderer());
        MinecraftForge.EVENT_BUS.register(new ContrailRenderer());
        
        
        
        MinecraftForge.EVENT_BUS.register(new SelfModelFallback());
        MinecraftForge.EVENT_BUS.register(new CameraController());
        MinecraftForge.EVENT_BUS.register(new FlightFeel());
        MinecraftForge.EVENT_BUS.register(new RealisticFlight());
        MinecraftForge.EVENT_BUS.register(new SafeLanding());
        MinecraftForge.EVENT_BUS.register(new ChunkSkip());
        MinecraftForge.EVENT_BUS.register(new FlightResume());
        MinecraftForge.EVENT_BUS.register(new XaeroTrackedFeed());
        MinecraftForge.EVENT_BUS.register(new MachProbe());
        MinecraftForge.EVENT_BUS.register(new ElytraSoundMute());
        MinecraftForge.EVENT_BUS.register(new CruiseEdgeAudio());
        MinecraftForge.EVENT_BUS.register(new SoundPreviews());
        MinecraftForge.EVENT_BUS.register(new RingOverlay());
        
        
        
        MinecraftForge.EVENT_BUS.register(new SpeedLinesOverlay());
        MinecraftForge.EVENT_BUS.register(new RawMeteorRenderer());
        
        
        MinecraftForge.EVENT_BUS.register(new CountdownOverlay());
        MinecraftForge.EVENT_BUS.register(new RawShockwaveRenderer());
        
        
        MinecraftForge.EVENT_BUS.register(new RemoteFxRenderer());
        
        
        MinecraftForge.EVENT_BUS.register(new ChargeOrbRenderer());
        
        
        
        MinecraftForge.EVENT_BUS.register(new AfterburnerFx());
        
        
        MinecraftForge.EVENT_BUS.register(new EffectEditMode());
        
        MinecraftForge.EVENT_BUS.register(new Stage3DarkOverlay());
        MinecraftForge.EVENT_BUS.register(new EffectProbe());
        MinecraftForge.EVENT_BUS.register(new OnboardingHandler());
        MinecraftForge.EVENT_BUS.register(new HudEditorLink());
        MinecraftForge.EVENT_BUS.register(new HudEditorLink());
        MinecraftForge.EVENT_BUS.register(new HudDebugLink());
        MinecraftForge.EVENT_BUS.register(new HudFrameStream());
        MinecraftForge.EVENT_BUS.register(new UiSpecRenderer());
        
        
        MinecraftForge.EVENT_BUS.register(new VanillaHudRenderer());
        
        MinecraftForge.EVENT_BUS.register(new ControlPanelKey());
        MinecraftForge.EVENT_BUS.register(new SurvivalReporter());
        
        
        MinecraftForge.EVENT_BUS.register(new HeatAlarm());
        MinecraftForge.EVENT_BUS.register(new VoiceCallout());
        MinecraftForge.EVENT_BUS.register(new SpeedLock());
        
        MinecraftForge.EVENT_BUS.register(new FlightLimbAnim());
        MinecraftForge.EVENT_BUS.register(new BorderDash());
        
        
        MinecraftForge.EVENT_BUS.register(new Milestones());
        
        MinecraftForge.EVENT_BUS.register(new HoverMining());

        
        
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ControlPanelKey::registerKey);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(MsdfFont::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudRing::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudShape::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudStick::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudOd::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudStageFx::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudAttitude::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudFuel::onRegisterShaders);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HudFpm::onRegisterShaders);
        
        FMLJavaModLoadingContext.get().getModEventBus().addListener(PanelRing::onRegisterShaders);

        
        
    }

    private ClientSetup() {
    }
}
