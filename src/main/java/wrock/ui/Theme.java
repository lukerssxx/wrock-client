package wrock.ui;

import wrock.render.FontRenderer;
import wrock.render.Renderer2D;

/**
 * Colors, rounding and font shared by the ClickGUI, HUD and menus. The ClickGUI module's settings
 * write here (the theme editor), so a change shows up immediately everywhere.
 */
public final class Theme {
    public static final Theme INSTANCE = new Theme();

    private int accent = 0xFF8B5CF6;
    private int accent2 = 0xFF22D3EE;
    private float rounding = 4f;
    private boolean blur = true;
    private float backgroundAlpha = 0.9f;
    private final FontRenderer font = new FontRenderer();

    public static final int TEXT = 0xFFE5E7EB;
    public static final int TEXT_DIM = 0xFF9CA3AF;
    public static final int TEXT_FAINT = 0xFF6B7280;
    public static final int SUCCESS = 0xFF34D399;
    public static final int WARNING = 0xFFFBBF24;
    public static final int ERROR = 0xFFF87171;

    private Theme() {
    }

    public int accent() { return accent; }
    public int accent2() { return accent2; }
    public float rounding() { return rounding; }
    public boolean blur() { return blur; }
    public FontRenderer font() { return font; }

    /** Panel body. */
    public int panel() { return Renderer2D.alpha(0x141218, Math.round(255 * backgroundAlpha)); }
    /** Panel header / raised surfaces. */
    public int surface() { return Renderer2D.alpha(0x1E1B26, Math.round(255 * Math.min(1, backgroundAlpha + 0.05f))); }
    /** Hover highlight. */
    public int hover() { return 0x18FFFFFF; }
    /** Track behind sliders and switches. */
    public int track() { return 0xFF2E2A3A; }

    public void setAccent(int c) { accent = c | 0xFF000000; }
    public void setAccent2(int c) { accent2 = c | 0xFF000000; }
    public void setRounding(float r) { rounding = Math.max(0, r); }
    public void setBlur(boolean b) { blur = b; }
    public void setBackgroundAlpha(float a) { backgroundAlpha = Math.max(0.3f, Math.min(1, a)); }
    public void setCustomFont(boolean inter) { font.setCustomFont(inter); }
}
