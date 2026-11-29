package wrock.core.rotation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.event.EventBus;
import wrock.event.events.RotationEvent;

/**
 * Connects {@link RotationManager} to the real player around {@code LocalPlayer.sendPosition()}
 * (see {@code LocalPlayerMixin}).
 *
 * <p>{@code sendPosition} builds the movement packet from {@code getYRot()/getXRot()} and
 * stores them as {@code yRotLast/xRotLast} for next tick's delta. For a silent rotation we swap
 * the server rotation in at HEAD and put the camera rotation back at TAIL. Rendering never sees
 * the swap, and the vanilla "rotation changed" detection keeps working against what was actually
 * sent.</p>
 */
public final class PlayerRotationBridge {
    private final RotationManager manager;
    private final CameraSmoother smoother;
    private final EventBus bus;
    private final double[] frameTurn = new double[2];
    private boolean swapped;
    private float savedYaw;
    private float savedPitch;

    public PlayerRotationBridge(RotationManager manager, CameraSmoother smoother, EventBus bus) {
        this.manager = manager;
        this.smoother = smoother;
        this.bus = bus;
    }

    /** HEAD of {@code sendPosition}. */
    public void beforeSend(LocalPlayer player) {
        swapped = false;
        double gcd = RotationMath.gcd(Minecraft.getInstance().options.sensitivity().get());
        // Where the camera is heading: its rotation plus any client-mode turn still being smoothed in.
        double playerYaw = player.getYRot() + smoother.pendingYaw();
        double playerPitch = player.getXRot() + smoother.pendingPitch();
        if (!manager.update(playerYaw, playerPitch, gcd)) {
            bus.post(RotationEvent.of(player.getYRot(), player.getXRot()));
            return;
        }
        float yaw = (float) manager.serverYaw();
        float pitch = (float) manager.serverPitch();
        bus.post(RotationEvent.of(yaw, pitch));
        if (manager.mode() == RotationManager.Mode.CLIENT) {
            // Turn the camera over this tick's frames (see CameraSmoother); never in one jump.
            smoother.submit(manager.serverYaw() - playerYaw, manager.serverPitch() - playerPitch, System.nanoTime());
            return;
        }
        savedYaw = player.getYRot();
        savedPitch = player.getXRot();
        player.setYRot(yaw);
        player.setXRot(pitch);
        swapped = true;
    }

    /**
     * Once per frame, after vanilla applied the mouse ({@code MouseHandler.handleAccumulatedMovement}
     * TAIL): applies this frame's share of a client-mode turn, the same way {@code Entity.turn} does.
     */
    public void onFrame(LocalPlayer player) {
        double gcd = RotationMath.gcd(Minecraft.getInstance().options.sensitivity().get());
        if (!smoother.frame(System.nanoTime(), gcd, frameTurn)) {
            return;
        }
        float dy = (float) frameTurn[0];
        float dp = (float) frameTurn[1];
        player.setYRot(player.getYRot() + dy);
        player.setXRot(Math.max(-90f, Math.min(90f, player.getXRot() + dp)));
        player.yRotO += dy;
        player.xRotO = Math.max(-90f, Math.min(90f, player.xRotO + dp));
    }

    /** TAIL of {@code sendPosition}. */
    public void afterSend(LocalPlayer player) {
        if (swapped) {
            player.setYRot(savedYaw);
            player.setXRot(savedPitch);
            swapped = false;
        }
    }
}
