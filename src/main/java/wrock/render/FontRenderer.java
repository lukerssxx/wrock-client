package wrock.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Text drawing with the bundled Inter TTF (or the vanilla font, per theme).
 *
 * <p><b>How the TTF path works:</b> {@code assets/wrock/font/inter.json} declares a {@code ttf}
 * provider (vanilla's FreeType rasterizer, oversampled 3x for crisp text at GUI scale 2-3)
 * followed by {@code reference} providers to vanilla's default bitmap font and Unifont.
 * Vanilla rasterizes glyphs on demand into its shared glyph atlas and keeps them there (the
 * atlas cache). Any codepoint Inter lacks falls through to the bitmap font, then Unifont
 * (Unicode fallback).</p>
 *
 * <p>This class adds two LRU caches so drawing the same label every frame doesn't rebuild a
 * {@code Component} or re-measure it: string to {@link FormattedCharSequence}, and string to
 * width.</p>
 */
public final class FontRenderer {
    public static final FontDescription.Resource INTER =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("wrock", "inter"));
    public static final FontDescription.Resource INTER_BOLD =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("wrock", "inter_bold"));
    private static final int CACHE_SIZE = 1024;

    private final Map<String, FormattedCharSequence> regular = lru();
    private final Map<String, FormattedCharSequence> bold = lru();
    private final Map<String, Integer> regularWidth = lru();
    private final Map<String, Integer> boldWidth = lru();
    private boolean custom = true;
    private Style regularStyle = Style.EMPTY.withFont(INTER);
    private Style boldStyle = Style.EMPTY.withFont(INTER_BOLD);

    private static <V> Map<String, V> lru() {
        return new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
                return size() > CACHE_SIZE;
            }
        };
    }

    /** Switches between Inter (true) and the vanilla font (false). Clears the caches. */
    public void setCustomFont(boolean useInter) {
        if (useInter == custom) {
            return;
        }
        custom = useInter;
        regularStyle = useInter ? Style.EMPTY.withFont(INTER) : Style.EMPTY;
        boldStyle = useInter ? Style.EMPTY.withFont(INTER_BOLD) : Style.EMPTY.withBold(true);
        regular.clear();
        bold.clear();
        regularWidth.clear();
        boldWidth.clear();
    }

    public boolean isCustomFont() { return custom; }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    /** @return line height in GUI pixels (vanilla's 9 for every font) */
    public int lineHeight() {
        return font().lineHeight;
    }

    public int width(String text) {
        return width(text, false);
    }

    public int width(String text, boolean isBold) {
        Map<String, Integer> cache = isBold ? boldWidth : regularWidth;
        Integer w = cache.get(text);
        if (w == null) {
            w = font().width(sequence(text, isBold));
            cache.put(text, w);
        }
        return w;
    }

    /** Draws at a float position (sub-pixel offsets are kept, so animations stay smooth). */
    public void draw(GuiGraphics g, String text, float x, float y, int color, boolean shadow) {
        draw(g, text, x, y, color, shadow, false);
    }

    public void draw(GuiGraphics g, String text, float x, float y, int color, boolean shadow, boolean isBold) {
        if (text.isEmpty() || (color >>> 24) == 0) {
            return;
        }
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        if (fx != 0 || fy != 0) {
            g.pose().pushMatrix();
            g.pose().translate(fx, fy);
            g.drawString(font(), sequence(text, isBold), ix, iy, color, shadow);
            g.pose().popMatrix();
        } else {
            g.drawString(font(), sequence(text, isBold), ix, iy, color, shadow);
        }
    }

    public void drawCentered(GuiGraphics g, String text, float cx, float y, int color, boolean shadow) {
        draw(g, text, cx - width(text) / 2f, y, color, shadow);
    }

    /** Draws scaled around its top-left corner. */
    public void drawScaled(GuiGraphics g, String text, float x, float y, float scale, int color, boolean shadow, boolean isBold) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        draw(g, text, 0, 0, color, shadow, isBold);
        g.pose().popMatrix();
    }

    /** Truncates with an ellipsis to fit {@code maxWidth}. */
    public String ellipsize(String text, int maxWidth) {
        if (width(text) <= maxWidth) {
            return text;
        }
        String dots = "…";
        int end = text.length();
        while (end > 0 && width(text.substring(0, end) + dots) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + dots;
    }

    private FormattedCharSequence sequence(String text, boolean isBold) {
        Map<String, FormattedCharSequence> cache = isBold ? bold : regular;
        FormattedCharSequence seq = cache.get(text);
        if (seq == null) {
            seq = Component.literal(text).withStyle(isBold ? boldStyle : regularStyle).getVisualOrderText();
            cache.put(text, seq);
        }
        return seq;
    }
}
