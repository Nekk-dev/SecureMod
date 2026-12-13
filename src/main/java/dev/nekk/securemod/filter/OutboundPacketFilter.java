package dev.nekk.securemod.filter;

import dev.nekk.securemod.SecureModClient;
import dev.nekk.securemod.config.ConfigManager;
import dev.nekk.securemod.config.PrivacyConfig;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Decides what happens to every outbound packet. Called from {@code ConnectionMixin}.
 *
 * <p>Only {@link ServerboundCustomPayloadPacket} and {@link ServerboundCustomQueryAnswerPacket}
 * (login-phase answers) are ever inspected; every other packet is returned untouched. Three kinds
 * of custom payload are recognised:
 * <ol>
 *   <li>{@code minecraft:brand} ({@link BrandPayload}): brand string is replaced.</li>
 *   <li>{@code minecraft:register} / {@code minecraft:unregister}: the channel list inside is
 *       filtered, and the packet is dropped if nothing is left. On modern versions these are
 *       sent by Fabric API's networking module, not by vanilla.</li>
 *   <li>Anything else: dropped unless its channel is allowed.</li>
 * </ol>
 */
public final class OutboundPacketFilter {
	private static final String BRAND = "minecraft:brand";
	private static final String REGISTER = "minecraft:register";
	private static final String UNREGISTER = "minecraft:unregister";

	private static final AtomicBoolean HOOK_SEEN = new AtomicBoolean();

	private OutboundPacketFilter() {
	}

	/**
	 * @return the packet to send: the same instance (unchanged), a replacement, or {@code null}
	 *         to drop it.
	 */
	public static Packet<?> apply(Packet<?> packet) {
		if (HOOK_SEEN.compareAndSet(false, true)) {
			// Lets users confirm in latest.log that the mixin really attached to this game version.
			SecureModClient.LOGGER.info("Outbound packet hook is active");
		}

		PrivacyConfig cfg = ConfigManager.get();
		if (!cfg.enabled) {
			return packet;
		}
		if (packet instanceof ServerboundCustomQueryAnswerPacket answer) {
			return handleLoginQueryAnswer(cfg, answer);
		}
		if (!(packet instanceof ServerboundCustomPayloadPacket custom)) {
			return packet;
		}

		CustomPacketPayload payload = custom.payload();
		String id = payload.type().id().toString();
		List<String> allowed = cfg.allowedChannels;

		if (id.equals(BRAND)) {
			return handleBrand(cfg, allowed, custom, payload);
		}
		if (id.equals(REGISTER) || id.equals(UNREGISTER)) {
			return handleRegistration(cfg, allowed, custom, payload, id);
		}
		if (cfg.filterCustomPayloads && !ChannelMatcher.isAllowed(id, allowed)) {
			logAction(cfg, "Blocked outbound payload on channel " + id);
			return null;
		}
		return custom;
	}

	/**
	 * Login-phase custom queries (a server asking "which mods/channels do you have?" before
	 * you even join) are answered by Fabric API with real data. A vanilla client answers every
	 * query with an empty answer, so when filtering is on we do the same.
	 */
	private static Packet<?> handleLoginQueryAnswer(PrivacyConfig cfg, ServerboundCustomQueryAnswerPacket answer) {
		if (cfg.filterCustomPayloads && answer.payload() != null) {
			logAction(cfg, "Replaced login query answer (id " + answer.transactionId() + ") with an empty answer");
			return new ServerboundCustomQueryAnswerPacket(answer.transactionId(), null);
		}
		return answer;
	}

	private static Packet<?> handleBrand(PrivacyConfig cfg, List<String> allowed,
			ServerboundCustomPayloadPacket packet, CustomPacketPayload payload) {
		if (cfg.filterCustomPayloads && !ChannelMatcher.isAllowed(BRAND, allowed)) {
			logAction(cfg, "Blocked outbound " + BRAND + " payload");
			return null;
		}
		if (cfg.spoofBrand && payload instanceof BrandPayload brand && !brand.brand().equals(cfg.clientBrandValue)) {
			logAction(cfg, "Replaced client brand '" + brand.brand() + "' with '" + cfg.clientBrandValue + "'");
			return new ServerboundCustomPayloadPacket(new BrandPayload(cfg.clientBrandValue));
		}
		return packet;
	}

	/**
	 * Handles {@code minecraft:register}/{@code unregister}. The payload class belongs to
	 * Fabric API (an impl class, so we do not compile against it): we read its {@code channels()}
	 * accessor and rebuild it through its canonical constructor via reflection. If that ever
	 * fails we drop the packet rather than leak the unfiltered channel list.
	 */
	private static Packet<?> handleRegistration(PrivacyConfig cfg, List<String> allowed,
			ServerboundCustomPayloadPacket packet, CustomPacketPayload payload, String id) {
		if (!cfg.filterCustomPayloads) {
			return packet;
		}
		// "unregister" only ever shrinks what we announced, so it follows "register".
		if (!ChannelMatcher.isAllowed(REGISTER, allowed)) {
			logAction(cfg, "Blocked outbound " + id + " (" + REGISTER + " is not allowed)");
			return null;
		}
		try {
			List<?> channels = (List<?>) payload.getClass().getMethod("channels").invoke(payload);
			List<Object> kept = new ArrayList<>();
			List<String> removed = new ArrayList<>();
			for (Object channel : channels) {
				if (ChannelMatcher.isAllowed(channel.toString(), allowed)) {
					kept.add(channel);
				} else {
					removed.add(channel.toString());
				}
			}
			if (removed.isEmpty()) {
				return packet;
			}
			if (kept.isEmpty()) {
				logAction(cfg, "Blocked outbound " + id + " listing only disallowed channels " + removed);
				return null;
			}
			Constructor<?> ctor = payload.getClass().getDeclaredConstructor(CustomPacketPayload.Type.class, List.class);
			ctor.setAccessible(true);
			CustomPacketPayload rebuilt = (CustomPacketPayload) ctor.newInstance(payload.type(), kept);
			logAction(cfg, "Removed channels " + removed + " from outbound " + id);
			return new ServerboundCustomPayloadPacket(rebuilt);
		} catch (ReflectiveOperationException | RuntimeException e) {
			SecureModClient.LOGGER.error("Could not filter {} payload ({}); dropping it to avoid leaking channels",
					id, payload.getClass().getName(), e);
			return null;
		}
	}

	private static void logAction(PrivacyConfig cfg, String message) {
		if (cfg.logFilteredPackets) {
			SecureModClient.LOGGER.info("[filtered] {}", message);
		}
	}
}
