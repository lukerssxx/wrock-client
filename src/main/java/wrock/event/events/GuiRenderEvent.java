package wrock.event.events;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import wrock.event.Event;

/** A screen finished rendering (posted after {@code Screen.render}). Reused instance. */
public final class GuiRenderEvent extends Event {
    private static final GuiRenderEvent INSTANCE = new GuiRenderEvent();

    private Screen screen;
    private GuiGraphics graphics;
    private int mouseX;
    private int mouseY;
    private float partialTick;

    private GuiRenderEvent() {
    }

    /** Resets and returns the shared instance. */
    public static GuiRenderEvent of(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        INSTANCE.screen = screen;
        INSTANCE.graphics = graphics;
        INSTANCE.mouseX = mouseX;
        INSTANCE.mouseY = mouseY;
        INSTANCE.partialTick = partialTick;
        return INSTANCE;
    }

    public Screen screen() { return screen; }
    public GuiGraphics graphics() { return graphics; }
    public int mouseX() { return mouseX; }
    public int mouseY() { return mouseY; }
    public float partialTick() { return partialTick; }
}
