package wrock.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;

/**
 * {@link SafetyGate.ConnectionProbe} backed by the live {@link Minecraft} instance.
 *
 * <p>Verified against 1.21.11 (Mojang names): {@code Minecraft#hasSingleplayerServer()} is
 * true only while this client runs the integrated server; {@code IntegratedServer#isPublished()}
 * is true after "Open to LAN"; {@code Minecraft#getCurrentServer()} returns the
 * {@link ServerData} of the multiplayer connection, whose {@code ip} field is the address the
 * user typed.</p>
 *
 * <p>{@code Minecraft.disconnect} keeps ticking the client while the integrated server shuts
 * down, with {@code singleplayerServer} already null and the level still set. That would
 * look like an unknown remote server. {@code MinecraftMixin} calls {@link #setLeaving} so
 * that window reports {@link SafetyGate.Status#NOT_IN_WORLD} instead.</p>
 */
public final class MinecraftConnectionProbe implements SafetyGate.ConnectionProbe {
    private volatile boolean leaving;

    /** Set while {@code Minecraft.disconnect} runs, cleared when a new level is set. */
    public void setLeaving(boolean leaving) {
        this.leaving = leaving;
    }

    @Override
    public boolean inWorld() {
        Minecraft mc = Minecraft.getInstance();
        return !leaving && mc.level != null && mc.player != null && mc.getConnection() != null;
    }

    @Override
    public boolean hostingIntegratedServer() {
        return Minecraft.getInstance().hasSingleplayerServer();
    }

    @Override
    public boolean publishedToLan() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server != null && server.isPublished();
    }

    @Override
    public String serverAddress() {
        ServerData data = Minecraft.getInstance().getCurrentServer();
        return data == null ? null : data.ip;
    }
}
