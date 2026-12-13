package dev.nekk.securemod.gui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Registers the settings screen with Mod Menu (and with clients that embed it, such as Lunar's
 * Fabric mods UI). Registered under the "modmenu" entrypoint key in fabric.mod.json.
 *
 * <p>This is the ONLY class that references Mod Menu. Fabric Loader instantiates "modmenu"
 * entrypoints only when Mod Menu itself asks for them, so if Mod Menu is not installed this class
 * is never loaded and no error occurs. The screen itself is plain vanilla and has no Mod Menu or
 * Cloth Config dependency.
 */
public final class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return PrivacyConfigScreen::new;
	}
}
