package dev.giveaway.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Read-only Twitch chat. Needs only the channel name: no password or token. */
public final class Twitch {
    public record Message(String login, String display, String text) {}

    public final ConcurrentLinkedQueue<Message> inbox = new ConcurrentLinkedQueue<>();
    private volatile String status = "Not connected";
    private volatile SSLSocket socket;
    private volatile int generation;

    public String status() { return status; }

    public synchronized void connect(String name) {
        disconnect();
        String channel = name.trim().toLowerCase(Locale.ROOT).replace("#", "").replace("@", "");
        if (!channel.matches("[a-z0-9_]{2,25}")) { status = "That is not a Twitch name"; return; }
        int mine = generation;
        status = "Connecting...";
        Thread t = new Thread(() -> run(channel, mine), "giveaway-twitch");
        t.setDaemon(true);
        t.start();
    }

    public synchronized void disconnect() {
        generation++;
        status = "Not connected";
        SSLSocket s = socket;
        if (s != null) try { s.close(); } catch (IOException ignored) { }
    }

    private void run(String channel, int mine) {
        while (mine == generation) {
            try (SSLSocket s = (SSLSocket) SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697)) {
                if (mine != generation) return;
                socket = s;
                s.setSoTimeout(360_000);   // Twitch pings about every 5 minutes
                var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                var out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                send(out, "CAP REQ :twitch.tv/tags");
                send(out, "NICK justinfan" + (10000 + (int) (Math.random() * 80000)));   // anonymous login
                send(out, "JOIN #" + channel);
                String line;
                while (mine == generation && (line = in.readLine()) != null) {
                    if (line.startsWith("PING")) send(out, "PONG" + line.substring(4));
                    else if (line.contains(" 366 ")) status = "Connected to " + channel;
                    else {
                        Message m = parse(line);
                        if (m != null) inbox.add(m);
                    }
                }
            } catch (IOException e) {
                // fall through and retry
            }
            if (mine != generation) return;
            status = "Reconnecting...";
            try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
        }
    }

    private static void send(BufferedWriter out, String line) throws IOException {
        out.write(line + "\r\n");
        out.flush();
    }

    private static final Pattern PRIVMSG =
            Pattern.compile("^(?:@(\\S+) )?:([a-z0-9_]+)!\\S+ PRIVMSG #\\S+ :(.*)$");

    public static Message parse(String line) {
        Matcher m = PRIVMSG.matcher(line);
        if (!m.matches()) return null;
        String login = m.group(2);
        String display = login;
        if (m.group(1) != null)
            for (String tag : m.group(1).split(";"))
                if (tag.startsWith("display-name=") && tag.substring(13).matches("[A-Za-z0-9_]+"))
                    display = tag.substring(13);
        // some chat apps add an invisible character to repeated messages
        String text = m.group(3).replace("\uDB40\uDC00", "").trim();
        return new Message(login, display, text);
    }
}
