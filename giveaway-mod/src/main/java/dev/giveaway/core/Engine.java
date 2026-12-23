package dev.giveaway.core;

import dev.giveaway.core.Games.Game;
import dev.giveaway.core.Games.Mechanic;

import java.util.*;

/** All game and auction rules. No Minecraft code, so it can be tested alone. Call from one thread. */
public final class Engine {
    public static final class Player {
        public final String login;
        public String display;
        public String mcName;
        Player(String login, String display, String mcName) {
            this.login = login; this.display = display; this.mcName = mcName;
        }
    }

    public record Bid(String login, String display, long amount) {}

    private final Random random;
    public final Map<String, Player> players = new LinkedHashMap<>();
    public boolean joinsOpen = true;

    // current round
    public Game game;
    public boolean running;
    public String prompt = "Pick a game";
    public Player winner;
    public long startedAt, endsAt;
    private String answer = "";
    private int target;
    private final Map<String, String> entries = new LinkedHashMap<>();

    // auction
    public boolean auctionRunning;
    public String auctionItem = "";
    public long auctionEndsAt;
    public final Map<String, Bid> bids = new HashMap<>();
    public Bid auctionWinner;

    public Engine() { this(new Random()); }
    public Engine(Random random) { this.random = random; }

    public void onChat(String login, String display, String message, long now) {
        String msg = message.trim();
        if (msg.isEmpty()) return;
        String[] parts = msg.split("\\s+");
        String command = parts[0].toLowerCase(Locale.ROOT);

        if (command.equals("!join")) {
            // no new joins while a draw animates, so the reel does not jump
            if (!joinsOpen || (running && game.mechanic() == Mechanic.DRAW)) return;
            String mc = parts.length > 1 && validName(parts[1]) ? parts[1] : login;
            Player p = players.get(login);
            if (p == null) players.put(login, new Player(login, display, mc));
            else p.mcName = mc;   // joining again changes the skin
            return;
        }
        if (command.equals("!leave")) { if (!running) players.remove(login); return; }
        if (command.equals("!bid")) {
            if (parts.length > 1) bid(login, display, parts[1], now);
            return;
        }
        Player p = players.get(login);
        if (running && p != null && now < endsAt) play(p, msg.toLowerCase(Locale.ROOT));
    }

    public static boolean validName(String name) { return name.matches("[A-Za-z0-9_]{1,16}"); }

    /** Returns false if the game cannot start. */
    public boolean start(Game g, long now) {
        if (auctionRunning) { prompt = "Finish the auction first"; return false; }
        if (players.isEmpty()) { prompt = "Nobody has typed !join yet"; return false; }
        game = g; winner = null; running = true; entries.clear(); startedAt = now;
        int seconds = 30;
        switch (g.mechanic()) {
            case DRAW -> {
                winner = randomOf(players.values());
                seconds = 7;
                prompt = "Drawing a winner...";
            }
            case PICK -> {
                answer = g.data().get(random.nextInt(g.data().size()));
                prompt = "Type one: " + String.join(" / ", g.data());
            }
            case NUMBER -> {
                target = 1 + random.nextInt(g.number());
                seconds = 90;
                prompt = "Guess the number from 1 to " + g.number();
            }
            case CLOSEST -> {
                target = 1 + random.nextInt(g.number());
                prompt = "One guess each, 1 to " + g.number() + ". Closest wins";
            }
            case UNIQUE -> prompt = "Lowest number nobody else picks, 1 to " + g.number();
            case ROLL -> prompt = "Type !roll. Highest d" + g.number() + " wins";
            case TYPE, SCRAMBLE, BACKWARDS, MISSING -> {
                answer = g.data().get(random.nextInt(g.data().size()));
                seconds = g.number();
                prompt = switch (g.mechanic()) {
                    case TYPE -> "First to type: " + answer.toUpperCase(Locale.ROOT);
                    case SCRAMBLE -> "Unscramble: " + scramble(answer).toUpperCase(Locale.ROOT);
                    case BACKWARDS -> "Type it forwards: " + new StringBuilder(answer).reverse().toString().toUpperCase(Locale.ROOT);
                    default -> "Fill it in: " + blank(answer).toUpperCase(Locale.ROOT);
                };
            }
            case MATH -> { seconds = 45; prompt = "Solve: " + math(g.number()); }
            case TRIVIA -> {
                String[] qa = g.data().get(random.nextInt(g.data().size())).split("\\|");
                prompt = qa[0]; answer = qa[1]; seconds = g.number();
            }
        }
        endsAt = now + seconds * 1000L;
        return true;
    }

