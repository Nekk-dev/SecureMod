package dev.nekk.securemod;

import dev.nekk.securemod.config.ConfigManager;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entrypoint. Only loads the config; all behaviour lives in the mixin + {@code OutboundPacketFilter}. */
public final class SecureModClient implements ClientModInitializer {
	public static final String MOD_ID = "securemod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		ConfigManager.load();
		LOGGER.info("SecureMod loaded (config: {})", ConfigManager.path());
	}
}
