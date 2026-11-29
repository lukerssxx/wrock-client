package wrock.event.events;

import net.minecraft.client.gui.GuiGraphics;
import wrock.event.Event;

/**
 * In-game HUD pass, fired from a Fabric {@code HudElementRegistry} element drawn after the
 * vanilla HUD. Reused instance; render thread only.
 */
public final class Render2DEvent extends Event {
    private static final Render2DEvent INSTANCE = new Render2DEvent();

    private GuiGraphics graphics;
    private float partialTick;

    private Render2DEvent() {
    }

    /** Resets and returns the shared instance. */
    public static Render2DEvent of(GuiGraphics graphics, float partialTick) {
        INSTANCE.graphics = graphics;
        INSTANCE.partialTick = partialTick;
        return INSTANCE;
    }

    public GuiGraphics graphics() { return graphics; }
    public float partialTick() { return partialTick; }
}