    private void play(Player p, String msg) {
        Mechanic m = game.mechanic();
        switch (m) {
            case DRAW -> { }
            case PICK -> { if (game.data().contains(msg)) entries.putIfAbsent(p.login, msg); }
            case ROLL -> {
                if (msg.equals("!roll"))
                    entries.computeIfAbsent(p.login, k -> String.valueOf(1 + random.nextInt(game.number())));
            }
            case NUMBER -> { if (parse(msg) == target) finish(p); }
            case CLOSEST, UNIQUE -> {
                int n = parse(msg);
                if (n >= 1 && n <= game.number()) entries.putIfAbsent(p.login, String.valueOf(n));
            }
            case MATH -> { if (msg.equals(answer)) finish(p); }
            default -> { if (msg.equals(answer)) finish(p); }
        }
    }

    public void tick(long now) {
        if (running && now >= endsAt) resolve();
        if (auctionRunning && now >= auctionEndsAt) endAuction();
    }

    /** Ends the round now and works out the winner. */
    public void resolve() {
        if (!running) return;
        Player result = null;
        String reveal = "";
        switch (game.mechanic()) {
            case DRAW -> result = winner;
            case PICK -> {
                reveal = "It was " + answer.toUpperCase(Locale.ROOT) + ". ";
                List<Player> right = new ArrayList<>();
                entries.forEach((k, v) -> { if (v.equals(answer)) right.add(players.get(k)); });
                if (!right.isEmpty()) result = randomOf(right);
            }
            case CLOSEST -> {
                reveal = "It was " + target + ". ";
                int best = Integer.MAX_VALUE;
                for (var e : entries.entrySet()) {
                    int diff = Math.abs(Integer.parseInt(e.getValue()) - target);
                    if (diff < best) { best = diff; result = players.get(e.getKey()); }
                }
            }
            case UNIQUE -> {
                Map<Integer, List<String>> byNumber = new TreeMap<>();
                entries.forEach((k, v) -> byNumber.computeIfAbsent(Integer.parseInt(v), x -> new ArrayList<>()).add(k));
                for (var e : byNumber.entrySet())
                    if (e.getValue().size() == 1) {
                        result = players.get(e.getValue().get(0));
                        reveal = "Number " + e.getKey() + ". ";
                        break;
                    }
            }
            case ROLL -> {
                int best = 0;
                List<Player> top = new ArrayList<>();
                for (var e : entries.entrySet()) {
                    int v = Integer.parseInt(e.getValue());
                    if (v > best) { best = v; top.clear(); }
                    if (v == best) top.add(players.get(e.getKey()));
                }
                if (!top.isEmpty()) { result = randomOf(top); reveal = "Rolled " + best + ". "; }
            }
            case NUMBER -> reveal = "Time! It was " + target + ". ";
            default -> reveal = "Time! It was " + answer.toUpperCase(Locale.ROOT) + ". ";
        }
        finish(result);
        prompt = reveal + (result == null ? "No winner" : result.display + " WINS!");
    }

    private void finish(Player p) {
        winner = p;
        running = false;
        if (p != null) prompt = p.display + " WINS!";
    }

    public void stop() { running = false; winner = null; prompt = "Round cancelled"; }

    public int entryCount() { return entries.size(); }

    // ---- auction ----

