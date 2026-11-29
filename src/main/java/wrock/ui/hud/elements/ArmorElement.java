package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/** Worn armor (head to feet) with durability percentage under each piece. */
public final class ArmorElement extends HudElement {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final BoolSetting durability = add(new BoolSetting("Durability", "Percent under each piece", true));
    private final BoolSetting background = add(new BoolSetting("Background", "", false));
    private final String[] pct = new String[4];
    private final int[] lastDamage = {-1, -1, -1, -1};

    public ArmorElement() {
        super("armor", "Armor", HudLayout.Anchor.BOTTOM_CENTER, 98, -40, true);
    }

    @Override public float width() { return 4 * 18 + 2; }
    @Override public float height() { return durability.isOn() ? 28 : 18; }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (background.isOn()) {
            Renderer2D.roundedRect(g, 0, 0, width(), height(), theme().rounding(), theme().panel());
        }
        for (int i = 0; i < 4; i++) {
            float x = 1 + i * 18;
            ItemStack stack = p == null ? ItemStack.EMPTY : p.getItemBySlot(SLOTS[i]);
            if (stack.isEmpty()) {
                if (editor) {
                    Renderer2D.roundedOutline(g, x, 1, 16, 16, 2, 1, 0x40FFFFFF);
                }
                continue;
            }
            g.renderItem(stack, (int) x, 1);
            if (durability.isOn() && stack.isDamageableItem()) {
                int dmg = stack.getDamageValue();
                if (dmg != lastDamage[i] || pct[i] == null) {
                    lastDamage[i] = dmg;
                    pct[i] = Math.round(100f * (stack.getMaxDamage() - dmg) / stack.getMaxDamage()) + "%";
                }
                float f = (stack.getMaxDamage() - dmg) / (float) stack.getMaxDamage();
                int c = f > 0.5f ? Theme.SUCCESS : f > 0.2f ? Theme.WARNING : Theme.ERROR;
                font().drawCentered(g, pct[i], x + 8, 19, c, true);
            }
        }
    }
}
