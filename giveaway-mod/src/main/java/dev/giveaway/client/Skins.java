package dev.giveaway.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.giveaway.core.Engine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Downloads skin pictures from mc-heads.net and draws them. */
public final class Skins {
    private record Picture(Identifier id, int width, int height) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Map<String, Picture> CACHE = new HashMap<>();

    public static void head(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        Picture p = get("avatar", name);
        if (p == null) g.fill(x, y, x + size, y + size, 0xFF3A3F55);
        else draw(g, p, x, y, size, size);
    }

    public static void body(GuiGraphicsExtractor g, String name, int centerX, int y, int height) {
        Picture p = get("body", name);
        if (p == null) return;
        int width = height * p.width() / p.height();
        draw(g, p, centerX - width / 2, y, width, height);
    }

    private static void draw(GuiGraphicsExtractor g, Picture p, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, p.id(), x, y, 0f, 0f, w, h,
                p.width(), p.height(), p.width(), p.height());
    }

    /** Returns null while the picture is still downloading. Only call from the render thread. */
    private static Picture get(String kind, String name) {
        if (!Engine.validName(name)) name = "MHF_Steve";
        String key = kind + "/" + name.toLowerCase(Locale.ROOT);
        if (CACHE.containsKey(key)) return CACHE.get(key);
        CACHE.put(key, null);
        var request = HttpRequest.newBuilder(URI.create("https://mc-heads.net/" + kind + "/" + name + "/100"))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "giveaway-mod")
                .build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).thenAccept(response -> {
            if (response.statusCode() != 200) return;
            try (InputStream in = response.body()) {
                NativeImage image = NativeImage.read(in);
                Minecraft.getInstance().execute(() -> {
                    Identifier id = Identifier.fromNamespaceAndPath("giveaway", "skin/" + key);
                    Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> key, image));
                    CACHE.put(key, new Picture(id, image.getWidth(), image.getHeight()));
                });
            } catch (Exception ignored) {
                // keeps the grey placeholder
            }
        });
        return null;
    }
}
