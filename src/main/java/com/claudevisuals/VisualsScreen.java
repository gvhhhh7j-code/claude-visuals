package com.claudevisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Меню Cloude Visual. Открывается и закрывается на Right Shift. */
public class VisualsScreen extends Screen {
	private static final String[] TABS = {"HUD", "Info", "Visuals", "Gear"};

	private static final int BUTTON_W = 150;
	private static final int BUTTON_H = 20;
	private static final int GAP = 4;
	private static final int PAD = 12;
	private static final int ROWS = 5;

	/** Запоминаем последнюю открытую вкладку. */
	private static int tab = 0;

	private final Screen parent;
	private int panelX, panelY, panelW, panelH;
	private int leftX, rightX, rowsTop;

	public VisualsScreen(Screen parent) {
		super(Text.literal("Cloude Visual"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		VisualsConfig c = VisualsConfig.INSTANCE;

		panelW = BUTTON_W * 2 + GAP + PAD * 2;
		panelH = 22 + (BUTTON_H + GAP) + ROWS * (BUTTON_H + GAP) + BUTTON_H + 26;
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;

		leftX = panelX + PAD;
		rightX = leftX + BUTTON_W + GAP;
		int tabsY = panelY + 22;
		rowsTop = tabsY + BUTTON_H + GAP + 4;

		// ---- вкладки ----
		int tabW = (BUTTON_W * 2 + GAP - GAP * (TABS.length - 1)) / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			final int index = i;
			Text label = Text.literal(TABS[i]);
			if (i == tab) {
				label = Text.literal(TABS[i]).formatted(Formatting.YELLOW, Formatting.BOLD);
			}
			addDrawableChild(ButtonWidget.builder(label, btn -> {
						if (tab != index) {
							tab = index;
							if (client != null) {
								client.setScreen(new VisualsScreen(parent));
							}
						}
					})
					.dimensions(leftX + i * (tabW + GAP), tabsY, tabW, BUTTON_H)
					.build());
		}

		// ---- содержимое вкладки ----
		switch (tab) {
			case 0 -> {
				toggle(0, 0, "HUD (master)", () -> c.hud, v -> c.hud = v);
				toggle(1, 0, "Watermark", () -> c.watermark, v -> c.watermark = v);
				toggle(0, 1, "Background", () -> c.background, v -> c.background = v);
				cycle(1, 1, "Position", HudRenderer.POSITION_NAMES, () -> c.position, v -> c.position = v);
				cycle(0, 2, "Theme", HudRenderer.THEME_NAMES, () -> c.theme, v -> c.theme = v);
				toggle(1, 2, "FPS", () -> c.fps, v -> c.fps = v);
				toggle(0, 3, "Coordinates", () -> c.coords, v -> c.coords = v);
				toggle(1, 3, "Nether coords", () -> c.netherCoords, v -> c.netherCoords = v);
				toggle(0, 4, "Direction", () -> c.direction, v -> c.direction = v);
				toggle(1, 4, "Biome", () -> c.biome, v -> c.biome = v);
			}
			case 1 -> {
				toggle(0, 0, "Clock", () -> c.clock, v -> c.clock = v);
				toggle(1, 0, "Ping", () -> c.ping, v -> c.ping = v);
				toggle(0, 1, "Speed", () -> c.speed, v -> c.speed = v);
				toggle(1, 1, "Light level", () -> c.light, v -> c.light = v);
				toggle(0, 2, "Memory", () -> c.memory, v -> c.memory = v);
				toggle(1, 2, "Session time", () -> c.session, v -> c.session = v);
				toggle(0, 3, "CPS", () -> c.cps, v -> c.cps = v);
				toggle(1, 3, "Keystrokes", () -> c.keystrokes, v -> c.keystrokes = v);
				toggle(0, 4, "Target info", () -> c.targetInfo, v -> c.targetInfo = v);
				toggle(1, 4, "Compass bar", () -> c.compass, v -> c.compass = v);
			}
			case 2 -> {
				toggle(0, 0, "Fullbright", () -> c.fullbright, v -> c.fullbright = v);
				toggle(1, 0, "Zoom (hold C)", () -> c.zoom, v -> c.zoom = v);
				cycle(0, 1, "Zoom level", HudRenderer.ZOOM_NAMES, () -> c.zoomLevel, v -> c.zoomLevel = v);
				cycle(1, 1, "Screen tint", HudRenderer.TINT_NAMES, () -> c.tint, v -> c.tint = v);
				toggle(0, 2, "No FOV effects", () -> c.noFovEffects, v -> c.noFovEffects = v);
				toggle(1, 2, "No view bobbing", () -> c.noBobbing, v -> c.noBobbing = v);
				toggle(0, 3, "No hurt cam", () -> c.noHurtCam, v -> c.noHurtCam = v);
				toggle(1, 3, "No entity shadows", () -> c.noShadows, v -> c.noShadows = v);
				toggle(0, 4, "Low health vignette", () -> c.lowHealth, v -> c.lowHealth = v);
				toggle(1, 4, "Cinematic bars", () -> c.cinematic, v -> c.cinematic = v);
			}
			default -> {
				cycle(0, 0, "Crosshair", HudRenderer.CROSSHAIR_NAMES, () -> c.crosshair, v -> c.crosshair = v);
				cycle(1, 0, "Size", HudRenderer.SIZE_NAMES, () -> c.crosshairSize, v -> c.crosshairSize = v);
				toggle(0, 1, "Crosshair gap", () -> c.crosshairGap, v -> c.crosshairGap = v);
				toggle(1, 1, "Dynamic color", () -> c.crosshairDynamic, v -> c.crosshairDynamic = v);
				toggle(0, 2, "Armor HUD", () -> c.armor, v -> c.armor = v);
				toggle(1, 2, "Item info", () -> c.itemInfo, v -> c.itemInfo = v);
				toggle(0, 3, "Effects HUD", () -> c.effects, v -> c.effects = v);
				addDrawableChild(ButtonWidget.builder(
								Text.literal("Reset all").formatted(Formatting.RED), btn -> {
									VisualsConfig.INSTANCE = new VisualsConfig();
									if (client != null) {
										client.setScreen(new VisualsScreen(parent));
									}
								})
						.dimensions(rightX, rowsTop + 3 * (BUTTON_H + GAP), BUTTON_W, BUTTON_H)
						.build());
			}
		}

		// ---- кнопка закрытия ----
		addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> close())
				.dimensions(leftX, rowsTop + ROWS * (BUTTON_H + GAP) + 2, BUTTON_W * 2 + GAP, BUTTON_H)
				.build());
	}

	private void toggle(int col, int row, String name, BooleanSupplier getter, Consumer<Boolean> setter) {
		int x = col == 0 ? leftX : rightX;
		int y = rowsTop + row * (BUTTON_H + GAP);
		addDrawableChild(ButtonWidget.builder(toggleLabel(name, getter.getAsBoolean()), btn -> {
					boolean value = !getter.getAsBoolean();
					setter.accept(value);
					btn.setMessage(toggleLabel(name, value));
				})
				.dimensions(x, y, BUTTON_W, BUTTON_H)
				.build());
	}

	private void cycle(int col, int row, String name, String[] options, IntSupplier getter, IntConsumer setter) {
		int x = col == 0 ? leftX : rightX;
		int y = rowsTop + row * (BUTTON_H + GAP);
		addDrawableChild(ButtonWidget.builder(cycleLabel(name, options[getter.getAsInt()]), btn -> {
					int next = (getter.getAsInt() + 1) % options.length;
					setter.accept(next);
					btn.setMessage(cycleLabel(name, options[next]));
				})
				.dimensions(x, y, BUTTON_W, BUTTON_H)
				.build());
	}

	private static Text toggleLabel(String name, boolean on) {
		return Text.literal(name + ": ")
				.append(Text.literal(on ? "ON" : "OFF").formatted(on ? Formatting.GREEN : Formatting.RED));
	}

	private static Text cycleLabel(String name, String value) {
		return Text.literal(name + ": ")
				.append(Text.literal(value).formatted(Formatting.AQUA));
	}

	/** Затемнение/блюр от ванили + наша панель. Здесь же, чтобы панель была под кнопками. */
	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.renderBackground(context, mouseX, mouseY, deltaTicks);
		context.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xE0121218);
		context.fill(panelX, panelY, panelX + panelW, panelY + 2, 0xFFB794F6);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, panelY + 8, 0xFFB794F6);
		context.drawCenteredTextWithShadow(textRenderer,
				Text.literal("Right Shift: close  |  C: zoom"),
				width / 2, panelY + panelH - 14, 0xFF8A8A99);
	}

	@Override
	public void close() {
		if (client != null) {
			client.setScreen(parent);
		}
	}

	@Override
	public void removed() {
		VisualsConfig.save();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
