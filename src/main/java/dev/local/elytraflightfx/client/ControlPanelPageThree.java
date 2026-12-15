package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;










final class ControlPanelPageThree {

    private static final float LEFT_X = 14.0F;
    private static final float RIGHT_X = 230.0F;
    private static final float LIST_W = 206.0F;
    private static final float RIGHT_W = 476.0F;
    private static final float TOP = 57.0F;
    private static final float ROW_H = 21.0F;
    private static final float BOX_PAD_TOP = 4.0F;
    private static final float HEADER_H = 12.0F;
    private static final float PAD_X = 9.0F;
    private static final float PAD_BOTTOM = 5.0F;

    
    private static String selected = "afterburner";

    
    private static final float VISIBLE_BOTTOM = 364.0F;
    private static final float SCROLLBAR_X = 710.0F;
    private static final float SCROLLBAR_W = 4.0F;
    private static float scrollY;
    private static float maxScroll;
    private static boolean scrollDragging;

    
    private static final double CONTRAIL_MIN = 20.0D;
    private static final double CONTRAIL_MAX = 300.0D;
    private static final double CONTRAIL_DEFAULT = 90.0D;

    
    private static int draggingRow = -1;
    private static double draggingMin;
    private static double draggingMax;
    private static int draggingComponent;
    private static float draggingLeft;
    private static float draggingWidth;
    
    private static boolean draggingContrail;
    private static float contrailLeft;
    private static float contrailWidth;

    private ControlPanelPageThree() {
    }