    public void startAuction(String item, int seconds, long now) {
        if (running) return;
        auctionItem = item.isBlank() ? "Mystery Prize" : item.trim();
        auctionRunning = true;
        auctionWinner = null;
        bids.clear();
        auctionEndsAt = now + seconds * 1000L;
    }

    private void bid(String login, String display, String text, long now) {
        if (!auctionRunning || now >= auctionEndsAt) return;
        long amount = money(text);
        List<Bid> top = topBids();
        if (amount <= 0 || (!top.isEmpty() && amount <= top.get(0).amount())) return;
        bids.put(login, new Bid(login, display, amount));
        if (auctionEndsAt - now < 10_000) auctionEndsAt = now + 10_000;   // anti-snipe
    }

    public List<Bid> topBids() {
        return bids.values().stream().sorted((a, b) -> Long.compare(b.amount(), a.amount())).toList();
    }

    public void endAuction() {
        if (!auctionRunning) return;
        auctionRunning = false;
        List<Bid> top = topBids();
        auctionWinner = top.isEmpty() ? null : top.get(0);
    }

    /** "500", "5k", "2.5m", "1b". Returns -1 if it is not a valid amount. */
    public static long money(String text) {
        var m = java.util.regex.Pattern.compile("(\\d{1,12})(\\.\\d{1,3})?([kmb])?")
                .matcher(text.toLowerCase(Locale.ROOT).replace(",", "").replace("$", ""));
        if (!m.matches()) return -1;
        double value = Double.parseDouble(m.group(1) + (m.group(2) == null ? "" : m.group(2)));
        String unit = m.group(3) == null ? "" : m.group(3);
        long scale = switch (unit) { case "k" -> 1_000L; case "m" -> 1_000_000L; case "b" -> 1_000_000_000L; default -> 1L; };
        return Math.round(value * scale);
    }

    // ---- helpers ----

    private Player randomOf(Collection<Player> c) {
        return new ArrayList<>(c).get(random.nextInt(c.size()));
    }

    private static int parse(String s) {
        return s.matches("\\d{1,9}") ? Integer.parseInt(s) : -1;
    }

    private String scramble(String word) {
        List<Character> chars = new ArrayList<>();
        for (char c : word.toCharArray()) chars.add(c);
        String out = word;
        for (int tries = 0; tries < 20 && out.equals(word); tries++) {
            Collections.shuffle(chars, random);
            StringBuilder b = new StringBuilder();
            chars.forEach(b::append);
            out = b.toString();
        }
        return out;
    }

    private String blank(String word) {
        char[] c = word.toCharArray();
        for (int i = 1; i < c.length; i += 2) c[i] = '_';
        return new String(c);
    }

    private int roll(int min, int max) { return min + random.nextInt(max - min + 1); }

    private String math(int type) {
        int a = roll(2, 12), b = roll(2, 12), c = roll(2, 20);
        int x = roll(20, 99), y = roll(20, 99);
        String text; int result;
        switch (type) {
            case 0 -> { text = a + " + " + b; result = a + b; }
            case 1 -> { text = (x * 7) + " + " + (y * 3); result = x * 7 + y * 3; }
            case 2 -> { text = (x + y) + " - " + y; result = x; }
            case 3 -> { text = (x * 11 + y * 5) + " - " + (y * 5); result = x * 11; }
            case 4 -> { text = a + " x " + b; result = a * b; }
            case 5 -> { text = x + " x " + b; result = x * b; }
            case 6 -> { text = (a * b) + " / " + b; result = a; }
            case 7 -> { text = x + " + " + y + " + " + c; result = x + y + c; }
            case 8 -> { text = a + " x " + b + " + " + c; result = a * b + c; }
            case 9 -> { text = "items in " + a + " stacks of 64"; result = a * 64; }
            case 10 -> { text = c + " squared"; result = c * c; }
            default -> { text = x + " - " + a + " x " + b; result = x - a * b; }
        }
        answer = String.valueOf(result);
        return text;
    }

    /** For tests only. */
    String answerForTest() { return game.mechanic() == Mechanic.NUMBER ? String.valueOf(target) : answer; }
}
