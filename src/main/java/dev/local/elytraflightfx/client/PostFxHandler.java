package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.AbstractUniform;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.List;















public class PostFxHandler {

    private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
    private static final ResourceLocation CHAIN =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "shaders/post/sonic_boom.json");

    private PostChain chain;
    private boolean failed;
    private int lastWidth = -1;
    private int lastHeight = -1;
    private static Field passesField;

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ControlPanelScreen.isOpen()) {
            return;
        }

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (failed || !cfgBool(FxConfig.ENABLE_POST_FX, true)) {
            return;
        }

        boolean active = ClientFxHandler.isOverStart();
        float secondsSinceBoom = ClientFxHandler.getSecondsSinceBoom();
        boolean boomPhase = secondsSinceBoom >= 0.0F && secondsSinceBoom < 1.2F;
        
        
        boolean charging = ClientFxHandler.getChargeProgress() > 0.001F;

        if (!active && !boomPhase && !charging) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        try {
            int width = mc.getWindow().getWidth();
            int height = mc.getWindow().getHeight();

            if (chain == null) {
                RenderTarget main = mc.getMainRenderTarget();
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main, CHAIN);
                chain.resize(width, height);
                lastWidth = width;
                lastHeight = height;
                LOG.info("[projectmach] sonic_boom post chain loaded");
            } else if (width != lastWidth || height != lastHeight) {
                chain.resize(width, height);
                lastWidth = width;
                lastHeight = height;
            }

            float intensity = Math.min(1.0F, Math.max(0.0F, ClientFxHandler.getIntensity()));
            float throttle = active ? 0.6F + 0.4F * intensity : 0.0F;
            float ripple = secondsSinceBoom < 0.0F ? 2.0F : Math.min(2.0F, secondsSinceBoom);

            
            
            
            float charge = ClientFxHandler.getChargeProgress();
            float chargeShake = charge * charge * 0.85F * (float) cfgDouble(FxConfig.CHARGE_SHAKE, 1.0D);
            float boomShake = secondsSinceBoom < 0.0F ? 0.0F : Math.max(0.0F, 1.0F - secondsSinceBoom * 3.0F);
            float takeoff = Math.max(chargeShake, boomShake);

            float time = mc.level.getGameTime() * 0.05F;

            
            
            
            
            int stage = DabrBoost.getStage();
            float shakeScale = 1.0F;
            if (cfgBool(FxConfig.ENABLE_SHAKE, true)) {
                double defaultTop;
                double configuredTop;
                float stageBias;
                if (stage == DabrBoost.STAGE1) {
                    defaultTop = 0.50D;
                    configuredTop = cfgDouble(FxConfig.PUSH_BUZZ_DEG, defaultTop);
                    stageBias = 0.85F;
                } else if (stage == DabrBoost.STAGE2) {
                    defaultTop = 0.83D;
                    configuredTop = cfgDouble(FxConfig.MAX_BUZZ_DEG, defaultTop);
                    stageBias = 1.0F;
                } else {
                    defaultTop = 1.60D;
                    configuredTop = cfgDouble(FxConfig.OVERDRIVE_BUZZ_DEG, defaultTop);
                    stageBias = 1.0F;
                }
                double ratio = defaultTop > 1.0E-4D ? configuredTop / defaultTop : 1.0D;
                shakeScale = (float) (stageBias * Math.max(0.0D, ratio));
                if (stage >= DabrBoost.STAGE3 && !ClientFxHandler.odShakeEnabled()) {
                    
                    
                    shakeScale = 0.0F;
                }
            } else {
                shakeScale = 0.0F;
            }
            applyUniforms(throttle, ripple, takeoff, time, shakeScale);
            chain.process(event.getPartialTick());

            
            
            mc.getMainRenderTarget().bindWrite(true);
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[projectmach] sonic_boom post fx disabled: {}", t.toString());
        }
    }

    private void applyUniforms(float throttle, float ripple, float takeoff, float time, float shakeScale) {
        List<PostPass> passes = findPasses();
        if (passes == null) {
            return;
        }
        for (PostPass pass : passes) {
            if (!"efx_sonic_boom".equals(pass.getName())) {
                continue;
            }
            EffectInstance effect = pass.getEffect();
            if (effect == null) {
                continue;
            }
            set(effect, "Throttle", throttle);
            set(effect, "RippleTime", ripple);
            set(effect, "Time", time);
            set(effect, "TakeoffShake", takeoff);
            set(effect, "ShakeScale", shakeScale);
        }
    }

    @SuppressWarnings("unchecked")
    private List<PostPass> findPasses() {
        try {
            if (passesField == null) {
                for (Field field : PostChain.class.getDeclaredFields()) {
                    if (!List.class.isAssignableFrom(field.getType())) {
                        continue;
                    }
                    field.setAccessible(true);
                    Object value = field.get(chain);
                    if (value instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof PostPass) {
                        passesField = field;
                        LOG.info("[projectmach] post chain passes field resolved: {}", field.getName());
                        break;
                    }
                }
            }
            if (passesField == null) {
                return null;
            }
            return (List<PostPass>) passesField.get(chain);
        } catch (Throwable t) {
            LOG.warn("[projectmach] could not read post chain passes: {}", t.toString());
            return null;
        }
    }

    private static void set(EffectInstance effect, String name, float value) {
        AbstractUniform uniform = effect.safeGetUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static boolean cfgBool(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    private static double cfgDouble(ForgeConfigSpec.DoubleValue value, double fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }
}
