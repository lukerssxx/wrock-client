package wrock.ui.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import wrock.core.WrockClient;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.util.Easing;
import wrock.util.Log;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrock's main menu: the vanilla panorama under a dark gradient, the logo (white texture tinted
 * with the accent, plus a glow), themed buttons, and a changelog panel read from
 * {@code assets/wrock/changelog.json}. "Vanilla menu" opens the normal title screen once.
 * Turn the replacement off with the MainMenu module.
 */
public final class WrockTitleScreen extends Screen {
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("wrock", "textures/gui/logo.png");
    private static boolean vanillaOnce;
    private static List<String[]> changelog;

    private final List<MenuButton> buttons = new ArrayList<>();
    private final Animation changelogScroll = Animation.spring(0, 200, 26);
    private float changelogTarget;
    private float changelogContent;
    private float clX, clY, clW, clH;
    private final Animation intro = Animation.eased(0, 600, Easing.EASE_OUT_CUBIC);

    public WrockTitleScreen() {
        super(Component.literal("Wrock"));
        intro.set(1);
    }

    /** @return true once after "Vanilla menu" was clicked (lets the next TitleScreen through) */
    public static boolean consumeVanillaBypass() {
        boolean v = vanillaOnce;
        vanillaOnce = false;
        return v;
    }

