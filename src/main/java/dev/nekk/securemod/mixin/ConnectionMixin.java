package dev.nekk.securemod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.nekk.securemod.SecureModClient;
import dev.nekk.securemod.filter.OutboundPacketFilter;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The single hook of this mod.
 *
 * <p>{@code Connection#sendPacket(Packet, ChannelFutureListener, boolean)} is the last method every
 * outbound packet passes through, whichever code created it (vanilla's configuration listener,
 * Fabric API's networking module, or another mod). Hooking here means the brand payload and the
 * {@code minecraft:register} packet are covered no matter who sends them.
 *
 * <p>We use MixinExtras' {@code @WrapMethod} (bundled with Fabric Loader) instead of
 * {@code @Inject}/{@code @Redirect} so that the replacement/dropping logic lives in one place and
 * other mods' injectors into the same method keep working. The method is matched by name only
 * ({@code sendPacket} is not overloaded), which is also how Fabric API itself targets it.
 */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
	@WrapMethod(method = "sendPacket")
	private void securemod$filterOutbound(Packet<?> packet, ChannelFutureListener listener, boolean flush,
			Operation<Void> original) {
		Packet<?> outgoing = packet;
		try {
			outgoing = OutboundPacketFilter.apply(packet);
		} catch (Throwable t) {
			// Never break networking because of us: log and send the packet as the game built it.
			SecureModClient.LOGGER.error("Packet filter failed; sending packet unmodified", t);
		}
		if (outgoing != null) {
			original.call(outgoing, listener, flush);
		}
	}
}
