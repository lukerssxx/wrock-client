package wrock.mixin;

import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Target: {@code Connection.channelRead0} (protected). Lets ConnectionMixin re-dispatch a replaced inbound packet. */
@Mixin(Connection.class)
public interface ConnectionInvoker {
    @Invoker("channelRead0")
    void wrock$channelRead0(ChannelHandlerContext ctx, Packet<?> packet);
}
