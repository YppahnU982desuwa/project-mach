package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;












public final class HudLayout {

    public enum Anchor {
        TOP_LEFT(0, 0), TOP_CENTER(1, 0), TOP_RIGHT(2, 0),
        LEFT_CENTER(0, 1), CENTER(1, 1), RIGHT_CENTER(2, 1),
        BOTTOM_LEFT(0, 2), BOTTOM_CENTER(1, 2), BOTTOM_RIGHT(2, 2);

        
        public final int x;
        public final int y;

        Anchor(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public static Anchor byName(String name) {
            for (Anchor anchor : values()) {
                if (anchor.name().equalsIgnoreCase(name)) {
                    return anchor;
                }
            }
            return CENTER;
        }
    }

    public enum Element {
        SPEED("speed", 250, 48),
        ALTITUDE("altitude", 250, 48),
        CHUNK("chunk", 300, 40),
        CHARGE("charge", 210, 36),
        STICK("stick", 68, 68);

        public final String id;
        public final int width;
        public final int height;

        Element(String id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }

        public static Element byId(String id) {
            for (Element element : values()) {
                if (element.id.equals(id)) {
                    return element;
                }
            }
            return null;
        }
    }

    private static final class Entry {
        Anchor anchor = Anchor.CENTER;
        float marginX;
        float marginY;
        float scale = 1.0F;
        boolean visible = true;
    }

    private static final Map<Element, Entry> ENTRIES = new EnumMap<>(Element.class);
    private static boolean loaded;
    private static boolean dirty;
    private static Path file;
    private static long lastReloadCheck;
    private static long lastKnownModified = -1L;

    private HudLayout() {
    }

    private static Path file() {
        if (file == null) {
            file = FMLPaths.CONFIGDIR.get().resolve("projectmach-hud-layout.txt");
        }
        return file;
    }

    public static void ensureLoaded(int screenWidth, int screenHeight) {
        if (loaded) {
            return;
        }
        loaded = true;
        for (Element element : Element.values()) {
            ENTRIES.put(element, new Entry());
        }
        if (Files.exists(file())) {
            try {
                List<String> legacy = new ArrayList<>();
                for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                    if (!parseLine(line, screenWidth, screenHeight)) {
                        legacy.add(line);
                    }
                }
                if (!legacy.isEmpty()) {
                    for (String line : legacy) {
                        migrateV1(line, screenWidth, screenHeight);
                    }
                    save();
                }
                lastKnownModified = Files.getLastModifiedTime(file()).toMillis();
                return;
            } catch (IOException ignored) {
                
            }
        }
        defaults(screenWidth, screenHeight);
        save();
    }

    
    private static void defaults(int w, int h) {
        place(Element.SPEED, Anchor.BOTTOM_CENTER, -230.0F, 96.0F);
        place(Element.ALTITUDE, Anchor.BOTTOM_CENTER, 230.0F, 96.0F);
        place(Element.CHUNK, Anchor.BOTTOM_CENTER, 0.0F, 45.0F);
        place(Element.CHARGE, Anchor.LEFT_CENTER, 100.0F - Element.CHARGE.width / 2.0F, 0.0F);
        place(Element.STICK, Anchor.RIGHT_CENTER, 78.0F - Element.STICK.width / 2.0F, 0.0F);
        if (w > 0 && h > 0) {
            dirty = true;
        }
    }

    private static void place(Element element, Anchor anchor, float marginX, float marginY) {
        Entry entry = entry(element);
        entry.anchor = anchor;
        entry.marginX = marginX;
        entry.marginY = marginY;
        entry.scale = 1.0F;
        entry.visible = true;
    }

