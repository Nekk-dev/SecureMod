package dev.nekk.securemod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.nekk.securemod.SecureModClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads and saves {@code config/mod-privacy.json}. Every failure is logged and swallowed:
 * a broken config must never stop the game from starting.
 */
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static volatile PrivacyConfig config = new PrivacyConfig();

	private ConfigManager() {
	}

	/** Current config. Never null. */
	public static PrivacyConfig get() {
		return config;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("mod-privacy.json");
	}

	/** Reads the file, or writes the defaults if it does not exist yet. */
	public static void load() {
		Path file = path();
		if (!Files.exists(file)) {
			config = new PrivacyConfig();
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(file)) {
			PrivacyConfig loaded = GSON.fromJson(reader, PrivacyConfig.class);
			if (loaded == null) {
				throw new IOException("file is empty");
			}
			loaded.sanitize();
			config = loaded;
			// Rewrite so keys added in newer versions of the mod appear in the file.
			save();
		} catch (Exception e) {
			// Keep the unreadable file untouched (the user may want to fix it) and run on defaults.
			SecureModClient.LOGGER.error("Could not read {}; using defaults for this session", file, e);
			config = new PrivacyConfig();
		}
	}

	/** Writes the current config. Called after every change in the GUI. */
	public static synchronized void save() {
		Path file = path();
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(tmp)) {
				GSON.toJson(config, writer);
			}
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			SecureModClient.LOGGER.error("Could not write {}", file, e);
		}
	}
}
