package wrock.core;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The one place that decides whether cheat modules may run.
 *
 * <p>Cheat modules are allowed only when the client is:</p>
 * <ul>
 *   <li>in a singleplayer world (this client hosts the integrated server),</li>
 *   <li>hosting that world over LAN ("Open to LAN": still our integrated server), or</li>
 *   <li>connected to a server whose address is in the whitelist ({@code config/wrock/safety.json}).</li>
 * </ul>
 * <p>Everything else is {@link Status#BLOCKED}, including joining <em>someone else's</em> LAN
 * world, Realms, and any connection whose address can't be determined. Out of a world the status
 * is {@link Status#NOT_IN_WORLD}, which is also not allowed, so every new connection starts with
 * every cheat module off.</p>
 *
 * <p>Whitelist matching is deliberately strict: case-insensitive host plus port (default
 * 25565). There's no subdomain or wildcard matching, so whitelisting {@code example.com}
 * does not unlock {@code mc.example.com}. Only the address the user typed counts.</p>
 *
 * <p>{@link wrock.module.Module#setEnabled} asks {@link #allows} before a cheat module's
 * {@code onEnable} runs. {@link #refresh()} runs at the start of every client tick, and a
 * transition to a disallowed state fires the listeners, which force-disable all cheat modules.</p>
 */
public final class SafetyGate {

    /** Default Java Edition port. */
    public static final int DEFAULT_PORT = 25565;

    /** Why cheats are or aren't allowed right now. */
    public enum Status {
        NOT_IN_WORLD(false, "Not in a world"),
        SINGLEPLAYER(true, "Singleplayer"),
        LAN_HOST(true, "LAN host"),
        WHITELISTED(true, "Whitelisted server"),
        BLOCKED(false, "Server not whitelisted");

        private final boolean allowed;
        private final String label;

        Status(boolean allowed, String label) {
            this.allowed = allowed;
            this.label = label;
        }

        /** @return whether cheat modules may be active */
        public boolean allowed() { return allowed; }

        /** @return short user-facing description */
        public String label() { return label; }
    }

    /**
     * Read-only view of the current connection. Implemented against {@code Minecraft} in
     * {@link MinecraftConnectionProbe} and faked in tests. Methods return primitives or a
     * string so refreshing every tick doesn't allocate.
     */
    public interface ConnectionProbe {
        /** @return whether a level and player exist and we're not tearing the world down */
        boolean inWorld();

        /** @return whether this client hosts the integrated server for the current world */
        boolean hostingIntegratedServer();

        /** @return whether the integrated server is published to LAN */
        boolean publishedToLan();

        /** @return the address the user typed for the current multiplayer server, or null */
        String serverAddress();
    }

    private final ConnectionProbe probe;
    private final List<Consumer<Status>> listeners = new CopyOnWriteArrayList<>();
    private volatile Set<String> whitelist = Set.of();
    private volatile Status status = Status.NOT_IN_WORLD;
    private String lastRawAddress;
    private String lastNormalizedAddress;

    public SafetyGate(ConnectionProbe probe, Collection<String> whitelist) {
        this.probe = probe;
        setWhitelist(whitelist);
    }

    /**
     * Pure decision function.
     *
     * @param normalizedAddress the server address after {@link #normalizeAddress}, or null
     * @param whitelist         normalized whitelist entries
     */
    public static Status evaluate(boolean inWorld, boolean hostingIntegratedServer, boolean publishedToLan,
                                  String normalizedAddress, Set<String> whitelist) {
        if (!inWorld) {
            return Status.NOT_IN_WORLD;
        }
        if (hostingIntegratedServer) {
            return publishedToLan ? Status.LAN_HOST : Status.SINGLEPLAYER;
        }
        if (normalizedAddress != null && whitelist.contains(normalizedAddress)) {
            return Status.WHITELISTED;
        }
        return Status.BLOCKED;
    }

    /**
     * Normalizes a server address to {@code host:port}: lowercase, trimmed, trailing dot removed,
     * default port added, IPv6 in brackets.
     *
     * @return the normalized form, or null if {@code raw} is empty or has a bad port
     */
    public static String normalizeAddress(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return null;
        }
        String host;
        String portText = null;
        if (s.startsWith("[")) {
            int close = s.indexOf(']');
            if (close < 0) {
                return null;
            }
            host = s.substring(1, close);
            String rest = s.substring(close + 1);
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":")) {
                    return null;
                }
                portText = rest.substring(1);
            }
        } else {
            int first = s.indexOf(':');
            int last = s.lastIndexOf(':');
            if (first >= 0 && first == last) {
                host = s.substring(0, first);
                portText = s.substring(first + 1);
            } else {
                // No colon, or a bare IPv6 literal without a port.
                host = s;
            }
        }
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty()) {
            return null;
        }
        int port = DEFAULT_PORT;
        if (portText != null) {
            try {
                port = Integer.parseInt(portText);
            } catch (NumberFormatException e) {
                return null;
            }
            if (port < 1 || port > 65535) {
                return null;
            }
        }
        return (host.indexOf(':') >= 0 ? "[" + host + "]" : host) + ":" + port;
    }

    /** Replaces the whitelist. Invalid entries are dropped. Re-evaluates immediately. */
    public void setWhitelist(Collection<String> entries) {
        Set<String> out = new LinkedHashSet<>();
        for (String e : entries) {
            String n = normalizeAddress(e);
            if (n != null) {
                out.add(n);
            }
        }
        this.whitelist = Collections.unmodifiableSet(out);
        refresh();
    }

    /** @return the normalized whitelist */
    public Set<String> whitelist() { return whitelist; }

    /**
     * Re-reads the connection and updates {@link #status()}. Fires listeners on change.
     *
     * @return the new status
     */
    public Status refresh() {
        boolean inWorld = probe.inWorld();
        boolean hosting = inWorld && probe.hostingIntegratedServer();
        boolean published = hosting && probe.publishedToLan();
        String normalized = null;
        if (inWorld && !hosting) {
            String raw = probe.serverAddress();
            // Cache by identity: ServerData.ip is a stable String while connected.
            if (raw != lastRawAddress) {
                lastRawAddress = raw;
                lastNormalizedAddress = normalizeAddress(raw);
            }
            normalized = lastNormalizedAddress;
        }
        Status next = evaluate(inWorld, hosting, published, normalized, whitelist);
        Status prev = this.status;
        if (next != prev) {
            this.status = next;
            for (Consumer<Status> l : listeners) {
                l.accept(next);
            }
        }
        return next;
    }

    /** @return the status from the last {@link #refresh()} */
    public Status status() { return status; }

    /** @return whether cheat modules may currently be active */
    public boolean isAllowed() { return status.allowed(); }

    /**
     * The check every module's enable path goes through.
     *
     * @param cheat whether the module is a cheat module ({@code Module.Info#cheat()})
     * @return whether it may be enabled right now
     */
    public boolean allows(boolean cheat) {
        return !cheat || refresh().allowed();
    }

    /** Registers a listener for status changes. */
    public void addListener(Consumer<Status> listener) {
        listeners.add(listener);
    }

    /** @return the current server's normalized address, or null in singleplayer / menus */
    public String currentAddress() {
        return status == Status.SINGLEPLAYER || status == Status.LAN_HOST || status == Status.NOT_IN_WORLD
                ? null : lastNormalizedAddress;
    }
}
