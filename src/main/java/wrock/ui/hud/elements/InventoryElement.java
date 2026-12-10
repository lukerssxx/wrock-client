package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/** The 27 main inventory slots (not the hotbar) with stack counts, so you can see what you carry without opening it. */
public final class InventoryElement extends HudElement {
    private static final int COLS = 9, ROWS = 3, CELL = 18;
    private final BoolSetting background = add(new BoolSetting("Background", "", true));

    public InventoryElement() {
        super("inventory", "Inventory", HudLayout.Anchor.TOP_CENTER, 0, 4, false);
    }

    @Override public float width() { return COLS * CELL + 4; }
    @Override public float height() { return ROWS * CELL + 4; }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (background.isOn()) {
            Renderer2D.roundedRect(g, 0, 0, width(), height(), theme().rounding(), theme().panel());
        }
        for (int i = 0; i < COLS * ROWS; i++) {
            int x = 2 + (i % COLS) * CELL + 1;
            int y = 2 + (i / COLS) * CELL + 1;
            ItemStack stack = p == null ? ItemStack.EMPTY : p.getInventory().getItem(9 + i);
            if (stack.isEmpty()) {
                if (editor) {
                    Renderer2D.roundedOutline(g, x, y, 16, 16, 2, 1, 0x30FFFFFF);
                }
                continue;
            }
            g.renderItem(stack, x, y);
            g.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
        }
    }
}
