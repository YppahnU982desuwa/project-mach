package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;








final class ControlPanelPageTwo {

    private static final float COL_A_X = 14.0F;
    private static final float COL_B_X = 366.0F;
    private static final float COL_W = 340.0F;
    private static final float CONTENT_TOP = 57.0F;
    private static final float ROW_H = 21.0F;
    
    private static final float COMPACT_ROW = 18.0F;
    private static final float BOX_PAD_TOP = 4.0F;
    private static final float HEADER_H = 12.0F;
    private static final float PAD_X = 9.0F;
    private static final float PAD_BOTTOM = 5.0F;

    
    private static final double STICK_MIN = 0.03D;
    private static final double STICK_MAX = 1.0D;
    private static final double STICK_DEFAULT = 0.22D;

    
    private static boolean draggingSlider;
    
    private static java.util.function.DoubleConsumer draggingSetter;
    private static double draggingMin;
    private static double draggingMax = 1.0D;
    private static float sliderLeft;
    private static float sliderWidth;
    



    private static boolean colorOpen;
    
    private static int colorTarget;
    private static int draggingThemeSlider = -1;
    private static float themeSliderLeft;
    private static float themeSliderWidth;
    
    
    
    private static final float[] themeHue = new float[2];
    private static final float[] themeSat = new float[2];
    private static final float[] themeVal = new float[2];
    
    private static final int[] themeApplied = new int[2];
    private static boolean themeFieldsSynced;

    private ControlPanelPageTwo() {
    }

    
    
    private static final float VISIBLE_BOTTOM = 364.0F; 
    private static final float SCROLLBAR_X = 710.0F;
    private static final float SCROLLBAR_W = 4.0F;
    private static float scrollY;
    private static float maxScroll;
    private static boolean scrollDragging;
    private static float scrollGrabOffset = -1.0F;

