package dev.nekk.securemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.nekk.securemod.probe.TranslationProbeGuard;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenSignEditorPacket;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Arms the sign-probe guard for exactly the duration of "server opens the sign editor".
 * The sign screen resolves the server-supplied text (translations, keybinds) while it is being
 * built, which happens inside this call. {@code @WrapMethod} gives us a try/finally so the guard
 * can never stay armed.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@WrapMethod(method = "handleOpenSignEditor")
	private void securemod$guardSignEditor(ClientboundOpenSignEditorPacket packet, Operation<Void> original) {
		boolean armed = TranslationProbeGuard.begin();
		try {
			original.call(packet);
		} finally {
			if (armed) {
				TranslationProbeGuard.end();
			}
		}
	}
}
