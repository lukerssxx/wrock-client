package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Block edges stop you as if you were sneaking, without slowing you down. Uses vanilla's own
 * sneak-edge logic ({@code Player.maybeBackOffFromEdge}), turned on through
 * {@code wrock.mixin.PlayerMixin}. Jumping still works, and it's off while flying.
 */
@Module.Info(name = "SafeWalk", description = "Never walk off block edges.", category = Category.MOVEMENT)
public final class SafeWalk extends Module {
    /** Read by {@code PlayerMixin} every movement tick. */
    public boolean holdsEdges() {
        if (!isEnabled()) {
            return false;
        }
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && !p.input.keyPresses.jump();
    }
}
