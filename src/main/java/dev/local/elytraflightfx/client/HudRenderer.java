package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;















public class HudRenderer {

    private static final double KMH_PER_BLOCK_PER_TICK = 72.0D;
    private static final double MACH_PER_BLOCK_PER_TICK = 20.0D / 343.0D;

    
    public static double kmhPerBlockTick() {
        return KMH_PER_BLOCK_PER_TICK;
    }

    public static double machPerBlockTick() {
        return MACH_PER_BLOCK_PER_TICK;
    }

    
    private static final int COLUMN_SPACING = 130;
    private static final float BIG_SCALE = 1.60F;
    private static final float UNIT_SCALE = 0.80F;
    private static final float SMALL_SCALE = 0.80F;
    
    private static final int SMALL_ROW = 23;
    private static final int BAR_WIDTH = 170;
    private static final float TAG_SCALE = 0.62F;

    
    private static int colorBig() { return 0xFF000000 | dev.local.elytraflightfx.FxTheme.text(); }
    private static int colorSmall() { return 0xFF000000 | dev.local.elytraflightfx.FxTheme.textDim(); }
    
    private static int colorBlinkA() { return 0xFFFFFFFF; }
    private static int colorBlinkB() { return 0xFF000000 | dev.local.elytraflightfx.FxTheme.text(); }

    
    private static final String STAGE_HOVER = "\u60ac\u505c";
    private static final String STAGE_CRUISE = "\u5de1\u7a7a";
    private static final String STAGE_PUSH = "\u63a8\u8fdb";
    private static final String STAGE_MAX = "\u6781\u9650\u63a8\u8fdb";
    private static final String STAGE_OVERDRIVE = "\u8d85\u9650\u63a8\u8fdb";
    private static final String LABEL_CHUNK = "\u533a\u5757\u672a\u52a0\u8f7d";

    







    private static Vec3 lastSamplePos;
    private static long lastSampleTick = -1L;
    private static double measuredSpeed;
    private static double measuredVertical;

