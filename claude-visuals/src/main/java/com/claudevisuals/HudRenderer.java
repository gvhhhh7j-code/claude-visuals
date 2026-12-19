package com.claudevisuals;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Рисует информационный HUD в левом верхнем углу. */
public final class HudRenderer {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final String[] DIRS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
	private static final int ACCENT = 0xFFB794F6;

	private HudRenderer() {}

	public static void register() {
		HudElementRegistry.attachElementAfter(
				VanillaHudElements.MISC_OVERLAYS,
				Identifier.of(ClaudeVisualsClient.MOD_ID, "hud"),
				HudRenderer::render);
	}

	private static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient mc = MinecraftClient.getInstance();
		VisualsConfig cfg = VisualsConfig.INSTANCE;
		if (!cfg.hud || mc.player == null || mc.options.hudHidden) {
			return;
		}

		List<String> lines = new ArrayList<>();
		if (cfg.watermark) {
			lines.add("Claude Visuals");
		}
		if (cfg.fps) {
			lines.add("FPS: " + mc.getCurrentFps());
		}
		if (cfg.coords) {
			lines.add(String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f",
					mc.player.getX(), mc.player.getY(), mc.player.getZ()));
		}
		if (cfg.direction) {
			lines.add("Facing: " + cardinal(mc.player.getYaw()));
		}
		if (cfg.clock) {
			lines.add("Time: " + LocalTime.now().format(TIME));
		}
		if (lines.isEmpty()) {
			return;
		}

		int x = 6;
		int y = 6;
		int lineHeight = mc.textRenderer.fontHeight + 2;
		int maxWidth = 0;
		for (String line : lines) {
			maxWidth = Math.max(maxWidth, mc.textRenderer.getWidth(line));
		}

		// фон и акцентная полоса слева
		context.fill(x - 4, y - 3, x + maxWidth + 4, y + lines.size() * lineHeight + 1, 0x90000000);
		context.fill(x - 4, y - 3, x - 2, y + lines.size() * lineHeight + 1, cfg.rainbow ? rainbow(0) : ACCENT);

		long time = System.currentTimeMillis();
		for (int i = 0; i < lines.size(); i++) {
			int color;
			if (cfg.rainbow) {
				color = rainbow(time / 20 + i * 14L);
			} else {
				color = (i == 0 && cfg.watermark) ? ACCENT : 0xFFFFFFFF;
			}
			context.drawTextWithShadow(mc.textRenderer, lines.get(i), x, y + i * lineHeight, color);
		}
	}

	private static int rainbow(long offset) {
		float hue = (offset % 360) / 360f;
		return 0xFF000000 | MathHelper.hsvToRgb(hue, 0.65f, 1.0f);
	}

	private static String cardinal(float yaw) {
		float a = MathHelper.wrapDegrees(yaw) + 180f; // 0 = север, 90 = восток, 180 = юг, 270 = запад
		int index = ((int) Math.floor((a + 22.5f) / 45f)) % 8;
		return DIRS[index];
	}
}
