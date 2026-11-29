package wrock.module.perf;

/**
 * What each Performance preset sets. Plain data (no Minecraft types) so the ordering between
 * presets is unit-tested.
 *
 * @param renderDistance     chunks
 * @param simulationDistance chunks (singleplayer / LAN host only; servers decide their own)
 * @param entityDistance     entity render distance scaling (vanilla 0.5-5.0)
 * @param particles          0 all, 1 decreased, 2 minimal
 * @param clouds             0 off, 1 fast, 2 fancy
 * @param entityShadows      vanilla entity shadows
 * @param menuBlur           vanilla menu background blur (0-10)
 * @param guiBlur            Wrock's ClickGUI background blur
 * @param espCap             "Max rendered" cap for BlockESP, Search and LightESP
 */
public record PerformancePreset(int renderDistance, int simulationDistance, double entityDistance, int particles,
                                int clouds, boolean entityShadows, int menuBlur, boolean guiBlur, int espCap) {
    public static final PerformancePreset QUALITY = new PerformancePreset(16, 12, 1.0, 0, 2, true, 5, true, 2000);
    public static final PerformancePreset BALANCED = new PerformancePreset(10, 8, 0.75, 1, 1, true, 3, true, 800);
    public static final PerformancePreset MAX_FPS = new PerformancePreset(6, 5, 0.5, 2, 0, false, 0, false, 250);
}
