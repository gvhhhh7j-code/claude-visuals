package com.claudevisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Меню Claude Visuals. Открывается и закрывается на Right Shift. */
public class VisualsScreen extends Screen {
	private static final int BUTTON_W = 150;
	private static final int BUTTON_H = 20;
	private static final int GAP = 4;
	private static final int PAD = 12;
	private static final int HEADER = 28;

	private final Screen parent;
	private int panelX, panelY, panelW, panelH;

	public VisualsScreen(Screen parent) {
		super(Text.literal("Claude Visuals"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		VisualsConfig c = VisualsConfig.INSTANCE;

		int rows = 5; // 9 переключателей в 2 колонки
		panelW = BUTTON_W * 2 + GAP + PAD * 2;
		panelH = HEADER + rows * (BUTTON_H + GAP) + BUTTON_H + PAD + 14;
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;

		int leftX = panelX + PAD;
		int rightX = leftX + BUTTON_W + GAP;
		int top = panelY + HEADER;

		// левая колонка: HUD
		addToggle(leftX, top, "HUD", () -> c.hud, v -> c.hud = v);
		addToggle(leftX, top + 1 * (BUTTON_H + GAP), "Watermark", () -> c.watermark, v -> c.watermark = v);
		addToggle(leftX, top + 2 * (BUTTON_H + GAP), "FPS", () -> c.fps, v -> c.fps = v);
		addToggle(leftX, top + 3 * (BUTTON_H + GAP), "Coordinates", () -> c.coords, v -> c.coords = v);
		addToggle(leftX, top + 4 * (BUTTON_H + GAP), "Direction", () -> c.direction, v -> c.direction = v);

		// правая колонка: стиль и визуальные функции
		addToggle(rightX, top, "Clock", () -> c.clock, v -> c.clock = v);
		addToggle(rightX, top + 1 * (BUTTON_H + GAP), "Rainbow", () -> c.rainbow, v -> c.rainbow = v);
		addToggle(rightX, top + 2 * (BUTTON_H + GAP), "Fullbright", () -> c.fullbright, v -> c.fullbright = v);
		addToggle(rightX, top + 3 * (BUTTON_H + GAP), "Zoom (hold C)", () -> c.zoom, v -> c.zoom = v);

		// кнопка закрытия
		addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> close())
				.dimensions(rightX, top + 4 * (BUTTON_H + GAP), BUTTON_W, BUTTON_H)
				.build());
	}

	private void addToggle(int x, int y, String name, BooleanSupplier getter, Consumer<Boolean> setter) {
		addDrawableChild(ButtonWidget.builder(label(name, getter.getAsBoolean()), btn -> {
					boolean value = !getter.getAsBoolean();
					setter.accept(value);
					btn.setMessage(label(name, value));
				})
				.dimensions(x, y, BUTTON_W, BUTTON_H)
				.build());
	}

	private static Text label(String name, boolean on) {
		return Text.literal(name + ": ")
				.append(Text.literal(on ? "ON" : "OFF").formatted(on ? Formatting.GREEN : Formatting.RED));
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
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, panelY + 10, 0xFFB794F6);
		context.drawCenteredTextWithShadow(textRenderer,
				Text.literal("Right Shift — закрыть меню"),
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
