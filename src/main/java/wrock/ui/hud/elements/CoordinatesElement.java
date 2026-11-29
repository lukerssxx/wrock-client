package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/** XYZ, the other dimension's coordinates (overworld x/8 &lt;-&gt; nether x*8) and facing. */
public final class CoordinatesElement extends HudElement {
    private final BoolSetting other = add(new BoolSetting("Other dimension", "Nether/overworld equivalent", true));
    private final BoolSetting facing = add(new BoolSetting("Facing", "", true));
    private final BoolSetting background = add(new BoolSetting("Background", "", true));
    private String xyz = "";
    private String alt = "";
    private String dir = "";
    private int lastX = Integer.MIN_VALUE, lastY, lastZ;
    private Direction lastDir;

    public CoordinatesElement() {
        super("coords", "Coordinates", HudLayout.Anchor.TOP_LEFT, 4, 73, true);
    }

    private void refresh(boolean editor) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            if (editor) {
                xyz = "XYZ 128 64 -256";
                alt = "Nether 16 64 -32";
                dir = "South (+Z)";
            }
            return;
        }
        int x = p.getBlockX(), y = p.getBlockY(), z = p.getBlockZ();
        Direction d = p.getDirection();
        if (x == lastX && y == lastY && z == lastZ && d == lastDir) {
            return; // only rebuild strings when something changed
        }
        lastX = x;
        lastY = y;
        lastZ = z;
        lastDir = d;
        xyz = "XYZ " + x + " " + y + " " + z;
        boolean nether = p.level().dimension() == Level.NETHER;
        alt = nether ? "Overworld " + x * 8 + " " + y + " " + z * 8 : "Nether " + Math.floorDiv(x, 8) + " " + y + " " + Math.floorDiv(z, 8);
        String axis = switch (d) {
            case NORTH -> "-Z";
            case SOUTH -> "+Z";
            case EAST -> "+X";
            case WEST -> "-X";
            default -> "";
        };
        String n = d.getName();
        dir = Character.toUpperCase(n.charAt(0)) + n.substring(1) + " (" + axis + ")";
    }

    private int lines() {
        return 1 + (other.isOn() ? 1 : 0) + (facing.isOn() ? 1 : 0);
    }

    @Override
    public float width() {
        float w = font().width(xyz);
        if (other.isOn()) {
            w = Math.max(w, font().width(alt));
        }
        if (facing.isOn()) {
            w = Math.max(w, font().width(dir));
        }
        return Math.max(60, w + 10);
    }

    @Override
    public float height() {
        return lines() * 10 + 4;
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        refresh(editor);
        if (background.isOn()) {
            Renderer2D.roundedRect(g, 0, 0, width(), height(), theme().rounding(), theme().panel());
        }
        boolean sh = !background.isOn();
        float y = 3;
        font().draw(g, xyz, 5, y, Theme.TEXT, sh);
        if (other.isOn()) {
            y += 10;
            font().draw(g, alt, 5, y, Theme.TEXT_DIM, sh);
        }
        if (facing.isOn()) {
            y += 10;
            font().draw(g, dir, 5, y, theme().accent(), sh);
        }
    }
}
