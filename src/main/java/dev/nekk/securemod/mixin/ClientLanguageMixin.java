package dev.nekk.securemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.nekk.securemod.probe.TranslationProbeGuard;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;

/**
 * While the sign-probe guard is armed (see {@link TranslationProbeGuard}), translation keys that
 * vanilla does not define are reported as missing: {@code getOrDefault} returns the supplied
 * default (the component's fallback, or the key itself) exactly like a vanilla client would.
 * When the guard is not armed this is a single volatile read and then the original method.
 */
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
	@WrapMethod(method = "getOrDefault")
	private String securemod$getOrDefault(String key, String defaultValue, Operation<String> original) {
		if (TranslationProbeGuard.shouldHide(key)) {
			return defaultValue;
		}
		return original.call(key, defaultValue);
	}

	@WrapMethod(method = "has")
	private boolean securemod$has(String key, Operation<Boolean> original) {
		if (TranslationProbeGuard.shouldHide(key)) {
			return false;
		}
		return original.call(key);
	}
}