    @SubscribeEvent
    public void sampleSpeed(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            lastSamplePos = null;
            measuredSpeed = 0.0D;
            return;
        }
        Vec3 pos = player.position();
        long now = mc.level.getGameTime();
        if (lastSamplePos != null && now == lastSampleTick + 1L) {
            double moved = pos.distanceTo(lastSamplePos);
            
            
            
            double teleportLimit = BorderDash.isActive()
                    ? 5.0E6D                                        
                    : Math.max(2000.0D,
                    FxConfig.SPEC.isLoaded() ? FxConfig.ABSOLUTE_SPEED_LIMIT.get() * 10.0D : 2000.0D);
            if (moved < teleportLimit) {
                measuredSpeed = moved;
                measuredVertical = pos.y - lastSamplePos.y;
            }
        }
        lastSamplePos = pos;
        lastSampleTick = now;
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (UiSpecRenderer.enabled || UiSpecRenderer.suspended) {
            return; 
        }
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        
        if (CountdownOverlay.impactActive()) {
            return;
        }
        if (!cfgBool(FxConfig.ENABLE_HUD, true)) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator()) {
            return;
        }
        
        
        
        boolean debugHud = HudDebugLink.active();
        if (!ElytraPhysics.wearingUnit(player) && !debugHud) {
            return;
        }

        int stage = debugHud ? HudDebugLink.stage() : DabrBoost.getStage();
        if (!debugHud && stage == DabrBoost.OFF && cfgBool(FxConfig.HUD_ONLY_IN_OVERDRIVE, true)) {
            return;
        }

        Vec3 motion = player.getDeltaMovement();
        
        
        double blocksPerTick = debugHud ? HudDebugLink.speedKmh() / KMH_PER_BLOCK_PER_TICK : measuredSpeed;
        double kmh = blocksPerTick * KMH_PER_BLOCK_PER_TICK;
        double mach = blocksPerTick * MACH_PER_BLOCK_PER_TICK;

        String stageLabel;
        if (!(debugHud ? HudDebugLink.fallFlying() : player.isFallFlying())) {
            stageLabel = en("HOVER", STAGE_HOVER);
        } else {
            stageLabel = switch (stage) {
                case DabrBoost.STAGE3 -> en("OVERDRIVE", STAGE_OVERDRIVE);
                case DabrBoost.STAGE2 -> en("MAX", STAGE_MAX);
                case DabrBoost.STAGE1 -> en("PUSH", STAGE_PUSH);
                default -> en("CRUISE", STAGE_CRUISE);
            };
        }

        double altitude = debugHud ? HudDebugLink.altitude() : player.getY();

        double time = (mc.level == null ? 0L : mc.level.getGameTime()) + event.getPartialTick();
        
        
        boolean blink = stage >= DabrBoost.STAGE3 && cfgBool(FxConfig.HUD_BLINK, true);
        int color = blink
                ? (((int) (time / 2.0D) & 1) == 0 ? colorBlinkA() : colorBlinkB())
                : baseColor(stage);
        int smallColor = blink ? color : colorSmall();

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();
        HudLayout.ensureLoaded(screenWidth, screenHeight);
        HudLayout.reloadIfChanged();

        int cx = screenWidth / 2 + cfgInt(FxConfig.HUD_X, 0);
        int baseY = screenHeight - 96 + cfgInt(FxConfig.HUD_Y, 0);
        int smallY = baseY + SMALL_ROW;

        
        
        
        int chargeX = 100;
        int chargeY = screenHeight / 2;
        if (HudLayout.visible(HudLayout.Element.CHARGE)) {
            HudLayout.push(graphics, HudLayout.Element.CHARGE, chargeX, chargeY, true);
            if (debugHud) {
                drawDebugCharge(graphics, font, chargeX, chargeY, time);
            } else {
                drawOverheatStatus(graphics, font, chargeX, chargeY, time);
            }
            HudLayout.pop(graphics);
        }

        
        if (HudLayout.visible(HudLayout.Element.SPEED)) {
            HudLayout.push(graphics, HudLayout.Element.SPEED, cx - COLUMN_SPACING - 100, baseY + 10, true);

        int leftAnchor = cx - COLUMN_SPACING;
        
        
        String speedText = String.format("%.0f", FxConfig.displaySpeed(kmh));
        String speedUnit = FxConfig.speedUnitLabel();
        int speedWidth = measure(font, speedText, BIG_SCALE);
        int unitWidth = measure(font, speedUnit, UNIT_SCALE);
        int speedStart = leftAnchor - speedWidth - 3 - unitWidth;
        drawScaled(graphics, font, speedText, speedStart, baseY, BIG_SCALE, color);
        drawScaled(graphics, font, speedUnit,
                speedStart + speedWidth + 3,
                baseY + Math.round(font.lineHeight * BIG_SCALE) - Math.round(font.lineHeight * UNIT_SCALE),
                UNIT_SCALE, smallColor);
        String machText = String.format("M %.2f", mach);
        drawScaled(graphics, font, machText, leftAnchor - measure(font, machText, SMALL_SCALE),
                smallY, SMALL_SCALE, smallColor);

            HudLayout.pop(graphics);
        }

        
        
        
        

        if (HudLayout.visible(HudLayout.Element.CHUNK)) {
            HudLayout.push(graphics, HudLayout.Element.CHUNK, cx, smallY + 8, true);
        
        
        
        String chunkLabel = null;
        String chunkSubLabel = null;
        float chunkAlpha = 1.0F;
        if (debugHud) {
            String debugChunk = HudDebugLink.chunk();
            switch (debugChunk) {
                case "skipping" -> {
                    chunkLabel = en("CHUNK SKIPPING", "\u533a\u5757\u8df3\u8dc3\u4e2d");
                    chunkSubLabel = en("LOD CONTACT OR HOVER LOADS", "\u649e\u5230LOD\u6216\u60ac\u6d6e\u5373\u52a0\u8f7d");
                    chunkAlpha = 0.06F + 0.94F * (0.5F + 0.5F * (float) Math.sin(time * 0.50D));
                }
                case "fallback" -> {
                    chunkLabel = en("GROUND CONTACT", "\u5df2\u89e6\u5e95");
                    chunkSubLabel = en("LOADING CHUNKS", "\u52a0\u8f7d\u533a\u5757\u4e2d");
                }
                case "terrain" -> {
                    chunkLabel = en("CHUNK LOADING", "\u533a\u5757\u52a0\u8f7d\u4e2d");
                }
                default -> {
                }
            }
        } else if (ChunkSkip.isSkipping()) {
            chunkLabel = en("CHUNK SKIPPING", "\u533a\u5757\u8df3\u8dc3\u4e2d");
            
            
            chunkSubLabel = en("LOD CONTACT OR HOVER LOADS", "\u649e\u5230LOD\u6216\u60ac\u6d6e\u5373\u52a0\u8f7d");
            
            chunkAlpha = 0.06F + 0.94F * (0.5F + 0.5F * (float) Math.sin(time * 0.50D));
        } else if (ChunkSkip.isSurfaceTpPending()) {
            
            
            chunkLabel = en("TP RESCUE", "\u4f20\u9001\u6551\u63f4\u4e2d");
            chunkSubLabel = en("WAITING FOR SURFACE", "\u7b49\u5f85\u670d\u52a1\u5668\u5b9a\u4f4d\u5730\u8868");
        } else if (ChunkSkip.isFallbackLoading()) {
            chunkLabel = en("GROUND CONTACT", "\u5df2\u89e6\u5e95");
            chunkSubLabel = en("LOADING CHUNKS", "\u52a0\u8f7d\u533a\u5757\u4e2d");
        } else if (ChunkSkip.isLandingCountdownActive() || ChunkSkip.isTerrainLoading()) {
            chunkLabel = en("CHUNK LOADING", "\u533a\u5757\u52a0\u8f7d\u4e2d");
        }
        if (chunkLabel != null) {
            int alpha = (int) (255.0F * Math.max(0.0F, Math.min(1.0F, chunkAlpha)));
            drawScaled(graphics, font, chunkLabel,
                    cx - measure(font, chunkLabel, SMALL_SCALE) / 2, smallY, SMALL_SCALE,
                    (alpha << 24) | 0x00FFFFFF);
            if (chunkSubLabel != null) {
                float subScale = SMALL_SCALE * 0.90F;
                int subY = smallY + Math.round(font.lineHeight * SMALL_SCALE) + 1;
                int subAlpha = (int) ((alpha & 0xFF) * 0.85F);
                drawScaled(graphics, font, chunkSubLabel,
                        cx - measure(font, chunkSubLabel, subScale) / 2, subY, subScale,
                        (subAlpha << 24) | 0x00FFFFFF);
            }
        }
            HudLayout.pop(graphics);
        }

        if (HudLayout.visible(HudLayout.Element.ALTITUDE)) {
            HudLayout.push(graphics, HudLayout.Element.ALTITUDE, cx + COLUMN_SPACING + 100, baseY + 10, true);

        int rightAnchor = cx + COLUMN_SPACING;
        String altText = String.format("%.0f", altitude);
        int altWidth = drawScaled(graphics, font, altText, rightAnchor, baseY, BIG_SCALE, color);
        float unitScale = 0.90F;
        int unitY = (int) (baseY + font.lineHeight * BIG_SCALE - font.lineHeight * unitScale);
        drawScaled(graphics, font, "m", rightAnchor + altWidth + 3, unitY, unitScale, smallColor);
        drawScaled(graphics, font, "STG " + stageLabel, rightAnchor, smallY, SMALL_SCALE, smallColor);

            HudLayout.pop(graphics);
        }

        
        
        lastBarX = cx;
        lastBarY = smallY + Math.round(font.lineHeight * SMALL_SCALE) + 5;
        lastBarWidth = BAR_WIDTH;

        
        if (HudLayout.visible(HudLayout.Element.ALTITUDE)) {
            HudLayout.push(graphics, HudLayout.Element.ALTITUDE, cx + COLUMN_SPACING + 100, baseY + 10, true);
            int rightAnchor = cx + COLUMN_SPACING;
            double vertical = debugHud ? HudDebugLink.vertical() : measuredVertical;
            int arrowX = rightAnchor - 14;
            int arrowY = baseY + 2;
            if (vertical > 0.02D) {
                drawArrow(graphics, arrowX, arrowY, true, color);
            } else if (vertical < -0.02D) {
                drawArrow(graphics, arrowX, arrowY, false, color);
            } else {
                graphics.fill(arrowX, arrowY + 4, arrowX + 7, arrowY + 6, color);
            }
            HudLayout.pop(graphics);
        }    }

    
    private static int lastBarX;
    private static int lastBarY;
    private static int lastBarWidth;
    private static float statusOpen;
    private static long statusFrameNanos;
    private static float chargeVis;
    private static boolean wasCharging;
    private static final float PILL_OPEN = 0.07F;

    
    private static final int[] FONT_SIZES = {12, 20, 30, 40, 60};
    private static final ResourceLocation[] FONTS = new ResourceLocation[FONT_SIZES.length];
    private static final ResourceLocation[] CJK_FONTS = new ResourceLocation[FONT_SIZES.length];

    static {
        for (int i = 0; i < FONT_SIZES.length; i++) {
            FONTS[i] = new ResourceLocation("projectmach", "hud_michroma_" + FONT_SIZES[i]);
            CJK_FONTS[i] = new ResourceLocation("projectmach", "cjk_noto_" + FONT_SIZES[i]);
        }
    }
    public static int chargeBarX() {
        return lastBarX;
    }

    public static int chargeBarY() {
        return lastBarY;
    }

    public static int chargeBarWidth() {
        return lastBarWidth;
    }

    private static void drawOverheatStatus(GuiGraphics graphics, Font font, int cx, int y, double time) {
        int tagColour;
        String tag;
        double pulse;
        int alpha;
        boolean charging = Stage3Sequence.getState() == 1;
        boolean alarm = HeatAlarm.active();
        boolean overdrive = DabrBoost.getStage() == 3 && Stage3Sequence.isBurning();
        int cooldown = Math.max(0, DabrBoost.getCooldownTicks());
        if (alarm) {
            pulse = 0.5D + 0.5D * Math.abs(Math.sin(time * 2.2D));
            alpha = (int) (255.0D * (0.45D + 0.55D * pulse));
            tag = en("OVERHEAT", "\u8fc7\u70ed");
            tagColour = alpha << 24 | 0xFF3B2E;
        } else if (overdrive) {
            pulse = 0.5D + 0.5D * Math.abs(Math.sin(time * 1.4D));
            alpha = (int) (255.0D * (0.55D + 0.45D * pulse));
            tag = en("OVERDRIVE", STAGE_OVERDRIVE);
            tagColour = alpha << 24 | 0xEAF6FF;
        } else if (charging) {
            tag = en("CHARGING", "\u5145\u80fd");
            tagColour = 0xFF9CD8FF;
        } else if (cooldown > 0) {
            tag = en("COOLDOWN", "\u51b7\u5374");
            tagColour = 0xFF6E8FA0;
        } else {
            tag = en("READY", "\u5c31\u7eea");
            tagColour = 0xFF7FBFDF;
        }
        drawScaled(graphics, font, tag, cx - measure(font, tag, 0.62F) / 2, y - 10, 0.62F, tagColour);
        int halfMax = 85;
        if (!charging) {
            wasCharging = false;
        }
        boolean resting = !charging && !overdrive && cooldown <= 0;
        float targetOpen = resting ? PILL_OPEN : 1.0F;
        long nowNanos = System.nanoTime();
        float statusDt = statusFrameNanos == 0L ? 0.016F : Math.min(0.1F, (nowNanos - statusFrameNanos) / 1.0E9F);
        statusFrameNanos = nowNanos;
        statusOpen += (targetOpen - statusOpen) * Math.min(1.0F, statusDt * 9.0F);
        int openHalf = Math.max(5, Math.round(halfMax * statusOpen));
        if (resting) {
            float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float) Math.sin(time * 0.25D));
            drawPill(graphics, cx, y, 6, (int) (255.0F * blink) << 24 | 0xFFFFFF);
            return;
        }
        if (alarm) {
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, 0x44202020);
            pulse = 0.5D + 0.5D * Math.abs(Math.sin(time * 2.2D));
            alpha = (int) (255.0D * (0.45D + 0.55D * pulse));
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 0xFF3B2E);
            return;
        }
        if (overdrive) {
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, 0x44202020);
            pulse = 0.5D + 0.5D * Math.abs(Math.sin(time * 1.4D));
            alpha = (int) (255.0D * (0.55D + 0.45D * pulse));
            graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, alpha << 24 | 0xEAF6FF);
            return;
        }
        if (charging) {
            int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
            float targetCharge = 1.0F - Math.min(1.0F, (float) Stage3Sequence.countdownTicksLeft() / (float) total);
            if (!wasCharging) {
                chargeVis = 0.0F;
                wasCharging = true;
            }
            chargeVis += (targetCharge - chargeVis) * Math.min(1.0F, statusDt * 14.0F);
            graphics.fill(cx - openHalf, y - 1, cx + openHalf, y, 0x88A8D8FF);
            graphics.fill(cx - openHalf, y + 2, cx + openHalf, y + 3, 0x88A8D8FF);
            int half = Math.round(openHalf * chargeVis);
            if (half > 0) {
                graphics.fill(cx - half, y, cx + half, y + 2, 0xFFBFE7FF);
            }
            return;
        }
        int total = (int) Math.max(1L, cooldownTotalTicks());
        graphics.fill(cx - openHalf, y - 1, cx + openHalf, y, 0x88A8D8FF);
        graphics.fill(cx - openHalf, y + 2, cx + openHalf, y + 3, 0x88A8D8FF);
        int half = Math.round(openHalf * Math.min(1.0F, (float) cooldown / (float) total));
        if (half > 0) {
            float pulseCooldown = 0.55F + 0.45F * Math.abs((float) Math.sin(time * 0.22D));
            int alphaCooldown = (int) (255.0F * pulseCooldown);
            graphics.fill(cx - half, y, cx + half, y + 2, alphaCooldown << 24 | 0x7FB0FF);
        }
        if (openHalf <= 7) {
            float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float) Math.sin(time * 0.25D));
            drawPill(graphics, cx, y, 6, (int) (255.0F * blink) << 24 | 0xFFFFFF);
        }
    }

    
    private static void drawDebugCharge(GuiGraphics graphics, Font font, int cx, int y, double time) {
        String state = HudDebugLink.charge();
        String tag = switch (state) {
            case "charging" -> en("CHARGING", "\u5145\u80fd");
            case "cooldown" -> en("COOLDOWN", "\u51b7\u5374");
            case "overheat" -> en("OVERHEAT", "\u8fc7\u70ed");
            case "overdrive" -> en("OVERDRIVE", STAGE_OVERDRIVE);
            default -> en("READY", "\u5c31\u7eea");
        };
        int tagColour = switch (state) {
            case "overheat" -> 0xFFFF3B2E;
            case "cooldown" -> 0xFF6E8FA0;
            case "overdrive" -> 0xFFEAF6FF;
            default -> 0xFF9CD8FF;
        };
        drawScaled(graphics, font, tag, cx - measure(font, tag, 0.62F) / 2, y - 10, 0.62F, tagColour);
        int halfMax = 85;
        float pulse = 0.5F + 0.5F * Math.abs((float) Math.sin(time * 1.4D));
        int alpha = (int) (255.0F * (0.55F + 0.45F * pulse));
        switch (state) {
            case "charging" -> {
                float fill = (float) (0.5D + 0.5D * Math.sin(time * 0.9D));
                graphics.fill(cx - halfMax, y - 1, cx + halfMax, y, 0x88A8D8FF);
                graphics.fill(cx - halfMax, y + 2, cx + halfMax, y + 3, 0x88A8D8FF);
                int half = Math.round(halfMax * fill);
                graphics.fill(cx - half, y, cx + half, y + 2, 0xFFBFE7FF);
            }
            case "cooldown" -> {
                graphics.fill(cx - halfMax, y - 1, cx + halfMax, y, 0x88A8D8FF);
                graphics.fill(cx - halfMax, y + 2, cx + halfMax, y + 3, 0x88A8D8FF);
                int half = Math.round(halfMax * 0.55F);
                graphics.fill(cx - half, y, cx + half, y + 2, (alpha << 24) | 0x7FB0FF);
            }
            case "overheat" -> graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, (alpha << 24) | 0xFF3B2E);
            case "overdrive" -> graphics.fill(cx - halfMax, y, cx + halfMax, y + 2, (alpha << 24) | 0xEAF6FF);
            default -> {
                float blink = 0.45F + 0.55F * (0.5F + 0.5F * (float) Math.sin(time * 0.25D));
                drawPill(graphics, cx, y, 6, (int) (255.0F * blink) << 24 | 0xFFFFFF);
            }
        }
    }
    private static void drawPill(GuiGraphics graphics, int cx, int y, int halfWidth, int colour) {
        graphics.fill(cx - halfWidth, y, cx + halfWidth, y + 2, colour);
        graphics.fill(cx - halfWidth + 1, y - 1, cx + halfWidth - 1, y + 3, colour);
    }

    private static long cooldownTotalTicks() {
        return FxConfig.SPEC.isLoaded() ? Math.max(1, FxConfig.STAGE3_COOLDOWN.get()) : 400L;
    }
    
    private static void drawArrow(GuiGraphics graphics, int x, int bottomY, boolean up, int colour) {
        
        int glow = (colour >>> 24 & 0xFF) / 3;
        int glowColour = (glow << 24) | (0x38BDF8);
        int cx = x + 3;
        if (up) {
            line(graphics, cx - 3, bottomY + 7, cx, bottomY + 1, 3, glowColour);
            line(graphics, cx, bottomY + 1, cx + 3, bottomY + 7, 3, glowColour);
            line(graphics, cx - 3, bottomY + 7, cx, bottomY + 1, 1, colour);
            line(graphics, cx, bottomY + 1, cx + 3, bottomY + 7, 1, colour);
        } else {
            line(graphics, cx - 3, bottomY + 1, cx, bottomY + 7, 3, glowColour);
            line(graphics, cx, bottomY + 7, cx + 3, bottomY + 1, 3, glowColour);
            line(graphics, cx - 3, bottomY + 1, cx, bottomY + 7, 1, colour);
            line(graphics, cx, bottomY + 7, cx + 3, bottomY + 1, 1, colour);
        }
    }

    
    private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int thickness, int colour) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int half = thickness / 2;
        while (true) {
            graphics.fill(x0 - half, y0 - half, x0 - half + thickness, y0 - half + thickness, colour);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = err * 2;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }
    private static int fontIndexFor(float targetScreenPx) {
        int best = 0;
        float bestDiff = Float.MAX_VALUE;
        for (int i = 0; i < FONT_SIZES.length; i++) {
            float diff = Math.abs(FONT_SIZES[i] - targetScreenPx);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return best;
    }

    
    public static int drawScaled(GuiGraphics graphics, Font font, String text, int x, int y,
                                  float scale, int color) {
        int guiScale = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        int offset = 0;
        int i = 0;
        while (i < text.length()) {
            boolean ascii = text.charAt(i) < 128;
            int start = i;
            while (i < text.length() && (text.charAt(i) < 128) == ascii) {
                i++;
            }
            String run = text.substring(start, i);
            if (ascii) {
                int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
                ResourceLocation fontId = FONTS[index];
                float runScale = (8.0F * scale) / FONT_SIZES[index];
                Component component = Component.literal(run).withStyle(style -> style.withFont(fontId));
                graphics.pose().pushPose();
                graphics.pose().scale(runScale, runScale, 1.0F);
                graphics.drawString(font, component, Math.round(offset / runScale), 0, color, false);
                graphics.pose().popPose();
                offset += Math.round(font.width(component) * runScale);
                        } else {
                int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
                ResourceLocation cjkId = CJK_FONTS[index];
                float runScale = (8.0F * scale) / FONT_SIZES[index];
                Component component = Component.literal(run).withStyle(style -> style.withFont(cjkId));
                graphics.pose().pushPose();
                graphics.pose().scale(runScale, runScale, 1.0F);
                graphics.drawString(font, component, Math.round(offset / runScale), 0, color, false);
                graphics.pose().popPose();
                offset += Math.round(font.width(component) * runScale);
            }
        }
        graphics.pose().popPose();
        return offset;
    }

    public static int measure(Font font, String text, float scale) {
        int guiScale = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        int total = 0;
        int i = 0;
        while (i < text.length()) {
            boolean ascii = text.charAt(i) < 128;
            int start = i;
            while (i < text.length() && (text.charAt(i) < 128) == ascii) {
                i++;
            }
            String run = text.substring(start, i);
            if (ascii) {
                int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
                float runScale = (8.0F * scale) / FONT_SIZES[index];
                Component component = Component.literal(run).withStyle(style -> style.withFont(FONTS[index]));
                total += Math.round(font.width(component) * runScale);
                        } else {
                int index = fontIndexFor(Math.max(4.0F, 8.0F * scale * guiScale));
                float runScale = (8.0F * scale) / FONT_SIZES[index];
                Component component = Component.literal(run).withStyle(style -> style.withFont(CJK_FONTS[index]));
                total += Math.round(font.width(component) * runScale);
            }
        }
        return total;
    }

    private static final int[] SPEC_SIZES = {12, 20, 30, 40, 60};
    private static final ResourceLocation[][] SPEC_FONTS = new ResourceLocation[3][5];

    static {
        for (int i = 0; i < SPEC_SIZES.length; i++) {
            SPEC_FONTS[0][i] = new ResourceLocation("projectmach", "hud_michroma_" + SPEC_SIZES[i]);
            SPEC_FONTS[1][i] = new ResourceLocation("projectmach", "f_rajdhani_" + SPEC_SIZES[i]);
            SPEC_FONTS[2][i] = new ResourceLocation("projectmach", "f_ibmplexmono_" + SPEC_SIZES[i]);
        }
    }

    private static int familyIndex(String family) {
        if ("rajdhani".equalsIgnoreCase(family)) return 1;
        if ("ibmplexmono".equalsIgnoreCase(family)) return 2;
        return 0;
    }

    private static int specFontIndexFor(float target) {
        int best = 0; float diff = Float.MAX_VALUE;
        for (int i = 0; i < SPEC_SIZES.length; i++) {
            float d = Math.abs(SPEC_SIZES[i] - target);
            if (d < diff) { diff = d; best = i; }
        }
        return best;
    }

    



    public static int drawScaledFont(GuiGraphics graphics, Font font, String text, int x, int y,
                                     float scale, int color, String family) {
        float size = 8.0F * scale;
        MsdfFont.draw(graphics, text, x, y + size * 0.84F, size, color);
        return Math.round(MsdfFont.width(text, size));
    }

    
    public static void drawHudString(GuiGraphics graphics, String text, int x, int y, int color) {
        float size = 8.0F;
        MsdfFont.draw(graphics, text, x, y + size * 0.84F, size, color);
    }

    public static int measureFont(Font font, String text, float scale, String family) {
        return Math.round(MsdfFont.width(text, 8.0F * scale));
    }

    




    public static double measuredKmh() {
        if (HudDebugLink.active()) {
            return HudDebugLink.speedKmh();
        }
        return measuredSpeed * KMH_PER_BLOCK_PER_TICK;
    }

    public static double measuredVertical() {
        if (HudDebugLink.active()) {
            return HudDebugLink.vertical();
        }
        return measuredVertical;
    }

    public static double measuredMach() {
        if (HudDebugLink.active()) {
            double blocksPerTick = HudDebugLink.speedKmh() / KMH_PER_BLOCK_PER_TICK;
            return blocksPerTick * MACH_PER_BLOCK_PER_TICK;
        }
        return measuredSpeed * MACH_PER_BLOCK_PER_TICK;
    }
    
    private static int baseColor(int stage) {
        return colorBig();
    }

    private static boolean cfgBool(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }

    
    private static boolean hudEnglish() {
        return !FxConfig.SPEC.isLoaded() || FxConfig.HUD_ENGLISH.get();
    }

    
    private static String en(String english, String chinese) {
        return hudEnglish() ? english : chinese;
    }

    private static int cfgInt(ForgeConfigSpec.IntValue value, int fallback) {
        return FxConfig.SPEC.isLoaded() ? value.get() : fallback;
    }
}