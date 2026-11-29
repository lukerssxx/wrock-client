package wrock.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import wrock.event.Subscribe;
import wrock.event.events.AttackEntityEvent;
import wrock.event.events.TickEvent;

/**
 * Tracks the last entity the player attacked (Target info HUD) and a hit combo (Combo counter):
 * <ul>
 *   <li>A hit counts toward the combo when the target can take damage (its {@code hurtTime} is
 *   0, i.e. it isn't in post-hit invulnerability).</li>
 *   <li>The combo resets when the player gets hurt or after {@link #COMBO_TIMEOUT_MS} with no
 *   hit.</li>
 * </ul>
 * A display aid, not a cheat: always on and gate-independent.
 */
public final class CombatTracker {
    public static final long COMBO_TIMEOUT_MS = 3000;
    public static final long TARGET_TIMEOUT_MS = 6000;

    private LivingEntity lastTarget;
    private long lastHitMs;
    private int combo;
    private long comboChangedMs;
    private int lastPlayerHurtTime;

    @Subscribe
    private void onAttack(AttackEntityEvent e) {
        if (!(e.target() instanceof LivingEntity living)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (living.hurtTime == 0) {
            if (living != lastTarget || now - lastHitMs > COMBO_TIMEOUT_MS) {
                combo = 0;
            }
            combo++;
            comboChangedMs = now;
        }
        lastTarget = living;
        lastHitMs = now;
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        if (p.hurtTime > lastPlayerHurtTime && combo > 0) {
            combo = 0;
            comboChangedMs = now;
        }
        lastPlayerHurtTime = p.hurtTime;
        if (combo > 0 && now - lastHitMs > COMBO_TIMEOUT_MS) {
            combo = 0;
            comboChangedMs = now;
        }
        if (lastTarget != null && (!lastTarget.isAlive() || now - lastHitMs > TARGET_TIMEOUT_MS)) {
            lastTarget = null;
        }
    }

    public void reset() {
        lastTarget = null;
        combo = 0;
        lastPlayerHurtTime = 0;
    }

    /** @return the recently attacked entity, or null */
    public LivingEntity target() { return lastTarget; }

    public int combo() { return combo; }

    /** @return when the combo last changed (for the pop animation) */
    public long comboChangedMs() { return comboChangedMs; }
}
