package wrock.ui.hud.elements;

import net.minecraft.client.gui.GuiGraphics;
import wrock.core.NotificationManager;
import wrock.core.WrockClient;
import wrock.module.Notifier;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/**
 * Toasts from {@link NotificationManager}. They stack away from the anchored edge: upward when
 * anchored at the bottom, downward otherwise. They slide in from the nearest side, and their
 * vertical slots glide (frame-time smoothing) when one appears or expires.
 * The Notifications module turns the manager on or off and holds its settings.
 */
public final class NotificationsElement extends HudElement {
    private static final float H = 18;
    private static final float GAP = 3;
    private static final float WIDTH = 150;
    private final NotificationManager.Toast[] buffer = new NotificationManager.Toast[NotificationManager.MAX_VISIBLE];
    private long lastFrameNanos;

    public NotificationsElement() {
        super("notifications", "Notifications", HudLayout.Anchor.BOTTOM_RIGHT, -2, -2, true);
    }

    @Override public float width() { return WIDTH; }
    @Override public boolean isShowing() { return WrockClient.get().notifications().snapshot(buffer) > 0; }
    @Override public float height() { return NotificationManager.MAX_VISIBLE * (H + GAP); }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        NotificationManager nm = WrockClient.get().notifications();
        int n = nm.snapshot(buffer);
        Theme th = theme();
        boolean up = anchor().fy == 1f;
        boolean fromRight = anchor().fx >= 0.5f;
        if (n == 0 && editor) {
            float y = up ? height() - H : 0;
            drawToast(g, fromRight ? WIDTH - 110 : 0, y, 110, Notifier.Level.SUCCESS, "Sprint enabled", 0.6, th);
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0 : Math.min(0.1f, (now - lastFrameNanos) / 1e9f);
        lastFrameNanos = now;
        float follow = 1f - (float) Math.exp(-12.0 * dt);
        for (int i = 0; i < n; i++) {
            NotificationManager.Toast t = buffer[i];
            if (t.width < 0) {
                t.width = font().width(t.message());
            }
            float w = Math.min(WIDTH, t.width + 14);
            float targetY = up ? height() - H - i * (H + GAP) : i * (H + GAP);
            if (Float.isNaN(t.renderY)) {
                t.renderY = targetY;
            } else {
                t.renderY += (targetY - t.renderY) * follow;
            }
            double slide = nm.slide(t);
            float offscreen = (float) ((1 - slide) * (w + 6));
            float x = fromRight ? WIDTH - w + offscreen : -offscreen;
            drawToast(g, x, t.renderY, w, t.level(), t.message(), nm.remaining(t), th);
            buffer[i] = null;
        }
    }

    private void drawToast(GuiGraphics g, float x, float y, float w, Notifier.Level level, String msg, double remaining, Theme th) {
        int accent = switch (level) {
            case INFO -> Theme.TEXT_DIM;
            case SUCCESS -> Theme.SUCCESS;
            case WARNING -> Theme.WARNING;
            case ERROR -> Theme.ERROR;
        };
        Renderer2D.shadow(g, x, y, w, H, th.rounding(), 4, 0x50000000);
        Renderer2D.roundedRect(g, x, y, w, H, th.rounding(), th.panel());
        Renderer2D.rect(g, x, y + 3, 2, H - 6, accent);
        font().draw(g, font().ellipsize(msg, (int) w - 14), x + 8, y + 5, Theme.TEXT, false);
        float barW = (float) ((w - 4) * remaining);
        Renderer2D.rect(g, x + 2, y + H - 1, w - 4, 1, th.track());
        Renderer2D.rect(g, x + 2, y + H - 1, barW, 1, accent);
    }
}
