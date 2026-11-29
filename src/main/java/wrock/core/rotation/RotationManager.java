package wrock.core.rotation;

import wrock.util.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * The single owner of the rotation the server sees. Modules never write the player's yaw or
 * pitch; they {@link #request} a rotation and this class decides what is sent.
 *
 * <h2>Arbitration</h2>
 * Each owner (usually a module) holds at most one request. A request lives for
 * {@code holdTicks} ticks, so a module that stops re-requesting (it was disabled, or lost its
 * target) automatically gives up control. The active request is the one with the highest
 * priority; ties go to the most recently refreshed.
 *
 * <h2>Motion</h2>
 * Once per tick, inside {@code LocalPlayer.sendPosition}, the server rotation steps toward the
 * active target with {@link RotationMath#step}: speed-limited per axis, eased near the target,
 * snapped to the mouse GCD and never overshooting. With no active request it eases back to the
 * player's own rotation at {@link #returnSpeed}, then goes idle and follows the player exactly,
 * so there is never a snap on release.
 *
 * <p>{@link Mode#SILENT} only changes what the server sees. {@link Mode#CLIENT} turns the
 * camera: each tick starts from the player's current rotation (mouse input included), and the
 * step is handed to {@link CameraSmoother}, which spreads it over that tick's frames.</p>
 *
 * <p>Plain Java on purpose (no Minecraft types), so it can be unit-tested.
 * {@link PlayerRotationBridge} connects it to the real player. Client thread only.</p>
 */
public final class RotationManager {

    /** Whether a rotation is server-only or also moves the camera. */
    public enum Mode { SILENT, CLIENT }

    /** A module's rotation request. Mutable and reused, so re-requesting every tick doesn't allocate. */
    public static final class Request {
        private final Object owner;
        private int priority;
        private double yaw;
        private double pitch;
        private double yawSpeed;
        private double pitchSpeed;
        private Easing curve;
        private Mode mode;
        private long expiresAt;
        private long refreshedAt;

        Request(Object owner) {
            this.owner = owner;
        }

        public Object owner() { return owner; }
        public int priority() { return priority; }
        public double yaw() { return yaw; }
        public double pitch() { return pitch; }
        public Mode mode() { return mode; }
    }

    /** Ticks a request stays active without being refreshed. */
    public static final int DEFAULT_HOLD_TICKS = 2;

    private final List<Request> requests = new ArrayList<>();
    private long tick;
    private boolean idle = true;
    private double serverYaw;
    private double serverPitch;
    private Request active;
    private double returnSpeed = 35.0;

    /**
     * Requests (or refreshes) a rotation for {@code owner}.
     *
     * @param yawSpeed   max horizontal degrees per tick
     * @param pitchSpeed max vertical degrees per tick
     * @param holdTicks  how long the request lasts without a refresh (&ge; 1)
     */
    public void request(Object owner, int priority, double yaw, double pitch, double yawSpeed, double pitchSpeed,
                        Easing curve, Mode mode, int holdTicks) {
        Request r = find(owner);
        if (r == null) {
            r = new Request(owner);
            requests.add(r);
        }
        r.priority = priority;
        r.yaw = yaw;
        r.pitch = RotationMath.clampPitch(pitch);
        r.yawSpeed = yawSpeed;
        r.pitchSpeed = pitchSpeed;
        r.curve = curve;
        r.mode = mode;
        r.expiresAt = tick + Math.max(1, holdTicks);
        r.refreshedAt = tick;
    }

    /** Shorthand: same speed on both axes, ease-out cubic, silent, default hold. */
    public void request(Object owner, int priority, double yaw, double pitch, double speed) {
        request(owner, priority, yaw, pitch, speed, speed, Easing.EASE_OUT_CUBIC, Mode.SILENT, DEFAULT_HOLD_TICKS);
    }

    /** Drops {@code owner}'s request immediately (the rotation eases back to the player's). */
    public void release(Object owner) {
        Request r = find(owner);
        if (r != null) {
            requests.remove(r);
            if (active == r) {
                active = null;
            }
        }
    }

    /** @return whether {@code owner} has the active request right now */
    public boolean isActive(Object owner) {
        return active != null && active.owner == owner;
    }

    /** @return the active request, or null */
    public Request active() { return active; }

    /** Speed used to ease back to the player's rotation after release (deg/tick). */
    public void setReturnSpeed(double degreesPerTick) { this.returnSpeed = degreesPerTick; }

    /**
     * Advances one tick and computes the rotation to send.
     *
     * @param playerYaw   the player's own (camera) yaw, unwrapped
     * @param playerPitch the player's own pitch
     * @param gcd         {@link RotationMath#gcd} for the current sensitivity
     * @return whether a rotation other than the player's own should be sent; read it with
     *         {@link #serverYaw()} / {@link #serverPitch()}
     */
    public boolean update(double playerYaw, double playerPitch, double gcd) {
        tick++;
        expire();
        active = pickActive();

        if (idle) {
            serverYaw = playerYaw;
            serverPitch = playerPitch;
            if (active == null) {
                return false;
            }
            idle = false;
        }
        if (active != null && active.mode == Mode.CLIENT) {
            // The camera is the rotation: start from wherever the player (and their mouse) left
            // it, so a client-side request nudges the view instead of fighting the mouse.
            serverYaw = playerYaw;
            serverPitch = playerPitch;
        }
        // Keep yaw continuous with the player's (unwrapped) yaw so packets never jump by 360.
        serverYaw = playerYaw + RotationMath.delta(playerYaw, serverYaw);

        double targetYaw;
        double targetPitch;
        double ySpeed;
        double pSpeed;
        Easing curve;
        if (active != null) {
            targetYaw = active.yaw;
            targetPitch = active.pitch;
            ySpeed = active.yawSpeed;
            pSpeed = active.pitchSpeed;
            curve = active.curve;
        } else {
            targetYaw = playerYaw;
            targetPitch = playerPitch;
            ySpeed = returnSpeed;
            pSpeed = returnSpeed;
            curve = Easing.EASE_OUT_CUBIC;
        }

        double dy = RotationMath.step(RotationMath.delta(serverYaw, targetYaw), ySpeed, curve, gcd);
        double dp = RotationMath.step(targetPitch - serverPitch, pSpeed, curve, gcd);
        serverYaw += dy;
        serverPitch = RotationMath.clampPitch(serverPitch + dp);

        if (active == null && Math.abs(RotationMath.delta(serverYaw, playerYaw)) < Math.max(gcd, 1e-6)
                && Math.abs(serverPitch - playerPitch) < Math.max(gcd, 1e-6)) {
            idle = true;
            serverYaw = playerYaw;
            serverPitch = playerPitch;
            return false;
        }
        return true;
    }

    /**
     * Re-syncs after the server set the player's rotation (teleport, or a rotate packet), so the
     * next eased step starts from where the server actually has us.
     */
    public void onServerRotation(double yaw, double pitch) {
        serverYaw = yaw;
        serverPitch = pitch;
        if (active == null) {
            idle = true;
        }
    }

    /** Clears every request and goes idle (world change, panic). */
    public void reset() {
        requests.clear();
        active = null;
        idle = true;
    }

    /** @return whether the manager is following the player (nothing to send) */
    public boolean isIdle() { return idle; }

    public double serverYaw() { return serverYaw; }

    public double serverPitch() { return serverPitch; }

    /** @return the mode of the active request, or SILENT while returning */
    public Mode mode() { return active == null ? Mode.SILENT : active.mode; }

    private void expire() {
        for (int i = requests.size() - 1; i >= 0; i--) {
            if (requests.get(i).expiresAt < tick) {
                requests.remove(i);
            }
        }
    }

    private Request pickActive() {
        Request best = null;
        for (Request r : requests) {
            if (best == null || r.priority > best.priority
                    || (r.priority == best.priority && r.refreshedAt > best.refreshedAt)) {
                best = r;
            }
        }
        return best;
    }

    private Request find(Object owner) {
        for (Request r : requests) {
            if (r.owner == owner) {
                return r;
            }
        }
        return null;
    }
}
