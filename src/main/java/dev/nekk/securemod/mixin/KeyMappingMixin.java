package dev.nekk.securemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.nekk.securemod.probe.TranslationProbeGuard;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Supplier;

/**
 * Keybind components ({@code {"keybind":"key.somemod.x"}}) are resolved through
 * {@code KeyMapping.createNameSupplier}. For a keybind the client knows (a mod's) it returns the
 * bound key ("Right Control"); for an unknown one vanilla returns {@code Component.translatable(name)},
 * i.e. the raw name. While the sign-probe guard is armed we return that vanilla answer for every
 * non-vanilla keybind.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@WrapMethod(method = "createNameSupplier")
	private static Supplier<Component> securemod$createNameSupplier(String name, Operation<Supplier<Component>> original) {
		if (TranslationProbeGuard.shouldHide(name)) {
			return () -> Component.translatable(name);
		}
		return original.call(name);
	}
}
