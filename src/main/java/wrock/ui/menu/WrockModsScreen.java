package wrock.ui.menu;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import wrock.render.Renderer2D;
import wrock.ui.Theme;

import java.util.Optional;

/**
 * Status of the recommended companion mods (installed version, missing, or no 1.21.11 build)
 * with a Modrinth link for each. Links go through vanilla's confirm-link dialog. Scrolls if the
 * window is short.
 */
public final class WrockModsScreen extends Screen {
    private static final float ROW = 26;
    private final Screen parent;
    private final MenuButton back;
    private float scroll;
    private float listX, listY, listW, listH;

    public WrockModsScreen(Screen parent) {
        super(Component.literal("Companion mods"));
        this.parent = parent;
        this.back = new MenuButton("Back", false, this::onClose);
    }

    private static Optional<String> installed(String modId) {
        return FabricLoader.getInstance().getModContainer(modId).map(c -> c.getMetadata().getVersion().getFriendlyString());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme th = Theme.INSTANCE;
        listW = Math.min(460, width - 40);
        listX = (width - listW) / 2;
        listY = 52;
        listH = height - listY - 40;
        int have = 0;
        int possible = 0;
        for (CompanionMods.Mod m : CompanionMods.ALL) {
            if (m.available()) {
                possible++;
                if (installed(m.modId()).isPresent()) {
                    have++;
                }
            }
        }
        th.font().draw(g, "Companion mods", listX, 18, Theme.TEXT, false, true);
        th.font().draw(g, have + " of " + possible + " recommended mods installed. Wrock never bundles them; get them from Modrinth.",
                listX, 31, Theme.TEXT_DIM, false);
        float content = CompanionMods.ALL.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - listH)));
        Renderer2D.roundedRect(g, listX - 4, listY - 4, listW + 8, listH + 8, th.rounding() + 1, th.panel());
        Renderer2D.pushScissor(g, listX - 4, listY - 2, listW + 8, listH + 4);
        float y = listY - scroll;
        for (CompanionMods.Mod m : CompanionMods.ALL) {
            renderRow(g, m, y, mouseX, mouseY, th);
            y += ROW;
        }
        Renderer2D.popScissor(g);
        back.at(width / 2f - 50, height - 30, 100, 20).render(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderRow(GuiGraphics g, CompanionMods.Mod m, float y, int mx, int my, Theme th) {
        boolean hover = mx >= listX && mx < listX + listW && my >= y && my < y + ROW - 2 && my >= listY && my < listY + listH;
        if (hover) {
            Renderer2D.roundedRect(g, listX, y, listW, ROW - 2, th.rounding(), th.hover());
        }
        th.font().draw(g, m.name(), listX + 6, y + 3, Theme.TEXT, false, true);
        th.font().draw(g, th.font().ellipsize(m.purpose() + "  ·  " + m.license(), (int) (listW - 190)), listX + 6, y + 13, Theme.TEXT_FAINT, false);
        Optional<String> v = installed(m.modId());
        String status;
        int color;
        if (v.isPresent()) {
            status = "Installed " + v.get();
            color = Theme.SUCCESS;
        } else if (!m.available()) {
            status = "No 1.21.11 build";
            color = Theme.TEXT_FAINT;
        } else {
            status = "Not installed";
            color = Theme.WARNING;
        }
        status = th.font().ellipsize(status, 110);
        float sw = th.font().width(status) + 10;
        float sx = listX + listW - 76 - sw;
        Renderer2D.roundedRect(g, sx, y + 5, sw, 13, 6, Renderer2D.alpha(color, 0x30));
        th.font().draw(g, status, sx + 5, y + 8, color, false);
        boolean linkHover = inLink(mx, my, y);
        Renderer2D.roundedRect(g, listX + listW - 70, y + 4, 64, 15, th.rounding(), linkHover ? th.accent() : th.surface());
        th.font().drawCentered(g, "Modrinth ↗", listX + listW - 38, y + 8, linkHover ? 0xFF0B0B10 : Theme.TEXT, false);
    }

    private boolean inLink(double mx, double my, float rowY) {
        return mx >= listX + listW - 70 && mx < listX + listW - 6 && my >= rowY + 4 && my < rowY + 19
                && my >= listY && my < listY + listH;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (back.contains(e.x(), e.y())) {
            onClose();
            return true;
        }
        float y = listY - scroll;
        for (CompanionMods.Mod m : CompanionMods.ALL) {
            if (inLink(e.x(), e.y(), y)) {
                ConfirmLinkScreen.confirmLinkNow(this, m.url(), true);
                return true;
            }
            y += ROW;
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * 20;
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
