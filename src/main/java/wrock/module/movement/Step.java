package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Walk straight up full blocks (or higher) like they were slabs. Adds a temporary modifier to
 * vanilla's step-height attribute, so collisions work exactly like vanilla stepping. The modifier
 * is re-added if a server attribute update clears it, and removed when you turn Step off.
 */
@Module.Info(name = "Step", description = "Walk up full blocks without jumping.", category = Category.MOVEMENT)
public final class Step extends Module {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("wrock", "step");
    private static final double VANILLA = 0.6;
    private final NumberSetting height = add(new NumberSetting("Height", "Blocks you can step up", 1.0, 0.6, 2.5, 0.1));

    public Step() {
        height.onChange((o, n) -> {
            if (isEnabled()) {
                remove();
            }
        });
    }

    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        AttributeInstance a = p == null ? null : p.getAttribute(Attributes.STEP_HEIGHT);
        if (a != null && !a.hasModifier(ID)) {
            a.addTransientModifier(new AttributeModifier(ID, height.value() - VANILLA, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @Override
    protected void onDisable() {
        remove();
    }

    private static void remove() {
        LocalPlayer p = Minecraft.getInstance().player;
        AttributeInstance a = p == null ? null : p.getAttribute(Attributes.STEP_HEIGHT);
        if (a != null) {
            a.removeModifier(ID);
        }
    }
}