    static void render(GuiGraphics graphics, List<PanelHit> hits) {
        final float displayTop = CONTENT_TOP;
        final float colorTop = displayTop + boxHeight(7) + 6.0F;
        final float settingsTop = colorTop + boxHeight(0) + 6.0F;
        final float keysTop = settingsTop + boxHeight(1) + 6.0F;
        final float audioTop = CONTENT_TOP;
        float flightTop = keysTop + compactBoxHeight(2) + 6.0F;
        float contentBottom = Math.max(
                Math.max(keysTop + compactBoxHeight(2), flightTop + compactBoxHeight(8)),
                audioTop + compactBoxHeight(15));
        maxScroll = Math.max(0.0F, contentBottom - VISIBLE_BOTTOM);
        scrollY = Math.max(0.0F, Math.min(maxScroll, scrollY));

        int firstHit = hits.size();
        boolean clipped = maxScroll > 0.0F;
        if (clipped) {
            graphics.enableScissor((int) PanelDraw.sx(0.0F), (int) PanelDraw.sy(CONTENT_TOP - 8.0F),
                    (int) PanelDraw.sx(PanelDraw.PANEL_W), (int) PanelDraw.sy(VISIBLE_BOTTOM));
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, -scrollY * PanelDraw.scale(), 0.0F);
        }
        try {
            renderBody(graphics, hits);
        } finally {
            if (clipped) {
                graphics.pose().popPose();
                graphics.disableScissor();
            }
        }
        if (clipped) {
            
            for (int i = firstHit; i < hits.size(); i++) {
                PanelHit hit = hits.get(i);
                hits.set(i, new PanelHit(hit.x(), hit.y() - scrollY, hit.width(), hit.height(), hit.action()));
            }
            drawScrollbar(graphics, hits);
        }
    }

    private static void drawScrollbar(GuiGraphics graphics, List<PanelHit> hits) {
        float trackTop = CONTENT_TOP - 6.0F;
        float trackH = VISIBLE_BOTTOM - trackTop;
        float thumbH = Math.max(30.0F, trackH * (trackH / (trackH + maxScroll)));
        float thumbTop = trackTop + (trackH - thumbH) * (scrollY / maxScroll);
        int track = PanelDraw.vanilla() ? 0xFF2A2A2A : 0x1A0B2A3E;
        int thumb = PanelDraw.vanilla() ? 0xFF8C8C8C : 0xFF5A8FBF;
        PanelDraw.fill(SCROLLBAR_X, trackTop, SCROLLBAR_W, trackH, track);
        PanelDraw.fill(SCROLLBAR_X, thumbTop, SCROLLBAR_W, thumbH, thumb);
        hits.add(new PanelHit(SCROLLBAR_X - 4.0F, trackTop, SCROLLBAR_W + 8.0F, trackH, () -> {
            scrollDragging = true;
        }));
    }

    
    static void scrollBy(double delta) {
        if (maxScroll <= 0.0F) {
            return;
        }
        scrollY = Math.max(0.0F, Math.min(maxScroll, scrollY - (float) delta * 24.0F));
    }

    static boolean isScrollDragging() {
        return scrollDragging;
    }

    static void dragScrollTo(float logicalY) {
        if (maxScroll <= 0.0F) {
            return;
        }
        float trackTop = CONTENT_TOP - 6.0F;
        float trackH = VISIBLE_BOTTOM - trackTop;
        float thumbH = Math.max(30.0F, trackH * (trackH / (trackH + maxScroll)));
        float travel = Math.max(1.0F, trackH - thumbH);
        float ratio = (logicalY - trackTop - thumbH * 0.5F) / travel;
        scrollY = Math.max(0.0F, Math.min(maxScroll, ratio * maxScroll));
    }

    static void releaseScroll() {
        scrollDragging = false;
    }

    private static void renderBody(GuiGraphics graphics, List<PanelHit> hits) {
        
        final float displayTop = CONTENT_TOP;
        final float colorTop = displayTop + boxHeight(7) + 6.0F;
        final float settingsTop = colorTop + boxHeight(0) + 6.0F;
        final float audioTop = CONTENT_TOP;
        final float keysTop = settingsTop + boxHeight(1) + 6.0F;

        if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.02F, 0.18F), 8.0F)) {
            box(COL_A_X, displayTop, COL_W, boxHeight(7), "display");
            final float rowTop = displayTop + boxRowStart();
            row(COL_A_X, COL_W, rowTop, "hud", null,
                    painters -> toggle(COL_A_X + COL_W - PAD_X, rowTop, FxConfig.ENABLE_HUD.get(), true, hits,
                            () -> setBoolean(FxConfig.ENABLE_HUD, !FxConfig.ENABLE_HUD.get())));
            row(COL_A_X, COL_W, rowTop + ROW_H, "hideHand", null,
                    painters -> toggle(COL_A_X + COL_W - PAD_X, rowTop + ROW_H,
                            FxConfig.HIDE_HAND_FIRST_PERSON.get(), true, hits,
                            () -> setBoolean(FxConfig.HIDE_HAND_FIRST_PERSON,
                                    !FxConfig.HIDE_HAND_FIRST_PERSON.get())));
            row(COL_A_X, COL_W, rowTop + 2.0F * ROW_H, "unit", null,
                    painters -> segmented(COL_A_X + COL_W - PAD_X, rowTop + 2.0F * ROW_H,
                            new String[]{"KPH", "MPH", "M/S"}, FxConfig.usingMps() ? 2
                                    : FxConfig.usingMph() ? 1 : 0, hits, index -> {
                                FxConfig.setValue(FxConfig.SPEED_UNIT, index == 2
                                        ? FxConfig.SpeedUnit.MPS
                                        : index == 1 ? FxConfig.SpeedUnit.MPH : FxConfig.SpeedUnit.KPH);
                                FxConfig.saveClient();
                            }));
            row(COL_A_X, COL_W, rowTop + 3.0F * ROW_H, "jetpack", null,
                    painters -> toggle(COL_A_X + COL_W - PAD_X, rowTop + 3.0F * ROW_H,
                            FxConfig.JETPACK_ENABLED.get(), true, hits,
                            () -> setBoolean(FxConfig.JETPACK_ENABLED, !FxConfig.JETPACK_ENABLED.get())));
            row(COL_A_X, COL_W, rowTop + 4.0F * ROW_H, "contrail", null,
                    painters -> toggle(COL_A_X + COL_W - PAD_X, rowTop + 4.0F * ROW_H,
                            FxConfig.ENABLE_CONTRAIL.get(), true, hits,
                            () -> setBoolean(FxConfig.ENABLE_CONTRAIL, !FxConfig.ENABLE_CONTRAIL.get())));
            
            
            
            
            
            
            
            row(COL_A_X, COL_W, rowTop + 5.0F * ROW_H, "chunkSkip", null,
                    painters -> {
                        Minecraft mc = Minecraft.getInstance();
                        boolean on = mc.level != null && FxConfig.chunkSkipEnabled(mc.level);
                        toggle(COL_A_X + COL_W - PAD_X, rowTop + 5.0F * ROW_H, on, true, hits, () -> {
                            Minecraft current = Minecraft.getInstance();
                            boolean next = current.level == null || !FxConfig.chunkSkipEnabled(current.level);
                            FxConfig.setChunkSkipForAll(next);
                            if (!next && current.player != null && ChunkSkip.isSkipping()) {
                                ServerBridge.current(current).syncPlayer(current.player);
                            }
                        });
                    });
            row(COL_A_X, COL_W, rowTop + 6.0F * ROW_H, "chunkSkipLod", null,
                    painters -> toggle(COL_A_X + COL_W - PAD_X, rowTop + 6.0F * ROW_H,
                            FxConfig.SKIP_SMART_LOD_PROBE.get(), true, hits,
                            () -> setBoolean(FxConfig.SKIP_SMART_LOD_PROBE,
                                    !FxConfig.SKIP_SMART_LOD_PROBE.get())));
            PanelDraw.popBlock();
        }

        if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.10F, 0.18F), 8.0F)) {
            colorBox(COL_A_X, colorTop, COL_W, hits);
            PanelDraw.popBlock();
        }

        if (!colorOpen && PanelDraw.pushBlock(PanelDraw.pageBlock(0.06F, 0.18F), 8.0F)) {
            box(COL_A_X, settingsTop, COL_W, boxHeight(1), "settings");
            final float rowTop = settingsTop + boxRowStart();
            final double stick = FxConfig.MANEUVER_STICK_SENSITIVITY.get();
            final double stickRatio = (STICK_MAX - stick) / (STICK_MAX - STICK_MIN);
            
            PanelDraw.text(labelName("sensitivity"), COL_A_X + PAD_X, rowTop + 13.0F, 6.2F,
                    PanelDraw.INK2, 0.06F);
            slider(COL_A_X, COL_W, rowTop, hits, "sensitivity", stickRatio, 0.0D, 1.0D,
                    String.format("%.0f%%", stickRatio * 100.0D),
                    ratio -> {
                        double cfg = STICK_MAX - ratio * (STICK_MAX - STICK_MIN);
                        FxConfig.setValue(FxConfig.MANEUVER_STICK_SENSITIVITY, cfg);
                        FxConfig.saveClient();
                    }, (STICK_MAX - STICK_DEFAULT) / (STICK_MAX - STICK_MIN));
            PanelDraw.popBlock();

        }

        if (PanelDraw.pushBlock(PanelDraw.pageBlock(0.04F, 0.18F), 8.0F)) {
            box(COL_B_X, audioTop, COL_W, compactBoxHeight(15), "audio", 42.0F);
            previewChip(COL_B_X + COL_W - PAD_X, audioTop, hits);
            final float firstRow = audioTop + boxRowStart();
            volumeRow(COL_B_X, COL_W, firstRow, hits, "volMaster", FxConfig.MASTER_VOLUME.get(), 4.0D,
                    v -> FxConfig.setValue(FxConfig.MASTER_VOLUME, v), SoundPreviews::master);
            volumeRow(COL_B_X, COL_W, firstRow + COMPACT_ROW, hits, "volWindPush",
                    FxConfig.WIND_PUSH_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.WIND_PUSH_VOLUME, v),
                    SoundPreviews::windPush);
            volumeRow(COL_B_X, COL_W, firstRow + 2.0F * COMPACT_ROW, hits, "volWindMax",
                    FxConfig.WIND_MAX_VOLUME_MULT.get(), 4.0D, v -> FxConfig.setValue(FxConfig.WIND_MAX_VOLUME_MULT, v),
                    SoundPreviews::windMax);
            volumeRow(COL_B_X, COL_W, firstRow + 3.0F * COMPACT_ROW, hits, "volWindOd",
                    FxConfig.WIND_OD_VOLUME_MULT.get(), 4.0D, v -> FxConfig.setValue(FxConfig.WIND_OD_VOLUME_MULT, v),
                    SoundPreviews::windOverdrive);
            volumeRow(COL_B_X, COL_W, firstRow + 4.0F * COMPACT_ROW, hits, "volBoostBoom",
                    FxConfig.BOOST_BOOM_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.BOOST_BOOM_VOLUME, v),
                    SoundPreviews::boostBoom);
            volumeRow(COL_B_X, COL_W, firstRow + 5.0F * COMPACT_ROW, hits, "volCrossing",
                    FxConfig.CROSSING_BOOM_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.CROSSING_BOOM_VOLUME, v),
                    SoundPreviews::crossingBoom);
            volumeRow(COL_B_X, COL_W, firstRow + 6.0F * COMPACT_ROW, hits, "voice",
                    FxConfig.VOICE_VOLUME.get(), 6.0D, v -> FxConfig.setValue(FxConfig.VOICE_VOLUME, v),
                    VoiceCallout::previewVoice);
            volumeRow(COL_B_X, COL_W, firstRow + 7.0F * COMPACT_ROW, hits, "alarm",
                    FxConfig.ALARM_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.ALARM_VOLUME, v),
                    HeatAlarm::previewAlarm);
            volumeRow(COL_B_X, COL_W, firstRow + 8.0F * COMPACT_ROW, hits, "cruiseEdge",
                    FxConfig.CRUISE_EDGE_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.CRUISE_EDGE_VOLUME, v),
                    SoundPreviews::cruiseEdge);
            volumeRow(COL_B_X, COL_W, firstRow + 9.0F * COMPACT_ROW, hits, "odBoom",
                    FxConfig.OD_IGNITION_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.OD_IGNITION_VOLUME, v),
                    SoundPreviews::overdriveBoom);
            volumeRow(COL_B_X, COL_W, firstRow + 10.0F * COMPACT_ROW, hits, "cooldown",
                    FxConfig.COOLDOWN_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.COOLDOWN_VOLUME, v),
                    SoundPreviews::cooldown);
            volumeRow(COL_B_X, COL_W, firstRow + 11.0F * COMPACT_ROW, hits, "panel",
                    FxConfig.PANEL_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.PANEL_VOLUME, v),
                    SoundPreviews::panel);
            volumeRow(COL_B_X, COL_W, firstRow + 12.0F * COMPACT_ROW, hits, "engine",
                    FxConfig.ENGINE_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.ENGINE_VOLUME, v),
                    SoundPreviews::engine);
            volumeRow(COL_B_X, COL_W, firstRow + 13.0F * COMPACT_ROW, hits, "jetpackBuild",
                    FxConfig.JETPACK_BUILD_VOLUME.get(), 4.0D, v -> FxConfig.setValue(FxConfig.JETPACK_BUILD_VOLUME, v),
                    SoundPreviews::jetpackBuild);
            row(COL_B_X, COL_W, firstRow + 14.0F * COMPACT_ROW, "sonic", null,
                    painters -> toggle(COL_B_X + COL_W - PAD_X, firstRow + 14.0F * COMPACT_ROW,
                            FxConfig.ENABLE_SOUND.get(), true, hits,
                            () -> setBoolean(FxConfig.ENABLE_SOUND, !FxConfig.ENABLE_SOUND.get())));
            PanelDraw.popBlock();
        }

        if (!colorOpen && PanelDraw.pushBlock(PanelDraw.pageBlock(0.08F, 0.18F), 8.0F)) {
            box(COL_A_X, keysTop, COL_W, compactBoxHeight(2), "keys");
            keyBinds(COL_A_X, keysTop + boxRowStart(), COL_W, hits);
            PanelDraw.popBlock();
        }
        if (!colorOpen && PanelDraw.pushBlock(PanelDraw.pageBlock(0.08F, 0.18F), 8.0F)) {
            float flightTop = keysTop + compactBoxHeight(2) + 6.0F;
            box(COL_A_X, flightTop, COL_W, compactBoxHeight(8), "flight");
            flightBinds(COL_A_X, flightTop + boxRowStart(), COL_W, hits);
            PanelDraw.popBlock();
        }

    }

    
    



    private static void keyBinds(float boxX, float top, float width, List<PanelHit> hits) {
        
        
        float columnWidth = width / 3.0F;
        for (int i = 0; i < MachBinds.FIRST_AXIS_ACTION; i++) {
            final int action = i;
            float x = boxX + (action % 3) * columnWidth;
            float rowTop = top + (action / 3) * COMPACT_ROW;
            PanelDraw.text(MachBinds.name(action), x + PAD_X, rowTop + 13.0F, 6.0F, PanelDraw.INK2, 0.05F);
            String text = MachBinds.describe(action);
            float chipWidth = Math.max(52.0F, PanelDraw.textWidth(text, 5.4F, 0.06F) + 12.0F);
            float chipX = x + columnWidth - PAD_X - chipWidth;
            PanelDraw.box(chipX, rowTop + 2.0F, chipWidth, 15.0F, 0, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
            PanelDraw.textCenter(text, chipX + chipWidth * 0.5F, rowTop + 12.0F, 5.4F,
                    PanelDraw.INK2, 0.06F);
            hits.add(new PanelHit(chipX, rowTop + 2.0F, chipWidth, 15.0F, () -> {
                PanelSounds.click();
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(new KeyBindScreen(action, mc.screen));
            }));
        }
    }

    
    private static final String[] AXIS_MIRROR = {"mousePitch", "mouseRoll", "mouseYaw", "mouseThrottle"};

    



    private static void flightBinds(float boxX, float top, float width, List<PanelHit> hits) {
        for (int axis = 0; axis < 4; axis++) {
            final int a = axis;
            float rowTop = top + axis * 2.0F * COMPACT_ROW;
            PanelDraw.text(axisName(axis), boxX + PAD_X, rowTop + 12.0F, 6.0F, PanelDraw.INK2, 0.05F);
            String spec = mouseAxis(axis);
            char mode = spec.isEmpty() ? ' ' : spec.charAt(spec.length() - 1);
            boolean inverted = spec.startsWith("-");
            float chipW = 18.0F;
            float gap = 3.0F;
            float invertW = 32.0F;
            float total = 3.0F * chipW + 2.0F * gap + 6.0F + invertW;
            float x0 = boxX + width - PAD_X - total;
            PanelDraw.text(PanelText.t("鼠标轴", "MOUSE"), x0 - 44.0F, rowTop + 12.0F, 5.2F,
                    PanelDraw.MUTED, 0.05F);
            char[] modes = {' ', 'X', 'Y'};
            String[] labels = {PanelText.t("无", "OFF"), "X", "Y"};
            for (int i = 0; i < 3; i++) {
                final int choice = i;
                float x = x0 + i * (chipW + gap);
                axisChip(x, rowTop + 2.0F, chipW, labels[i], mode == modes[i], hits, () -> {
                    String next = choice == 0 ? "" : (choice == 1 ? "X" : "Y");
                    if (inverted && choice != 0) {
                        next = "-" + next;
                    }
                    setMouseAxis(a, next);
                });
            }
            float invX = x0 + 3.0F * chipW + 2.0F * gap + 6.0F;
            axisChip(invX, rowTop + 2.0F, invertW, PanelText.t("反转", "INV"), inverted, hits, () -> {
                if (!spec.isEmpty()) {
                    setMouseAxis(a, inverted ? spec.substring(1) : "-" + spec);
                }
            });
            float chipTop = rowTop + COMPACT_ROW + 1.0F;
            float bindW = (width - 2.0F * PAD_X - 6.0F) * 0.5F;
            bindChip(boxX + PAD_X, chipTop, bindW, axisPosAction(axis), axisPosLabel(axis), hits);
            bindChip(boxX + PAD_X + bindW + 6.0F, chipTop, bindW, axisNegAction(axis), axisNegLabel(axis), hits);
        }
    }

    private static void axisChip(float x, float y, float width, String label, boolean selected,
                                 List<PanelHit> hits, Runnable action) {
        boolean hover = PanelDraw.inside(x, y, width, 15.0F);
        PanelDraw.box(x, y, width, 15.0F, 2.0F,
                selected ? PanelDraw.BLUE : (hover ? PanelDraw.PALE : PanelDraw.SURFACE),
                selected ? PanelDraw.BLUE : PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(label, x + width * 0.5F, y + 10.5F, 5.0F,
                selected ? 0xFFFFFFFF : PanelDraw.INK2, 0.04F);
        hits.add(new PanelHit(x, y, width, 15.0F, () -> {
            PanelSounds.click();
            action.run();
        }));
    }

    private static void bindChip(float x, float y, float width, int action, String dir, List<PanelHit> hits) {
        boolean hover = PanelDraw.inside(x, y, width, 15.0F);
        PanelDraw.box(x, y, width, 15.0F, 0, hover ? PanelDraw.PALE : PanelDraw.SURFACE,
                PanelDraw.LINE_BLUE, 1.0F);
        String text = dir + PanelText.t("：", ": ") + MachBinds.describe(action);
        PanelDraw.text(text, x + 6.0F, y + 10.6F, 5.2F, PanelDraw.INK2, 0.04F);
        hits.add(new PanelHit(x, y, width, 15.0F, () -> {
            PanelSounds.click();
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new KeyBindScreen(action, mc.screen));
        }));
    }

    private static String axisName(int axis) {
        return switch (axis) {
            case 0 -> PanelText.t("俯仰", "PITCH");
            case 1 -> PanelText.t("滚转", "ROLL");
            case 2 -> PanelText.t("偏航", "YAW");
            default -> PanelText.t("油门", "THROTTLE");
        };
    }

    private static String axisPosLabel(int axis) {
        return switch (axis) {
            case 0 -> PanelText.t("低头", "NOSE DN");
            case 1 -> PanelText.t("右滚", "ROLL R");
            case 2 -> PanelText.t("左偏", "YAW L");
            default -> PanelText.t("加油", "UP");
        };
    }

    private static String axisNegLabel(int axis) {
        return switch (axis) {
            case 0 -> PanelText.t("抬头", "NOSE UP");
            case 1 -> PanelText.t("左滚", "ROLL L");
            case 2 -> PanelText.t("右偏", "YAW R");
            default -> PanelText.t("收油", "DOWN");
        };
    }

    private static int axisPosAction(int axis) {
        return switch (axis) {
            case 0 -> MachBinds.PITCH_POS;
            case 1 -> MachBinds.ROLL_POS;
            case 2 -> MachBinds.YAW_POS;
            default -> MachBinds.THROTTLE_POS;
        };
    }

    private static int axisNegAction(int axis) {
        return switch (axis) {
            case 0 -> MachBinds.PITCH_NEG;
            case 1 -> MachBinds.ROLL_NEG;
            case 2 -> MachBinds.YAW_NEG;
            default -> MachBinds.THROTTLE_NEG;
        };
    }

    private static String mouseAxis(int axis) {
        if (!FxConfig.SPEC.isLoaded()) {
            return axis == 0 ? "Y" : axis == 1 ? "X" : "";
        }
        return switch (axis) {
            case 0 -> FxConfig.BIND_PITCH_MOUSE.get();
            case 1 -> FxConfig.BIND_ROLL_MOUSE.get();
            case 2 -> FxConfig.BIND_YAW_MOUSE.get();
            default -> FxConfig.BIND_THROTTLE_MOUSE.get();
        };
    }

    private static void setMouseAxis(int axis, String spec) {
        if (!FxConfig.SPEC.isLoaded()) {
            return;
        }
        switch (axis) {
            case 0 -> FxConfig.setValue(FxConfig.BIND_PITCH_MOUSE, spec);
            case 1 -> FxConfig.setValue(FxConfig.BIND_ROLL_MOUSE, spec);
            case 2 -> FxConfig.setValue(FxConfig.BIND_YAW_MOUSE, spec);
            default -> FxConfig.setValue(FxConfig.BIND_THROTTLE_MOUSE, spec);
        }
        dev.local.elytraflightfx.FxPrefs.capture(AXIS_MIRROR[axis]);
        FxConfig.saveClient();
    }

    
    private static float boxHeight(int rows) {
        return BOX_PAD_TOP + HEADER_H + rows * ROW_H + PAD_BOTTOM;
    }

    private static float compactBoxHeight(int rows) {
        return BOX_PAD_TOP + HEADER_H + rows * COMPACT_ROW + PAD_BOTTOM;
    }

    private static float boxRowStart() {
        return BOX_PAD_TOP + HEADER_H;
    }

    private static void box(float x, float top, float width, float height, String section) {
        box(x, top, width, height, section, 0.0F);
    }

    
    private static void box(float x, float top, float width, float height, String section, float ruleInset) {
        PanelDraw.box(x, top, width, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        float fontSize = PanelText.chinese ? 6.8F : 6.2F;
        float tracking = PanelText.chinese ? 0.18F : 0.26F;
        PanelDraw.text(sectTitle(section), x + PAD_X, top + BOX_PAD_TOP + 8.0F, fontSize, PanelDraw.MUTED, tracking);
        float labelWidth = PanelDraw.textWidth(sectTitle(section), fontSize, tracking);
        float ruleLeft = x + PAD_X + labelWidth + 6.0F;
        PanelDraw.hline(ruleLeft, top + BOX_PAD_TOP + 6.0F, (x + width - PAD_X - ruleInset) - ruleLeft,
                PanelDraw.LINE);
    }

    
    private static void previewChip(float rightX, float boxTop, List<PanelHit> hits) {
        float width = 34.0F;
        float x = rightX - width;
        float y = boxTop + BOX_PAD_TOP + 1.0F;
        boolean hover = PanelDraw.inside(x, y, width, 12.0F);
        PanelDraw.box(x, y, width, 12.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(PanelText.t("试听", "TEST"), x + width * 0.5F, y + 8.6F, 4.8F,
                PanelDraw.BLUE, 0.04F);
        hits.add(new PanelHit(x, y, width, 12.0F, () -> {
            PanelSounds.click();
            VoiceCallout.previewVoice();
        }));
    }

    private static String sectTitle(String section) {
        return switch (section) {
            case "display" -> PanelText.t("显示", "DISPLAY");
            case "settings" -> PanelText.t("设置", "SETTINGS");
            case "audio" -> PanelText.t("音量", "VOLUME");
            case "remoteAudio" -> PanelText.t("远端音效", "REMOTE SOUND");
            case "keys" -> PanelText.t("按键", "KEY BINDINGS");
            case "flight" -> PanelText.t("飞行控制", "FLIGHT CONTROLS");
            case "sfx" -> PanelText.t("音效", "SOUND");
            case "system" -> PanelText.t("设置", "SETTINGS");
            default -> PanelText.t("生存规则", "SURVIVAL RULES");
        };
    }

    private interface ControlPainter {
        void paint(int hoverIndex);
    }

    
    private static void row(float boxX, float boxWidth, float rowTop, String key, String chip,
                            ControlPainter painter) {
        float labelX = boxX + PAD_X;
        PanelDraw.text(labelName(key), labelX, rowTop + 14.0F, 6.9F, PanelDraw.INK2, 0.08F);
        float after = labelX + PanelDraw.textWidth(labelName(key), 6.9F, 0.08F) + 6.0F;
        if (chip != null) {
            keyChip(after, rowTop, chip, PanelDraw.BLUE);
        }
        painter.paint(0);
    }

    private static String labelName(String key) {
        return switch (key) {
            case "hud" -> PanelText.t("HUD", "HUD");
            case "jetpackBuild" -> PanelText.t("构建背包", "JETPACK BUILD");
            case "hideHand" -> PanelText.t("隐藏第一人称手", "HIDE HAND");
            case "unit" -> PanelText.t("速度单位", "SPEED UNIT");
            case "jetpack" -> PanelText.t("超音速喷气背包", "SUPERSONIC JETPACK");
            case "contrail" -> PanelText.t("航迹云", "CONTRAIL");
            case "chunkSkip" -> PanelText.t("区块跳过", "CHUNK SKIP");
            case "chunkSkipLod" -> PanelText.t("跳跃状态时启用LOD碰撞", "LOD COLLISION IN SKIP");
            case "fxPreview" -> PanelText.t("特效预览", "EFFECT PREVIEW");
            case "sensitivity" -> PanelText.t("操作灵敏度", "STICK SENSITIVITY");
            case "volMaster" -> PanelText.t("总音量", "MASTER");
            case "volWindPush" -> PanelText.t("风噪 · PUSH", "WIND · PUSH");
            case "volWindMax" -> PanelText.t("风噪 · SUPERSONIC", "WIND · SUPERSONIC");
            case "volWindOd" -> PanelText.t("风噪 · OVERDRIVE", "WIND · OVERDRIVE");
            case "volBoostBoom" -> PanelText.t("BOOST 音爆", "BOOST BOOM");
            case "volCrossing" -> PanelText.t("音障音爆", "MACH 1 BOOM");
            case "voice" -> PanelText.t("语音提示", "VOICE");
            case "alarm" -> PanelText.t("警告声", "ALARMS");
            case "sonic" -> PanelText.t("音效总开关", "ALL SOUNDS");
            case "volRemoteMaster" -> PanelText.t("客机音量", "OBSERVER VOLUME");
            case "volRemoteBoom" -> PanelText.t("远端音爆", "REMOTE BOOM");
            case "volRemoteOd" -> PanelText.t("远端 OD 飞行声", "REMOTE OD LOOP");
            case "volRemoteFlight" -> PanelText.t("远端飞行声", "REMOTE FLIGHT");
            case "volRemoteAir" -> PanelText.t("气流声", "AIRFLOW");
            case "volRemoteSub" -> PanelText.t("亚音速飞行声", "SUBSONIC");
            case "volRemoteSuper" -> PanelText.t("超音速飞行声", "SUPERSONIC");
            case "cruiseEdge" -> PanelText.t("进出巡航", "CRUISE EDGE");
            case "odBoom" -> PanelText.t("OD 点火", "OD BOOM");
            case "cooldown" -> PanelText.t("冷却提示", "COOLDOWN");
            case "panel" -> PanelText.t("面板音效", "PANEL UI");
            case "engine" -> PanelText.t("喷气发动机", "JET ENGINE");
            case "resetHud" -> PanelText.t("重置 HUD", "RESET HUD");
            default -> key;
        };
    }

    
    private static void keyChip(float x, float rowTop, String text, int color) {
        float width = PanelDraw.textWidth(text, 5.2F, 0.06F) + 6.0F;
        PanelDraw.box(x, rowTop + 6.5F, width, 9.0F, 0, 0, PanelDraw.LINE, 1.0F);
        PanelDraw.text(text, x + 3.0F, rowTop + 13.5F, 5.2F, PanelDraw.FAINT, 0.06F);
    }

    private static void toggle(float rightX, float rowTop, boolean on, boolean enabled, List<PanelHit> hits,
                               Runnable action) {
        String state = on ? PanelText.t("开", "ON") : PanelText.t("关", "OFF");
        PanelDraw.textRight(state, rightX - 32.0F, rowTop + 14.0F, 5.6F,
                enabled ? (on ? PanelDraw.BLUE : PanelDraw.FAINT) : PanelDraw.FAINT, 0.12F);
        float boxX = rightX - 24.0F;
        float boxY = rowTop + 6.0F;
        PanelDraw.box(boxX, boxY, 24.0F, 12.0F, 0, on ? PanelDraw.BLUE : PanelDraw.SURFACE,
                enabled ? PanelDraw.LINE_BLUE : PanelDraw.LINE, 1.0F);
        PanelDraw.fill(boxX + (on ? 13.0F : 1.0F), boxY + 1.0F, 8.0F, 10.0F,
                on ? 0xFFFFFFFF : PanelDraw.FAINT);
        if (enabled) {
            hits.add(new PanelHit(boxX - 34.0F, boxY - 4.0F, 58.0F, 20.0F, () -> {
                PanelSounds.switchValue();
                action.run();
            }));
        }
    }

    private static void segmented(float rightX, float rowTop, String[] labels, int active, List<PanelHit> hits,
                                  java.util.function.IntConsumer onPick) {
        float cellWidthsTotal = 0.0F;
        float[] widths = new float[labels.length];
        for (int i = 0; i < labels.length; i++) {
            widths[i] = PanelDraw.textWidth(labels[i], 5.8F, 0.08F) + 14.0F;
            cellWidthsTotal += widths[i];
        }
        float x = rightX - cellWidthsTotal;
        float top = rowTop + 3.0F;
        PanelDraw.box(x, top, cellWidthsTotal, 16.0F, 0, PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            if (i == active) {
                PanelDraw.fill(x, top, widths[i], 16.0F, PanelDraw.BLUE);
            }
            PanelDraw.textCenter(labels[i], x + widths[i] * 0.5F, top + 10.5F, 5.8F,
                    i == active ? 0xFFFFFFFF : PanelDraw.MUTED, 0.08F);
            if (i != active) {
                hits.add(new PanelHit(x, top, widths[i], 16.0F, () -> {
                    PanelSounds.switchValue();
                    onPick.accept(index);
                }));
            }
            x += widths[i];
            if (i > 0 && i < labels.length) {
                PanelDraw.vline(x, top, 16.0F, PanelDraw.LINE_BLUE);
            }
        }
    }

    private static void button(float rightX, float rowTop, String label, List<PanelHit> hits, Runnable action,
                               float width) {
        float height = 16.0F;
        float x = rightX - width;
        float y = rowTop + 2.5F;
        boolean hover = PanelDraw.inside(x, y, width, height);
        PanelDraw.box(x, y, width, height, 0, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(label, x + width * 0.5F, y + 10.5F, 5.8F, PanelDraw.BLUE, 0.08F);
        hits.add(new PanelHit(x, y, width, height, () -> {
            PanelSounds.click();
            action.run();
        }));
    }

    



    private static void slider(float boxX, float boxWidth, float rowTop, List<PanelHit> hits, String key,
                               double value, double min, double max, String valueText,
                               java.util.function.DoubleConsumer setter, double defaultValue) {
        
        
        float rightX = boxX + boxWidth - PAD_X;
        float chip = 26.0F;
        float valueWidth = 40.0F;
        float width = 88.0F;
        float left = rightX - chip - 4.0F - valueWidth - 6.0F - width;
        double span = Math.max(0.0001D, max - min);
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (value - min) / span));
        float trackY = rowTop + 9.5F;
        PanelDraw.fill(left, trackY, width, 2.0F, PanelDraw.TRACK_SOFT);
        PanelDraw.fill(left, trackY, width * ratio, 2.0F, PanelDraw.BLUE);
        PanelDraw.box(left + width * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, 0xFFFFFFFF, PanelDraw.BLUE, 1.0F);
        PanelDraw.textRight(valueText, rightX - chip - 4.0F, rowTop + 12.5F, 6.0F, PanelDraw.INK2, 0.04F);
        final float fLeft = left;
        final float fWidth = width;
        final double fMin = min;
        final double fSpan = span;
        hits.add(new PanelHit(left - 4.0F, rowTop + 1.0F, width + 8.0F, 17.0F, () -> {
            draggingSlider = true;
            draggingSetter = setter;
            draggingMin = fMin;
            draggingMax = fSpan;
            sliderLeft = fLeft;
            sliderWidth = fWidth;
            drag(PanelDraw.mouseX());
        }));
        resetChip(rightX, rowTop, hits, () -> {
            draggingSetter = null;
            draggingSlider = false;
            setter.accept(defaultValue);
        });
    }

    
    
    static void thirdPersonVolumeRow(float boxX, float boxWidth, float rowTop, List<PanelHit> hits, String key,
                                     double value, double max, java.util.function.DoubleConsumer setter,
                                     Runnable preview) {
        volumeRow(boxX, boxWidth, rowTop, hits, key, value, max, setter, preview);
    }

    private static void volumeRow(float boxX, float boxWidth, float rowTop, List<PanelHit> hits, String key,
                                  double value, double max, java.util.function.DoubleConsumer setter,
                                  Runnable preview) {
        sliderWithPreview(boxX, boxWidth, rowTop, hits, key, value, 0.0D, max, String.format("%.2f", value),
                v -> {
                    setter.accept(v);
                    FxConfig.saveClient();
                }, 1.0D, preview);
    }

    




    private static void sliderWithPreview(float boxX, float boxWidth, float rowTop, List<PanelHit> hits,
                                          String key, double value, double min, double max, String valueText,
                                          java.util.function.DoubleConsumer setter, double defaultValue,
                                          Runnable preview) {
        float labelX = boxX + PAD_X;
        PanelDraw.text(labelName(key), labelX, rowTop + 13.0F, 6.2F, PanelDraw.INK2, 0.06F);
        float rightX = boxX + boxWidth - PAD_X;
        float chip = 22.0F;
        float previewWidth = 24.0F;
        float valueWidth = 34.0F;
        float width = 70.0F;
        float previewX = rightX - chip - 4.0F - previewWidth;
        float valueRight = previewX - 4.0F;
        float left = valueRight - valueWidth - 6.0F - width;
        double span = Math.max(0.0001D, max - min);
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (value - min) / span));
        float trackY = rowTop + 9.5F;
        PanelDraw.fill(left, trackY, width, 2.0F, PanelDraw.TRACK_SOFT);
        PanelDraw.fill(left, trackY, width * ratio, 2.0F, PanelDraw.BLUE);
        PanelDraw.box(left + width * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F, 0xFFFFFFFF, PanelDraw.BLUE, 1.0F);
        PanelDraw.textRight(valueText, valueRight, rowTop + 12.5F, 5.6F, PanelDraw.INK2, 0.02F);
        previewMini(previewX, rowTop, hits, preview);
        final float fLeft = left;
        final float fWidth = width;
        final double fMin = min;
        final double fSpan = span;
        hits.add(new PanelHit(left - 4.0F, rowTop + 1.0F, width + 8.0F, 17.0F, () -> {
            draggingSlider = true;
            draggingSetter = setter;
            draggingMin = fMin;
            draggingMax = fSpan;
            sliderLeft = fLeft;
            sliderWidth = fWidth;
            drag(PanelDraw.mouseX());
        }));
        resetChip(rightX, rowTop, hits, () -> {
            draggingSetter = null;
            draggingSlider = false;
            setter.accept(defaultValue);
        });
    }

    
    private static void previewMini(float x, float rowTop, List<PanelHit> hits, Runnable preview) {
        float w = 24.0F;
        float h = 11.0F;
        float y = rowTop + 4.0F;
        boolean hover = PanelDraw.inside(x, y, w, h);
        PanelDraw.box(x, y, w, h, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(PanelText.t("试听", "TEST"), x + w * 0.5F, y + 7.8F, 4.2F,
                PanelDraw.BLUE, 0.0F);
        hits.add(new PanelHit(x, y, w, h, () -> {
            PanelSounds.click();
            preview.run();
        }));
    }

    private static void resetChip(float rightX, float rowTop, List<PanelHit> hits, Runnable action) {
        float width = 22.0F;
        float x = rightX - width;
        float y = rowTop + 4.0F;
        boolean hover = PanelDraw.inside(x, y, width, 11.0F);
        PanelDraw.box(x, y, width, 11.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE,
                PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(PanelText.t("默认", "DEF"), x + width * 0.5F, y + 7.8F, 4.4F,
                PanelDraw.BLUE, 0.0F);
        hits.add(new PanelHit(x, y, width, 11.0F, () -> {
            PanelSounds.switchValue();
            action.run();
        }));
    }

    static boolean isDraggingSlider() {
        return draggingSlider || draggingThemeSlider >= 0;
    }

    static void drag(float logicalX) {
        if (draggingThemeSlider >= 0) {
            themeDrag(logicalX);
            return;
        }
        if (!draggingSlider || sliderWidth <= 0.0F) {
            return;
        }
        double ratio = Math.max(0.0D, Math.min(1.0D, (logicalX - sliderLeft) / sliderWidth));
        double value = draggingMin + ratio * draggingMax;
        value = Math.round(value / 0.02D) * 0.02D;
        if (draggingSetter != null) {
            draggingSetter.accept(value);
            FxConfig.saveClient();
        }
    }

    static void release() {
        draggingSlider = false;
        if (draggingThemeSlider >= 0) {
            draggingThemeSlider = -1;
            
            UiSkin.save();
        }
    }

    
    





    private static void colorBox(float x, float top, float width, List<PanelHit> hits) {
        if (!themeFieldsSynced) {
            syncThemeFields();
        }
        int rows = colorOpen ? 4 : 0;
        float height = BOX_PAD_TOP + HEADER_H + rows * ROW_H + PAD_BOTTOM;
        PanelDraw.box(x, top, width, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        float fontSize = PanelText.chinese ? 6.8F : 6.2F;
        float tracking = PanelText.chinese ? 0.18F : 0.26F;
        String title = PanelText.t("颜色", "COLOUR");
        PanelDraw.text(title, x + PAD_X, top + BOX_PAD_TOP + 8.0F, fontSize, PanelDraw.MUTED, tracking);
        float labelWidth = PanelDraw.textWidth(title, fontSize, tracking);
        float ruleLeft = x + PAD_X + labelWidth + 6.0F;
        float arrowX = x + width - PAD_X - 9.0F;
        
        float textSwatchX = arrowX - 19.0F;
        float mainSwatchX = textSwatchX - 19.0F;
        float resetX = mainSwatchX - 48.0F;
        PanelDraw.hline(ruleLeft, top + BOX_PAD_TOP + 6.0F, resetX - 6.0F - ruleLeft, PanelDraw.LINE);
        themeSwatch(mainSwatchX, top + BOX_PAD_TOP + 1.5F, UiSkin.mainRgb(), colorTarget == 0);
        themeSwatch(textSwatchX, top + BOX_PAD_TOP + 1.5F, UiSkin.textRgb(), colorTarget == 1);
        hits.add(new PanelHit(mainSwatchX - 2.0F, top + BOX_PAD_TOP - 1.0F, 19.0F, 14.0F, () -> {
            PanelSounds.switchValue();
            colorTarget = 0;
            colorOpen = true;
        }));
        hits.add(new PanelHit(textSwatchX - 2.0F, top + BOX_PAD_TOP - 1.0F, 19.0F, 14.0F, () -> {
            PanelSounds.switchValue();
            colorTarget = 1;
            colorOpen = true;
        }));
        
        String reset = PanelText.t("默认", "DEF");
        float resetSize = 5.4F;
        float resetWidth = PanelDraw.textWidth(reset, resetSize, 0.08F) + 8.0F;
        PanelDraw.box(resetX, top + BOX_PAD_TOP + 1.0F, resetWidth, 10.0F, 2.0F, PanelDraw.SURFACE,
                PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(reset, resetX + resetWidth * 0.5F, top + BOX_PAD_TOP + 8.6F, resetSize,
                PanelDraw.BLUE, 0.08F);
        hits.add(new PanelHit(resetX, top + BOX_PAD_TOP, resetWidth, 12.0F, () -> {
            PanelSounds.switchValue();
            UiSkin.resetColors();
            themeFieldsSynced = false;
        }));
        
        PanelDraw.text(colorOpen ? "v" : ">", arrowX, top + BOX_PAD_TOP + 8.0F, 7.0F, PanelDraw.BLUE, 0.0F);
        hits.add(new PanelHit(x, top, width, BOX_PAD_TOP + HEADER_H, () -> {
            colorOpen = !colorOpen;
            PanelSounds.switchValue();
        }));
        if (!colorOpen) {
            return;
        }
        float rowTop = top + boxRowStart();
        float innerX = x + PAD_X;
        float innerWidth = width - PAD_X * 2.0F;
        float gap = 6.0F;
        float cellWidth = (innerWidth - gap) * 0.5F;
        themeChoice(innerX, rowTop, cellWidth, PanelText.t("主色", "MAIN"), UiSkin.mainRgb(),
                colorTarget == 0, hits, () -> colorTarget = 0);
        themeChoice(innerX + cellWidth + gap, rowTop, cellWidth, PanelText.t("文字", "TEXT"),
                UiSkin.textRgb(), colorTarget == 1, hits, () -> colorTarget = 1);
        float sliderTop = rowTop + ROW_H;
        themeSlider(sliderTop, 0, PanelText.t("色相", "HUE"), hits);
        themeSlider(sliderTop + ROW_H, 1, PanelText.t("饱和度", "SATURATION"), hits);
        themeSlider(sliderTop + 2.0F * ROW_H, 2, PanelText.t("亮度", "BRIGHTNESS"), hits);
    }

    
    private static void themeChoice(float x, float rowTop, float width, String label, int rgb, boolean active,
                                    List<PanelHit> hits, Runnable action) {
        float y = rowTop + 2.5F;
        float height = 16.0F;
        PanelDraw.box(x, y, width, height, 0, active ? PanelDraw.BLUE : PanelDraw.SURFACE, PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.box(x + 5.0F, y + 3.0F, 18.0F, 10.0F, 2.0F, 0xFF000000 | (rgb & 0xFFFFFF),
                active ? 0xFFFFFFFF : PanelDraw.LINE, 1.0F);
        PanelDraw.text(label, x + 29.0F, y + 10.5F, 6.2F, active ? 0xFFFFFFFF : PanelDraw.BLUE, 0.10F);
        PanelDraw.textRight(String.format("%06X", rgb & 0xFFFFFF), x + width - 5.0F, y + 10.5F, 5.2F,
                active ? 0xFFFFFFFF : PanelDraw.FAINT, 0.03F);
        hits.add(new PanelHit(x, y, width, height, () -> {
            PanelSounds.switchValue();
            action.run();
        }));
    }

    
    private static void themeSwatch(float x, float y, int rgb, boolean active) {
        PanelDraw.box(x, y, 15.0F, 9.0F, 2.0F, 0xFF000000 | (rgb & 0xFFFFFF),
                active ? PanelDraw.BLUE : PanelDraw.LINE, active ? 2.0F : 1.0F);
    }

    
    private static void syncThemeFields() {
        for (int i = 0; i < 2; i++) {
            syncThemeColor(i);
        }
        themeFieldsSynced = true;
    }

    private static void syncThemeColor(int i) {
        int rgb = i == 0 ? UiSkin.mainRgb() : UiSkin.textRgb();
        themeHue[i] = FxTheme.hue(rgb);
        themeSat[i] = FxTheme.saturation(rgb);
        themeVal[i] = FxTheme.brightness(rgb);
        themeApplied[i] = rgb;
    }

    




    private static void refreshThemeFields() {
        for (int i = 0; i < 2; i++) {
            int rgb = i == 0 ? UiSkin.mainRgb() : UiSkin.textRgb();
            if (!themeFieldsSynced || rgb != themeApplied[i]) {
                syncThemeColor(i);
            }
        }
        themeFieldsSynced = true;
    }

    
    static void resetEditorState() {
        colorOpen = false;
        colorTarget = 0;
        draggingSlider = false;
        draggingThemeSlider = -1;
        refreshThemeFields();
    }

    
    private static void themeSlider(float rowTop, int index, String label, List<PanelHit> hits) {
        final int target = colorTarget;
        final float ratio;
        final String valueText;
        switch (index) {
            case 0 -> {
                ratio = themeHue[target] / 360.0F;
                valueText = String.format("%d\u00b0", (int) Math.min(359.0F, Math.round(themeHue[target])));
            }
            case 1 -> {
                ratio = themeSat[target];
                valueText = String.format("%.0f%%", themeSat[target] * 100.0F);
            }
            default -> {
                ratio = themeVal[target];
                valueText = String.format("%.0f%%", themeVal[target] * 100.0F);
            }
        }
        float labelX = COL_A_X + PAD_X;
        float labelSize = 6.9F;
        float tracking = 0.08F;
        PanelDraw.text(label, labelX, rowTop + 14.0F, labelSize, PanelDraw.INK2, tracking);
        float valueWidth = Math.max(34.0F, PanelDraw.textWidth(valueText, 6.6F, 0.04F) + 6.0F);
        float right = COL_A_X + COL_W - PAD_X;
        float trackLeft = labelX + Math.max(54.0F, PanelDraw.textWidth(label, labelSize, tracking) + 10.0F);
        float trackWidth = Math.max(40.0F, right - valueWidth - 8.0F - trackLeft);
        float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
        float trackY = rowTop + 10.0F;
        PanelDraw.fill(trackLeft, trackY, trackWidth, 2.0F, PanelDraw.TRACK_SOFT);
        PanelDraw.fill(trackLeft, trackY, trackWidth * clamped, 2.0F, PanelDraw.BLUE);
        PanelDraw.box(trackLeft + trackWidth * clamped - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F,
                0xFFFFFFFF, PanelDraw.BLUE, 1.0F);
        PanelDraw.textRight(valueText, right, rowTop + 14.0F, 6.6F, PanelDraw.INK2, 0.04F);
        final float fLeft = trackLeft;
        final float fWidth = trackWidth;
        hits.add(new PanelHit(trackLeft - 4.0F, rowTop + 2.0F, trackWidth + 8.0F, 18.0F, () -> {
            draggingThemeSlider = index;
            themeSliderLeft = fLeft;
            themeSliderWidth = fWidth;
            themeDrag(PanelDraw.mouseX());
        }));
    }

    private static void themeDrag(float logicalX) {
        if (draggingThemeSlider < 0 || themeSliderWidth <= 0.0F) {
            return;
        }
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (logicalX - themeSliderLeft) / themeSliderWidth));
        int target = colorTarget;
        switch (draggingThemeSlider) {
            
            
            case 0 -> themeHue[target] = Math.min(359.9F, ratio * 360.0F);
            case 1 -> themeSat[target] = ratio;
            default -> themeVal[target] = ratio;
        }
        UiSkin.setHsv(target == 1, themeHue[target], themeSat[target], themeVal[target]);
        themeApplied[target] = target == 1 ? UiSkin.textRgb() : UiSkin.mainRgb();
    }

    
    private static void setBoolean(ForgeConfigSpec.BooleanValue value, boolean next) {
        
        
        FxConfig.setValue(value, next);
        FxConfig.saveClient();
    }
}