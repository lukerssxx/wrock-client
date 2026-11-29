package wrock.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.loader.api.FabricLoader;
import wrock.util.Log;

import java.lang.reflect.Method;

/**
 * Optional Iris support, by reflection (Iris is never a compile or runtime dependency).
 *
 * <p>With a shader pack on, Iris replaces every render pipeline's shader with one of the pack's
 * programs, and it needs to be told which program fits a pipeline it doesn't know; otherwise it
 * logs "Missing program ... in override list" and the geometry doesn't render. Wrock registers
 * its custom pipelines through Iris's public API ({@code IrisApi.assignPipeline}, API v0).</p>
 */
public final class IrisCompat {
    private IrisCompat() {
    }

    /**
     * Tells Iris which shader-pack program to use for {@code pipeline}. No-op without Iris.
     *
     * @param program an {@code IrisProgram} constant name ({@code LINES}, {@code BASIC}, {@code ENTITIES}, ...)
     */
    public static void assign(RenderPipeline pipeline, String program) {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Class<?> programType = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Object instance = api.getMethod("getInstance").invoke(null);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object value = Enum.valueOf((Class<? extends Enum>) programType.asSubclass(Enum.class), program);
            Method assign = api.getMethod("assignPipeline", RenderPipeline.class, programType);
            assign.invoke(instance, pipeline, value);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.warn("Couldn't register {} with Iris ({}); it may not render with shaders on",
                    pipeline.getLocation(), e.toString());
        }
    }
}
