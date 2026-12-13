package dev.nekk.securemod.config;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * The settings stored in {@code config/mod-privacy.json}.
 *
 * <p>Fields are {@code volatile} because the GUI (render thread) writes them while the
 * networking code (netty thread) reads them. {@code allowedChannels} is always replaced
 * wholesale with a new immutable list, never mutated in place.
 */
public final class PrivacyConfig {
	public static final String DEFAULT_BRAND = "vanilla";
	public static final List<String> DEFAULT_ALLOWED_CHANNELS = List.of("minecraft:brand", "minecraft:register");

	/** Master switch. When false the mod never touches any packet. */
	@SerializedName("enabled")
	public volatile boolean enabled = true;

	/** Replace the brand string sent in the {@code minecraft:brand} payload. */
	@SerializedName("spoof_brand")
	public volatile boolean spoofBrand = true;

	/** Brand string to send when {@link #spoofBrand} is on. */
	@SerializedName("client_brand_value")
	public volatile String clientBrandValue = DEFAULT_BRAND;

	/** Drop outbound custom payloads / channel registrations that are not in {@link #allowedChannels}. */
	@SerializedName("filter_custom_payloads")
	public volatile boolean filterCustomPayloads = true;

	/**
	 * Channels that may leave the client. Entries are {@code namespace:path}, {@code namespace:*}
	 * or a bare {@code namespace}.
	 */
	@SerializedName("allowed_channels")
	public volatile List<String> allowedChannels = new ArrayList<>(DEFAULT_ALLOWED_CHANNELS);

	/**
	 * Make sign-editor translation/keybind probes (MC-265322) resolve exactly as on a vanilla
	 * client: unknown keys come back as their fallback (or the raw key) instead of leaking
	 * this client's modded translations and keybinds.
	 */
	@SerializedName("block_sign_translation_probe")
	public volatile boolean blockSignTranslationProbe = true;

	/** Log every blocked or modified outbound payload to latest.log. */
	@SerializedName("log_filtered_packets")
	public volatile boolean logFilteredPackets = false;

	/** Repairs values that a hand-edited or old config file may have left invalid. */
	void sanitize() {
		if (clientBrandValue == null || clientBrandValue.isBlank()) {
			clientBrandValue = DEFAULT_BRAND;
		}
		List<String> channels = allowedChannels;
		allowedChannels = channels == null ? new ArrayList<>(DEFAULT_ALLOWED_CHANNELS) : List.copyOf(channels.stream()
				.filter(s -> s != null && !s.isBlank())
				.map(String::trim)
				.distinct()
				.toList());
	}

	/** Copies every setting from {@code defaults}. Used by the GUI's "Reset to Defaults". */
	public void resetToDefaults() {
		PrivacyConfig d = new PrivacyConfig();
		enabled = d.enabled;
		spoofBrand = d.spoofBrand;
		clientBrandValue = d.clientBrandValue;
		filterCustomPayloads = d.filterCustomPayloads;
		allowedChannels = d.allowedChannels;
		blockSignTranslationProbe = d.blockSignTranslationProbe;
		logFilteredPackets = d.logFilteredPackets;
	}
}
