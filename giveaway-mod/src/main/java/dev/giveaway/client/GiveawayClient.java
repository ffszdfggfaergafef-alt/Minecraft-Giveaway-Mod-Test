package dev.giveaway.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.giveaway.core.Engine;
import dev.giveaway.core.Twitch;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class GiveawayClient implements ClientModInitializer {
    public static final Engine ENGINE = new Engine();
    public static final Twitch TWITCH = new Twitch();
    public static String channel = "";
    private static final Path SAVE = FabricLoader.getInstance().getConfigDir().resolve("giveaway-channel.txt");

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("giveaway", "main"));
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.giveaway.open", InputConstants.Type.KEYSYM, InputConstants.KEY_F8, category));

        try {
            if (Files.exists(SAVE)) channel = Files.readString(SAVE).trim();
        } catch (IOException ignored) { }
        if (!channel.isEmpty()) TWITCH.connect(channel);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // chat is handled here so games keep running while the menu is closed
            Twitch.Message m;
            while ((m = TWITCH.inbox.poll()) != null)
                ENGINE.onChat(m.login(), m.display(), m.text(), System.currentTimeMillis());
            ENGINE.tick(System.currentTimeMillis());
            while (open.consumeClick())
                if (client.screen == null) client.setScreen(new GiveawayScreen());
        });
    }

    public static void connect(String name) {
        channel = name.trim();
        TWITCH.connect(channel);
        try {
            Files.writeString(SAVE, channel);
        } catch (IOException ignored) { }
    }
}
