package wrock.event.events;

import wrock.event.Event;
import wrock.render.Render3D;

/**
 * World overlay pass, posted once per frame inside the main frame pass, right after
 * translucent terrain ({@code ChunkSectionsToRenderMixin}; Fabric BEFORE_TRANSLUCENT as fallback). Add geometry to {@link #renderer()}; it's drawn in
 * at most four batched draws after all listeners have run. Reused instance.
 */
public final class Render3DEvent extends Event {
    private static final Render3DEvent INSTANCE = new Render3DEvent();
    private Render3D renderer;
    private float partialTick;

    private Render3DEvent() {
    }

    public static Render3DEvent of(Render3D renderer, float partialTick) {
        INSTANCE.renderer = renderer;
        INSTANCE.partialTick = partialTick;
        return INSTANCE;
    }

    public Render3D renderer() { return renderer; }
    public float partialTick() { return partialTick; }
}
