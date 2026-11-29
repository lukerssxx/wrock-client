package wrock.event.events;

import net.minecraft.client.gui.GuiGraphics;
import wrock.event.Event;

/**
 * 2D pass for screen-space marks anchored to the world (nametags, health bars, 2D boxes,
 * waypoint labels). Fired from a Fabric HUD element attached right after vanilla's misc
 * overlays (vignette, pumpkin), so the crosshair, hotbar, chat and Wrock's own HUD
 * ({@link Render2DEvent}) all draw on top of it. Reused instance; render thread only.
 */
public final class WorldOverlay2DEvent extends Event {
    private static final WorldOverlay2DEvent INSTANCE = new WorldOverlay2DEvent();

    private GuiGraphics graphics;
    private float partialTick;

    private WorldOverlay2DEvent() {
    }

    /** Resets and returns the shared instance. */
    public static WorldOverlay2DEvent of(GuiGraphics graphics, float partialTick) {
        INSTANCE.graphics = graphics;
        INSTANCE.partialTick = partialTick;
        return INSTANCE;
    }

    public GuiGraphics graphics() { return graphics; }
    public float partialTick() { return partialTick; }
}
