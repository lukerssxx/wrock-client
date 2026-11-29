package wrock.core;

import java.util.function.LongSupplier;

/**
 * Estimates the server tick rate from {@code ClientboundSetTimePacket}, which servers send
 * about once a second with the current game time:
 * {@code tps = Δgame-ticks / Δseconds}, clamped to 0..20 and smoothed (EMA). Fed by
 * {@code ClientPacketListenerMixin} on the main thread.
 */
public final class TpsTracker {
    private final LongSupplier clockNanos;
    private long lastGameTime = -1;
    private long lastNanos;
    private volatile double tps = 20;

    public TpsTracker() {
        this(System::nanoTime);
    }

    public TpsTracker(LongSupplier clockNanos) {
        this.clockNanos = clockNanos;
    }

    public void onTimeUpdate(long gameTime) {
        long now = clockNanos.getAsLong();
        if (lastGameTime >= 0 && gameTime > lastGameTime) {
            double seconds = (now - lastNanos) / 1e9;
            if (seconds > 0.05) {
                double sample = Math.max(0, Math.min(20, (gameTime - lastGameTime) / seconds));
                tps = tps * 0.6 + sample * 0.4;
            }
        }
        lastGameTime = gameTime;
        lastNanos = now;
    }

    /** Forget history (world change). */
    public void reset() {
        lastGameTime = -1;
        tps = 20;
    }

    public double tps() { return tps; }
}
