package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * Bounded numeric setting. Values are clamped to [min, max] and snapped to the nearest
 * {@code step} counted from {@code min}. Snapping removes floating-point drift, so 0.1 steps
 * store exactly 0.3, not 0.30000000000000004.
 */
public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;
    private final int decimals;

    /**
     * @param step increment for sliders; must be &gt; 0. Use 1 for integer settings.
     */
    public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
        super(name, description, defaultValue);
        if (!(min < max)) {
            throw new IllegalArgumentException(name + ": min must be < max");
        }
        if (!(step > 0) || Double.isInfinite(step)) {
            throw new IllegalArgumentException(name + ": step must be > 0");
        }
        this.min = min;
        this.max = max;
        this.step = step;
        this.decimals = decimalsOf(step);
        init();
    }

    public double min() { return min; }
    public double max() { return max; }
    public double step() { return step; }

    /** @return the value as a double */
    public double value() { return get(); }
    /** @return the value rounded to an int */
    public int intValue() { return (int) Math.round(get()); }
    /** @return the value as a float */
    public float floatValue() { return get().floatValue(); }

    /** Sets the value from a 0..1 slider fraction. */
    public void setFraction(double fraction) {
        set(min + (max - min) * Math.max(0, Math.min(1, fraction)));
    }

    /** @return the value as a 0..1 fraction of the range, for slider rendering */
    public double fraction() { return (get() - min) / (max - min); }

    @Override
    protected Double sanitize(Double candidate) {
        double v = candidate;
        if (Double.isNaN(v)) {
            v = min;
        }
        v = Math.max(min, Math.min(max, v));
        double steps = Math.round((v - min) / step);
        v = min + steps * step;
        if (v > max) {
            v -= step;
        }
        double scale = Math.pow(10, decimals);
        v = Math.round(v * scale) / scale;
        return Math.max(min, Math.min(max, v));
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(get()); }

    @Override
    protected Double parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            return null;
        }
        double d = json.getAsDouble();
        return Double.isFinite(d) ? d : null;
    }

    @Override
    public boolean parseAndSet(String text) {
        try {
            double d = Double.parseDouble(text.trim());
            if (!Double.isFinite(d)) {
                return false;
            }
            set(d);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public java.util.List<String> suggestions() {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>();
        s.add(displayValue());
        s.add(format(min));
        s.add(format(max));
        return java.util.List.copyOf(s);
    }

    private String format(double v) {
        return decimals == 0 ? Long.toString(Math.round(v)) : String.format(java.util.Locale.ROOT, "%." + decimals + "f", v);
    }

    @Override
    public String displayValue() {
        return decimals == 0 ? Long.toString(Math.round(get())) : String.format(java.util.Locale.ROOT, "%." + decimals + "f", get());
    }

    private static int decimalsOf(double step) {
        String s = java.math.BigDecimal.valueOf(step).stripTrailingZeros().toPlainString();
        int dot = s.indexOf('.');
        return dot < 0 ? 0 : Math.min(6, s.length() - dot - 1);
    }
}
