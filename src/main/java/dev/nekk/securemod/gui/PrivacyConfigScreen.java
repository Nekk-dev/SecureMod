package dev.nekk.securemod.gui;

import dev.nekk.securemod.config.ConfigManager;
import dev.nekk.securemod.config.PrivacyConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Plain vanilla settings screen (no Cloth Config). Every change is written to
 * {@code config/mod-privacy.json} immediately.
 */
public final class PrivacyConfigScreen extends Screen {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFA0A0A0;

	private final Screen parent;
	private final PrivacyConfig config = ConfigManager.get();

	private Button enabledButton;
	private Button spoofButton;
	private Button filterButton;
	private Button logButton;
	private Button signButton;
	private EditBox brandBox;
	private EditBox channelsBox;

	public PrivacyConfigScreen(Screen parent) {
		super(Component.literal("SecureMod - Client Privacy"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int left = cx - 154;
		int right = cx + 4;

		enabledButton = addRenderableWidget(toggle(left, 32, "Enabled", () -> config.enabled, v -> config.enabled = v));
		spoofButton = addRenderableWidget(toggle(right, 32, "Spoof Brand", () -> config.spoofBrand, v -> config.spoofBrand = v));
		filterButton = addRenderableWidget(toggle(left, 56, "Filter Custom Payloads", () -> config.filterCustomPayloads, v -> config.filterCustomPayloads = v));
		logButton = addRenderableWidget(toggle(right, 56, "Log Filtered Packets", () -> config.logFilteredPackets, v -> config.logFilteredPackets = v));

		signButton = addRenderableWidget(toggle(left, 80, "Block Sign Probe", () -> config.blockSignTranslationProbe, v -> config.blockSignTranslationProbe = v));

		brandBox = new EditBox(this.font, left, 117, 308, 20, Component.literal("Client Brand Value"));
		brandBox.setMaxLength(64);
		brandBox.setValue(config.clientBrandValue);
		brandBox.setResponder(text -> {
			// An empty brand is never saved; the config falls back to "vanilla" instead.
			config.clientBrandValue = text.isBlank() ? PrivacyConfig.DEFAULT_BRAND : text;
			ConfigManager.save();
		});
		addRenderableWidget(brandBox);

		channelsBox = new EditBox(this.font, left, 153, 308, 20, Component.literal("Allowed Channels"));
		channelsBox.setMaxLength(4096);
		channelsBox.setValue(String.join(", ", config.allowedChannels));
		channelsBox.setResponder(text -> {
			config.allowedChannels = parseChannels(text);
			ConfigManager.save();
		});
		addRenderableWidget(channelsBox);

		addRenderableWidget(Button.builder(Component.literal("Reset to Defaults"), b -> resetToDefaults())
				.bounds(left, 182, 150, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Save & Close"), b -> onClose())
				.bounds(right, 182, 150, 20).build());
	}

	/** Builds an ON/OFF button that flips the setting, saves, and refreshes its own label. */
	private Button toggle(int x, int y, String name, BooleanSupplier getter, Consumer<Boolean> setter) {
		return Button.builder(toggleLabel(name, getter.getAsBoolean()), button -> {
			boolean value = !getter.getAsBoolean();
			setter.accept(value);
			ConfigManager.save();
			button.setMessage(toggleLabel(name, value));
		}).bounds(x, y, 150, 20).build();
	}

	private static Component toggleLabel(String name, boolean on) {
		return Component.literal(name + ": " + (on ? "ON" : "OFF"));
	}

	private void resetToDefaults() {
		config.resetToDefaults();
		ConfigManager.save();
		enabledButton.setMessage(toggleLabel("Enabled", config.enabled));
		spoofButton.setMessage(toggleLabel("Spoof Brand", config.spoofBrand));
		filterButton.setMessage(toggleLabel("Filter Custom Payloads", config.filterCustomPayloads));
		logButton.setMessage(toggleLabel("Log Filtered Packets", config.logFilteredPackets));
		signButton.setMessage(toggleLabel("Block Sign Probe", config.blockSignTranslationProbe));
		// setValue fires the responders, which save the same default values again - harmless.
		brandBox.setValue(config.clientBrandValue);
		channelsBox.setValue(String.join(", ", config.allowedChannels));
	}

	/** Splits on commas/whitespace, drops blanks and duplicates. */
	static List<String> parseChannels(String text) {
		return Arrays.stream(text.split("[,\\s]+"))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.distinct()
				.toList();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int cx = this.width / 2;
		int left = cx - 154;

		String title = this.title.getString();
		graphics.text(this.font, title, cx - this.font.width(title) / 2, 16, WHITE, true);
		graphics.text(this.font, "Client Brand Value (sent to servers instead of the real one)", left, 105, GRAY, true);
		graphics.text(this.font, "Allowed Channels (comma-separated; ns:path, ns:* or ns)", left, 141, GRAY, true);
		graphics.text(this.font, "Changes are saved automatically.", left, 208, GRAY, true);
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		this.minecraft.gui.setScreen(parent);
	}
}