    static void render(GuiGraphics graphics, List<PanelHit> hits) {
        if (EffectOffsets.EFFECTS.isEmpty()) {
            return;
        }
        if (indexOf(selected) < 0) {
            selected = EffectOffsets.EFFECTS.get(0).id();
        }
        maxScroll = Math.max(0.0F, contentBottom() - VISIBLE_BOTTOM);
        scrollY = Math.max(0.0F, Math.min(maxScroll, scrollY));
        int firstHit = hits.size();
        boolean clipped = maxScroll > 0.0F;
        if (clipped) {
            graphics.enableScissor((int) PanelDraw.sx(0.0F), (int) PanelDraw.sy(TOP - 8.0F),
                    (int) PanelDraw.sx(PanelDraw.PANEL_W), (int) PanelDraw.sy(VISIBLE_BOTTOM));
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, -scrollY * PanelDraw.scale(), 0.0F);
        }
        try {
            renderBody(hits);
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
            drawScrollbar(hits);
        }
    }

    private static void renderBody(List<PanelHit> hits) {
        renderList(hits);
        renderParams(hits);
        renderSoundGroup(hits);
        renderContrailGroup(hits);
    }

    
    private static float contentBottom() {
        float paramsHeight = boxHeight(rowsFor(selected).size() + 1);
        float soundHeight = BOX_PAD_TOP + HEADER_H + 5.0F * 18.0F + PAD_BOTTOM;
        float contrailHeight = BOX_PAD_TOP + HEADER_H + 18.0F + PAD_BOTTOM;
        float rightBottom = TOP + paramsHeight + 8.0F + soundHeight + 8.0F + contrailHeight;
        float leftBottom = TOP + boxHeight(EffectOffsets.EFFECTS.size());
        return Math.max(leftBottom, rightBottom);
    }

    private static void drawScrollbar(List<PanelHit> hits) {
        float trackTop = TOP - 6.0F;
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
        float trackTop = TOP - 6.0F;
        float trackH = VISIBLE_BOTTOM - trackTop;
        float thumbH = Math.max(30.0F, trackH * (trackH / (trackH + maxScroll)));
        float travel = Math.max(1.0F, trackH - thumbH);
        float ratio = (logicalY - trackTop - thumbH * 0.5F) / travel;
        scrollY = Math.max(0.0F, Math.min(maxScroll, ratio * maxScroll));
    }

    static void releaseScroll() {
        scrollDragging = false;
    }

    



    private static void renderSoundGroup(List<PanelHit> hits) {
        String id = selected;
        float paramsHeight = boxHeight(rowsFor(id).size() + 1);
        float top = TOP + paramsHeight + 8.0F;
        float rows = 5.0F;
        float rowH = 18.0F;
        float height = BOX_PAD_TOP + HEADER_H + rows * rowH + PAD_BOTTOM;
        if (!PanelDraw.pushBlock(PanelDraw.pageBlock(0.11F, 0.18F), 8.0F)) {
            return;
        }
        PanelDraw.box(RIGHT_X, top, RIGHT_W, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        header(RIGHT_X, top, RIGHT_W, PanelText.t("第三人称音效", "THIRD PERSON SOUND"), null);
        float rowTop = top + BOX_PAD_TOP + HEADER_H;
        
        ControlPanelPageTwo.thirdPersonVolumeRow(RIGHT_X, RIGHT_W, rowTop, hits, "volRemoteMaster",
                dev.local.elytraflightfx.FxConfig.REMOTE_MASTER_VOLUME.get(), 4.0D,
                v -> FxConfig.setValue(FxConfig.REMOTE_MASTER_VOLUME, v), SoundPreviews::remoteMaster);
        ControlPanelPageTwo.thirdPersonVolumeRow(RIGHT_X, RIGHT_W, rowTop + rowH, hits, "volRemoteBoom",
                dev.local.elytraflightfx.FxConfig.REMOTE_BOOM_VOLUME.get(), 4.0D,
                v -> FxConfig.setValue(FxConfig.REMOTE_BOOM_VOLUME, v), SoundPreviews::remoteBoomPass);
        ControlPanelPageTwo.thirdPersonVolumeRow(RIGHT_X, RIGHT_W, rowTop + 2.0F * rowH, hits, "volRemoteAir",
                dev.local.elytraflightfx.FxConfig.REMOTE_AIR_VOLUME.get(), 4.0D,
                v -> FxConfig.setValue(FxConfig.REMOTE_AIR_VOLUME, v), SoundPreviews::remoteAir);
        ControlPanelPageTwo.thirdPersonVolumeRow(RIGHT_X, RIGHT_W, rowTop + 3.0F * rowH, hits, "volRemoteSuper",
                dev.local.elytraflightfx.FxConfig.REMOTE_SUPER_VOLUME.get(), 4.0D,
                v -> FxConfig.setValue(FxConfig.REMOTE_SUPER_VOLUME, v), SoundPreviews::remoteSuper);
        ControlPanelPageTwo.thirdPersonVolumeRow(RIGHT_X, RIGHT_W, rowTop + 4.0F * rowH, hits, "volRemoteOd",
                dev.local.elytraflightfx.FxConfig.REMOTE_OD_VOLUME.get(), 4.0D,
                v -> FxConfig.setValue(FxConfig.REMOTE_OD_VOLUME, v), SoundPreviews::remoteOdPass);
        PanelDraw.popBlock();
    }

    



    private static void renderContrailGroup(List<PanelHit> hits) {
        float paramsHeight = boxHeight(rowsFor(selected).size() + 1);
        float soundHeight = BOX_PAD_TOP + HEADER_H + 5.0F * 18.0F + PAD_BOTTOM;
        float top = TOP + paramsHeight + 8.0F + soundHeight + 8.0F;
        float rowH = 18.0F;
        float height = BOX_PAD_TOP + HEADER_H + rowH + PAD_BOTTOM;
        if (!PanelDraw.pushBlock(PanelDraw.pageBlock(0.11F, 0.18F), 8.0F)) {
            return;
        }
        PanelDraw.box(RIGHT_X, top, RIGHT_W, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        header(RIGHT_X, top, RIGHT_W, PanelText.t("航迹云", "CONTRAIL"),
                PanelText.t("本地与联机观察者", "LOCAL + OBSERVERS"));
        float rowTop = top + BOX_PAD_TOP + HEADER_H;
        double value = FxConfig.SPEC.isLoaded() ? FxConfig.CONTRAIL_LIFETIME_SECONDS.get() : CONTRAIL_DEFAULT;
        PanelDraw.text(PanelText.t("持续时间", "DURATION"), RIGHT_X + PAD_X, rowTop + 14.0F, 6.9F,
                PanelDraw.INK2, 0.08F);
        float rightX = RIGHT_X + RIGHT_W - PAD_X;
        float ratio = (float) Math.max(0.0D, Math.min(1.0D,
                (value - CONTRAIL_MIN) / (CONTRAIL_MAX - CONTRAIL_MIN)));
        float valueWidth = 40.0F;
        float chip = 20.0F;
        float trackWidth = 150.0F;
        float trackLeft = rightX - chip - 5.0F - valueWidth - 5.0F - trackWidth;
        float trackY = rowTop + 9.5F;
        PanelDraw.fill(trackLeft, trackY, trackWidth, 2.0F, PanelDraw.TRACK_SOFT);
        PanelDraw.fill(trackLeft, trackY, trackWidth * ratio, 2.0F, PanelDraw.BLUE);
        PanelDraw.box(trackLeft + trackWidth * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F,
                0xFFFFFFFF, PanelDraw.BLUE, 1.0F);
        PanelDraw.textRight(String.format("%.0f s", value), rightX - chip - 5.0F, rowTop + 12.5F, 6.2F,
                PanelDraw.INK2, 0.04F);
        resetChip(rightX, rowTop, hits, () -> {
            setContrailLifetime(CONTRAIL_DEFAULT);
            if (FxConfig.SPEC.isLoaded()) {
                FxConfig.saveClient();
            }
        });
        final float fLeft = trackLeft;
        final float fWidth = trackWidth;
        hits.add(new PanelHit(trackLeft - 4.0F, rowTop + 1.0F, trackWidth + 8.0F, 18.0F, () -> {
            draggingContrail = true;
            contrailLeft = fLeft;
            contrailWidth = fWidth;
            dragContrail(PanelDraw.mouseX());
        }));
        PanelDraw.popBlock();
    }

    private static void setContrailLifetime(double seconds) {
        double clamped = Math.max(CONTRAIL_MIN, Math.min(CONTRAIL_MAX, Math.round(seconds)));
        if (FxConfig.SPEC.isLoaded()) {
            FxConfig.setValue(FxConfig.CONTRAIL_LIFETIME_SECONDS, clamped);
        }
    }

    private static void dragContrail(float logicalX) {
        if (!draggingContrail || contrailWidth <= 0.0F) {
            return;
        }
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (logicalX - contrailLeft) / contrailWidth));
        double seconds = CONTRAIL_MIN + ratio * (CONTRAIL_MAX - CONTRAIL_MIN);
        seconds = Math.round(seconds / 5.0D) * 5.0D;
        setContrailLifetime(seconds);
    }

    
    private static void renderList(List<PanelHit> hits) {
        List<EffectOffsets.Entry> effects = EffectOffsets.EFFECTS;
        float height = boxHeight(effects.size());
        if (!PanelDraw.pushBlock(PanelDraw.pageBlock(0.02F, 0.18F), 8.0F)) {
            return;
        }
        PanelDraw.box(LEFT_X, TOP, LIST_W, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        header(LEFT_X, TOP, LIST_W, PanelText.t("特效", "EFFECTS"), null);
        for (int i = 0; i < effects.size(); i++) {
            EffectOffsets.Entry entry = effects.get(i);
            float rowTop = TOP + boxRowStart() + i * ROW_H;
            boolean active = entry.id().equals(selected);
            if (active) {
                PanelDraw.fill(LEFT_X, rowTop, LIST_W, ROW_H, PanelDraw.PALE);
                PanelDraw.fill(LEFT_X, rowTop, 2.0F, ROW_H, PanelDraw.BLUE);
            }
            PanelDraw.text(name(entry), LEFT_X + PAD_X + (active ? 4.0F : 0.0F), rowTop + 14.0F, 6.9F,
                    active ? PanelDraw.BLUE : PanelDraw.INK2, 0.08F);
            final String id = entry.id();
            boolean shown = EffectOffsets.visible(id);
            float toggleW = 34.0F;
            float toggleH = ROW_H - 6.0F;
            float toggleX = LEFT_X + LIST_W - toggleW - 4.0F;
            float toggleY = rowTop + 3.0F;
            PanelDraw.fill(toggleX, toggleY, toggleW, toggleH,
                    shown ? PanelDraw.BLUE : PanelDraw.PALE);
            PanelDraw.textCenter(PanelText.t(shown ? "\u663e\u793a" : "\u9690\u85cf",
                            shown ? "ON" : "OFF"),
                    toggleX + toggleW * 0.5F, toggleY + toggleH * 0.5F + 2.0F, 5.2F,
                    shown ? 0xFFFFFFFF : PanelDraw.INK2, 0.05F);
            hits.add(new PanelHit(toggleX, toggleY, toggleW, toggleH, () -> {
                PanelSounds.click();
                EffectOffsets.toggleVisible(id);
            }));
            hits.add(new PanelHit(LEFT_X, rowTop, LIST_W, ROW_H, () -> {
                PanelSounds.click();
                selected = id;
            }));
        }
        PanelDraw.popBlock();
    }

    
    private record Row(String label, int component, double min, double max, String format) {
    }

    private static List<Row> rowsFor(String id) {
        List<Row> rows = new ArrayList<>(6);
        rows.add(new Row(PanelText.t("左右", "LEFT / RIGHT"), 0, EffectOffsets.componentMin(id, 0),
                EffectOffsets.componentMax(id, 0), "%+.2f"));
        rows.add(new Row(PanelText.t("前后", "FRONT / BACK"), 1, EffectOffsets.componentMin(id, 1),
                EffectOffsets.componentMax(id, 1), "%+.2f"));
        rows.add(new Row(PanelText.t("上下", "UP / DOWN"), 2, EffectOffsets.componentMin(id, 2),
                EffectOffsets.componentMax(id, 2), "%+.2f"));
        if (EffectOffsets.scalable(id)) {
            rows.add(new Row(PanelText.t("大小", "SIZE"), 3, EffectOffsets.componentMin(id, 3),
                    EffectOffsets.componentMax(id, 3), "%.2f"));
        }
        if (EffectOffsets.lengthAdjustable(id)) {
            rows.add(new Row(PanelText.t("长度", "LENGTH"), 4, EffectOffsets.componentMin(id, 4),
                    EffectOffsets.componentMax(id, 4), "%.2f"));
        }
        if (EffectOffsets.spacingAdjustable(id)) {
            rows.add(new Row(PanelText.t("间距", "SPACING"), 5, EffectOffsets.componentMin(id, 5),
                    EffectOffsets.componentMax(id, 5), "%.2f"));
        }
        return rows;
    }

    private static void renderParams(List<PanelHit> hits) {
        String id = selected;
        List<Row> rows = rowsFor(id);
        float height = boxHeight(rows.size() + 1);
        if (!PanelDraw.pushBlock(PanelDraw.pageBlock(0.06F, 0.18F), 8.0F)) {
            return;
        }
        PanelDraw.box(RIGHT_X, TOP, RIGHT_W, height, 0, PanelDraw.CARD, PanelDraw.LINE, 1.0F);
        header(RIGHT_X, TOP, RIGHT_W, PanelText.t("参数", "PARAMETERS"),
                PanelText.t("方向：左右 / 前后 / 上下（按飞行姿态）", "LEFT/RIGHT · FRONT/BACK · UP/DOWN"));
        float firstTop = TOP + boxRowStart();
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            sliderRow(RIGHT_X, RIGHT_W, firstTop + i * ROW_H, hits, row, id);
        }
        float resetTop = firstTop + rows.size() * ROW_H;
        button(RIGHT_X + RIGHT_W - PAD_X, resetTop, PanelText.t("重置此特效", "RESET EFFECT"), hits, () -> {
            for (int component = 0; component <= 5; component++) {
                EffectOffsets.setComponent(id, component,
                        EffectOffsets.componentDefault(id, component));
            }
            EffectOffsets.flush();
            ControlPanelScreen.showHint(PanelText.t("特效位置已恢复默认", "Effect placement reset"));
        }, 88.0F);
        button(RIGHT_X + RIGHT_W - PAD_X - 98.0F, resetTop, PanelText.t("编辑特效", "EDIT"), hits,
                () -> EffectEditScreen.open(selected), 88.0F);
        PanelDraw.text(PanelText.t("位置 / 大小 / 长度 / 间距", "POSITION / SIZE / LENGTH / SPACING"),
                RIGHT_X + PAD_X, resetTop + 14.0F, 6.2F, PanelDraw.MUTED, 0.06F);
        PanelDraw.popBlock();
    }

    
    private static void sliderRow(float boxX, float boxWidth, float rowTop, List<PanelHit> hits, Row row,
                                  String id) {
        float labelX = boxX + PAD_X;
        PanelDraw.text(row.label(), labelX, rowTop + 14.0F, 6.9F, PanelDraw.INK2, 0.08F);
        float rightX = boxX + boxWidth - PAD_X;
        double value = EffectOffsets.component(id, row.component());
        double span = Math.max(0.0001D, row.max() - row.min());
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (value - row.min()) / span));
        float valueWidth = 40.0F;
        float chip = 20.0F;
        float trackWidth = 150.0F;
        float trackLeft = rightX - chip - 5.0F - valueWidth - 5.0F - trackWidth;
        float trackY = rowTop + 9.5F;
        PanelDraw.fill(trackLeft, trackY, trackWidth, 2.0F, PanelDraw.TRACK_SOFT);
        PanelDraw.fill(trackLeft, trackY, trackWidth * ratio, 2.0F, PanelDraw.BLUE);
        PanelDraw.box(trackLeft + trackWidth * ratio - 4.0F, trackY - 3.0F, 8.0F, 8.0F, 4.0F,
                0xFFFFFFFF, PanelDraw.BLUE, 1.0F);
        PanelDraw.textRight(String.format(row.format(), value), rightX - chip - 5.0F, rowTop + 12.5F, 6.2F,
                PanelDraw.INK2, 0.04F);
        resetChip(rightX, rowTop, hits, () -> {
            EffectOffsets.setComponent(id, row.component(), EffectOffsets.componentDefault(id, row.component()));
            EffectOffsets.flush();
        });
        final float fLeft = trackLeft;
        final float fWidth = trackWidth;
        final double fMin = row.min();
        final double fSpan = span;
        final int component = row.component();
        hits.add(new PanelHit(trackLeft - 4.0F, rowTop + 1.0F, trackWidth + 8.0F, 18.0F, () -> {
            draggingRow = component;
            draggingComponent = component;
            draggingMin = fMin;
            draggingMax = fSpan;
            draggingLeft = fLeft;
            draggingWidth = fWidth;
            drag(PanelDraw.mouseX(), id);
        }));
    }

    
    private static void resetChip(float rightX, float rowTop, List<PanelHit> hits, Runnable action) {
        float width = 20.0F;
        float x = rightX - width;
        float y = rowTop + 3.0F;
        boolean hover = PanelDraw.inside(x, y, width, 13.0F);
        PanelDraw.box(x, y, width, 13.0F, 2.0F, hover ? PanelDraw.PALE : PanelDraw.SURFACE,
                PanelDraw.LINE_BLUE, 1.0F);
        PanelDraw.textCenter(PanelText.t("默认", "DEF"), x + width * 0.5F, y + 9.0F, 4.6F,
                PanelDraw.BLUE, 0.02F);
        hits.add(new PanelHit(x, y, width, 13.0F, () -> {
            PanelSounds.switchValue();
            action.run();
        }));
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

    private static void header(float x, float top, float width, String label, String right) {
        float pixelSize = PanelText.chinese ? 6.8F : 6.2F;
        float tracking = PanelText.chinese ? 0.18F : 0.26F;
        PanelDraw.text(label, x + PAD_X, top + BOX_PAD_TOP + 8.0F, pixelSize, PanelDraw.MUTED, tracking);
        float left = x + PAD_X + PanelDraw.textWidth(label, pixelSize, tracking) + 6.0F;
        float rightEdge = x + width - PAD_X;
        if (right != null) {
            PanelDraw.textRight(right, x + width - PAD_X, top + BOX_PAD_TOP + 8.0F, 5.2F, PanelDraw.FAINT, 0.04F);
            rightEdge -= PanelDraw.textWidth(right, 5.2F, 0.04F) + 6.0F;
        }
        if (rightEdge > left) {
            PanelDraw.hline(left, top + BOX_PAD_TOP + 6.0F, rightEdge - left, PanelDraw.LINE);
        }
    }

    private static float boxHeight(int rows) {
        return BOX_PAD_TOP + HEADER_H + rows * ROW_H + PAD_BOTTOM;
    }

    private static float boxRowStart() {
        return BOX_PAD_TOP + HEADER_H;
    }

    
    static boolean isDragging() {
        return draggingRow >= 0 || draggingContrail;
    }

    
    static void drag(float logicalX, String id) {
        if (draggingRow < 0 || draggingWidth <= 0.0F) {
            return;
        }
        float ratio = (float) Math.max(0.0D, Math.min(1.0D, (logicalX - draggingLeft) / draggingWidth));
        double value = draggingMin + ratio * draggingMax;
        EffectOffsets.setComponent(id, draggingComponent, value);
    }

    static void release() {
        if (draggingRow >= 0) {
            draggingRow = -1;
            EffectOffsets.flush();
        }
        if (draggingContrail) {
            draggingContrail = false;
            if (FxConfig.SPEC.isLoaded()) {
                FxConfig.saveClient();
            }
        }
    }

    
    static void dragOnPage(float logicalX) {
        if (draggingContrail) {
            dragContrail(logicalX);
            return;
        }
        drag(logicalX, selected);
    }

    
    private static String name(EffectOffsets.Entry entry) {
        return PanelText.chinese ? entry.zh() : entry.en();
    }

    private static int indexOf(String id) {
        for (int i = 0; i < EffectOffsets.EFFECTS.size(); i++) {
            if (EffectOffsets.EFFECTS.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }
}
