package dev.giveaway.client;

import dev.giveaway.core.Engine;
import dev.giveaway.core.Games;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class GiveawayScreen extends Screen {
    private enum Tab { GAMES, LIVE, PLAYERS, AUCTION }

    private static final int GOLD = 0xFFFFC940, CYAN = 0xFF4DE8FF, WHITE = 0xFFFFFFFF, GREY = 0xFF9AA0B8, GREEN = 0xFF5CFF8A;

    // remembered between openings
    private static Tab tab = Tab.GAMES;
    private static int category = 0, page = 0, playerPage = 0;
    private static String itemName = "";

    private final Engine engine = GiveawayClient.ENGINE;
    private int left, top, w, h;
    private boolean auctionWasRunning;

    public GiveawayScreen() { super(Component.literal("Giveaway")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        w = Math.min(width - 4, 440);
        h = Math.min(height - 4, 250);
        left = (width - w) / 2;
        top = (height - h) / 2;
        auctionWasRunning = engine.auctionRunning;

        EditBox channel = new EditBox(font, left + w - 204, top + 6, 130, 16, Component.literal("Twitch name"));
        channel.setMaxLength(25);
        channel.setHint(Component.literal("twitch name"));
        channel.setValue(GiveawayClient.channel);
        addRenderableWidget(channel);
        button("Connect", left + w - 70, top + 5, 64, () -> GiveawayClient.connect(channel.getValue()));

        int tw = (w - 12) / 4;
        for (Tab t : Tab.values())
            button((t == tab ? "§e§l" : "") + t.name(), left + 6 + t.ordinal() * tw, top + 28, tw - 2,
                    () -> { tab = t; rebuildWidgets(); });

        switch (tab) {
            case GAMES -> initGames();
            case LIVE -> {
                button("End Now", left + 8, top + h - 24, 90, engine::resolve);
                button("Cancel", left + 102, top + h - 24, 90, engine::stop);
            }
            case PLAYERS -> initPlayers();
            case AUCTION -> initAuction();
        }
    }

    private void initGames() {
        List<String> categories = Games.categories();
        int rowHeight = Math.min(15, (h - 58) / categories.size());
        for (int i = 0; i < categories.size(); i++) {
            int index = i;
            addRenderableWidget(Button.builder(
                            Component.literal((i == category ? "§b▶ " : "") + categories.get(i)),
                            b -> { category = index; page = 0; rebuildWidgets(); })
                    .bounds(left + 6, top + 52 + i * rowHeight, 110, rowHeight - 1).build());
        }
        List<Games.Game> games = Games.in(categories.get(category));
        int rows = Math.max(1, (h - 80) / 20);
        int perPage = rows * 2;
        int pages = (games.size() + perPage - 1) / perPage;
        page = Math.min(page, pages - 1);
        int gw = (w - 128) / 2;
        for (int i = page * perPage; i < Math.min(games.size(), (page + 1) * perPage); i++) {
            Games.Game game = games.get(i);
            int n = i - page * perPage;
            button(game.name(), left + 122 + (n % 2) * gw, top + 52 + (n / 2) * 20, gw - 4, () -> {
                if (engine.running) { tab = Tab.LIVE; }
                else if (engine.start(game, System.currentTimeMillis())) tab = Tab.LIVE;
                rebuildWidgets();
            });
        }
        button("<", left + 122, top + h - 24, 24, () -> { page = (page + pages - 1) % pages; rebuildWidgets(); });
        button(">", left + 150, top + h - 24, 24, () -> { page = (page + 1) % pages; rebuildWidgets(); });
    }

    private void initPlayers() {
        button(engine.joinsOpen ? "§aJoins: OPEN" : "§cJoins: CLOSED", left + 8, top + h - 24, 100,
                () -> { engine.joinsOpen = !engine.joinsOpen; rebuildWidgets(); });
        button("Clear All", left + 112, top + h - 24, 70, () -> {
            if (!engine.running) engine.players.clear();
            playerPage = 0;
        });
        button("<", left + 188, top + h - 24, 24, () -> playerPage = Math.max(0, playerPage - 1));
        button(">", left + 216, top + h - 24, 24, () -> playerPage++);
    }

    private void initAuction() {
        if (engine.auctionRunning) {
            button("End Auction", left + 8, top + h - 24, 100, () -> { engine.endAuction(); rebuildWidgets(); });
            return;
        }
        EditBox item = new EditBox(font, left + 8, top + 64, w - 16, 18, Component.literal("Prize"));
        item.setMaxLength(60);
        item.setHint(Component.literal("what are you auctioning? e.g. 64x Skeleton Spawner"));
        item.setValue(itemName);
        item.setResponder(s -> itemName = s);
        addRenderableWidget(item);
        int[] times = {30, 60, 120};
        for (int i = 0; i < times.length; i++) {
            int seconds = times[i];
            button("Start " + seconds + "s", left + 8 + i * 84, top + h - 24, 80, () -> {
                engine.startAuction(itemName, seconds, System.currentTimeMillis());
                rebuildWidgets();
            });
        }
    }

    private void button(String label, int x, int y, int bw, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, bw, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (tab == Tab.AUCTION && auctionWasRunning != engine.auctionRunning) rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        // panel with a slowly shifting rainbow border
        int border = java.awt.Color.HSBtoRGB((now % 6000) / 6000f, 0.65f, 1f) | 0xFF000000;
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, border);
        g.fillGradient(left, top, left + w, top + h, 0xFF1B1E33, 0xFF0B0C16);
        g.fill(left, top + 49, left + w, top + 50, 0x55FFFFFF);

        g.text(font, "§lGIVEAWAY", left + 8, top + 7, GOLD, true);
        g.text(font, GiveawayClient.TWITCH.status(), left + 8, top + 18,
                GiveawayClient.TWITCH.status().startsWith("Connected") ? GREEN : GREY, false);

        switch (tab) {
            case GAMES -> g.text(font, engine.auctionRunning ? "Finish the auction first"
                    : engine.players.isEmpty() ? "Need a !join before you can play"
                    : engine.players.size() + " joined  |  " + Games.ALL.size() + " games",
                    left + 182, top + h - 19, GREY, false);
            case LIVE -> drawLive(g, now);
            case PLAYERS -> drawPlayers(g);
            case AUCTION -> drawAuction(g, now);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);   // buttons and text boxes
    }

    private void drawLive(GuiGraphicsExtractor g, long now) {
        int cx = left + w / 2;
        if (engine.game != null) g.centeredText(font, "§l" + engine.game.name(), cx, top + 56, CYAN);
        g.centeredText(font, engine.prompt, cx, top + 70, engine.winner != null && !engine.running ? GOLD : WHITE);

        if (engine.running) {
            g.centeredText(font, Math.max(0, (engine.endsAt - now) / 1000 + 1) + "s", cx, top + 84, GOLD);
            if (engine.game.mechanic() == Games.Mechanic.DRAW) drawAnimation(g, now);
            else g.centeredText(font, engine.entryCount() + " answers locked in", cx, top + 104, GREY);
        } else if (engine.winner != null) {
            int bodyHeight = h - 130;
            // confetti
            for (int i = 0; i < 60; i++) {
                int x = left + 4 + (i * 73) % (w - 10);
                int y = top + 52 + (int) ((now / (12 + i % 7) + i * 41L) % (h - 84));
                g.fill(x, y, x + 3, y + 3, java.awt.Color.HSBtoRGB(i / 17f, 0.8f, 1f) | 0xFF000000);
            }
            Skins.body(g, engine.winner.mcName, cx, top + 84, bodyHeight);
            g.centeredText(font, "Minecraft: " + engine.winner.mcName, cx, top + 86 + bodyHeight, GREEN);
        }
    }

    private void drawAnimation(GuiGraphicsExtractor g, long now) {
        List<Engine.Player> all = new ArrayList<>(engine.players.values());
        Engine.Player win = engine.winner;
        float t = Math.min(1f, (now - engine.startedAt) / 6500f);
        int cx = left + w / 2;
        switch (engine.game.style()) {
            case REEL -> {
                // slows down and stops with the winner in the middle
                double end = all.indexOf(win) + all.size() * Math.max(2, 40 / all.size());
                double pos = end * (1 - Math.pow(1 - t, 3));
                g.enableScissor(left + 6, top + 96, left + w - 6, top + 160);
                for (int k = -5; k <= 5; k++) {
                    int i = (int) Math.floor(pos) + k;
                    Engine.Player p = all.get(Math.floorMod(i, all.size()));
                    int x = cx - 20 + (int) ((i - pos) * 48);
                    Skins.head(g, p.mcName, x, top + 100, 40);
                    g.centeredText(font, shorten(p.display), x + 20, top + 144, WHITE);
                }
                g.disableScissor();
                g.fill(cx - 1, top + 96, cx + 1, top + 100, GOLD);
                g.fill(cx - 1, top + 156, cx + 1, top + 162, GOLD);
            }
            case ELIMINATION -> {
                List<Engine.Player> alive = new ArrayList<>(all);
                alive.remove(win);
                int keep = (int) Math.ceil(alive.size() * (1 - t));
                List<Engine.Player> shown = new ArrayList<>(alive.subList(0, keep));
                shown.add(Math.floorMod(win.login.hashCode(), shown.size() + 1), win);
                int cols = (w - 20) / 26;
                for (int i = 0; i < Math.min(shown.size(), cols * 4); i++)
                    Skins.head(g, shown.get(i).mcName, left + 10 + (i % cols) * 26, top + 98 + (i / cols) * 26, 22);
                g.centeredText(font, shown.size() + " left", cx, top + h - 38, GREY);
            }
            case RACE -> {
                List<Engine.Player> racers = new ArrayList<>(all);
                racers.remove(win);
                racers = new ArrayList<>(racers.subList(0, Math.min(5, racers.size())));
                racers.add(Math.floorMod(win.login.hashCode(), racers.size() + 1), win);
                int track = w - 130;
                for (int i = 0; i < racers.size(); i++) {
                    Engine.Player p = racers.get(i);
                    double speed = p == win ? 1.0 : 0.72 + Math.floorMod(p.login.hashCode(), 20) / 100.0;
                    double wobble = Math.sin(t * 14 + i * 2) * 0.05 * (1 - t);
                    int x = left + 90 + (int) (track * Math.min(1, Math.max(0, t * speed + wobble)));
                    int y = top + 98 + i * 19;
                    g.text(font, shorten(p.display), left + 8, y + 4, WHITE, false);
                    g.fill(left + 90, y + 15, left + 90 + track + 16, y + 16, 0x44FFFFFF);
                    Skins.head(g, p.mcName, x, y, 15);
                }
            }
        }
    }

    private void drawPlayers(GuiGraphicsExtractor g) {
        List<Engine.Player> all = new ArrayList<>(engine.players.values());
        if (all.isEmpty()) {
            g.centeredText(font, "Viewers type !join or !join TheirMinecraftName", left + w / 2, top + 90, GREY);
            return;
        }
        int rows = Math.max(1, (h - 82) / 22), cols = 3, per = rows * cols;
        playerPage = Math.min(playerPage, (all.size() - 1) / per);
        int cw = (w - 16) / cols;
        for (int i = playerPage * per; i < Math.min(all.size(), (playerPage + 1) * per); i++) {
            int n = i - playerPage * per;
            int x = left + 8 + (n % cols) * cw, y = top + 54 + (n / cols) * 22;
            Skins.head(g, all.get(i).mcName, x, y, 18);
            g.text(font, shorten(all.get(i).display), x + 22, y + 5, WHITE, false);
        }
        g.text(font, all.size() + " joined", left + 250, top + h - 19, GOLD, false);
    }

    private void drawAuction(GuiGraphicsExtractor g, long now) {
        int cx = left + w / 2;
        if (engine.auctionRunning) {
            g.centeredText(font, "§l" + engine.auctionItem, cx, top + 56, GOLD);
            g.centeredText(font, "Type !bid 5k / 2.5m / 1b   -   " + Math.max(0, (engine.auctionEndsAt - now) / 1000) + "s left",
                    cx, top + 70, WHITE);
            List<Engine.Bid> top5 = engine.topBids();
            for (int i = 0; i < Math.min(5, top5.size()); i++) {
                Engine.Bid bid = top5.get(i);
                int y = top + 86 + i * 20;
                Skins.head(g, skinFor(bid.login()), left + 60, y, 16);
                g.text(font, bid.display(), left + 84, y + 4, i == 0 ? GOLD : WHITE, false);
                g.text(font, String.format("$%,d", bid.amount()), left + w - 140, y + 4, GREEN, false);
            }
            return;
        }
        g.text(font, engine.running ? "Finish the current game first" : "Prize name", left + 8, top + 54, GREY, false);
        Engine.Bid win = engine.auctionWinner;
        if (win != null) {
            String line = win.display() + " won " + engine.auctionItem + " for " + String.format("$%,d", win.amount());
            g.centeredText(font, line, cx, top + 90, GOLD);
            Skins.body(g, skinFor(win.login()), cx, top + 102, h - 132);
        }
    }

    private String skinFor(String login) {
        Engine.Player p = engine.players.get(login);
        return p == null ? login : p.mcName;
    }

    private static String shorten(String s) { return s.length() > 10 ? s.substring(0, 9) + "." : s; }
}
