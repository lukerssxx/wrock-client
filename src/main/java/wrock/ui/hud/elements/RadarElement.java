package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import wrock.core.WrockClient;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/**
 * Circular radar, rotated with the player (forward is up). Dots: players red (friends green),
 * hostiles orange, passives gray. Positions are interpolated with the frame's partial tick, so
 * dots glide instead of stepping each tick.
 */
public final class RadarElement extends HudElement {
    private final NumberSetting size = add(new NumberSetting("Size", "Diameter in GUI pixels", 70, 40, 140, 2));
    private final NumberSetting range = add(new NumberSetting("Range", "Blocks from center to edge", 32, 8, 128, 4));
    private final BoolSetting players = add(new BoolSetting("Players", "", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", "", true));
    private final BoolSetting animals = add(new BoolSetting("Animals", "", false));

    public RadarElement() {
        super("radar", "Radar", HudLayout.Anchor.TOP_LEFT, 4, 115, false);
    }

    @Override public float width() { return size.floatValue(); }
    @Override public float height() { return size.floatValue(); }

    @Override
    public void render(GuiGraphics g, float pt, boolean editor) {
        Theme th = theme();
        float s = size.floatValue();
        float r = s / 2;
        Renderer2D.shadow(g, 0, 0, s, s, r, 4, 0x50000000);
        Renderer2D.circle(g, r, r, r, th.panel());
        Renderer2D.roundedOutline(g, 0, 0, s, s, r, 1, Renderer2D.alpha(th.accent(), 0x90));
        Renderer2D.rect(g, r - 0.5f, 3, 1, s - 6, 0x20FFFFFF);
        Renderer2D.rect(g, 3, r - 0.5f, s - 6, 1, 0x20FFFFFF);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p != null && mc.level != null) {
            double px = p.xOld + (p.getX() - p.xOld) * pt;
            double pz = p.zOld + (p.getZ() - p.zOld) * pt;
            double yaw = Math.toRadians(p.getViewYRot(pt));
            double cos = Math.cos(yaw);
            double sin = Math.sin(yaw);
            float scale = r / range.floatValue();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity) || e instanceof ArmorStand) {
                    continue;
                }
                int color;
                if (e instanceof Player pl) {
                    if (!players.isOn()) {
                        continue;
                    }
                    color = WrockClient.get().friends().isFriend(pl.getGameProfile().name()) ? Theme.SUCCESS : Theme.ERROR;
                } else if (e instanceof Enemy) {
                    if (!mobs.isOn()) {
                        continue;
                    }
                    color = Theme.WARNING;
                } else if (e instanceof Mob) {
                    if (!animals.isOn()) {
                        continue;
                    }
                    color = 0xFFBBBBBB;
                } else {
                    continue;
                }
                double dx = (e.xOld + (e.getX() - e.xOld) * pt) - px;
                double dz = (e.zOld + (e.getZ() - e.zOld) * pt) - pz;
                // Rotate so the player's facing direction points up.
                double rx = dx * cos + dz * sin;
                double ry = dx * sin - dz * cos;
                float sx = (float) (-rx * scale);
                float sy = (float) (ry * scale);
                if (sx * sx + sy * sy > (r - 3) * (r - 3)) {
                    continue;
                }
                Renderer2D.circle(g, r + sx, r + sy, 1.8f, color);
            }
        } else if (editor) {
            Renderer2D.circle(g, r + 12, r - 9, 1.8f, Theme.ERROR);
            Renderer2D.circle(g, r - 15, r + 6, 1.8f, Theme.WARNING);
        }
        Renderer2D.circle(g, r, r, 2.2f, Theme.TEXT);
        Renderer2D.rect(g, r - 0.5f, r - 6, 1, 4, Theme.TEXT);
    }
}
