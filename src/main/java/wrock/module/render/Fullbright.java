package wrock.module.render;

import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Full brightness everywhere. The lightmap is computed as if the player had Night Vision at
 * full strength ({@code LightTextureMixin} + {@code GameRendererMixin.getNightVisionScale}), so
 * nothing about gamma options or saved settings is touched and turning it off is instant.
 * Xray forces it on while active.
 */
@Module.Info(name = "Fullbright", description = "See in the dark (night-vision lightmap, no gamma hacks).", category = Category.RENDER)
public final class Fullbright extends Module {
    /** @return whether the lightmap should be at full brightness this frame */
    public boolean isActive() {
        return isEnabled() || WrockClient.get().modules().get(Xray.class).isEnabled();
    }
}