    private static Entry entry(Element element) {
        Entry entry = ENTRIES.get(element);
        if (entry == null) {
            entry = new Entry();
            ENTRIES.put(element, entry);
        }
        return entry;
    }

    
    private static boolean parseLine(String line, int w, int h) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return true;
        }
        String[] parts = trimmed.split(";");
        if (parts.length < 6) {
            return false;
        }
        Element element = Element.byId(parts[0].trim().toLowerCase(Locale.ROOT));
        if (element == null) {
            return true;
        }
        try {
            Entry entry = entry(element);
            entry.anchor = Anchor.byName(parts[1].trim());
            entry.marginX = Float.parseFloat(parts[2].trim());
            entry.marginY = Float.parseFloat(parts[3].trim());
            entry.scale = Math.max(0.5F, Math.min(2.0F, Float.parseFloat(parts[4].trim())));
            entry.visible = Boolean.parseBoolean(parts[5].trim());
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    
    private static void migrateV1(String line, int w, int h) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return;
        }
        String[] parts = trimmed.split(";");
        if (parts.length < 5) {
            return;
        }
        Element element = Element.byId(parts[0].trim().toLowerCase(Locale.ROOT));
        if (element == null) {
            return;
        }
        try {
            float x = Float.parseFloat(parts[1].trim());
            float y = Float.parseFloat(parts[2].trim());
            float scale = Math.max(0.5F, Math.min(2.0F, Float.parseFloat(parts[3].trim())));
            boolean visible = Boolean.parseBoolean(parts[4].trim());
            Anchor anchor = nearestAnchor(x, y);
            Entry entry = entry(element);
            entry.scale = scale;
            entry.visible = visible;
            entry.anchor = anchor;
            entry.marginX = x * Math.max(1, w) - baseX(element, anchor, scale, w);
            entry.marginY = y * Math.max(1, h) - baseY(element, anchor, scale, h);
        } catch (NumberFormatException ignored) {
        }
    }

    private static Anchor nearestAnchor(float x, float y) {
        int col = x < 1.0F / 3.0F ? 0 : (x > 2.0F / 3.0F ? 2 : 1);
        int row = y < 1.0F / 3.0F ? 0 : (y > 2.0F / 3.0F ? 2 : 1);
        for (Anchor anchor : Anchor.values()) {
            if (anchor.x == col && anchor.y == row) {
                return anchor;
            }
        }
        return Anchor.CENTER;
    }

    private static float baseX(Element element, Anchor anchor, float scale, int w) {
        float halfW = element.width * scale / 2.0F;
        return switch (anchor.x) {
            case 0 -> halfW;
            case 2 -> w - halfW;
            default -> w / 2.0F;
        };
    }

    private static float baseY(Element element, Anchor anchor, float scale, int h) {
        float halfH = element.height * scale / 2.0F;
        return switch (anchor.y) {
            case 0 -> halfH;
            case 2 -> h - halfH;
            default -> h / 2.0F;
        };
    }

    public static void save() {
        StringBuilder out = new StringBuilder();
        out.append("# Project MACH HUD layout v3: id;anchor;marginX;marginY;scale;visible;font\n");
        for (Element element : Element.values()) {
            Entry entry = entry(element);
            out.append(element.id).append(';')
                    .append(entry.anchor.name()).append(';')
                    .append(String.format(Locale.ROOT, "%.2f;%.2f;%.3f;%s",
                            entry.marginX, entry.marginY, entry.scale, entry.visible))
                    .append('\n');
        }
        try {
            Files.writeString(file(), out.toString(), StandardCharsets.UTF_8);
            dirty = false;
            lastKnownModified = Files.getLastModifiedTime(file()).toMillis();
        } catch (IOException ignored) {
            dirty = true;
        }
    }

    public static boolean isDirty() {
        return dirty;
    }

    
    public static float[] centre(Element element, int w, int h) {
        ensureLoaded(w, h);
        Entry entry = entry(element);
        float cx = baseX(element, entry.anchor, entry.scale, w) + entry.marginX;
        float cy = baseY(element, entry.anchor, entry.scale, h) + entry.marginY;
        return clampCentre(element, cx, cy, w, h);
    }

    private static float[] clampCentre(Element element, float px, float py, int w, int h) {
        float scale = scale(element);
        float halfW = element.width * scale / 2.0F;
        float halfH = element.height * scale / 2.0F;
        float maxX = Math.max(halfW + 4.0F, w - halfW - 4.0F);
        float maxY = Math.max(halfH + 4.0F, h - halfH - 4.0F);
        return new float[]{Math.max(halfW + 4.0F, Math.min(maxX, px)),
                Math.max(halfH + 4.0F, Math.min(maxY, py))};
    }

    public static float scale(Element element) {
        return entry(element).scale;
    }

    public static boolean visible(Element element) {
        return entry(element).visible;
    }

    public static Anchor anchor(Element element) {
        return entry(element).anchor;
    }

    
    public static void setCentre(Element element, float px, float py, int w, int h) {
        Entry entry = entry(element);
        entry.marginX = px - baseX(element, entry.anchor, entry.scale, w);
        entry.marginY = py - baseY(element, entry.anchor, entry.scale, h);
        dirty = true;
    }

    
    public static void setAnchor(Element element, Anchor anchor, int w, int h) {
        Entry entry = entry(element);
        entry.anchor = anchor;
        dirty = true;
    }

    public static void setScale(Element element, float scale) {
        entry(element).scale = Math.max(0.5F, Math.min(2.0F, scale));
        dirty = true;
    }

    public static void setVisible(Element element, boolean visible) {
        entry(element).visible = visible;
        dirty = true;
    }

    public static void resetAll(int w, int h) {
        defaults(w, h);
        dirty = true;
    }

    
    public static float[] bounds(Element element, int w, int h) {
        float[] centre = centre(element, w, h);
        float scale = scale(element);
        float halfW = element.width * scale / 2.0F;
        float halfH = element.height * scale / 2.0F;
        return new float[]{centre[0] - halfW, centre[1] - halfH, centre[0] + halfW, centre[1] + halfH};
    }

    public static void push(GuiGraphics graphics, Element element, float defX, float defY) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        float[] centre = centre(element, w, h);
        float scale = scale(element);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centre[0], centre[1], 0.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-defX, -defY, 0.0F);
    }

    
    public static void push(GuiGraphics graphics, Element element, float defX, float defY, boolean ignoredScaleFlag) {
        push(graphics, element, defX, defY);
    }
    public static void pop(GuiGraphics graphics) {
        graphics.pose().popPose();
    }

    
    public static void reloadIfChanged() {
        long now = System.currentTimeMillis();
        if (now - lastReloadCheck < 500L) {
            return;
        }
        lastReloadCheck = now;
        try {
            Path path = file();
            if (!Files.exists(path)) {
                return;
            }
            long modified = Files.getLastModifiedTime(path).toMillis();
            if (modified == lastKnownModified) {
                return;
            }
            lastKnownModified = modified;
            if (!loaded) {
                return;
            }
            ENTRIES.clear();
            for (Element element : Element.values()) {
                ENTRIES.put(element, new Entry());
            }
            int w = Minecraft.getInstance().getWindow().getGuiScaledWidth();
            int h = Minecraft.getInstance().getWindow().getGuiScaledHeight();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                if (!parseLine(line, w, h)) {
                    migrateV1(line, w, h);
                }
            }
            dirty = false;
        } catch (IOException ignored) {
        }
    }
}