    @Override
    protected void init() {
        buttons.clear();
        float bw = 150;
        float bh = 20;
        float x = Math.max(30, width * 0.08f);
        float y = height * 0.38f;
        float gap = 6;
        buttons.add(new MenuButton("Singleplayer", true, () -> minecraft.setScreen(new SelectWorldScreen(this))).at(x, y, bw, bh));
        buttons.add(new MenuButton("Multiplayer", false, () -> minecraft.setScreen(new JoinMultiplayerScreen(this))).at(x, y += bh + gap, bw, bh));
        buttons.add(new MenuButton("Realms", false, () -> minecraft.setScreen(new RealmsMainScreen(this))).at(x, y += bh + gap, bw, bh));
        buttons.add(new MenuButton("Mods", false, () -> minecraft.setScreen(new WrockModsScreen(this))).at(x, y += bh + gap, bw, bh));
        buttons.add(new MenuButton("Options", false, () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))).at(x, y += bh + gap, bw, bh));
        float half = (bw - gap) / 2;
        buttons.add(new MenuButton("Vanilla menu", false, () -> {
            vanillaOnce = true;
            minecraft.setScreen(new TitleScreen());
        }).at(x, y += bh + gap, half, bh));
        buttons.add(new MenuButton("Quit", false, () -> minecraft.stop()).at(x + half + gap, y, half, bh));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderPanorama(g, partialTick);
        Renderer2D.gradientH(g, 0, 0, width, height, 0xE00B0A10, 0x400B0A10);
        Renderer2D.gradientV(g, 0, height * 0.7f, width, height * 0.3f, 0x00000000, 0x90000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme th = Theme.INSTANCE;
        float t = intro.getFloat();
        float x = Math.max(30, width * 0.08f);
        float logoY = height * 0.14f + (1 - t) * -10;
        int lw = 170;
        int lh = 42;
        Renderer2D.glow(g, x + 16, logoY + 14, lw - 32, lh - 28, 6, 22, Renderer2D.alpha(th.accent(), Math.round(0x22 * t)));
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, (int) x, (int) logoY, 0, 0, lw, lh, 512, 128, 512, 128,
                Renderer2D.fade(th.accent() | 0xFF000000, t));
        th.font().draw(g, "CLIENT  ·  " + WrockClient.VERSION + "  ·  Minecraft " + SharedConstants.getCurrentVersion().name(),
                x + 4, logoY + lh + 2, Renderer2D.fade(Theme.TEXT_DIM, t), false);

        for (MenuButton b : buttons) {
            b.render(g, mouseX, mouseY);
        }
        if (width >= 520) {
            renderChangelog(g, t);
        }
        th.font().draw(g, "Fabric · Inter font (OFL)", 6, height - 12, Theme.TEXT_FAINT, false);
        String right = "Cheats lock outside your own worlds";
        th.font().draw(g, right, width - 6 - th.font().width(right), height - 12, Theme.TEXT_FAINT, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderChangelog(GuiGraphics g, float t) {
        Theme th = Theme.INSTANCE;
        float pw = Math.min(230, width * 0.36f);
        float px = width - pw - Math.max(24, width * 0.06f) + (1 - t) * 20;
        float py = height * 0.14f;
        float ph = height * 0.72f;
        Renderer2D.shadow(g, px, py, pw, ph, th.rounding() + 2, 10, Renderer2D.fade(0x80000000, t));
        Renderer2D.roundedRect(g, px, py, pw, ph, th.rounding() + 2, Renderer2D.fade(th.panel(), t));
        th.font().draw(g, "What's new", px + 10, py + 9, Renderer2D.fade(Theme.TEXT, t), false, true);
        Renderer2D.rect(g, px + 10, py + 21, pw - 20, 1, Renderer2D.alpha(th.accent(), Math.round(0xA0 * t)));
        clX = px;
        clY = py;
        clW = pw;
        clH = ph;
        Renderer2D.pushScissor(g, px, py + 24, pw, ph - 28);
        float visible = ph - 32;
        changelogTarget = Math.max(0, Math.min(changelogTarget, Math.max(0, changelogContent - visible)));
        float startY = py + 28;
        float y = startY - (float) changelogScroll.set(changelogTarget).get();
        for (String[] line : changelog()) {
            boolean header = line[0].equals("h");
            if (header) {
                y += 3;
                th.font().draw(g, line[1], px + 10, y, Renderer2D.fade(th.accent(), t), false, true);
                y += 12;
            } else {
                for (String part : wrapped(line[1], (int) (pw - 30))) {
                    th.font().draw(g, part, px + 14, y, Renderer2D.fade(Theme.TEXT_DIM, t), false);
                    y += 10;
                }
                y += 1;
            }
        }
        changelogContent = y + (float) changelogScroll.get() - startY;
        Renderer2D.popScissor(g);
        if (changelogContent > visible) {
            // Fade hint at the bottom edge while more is below.
            if (changelogTarget < changelogContent - visible - 1) {
                Renderer2D.gradientV(g, px + 1, py + ph - 22, pw - 2, 18, 0x00000000, Renderer2D.fade(th.panel(), t));
            }
            float barH = Math.max(14, visible * visible / changelogContent);
            float barY = py + 28 + (visible - barH) * (float) (changelogScroll.get() / Math.max(1, changelogContent - visible));
            Renderer2D.roundedRect(g, px + pw - 4, barY, 2, barH, 1, 0x50FFFFFF);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx >= clX && mx < clX + clW && my >= clY && my < clY + clH) {
            changelogTarget -= (float) v * 20;
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    private final java.util.Map<String, List<String>> wrapCache = new java.util.HashMap<>();
    private int wrapWidth = -1;

    /** Word-wraps an entry to {@code maxWidth}; continuation lines are indented. Cached per width. */
    private List<String> wrapped(String text, int maxWidth) {
        if (maxWidth != wrapWidth) {
            wrapCache.clear();
            wrapWidth = maxWidth;
        }
        return wrapCache.computeIfAbsent(text, s -> {
            List<String> out = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : s.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && Theme.INSTANCE.font().width(candidate) > maxWidth) {
                    out.add(line.toString());
                    line = new StringBuilder("  ").append(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            if (!line.isEmpty()) {
                out.add(line.toString());
            }
            return out;
        });
    }

    /** @return lines as {"h", version} or {"e", entry}, loaded once from the jar */
    static List<String[]> changelog() {
        if (changelog != null) {
            return changelog;
        }
        List<String[]> out = new ArrayList<>();
        try (InputStream in = WrockTitleScreen.class.getResourceAsStream("/assets/wrock/changelog.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement v : root.getAsJsonArray("versions")) {
                    JsonObject o = v.getAsJsonObject();
                    out.add(new String[] {"h", o.get("version").getAsString()});
                    for (JsonElement e : o.getAsJsonArray("entries")) {
                        out.add(new String[] {"e", e.getAsString()});
                    }
                }
            }
        } catch (Exception e) {
            Log.warn("Couldn't read changelog: {}", e.toString());
        }
        changelog = out;
        return out;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        for (MenuButton b : buttons) {
            if (b.contains(e.x(), e.y()) && e.button() == 0) {
                b.action.run();
                return true;
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
