package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;










public class HudFrameStream {

    private static final String ENDPOINT = "http://127.0.0.1:7691/api/frame";
    private static final String WANTED_ENDPOINT = "http://127.0.0.1:7691/api/frame/wanted";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "projectmach-frame-stream");
        thread.setDaemon(true);
        return thread;
    });

    private static long lastCapture;
    private static long lastWantedCheck;
    private static volatile boolean wanted;
    private static final AtomicBoolean busy = new AtomicBoolean(false);
    private static ByteBuffer pixelBuffer;

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        long now = System.currentTimeMillis();
        if (busy.get() || now - lastCapture < 1200L) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (now - lastWantedCheck > 1500L) {
            lastWantedCheck = now;
            checkWanted();
        }
        if (!wanted) {
            return;
        }
        int width = mc.getWindow().getWidth();
        int height = mc.getWindow().getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        lastCapture = now;
        try {
            int needed = width * height * 4;
            if (pixelBuffer == null || pixelBuffer.capacity() < needed) {
                pixelBuffer = ByteBuffer.allocateDirect(needed);
            }
            pixelBuffer.clear();
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixelBuffer);
            
            ByteBuffer frame = pixelBuffer;
            int frameWidth = width;
            int frameHeight = height;
            int guiWidth = mc.getWindow().getGuiScaledWidth();
            int guiHeight = mc.getWindow().getGuiScaledHeight();
            WORKER.submit(() -> encodeAndSend(frame, frameWidth, frameHeight, guiWidth, guiHeight));
        } catch (Throwable ignored) {
            busy.set(false);
        }
    }

    private static void checkWanted() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(WANTED_ENDPOINT))
                .timeout(Duration.ofMillis(400))
                .GET()
                .build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            if (error != null || response == null || response.statusCode() != 200) {
                wanted = false;
                return;
            }
            wanted = response.body().contains("\"wanted\":true");
        });
    }

    private static void encodeAndSend(ByteBuffer buffer, int width, int height, int guiWidth, int guiHeight) {
        try {
            int targetWidth = 960;
            int targetHeight = Math.max(1, height * targetWidth / width);
            BufferedImage image = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
            float ratioX = (float) width / (float) targetWidth;
            float ratioY = (float) height / (float) targetHeight;
            for (int y = 0; y < targetHeight; y++) {
                int srcY = height - 1 - Math.min(height - 1, Math.round(y * ratioY)); 
                int rowStart = srcY * width * 4;
                for (int x = 0; x < targetWidth; x++) {
                    int srcX = Math.min(width - 1, Math.round(x * ratioX));
                    int index = rowStart + srcX * 4;
                    int r = buffer.get(index) & 0xFF;
                    int g = buffer.get(index + 1) & 0xFF;
                    int b = buffer.get(index + 2) & 0xFF;
                    image.setRGB(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
                }
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            String base64 = Base64.getEncoder().encodeToString(png.toByteArray());
            String json = "{\"image\":\"" + base64 + "\",\"width\":" + width + ",\"height\":" + height
                    + ",\"guiWidth\":" + guiWidth + ",\"guiHeight\":" + guiHeight + "}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT))
                    .timeout(Duration.ofMillis(1500))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HTTP.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (Throwable ignored) {
            
        } finally {
            busy.set(false);
        }
    }
}
