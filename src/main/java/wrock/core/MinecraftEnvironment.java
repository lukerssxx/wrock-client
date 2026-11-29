package wrock.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.LevelResource;
import wrock.command.Environment;
import wrock.core.social.WaypointManager;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** {@link Environment} backed by the live client. Client thread only. */
public final class MinecraftEnvironment implements Environment {
    private final SafetyGate gate;

    public MinecraftEnvironment(SafetyGate gate) {
        this.gate = gate;
    }

    @Override
    public String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        IntegratedServer server = mc.getSingleplayerServer();
        if (server != null) {
            // Save folder name: stable across renames of the world's display name.
            Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            return WaypointManager.worldKey(true, root.getFileName().toString());
        }
        String address = gate.currentAddress();
        return address == null ? null : WaypointManager.worldKey(false, address);
    }

    @Override
    public String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "minecraft:overworld" : mc.level.dimension().identifier().toString();
    }

    @Override
    public int[] blockPos() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        BlockPos p = mc.player.blockPosition();
        return new int[] {p.getX(), p.getY(), p.getZ()};
    }

    @Override
    public Collection<String> onlinePlayers() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            names.add(info.getProfile().name());
        }
        return names;
    }

    @Override
    public String serverAddress() {
        return gate.currentAddress();
    }

    @Override
    public void closeScreens() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            mc.setScreen(null);
        }
    }
}
