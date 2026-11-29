package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import wrock.event.Subscribe;
import wrock.event.events.Render2DEvent;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;
import wrock.setting.StringSetting;
import wrock.ui.Theme;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;

/**
 * Find blocks by name: every block whose id contains the query ("diamond", "chest",
 * "shulker") is highlighted with tracers, and a readout shows how many are in range and how
 * far the nearest is. Change the query with {@code .set Search Query <text>}.
 */
@Module.Info(name = "Search", description = "Find blocks by name with tracers and a live count.", category = Category.RENDER)
public final class Search extends Module {
    private final StringSetting query = add(new StringSetting("Query", "Part of a block id (min 3 letters)", "diamond", 40));
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFFFBBF24, true));
    private final NumberSetting radius = add(new NumberSetting("Radius", "", 96, 8, 256, 8));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", "", true));
    private final BoolSetting readout = add(new BoolSetting("Readout", "Count and nearest distance on screen", true));
    private final BlockMatchRenderer engine = new BlockMatchRenderer("Search");
    private int matchedTypes;
    private String text = "";
    private int lastFound = -1;
    private long lastNearest = -2;

    public Search() {
        query.onChange((o, n) -> engine.setBlocks(resolve()));
    }

    private Set<Block> resolve() {
        String q = query.get().trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        Set<Block> set = Collections.newSetFromMap(new IdentityHashMap<>());
        if (q.length() >= 3) {
            for (Block b : BuiltInRegistries.BLOCK) {
                if (BuiltInRegistries.BLOCK.getKey(b).getPath().contains(q)) {
                    set.add(b);
                }
            }
        }
        matchedTypes = set.size();
        return Collections.unmodifiableSet(set);
    }

    @Override
    protected void onEnable() {
        engine.setBlocks(resolve());
        engine.activate();
    }

    @Override
    protected void onDisable() {
        engine.deactivate();
    }

    @Override
    public String suffix() { return query.get(); }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        engine.tick(radius.value());
        long near = Math.round(engine.nearest);
        if (engine.found != lastFound || near != lastNearest) {
            lastFound = engine.found;
            lastNearest = near;
            text = "Search \"" + query.get() + "\" (" + matchedTypes + " block types): " + engine.found + " in range"
                    + (engine.found > 0 ? " · nearest " + near + " m" : "");
        }
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        engine.render(e.renderer(), radius.value(), color.argb(), true, true, tracers.isOn(), 600);
    }

    @Subscribe
    private void on2D(Render2DEvent e) {
        if (!readout.isOn() || Minecraft.getInstance().options.hideGui || text.isEmpty()) {
            return;
        }
        Theme th = Theme.INSTANCE;
        float w = th.font().width(text) + 12;
        float x = e.graphics().guiWidth() / 2f - w / 2;
        Renderer2D.roundedRect(e.graphics(), x, 22, w, 14, th.rounding(), th.panel());
        th.font().draw(e.graphics(), text, x + 6, 25, color.argb(), false);
    }
}
