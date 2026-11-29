package wrock.module.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.pipeline.BlendFunction;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.MultiSetting;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * See entity models through walls. For targeted entities, {@code LivingEntityRendererMixin}
 * swaps the render type from {@code LivingEntityRenderer.getRenderType} for a copy of vanilla's
 * {@code ENTITY_TRANSLUCENT} pipeline with no depth test or depth write, so the textured model
 * draws on top of terrain. One render type per texture, cached.
 *
 * <p>Limitation: entities are matched by type from the render state (players, monsters,
 * animals). Friends can't be told apart at that point.</p>
 */
@Module.Info(name = "Chams", description = "See entity models through walls.", category = Category.RENDER)
public final class Chams extends Module {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("wrock", "pipeline/entity_chams"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("PER_FACE_LIGHTING")
            .withSampler("Sampler1")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .build());
    static {
        wrock.render.IrisCompat.assign(PIPELINE, "ENTITIES");
    }

    private static final Map<Identifier, RenderType> TYPES = new ConcurrentHashMap<>();

    private final MultiSetting types = add(new MultiSetting("Entities", "", List.of("Players", "Monsters", "Animals"), Set.of("Players")));

    /** @return whether entities of {@code type} get chams */
    public boolean targets(EntityType<?> type) {
        if (!isEnabled() || type == null) {
            return false;
        }
        if (type == EntityType.PLAYER) {
            return types.isSelected("Players");
        }
        MobCategory c = type.getCategory();
        if (c == MobCategory.MONSTER) {
            return types.isSelected("Monsters");
        }
        return c != MobCategory.MISC && types.isSelected("Animals");
    }

    /** @return the see-through render type for a texture */
    public static RenderType renderType(Identifier texture) {
        return TYPES.computeIfAbsent(texture, t -> RenderType.create("wrock_chams", RenderSetup.builder(PIPELINE)
                .withTexture("Sampler0", t)
                .useLightmap()
                .useOverlay()
                .sortOnUpload()
                .createRenderSetup()));
    }
}
