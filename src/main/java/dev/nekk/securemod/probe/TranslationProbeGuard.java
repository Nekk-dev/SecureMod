package dev.nekk.securemod.probe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nekk.securemod.SecureModClient;
import dev.nekk.securemod.config.ConfigManager;
import dev.nekk.securemod.config.PrivacyConfig;
import net.minecraft.client.Minecraft;

import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;

/**
 * Defence against the sign-translation probe (MC-265322).
 *
 * <p><b>The attack.</b> A server opens the sign editor on your client with text such as
 * {@code {"translate":"key.somemod.open","fallback":"apple"}} or {@code {"keybind":"key.somemod.open"}}.
 * The client resolves the text locally and sends the result back in the sign-update packet. A vanilla
 * client does not know {@code key.somemod.open}, so it answers {@code apple} (or the raw key). A client
 * with that mod answers with the mod's translated text or the bound key, which reveals the mod, its
 * keybinds and the language.
 *
 * <p><b>The defence.</b> While a sign editor is being opened ({@code ClientPacketListenerMixin}) any
 * translation key that does not exist in the vanilla {@code en_us.json} is treated as missing, and
 * keybind components for non-vanilla keybinds are treated as unknown keybinds. Both then resolve
 * exactly as they would on a vanilla client. Everywhere else in the game translations are untouched.
 *
 * <p>Known limit: vanilla keys still resolve in your language / resource pack, as on a vanilla client.
 */
public final class TranslationProbeGuard {
	private static final String VANILLA_LANG = "assets/minecraft/lang/en_us.json";

	/** The thread currently inside a sign-editor-open call, or null. Only that thread is affected. */
	private static volatile Thread owner;

	private static volatile Set<String> vanillaKeys;
	private static boolean loadFailed;

	private TranslationProbeGuard() {
	}

	/**
	 * Starts guarding the current thread.
	 *
	 * @return true if the guard was armed, in which case the caller must call {@link #end()}.
	 */
	public static boolean begin() {
		PrivacyConfig cfg = ConfigManager.get();
		if (!cfg.enabled || !cfg.blockSignTranslationProbe || owner != null || loadVanillaKeys() == null) {
			return false;
		}
		owner = Thread.currentThread();
		return true;
	}

	public static void end() {
		owner = null;
	}

	/** True if {@code key} must be treated as unknown right now (guard armed on this thread, non-vanilla key). */
	public static boolean shouldHide(String key) {
		Thread t = owner;
		if (t == null || t != Thread.currentThread()) {
			return false;
		}
		Set<String> keys = vanillaKeys;
		boolean hide = keys != null && !keys.contains(key);
		if (hide && ConfigManager.get().logFilteredPackets) {
			SecureModClient.LOGGER.info("[filtered] Sign probe: treated translation/keybind '{}' as unknown", key);
		}
		return hide;
	}

	private static synchronized Set<String> loadVanillaKeys() {
		if (vanillaKeys != null || loadFailed) {
			return vanillaKeys;
		}
		try (Reader reader = new InputStreamReader(openVanillaLang(), StandardCharsets.UTF_8)) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			Set<String> keys = new HashSet<>();
			for (var entry : json.entrySet()) {
				keys.add(entry.getKey());
			}
			vanillaKeys = Collections.unmodifiableSet(keys);
			SecureModClient.LOGGER.info("Sign-probe guard ready ({} vanilla translation keys)", keys.size());
		} catch (Exception e) {
			loadFailed = true;
			SecureModClient.LOGGER.error("Could not load vanilla language keys; sign-probe protection is OFF", e);
		}
		return vanillaKeys;
	}

	/** Opens en_us.json from the same jar as the Minecraft classes, so mods/packs cannot widen the "vanilla" set. */
	private static java.io.InputStream openVanillaLang() throws java.io.IOException {
		URL classUrl = Minecraft.class.getResource("Minecraft.class");
		String prefix = null;
		if (classUrl != null) {
			String s = classUrl.toString();
			int bang = s.indexOf("!/");
			if (bang > 0) {
				prefix = s.substring(0, bang + 2);
			}
		}
		Enumeration<URL> urls = Minecraft.class.getClassLoader().getResources(VANILLA_LANG);
		URL first = null;
		while (urls.hasMoreElements()) {
			URL url = urls.nextElement();
			if (first == null) {
				first = url;
			}
			if (prefix != null && url.toString().startsWith(prefix)) {
				return url.openStream();
			}
		}
		if (first == null) {
			throw new java.io.FileNotFoundException(VANILLA_LANG);
		}
		return first.openStream();
	}
}
