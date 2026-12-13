package dev.nekk.securemod.filter;

import java.util.List;
import java.util.Locale;

/**
 * Pure-Java matching of channel ids against the {@code allowed_channels} list.
 * Deliberately has no Minecraft imports so it is trivial to audit and test.
 *
 * <p>Supported entries (case-insensitive):
 * <ul>
 *   <li>{@code namespace:path} - exact channel</li>
 *   <li>{@code namespace:*} or bare {@code namespace} - every channel in that namespace</li>
 * </ul>
 */
public final class ChannelMatcher {
	private ChannelMatcher() {
	}

	public static boolean isAllowed(String channelId, List<String> allowed) {
		if (channelId == null || allowed == null) {
			return false;
		}
		String id = channelId.toLowerCase(Locale.ROOT);
		int colon = id.indexOf(':');
		String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);

		for (String entry : allowed) {
			if (entry == null) {
				continue;
			}
			String e = entry.trim().toLowerCase(Locale.ROOT);
			if (e.isEmpty()) {
				continue;
			}
			if (e.equals(id) || e.equals(namespace) || e.equals(namespace + ":*")) {
				return true;
			}
		}
		return false;
	}
}
