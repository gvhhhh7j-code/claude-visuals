package com.claudevisuals;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Вся отрисовка Cloude Visual: HUD, прицел, эффекты экрана. */
final class HudRenderer {
	static final String[] THEME_NAMES = {"Purple", "Blue", "Green", "Red", "Orange", "Pink", "Rainbow"};
	static final String[] POSITION_NAMES = {"Top-Left", "Top-Right", "Bottom-Left", "Bottom-Right"};
	static final String[] TINT_NAMES = {"Off", "Warm", "Cool", "Green", "Purple", "Dark", "Sepia"};
	static final String[] CROSSHAIR_NAMES = {"Vanilla", "Cross", "Dot", "Box", "Plus"};
	static final String[] SIZE_NAMES = {"Small", "Medium", "Large"};
	static final String[] ZOOM_NAMES = {"Strong", "Medium", "Weak"};

	private static final int[] THEME_COLORS = {
			0xFFB794F6, 0xFF60A5FA, 0xFF4ADE80, 0xFFF87171, 0xFFFB923C, 0xFFF472B6};
	private static final int[] TINT_COLORS = {
			0x00000000, 0x2AFFA040, 0x2A4090FF, 0x2240FF80, 0x2AA060FF, 0x50000000, 0x40704214};

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final String[] DIRS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
	private static final float[] DIR_ANGLES = {180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f};

	// состояние для CPS и скорости
	private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
	private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
	private static boolean leftDown;
	private static boolean rightDown;
	private static double speed;
	private static double lastX;
	private static double lastZ;
	private static long lastSpeedTime;

	private HudRenderer() {}

	static void register() {
		// подложка (тинт, виньетка, кинобары) рисуется до прицела
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, id("backdrop"), HudRenderer::renderBackdrop);
		// свой прицел вместо ванильного
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR,
				original -> (context, tick) -> renderCrosshair(original, context, tick));
		// основной HUD
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, id("hud"), HudRenderer::render);
	}

	private static Identifier id(String path) {
		return Identifier.of(ClaudeVisualsClient.MOD_ID, path);
	}

	// ------------------------------------------------------------------ цвета

	static int themeColor(int theme, long offset) {
		if (theme >= THEME_COLORS.length) {
			return rainbow(System.currentTimeMillis() / 20 + offset);
		}
		return THEME_COLORS[theme];
	}

	private static int rainbow(long offset) {
		float hue = (Math.floorMod(offset, 360L)) / 360f;
		return 0xFF000000 | MathHelper.hsvToRgb(hue, 0.65f, 1.0f);
	}

	// ------------------------------------------------------------- подложка

	private static void renderBackdrop(DrawContext ctx, RenderTickCounter tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		VisualsConfig cfg = VisualsConfig.INSTANCE;
		if (mc.player == null || mc.options.hudHidden) {
			return;
		}
		int w = ctx.getScaledWindowWidth();
		int h = ctx.getScaledWindowHeight();

		if (cfg.tint > 0) {
			ctx.fill(0, 0, w, h, TINT_COLORS[cfg.tint]);
		}

		if (cfg.lowHealth) {
			float hp = mc.player.getHealth();
			if (hp > 0f && hp <= 8f) {
				float severity = Math.min(1f, (9f - hp) / 8f);
				float pulse = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 180.0);
				int bands = 14;
				int step = Math.max(2, Math.min(w, h) / 40);
				for (int i = 0; i < bands; i++) {
					float f = 1f - i / (float) bands;
					int alpha = (int) (150 * severity * pulse * f * f);
					if (alpha <= 0) {
						continue;
					}
					int color = (alpha << 24) | 0xFF1010;
					int o = i * step;
					ctx.fill(0, o, w, o + step, color);
					ctx.fill(0, h - o - step, w, h - o, color);
					ctx.fill(o, 0, o + step, h, color);
					ctx.fill(w - o - step, 0, w - o, h, color);
				}
			}
		}

		if (cfg.cinematic) {
			int bar = (int) (h * 0.11f);
			ctx.fill(0, 0, w, bar, 0xFF000000);
			ctx.fill(0, h - bar, w, h, 0xFF000000);
		}
	}

	// ----------------------------------------------------------------- прицел

	private static void renderCrosshair(HudElement original, DrawContext ctx, RenderTickCounter tick) {
		VisualsConfig cfg = VisualsConfig.INSTANCE;
		if (cfg.crosshair == 0) {
			original.render(ctx, tick);
			return;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()) {
			return;
		}

		int cx = ctx.getScaledWindowWidth() / 2;
		int cy = ctx.getScaledWindowHeight() / 2;
		int color = themeColor(cfg.theme, 0);
		if (cfg.crosshairDynamic && mc.crosshairTarget != null
				&& mc.crosshairTarget.getType() == HitResult.Type.ENTITY) {
			color = 0xFFFF4040;
		}
		int len = new int[]{3, 5, 8}[cfg.crosshairSize];
		int gap = cfg.crosshairGap ? 3 : 1;

		for (int pass = 0; pass < 2; pass++) {
			boolean outline = pass == 0;
			int c = outline ? 0xB0000000 : color;
			int o = outline ? 1 : 0;
			switch (cfg.crosshair) {
				case 1 -> drawCross(ctx, cx, cy, len, gap, c, o);
				case 2 -> ctx.fill(cx - 1 - o, cy - 1 - o, cx + 2 + o, cy + 2 + o, c);
				case 3 -> drawBox(ctx, cx, cy, len + 1, c, o);
				case 4 -> {
					drawCross(ctx, cx, cy, len, gap, c, o);
					ctx.fill(cx - o, cy - o, cx + 1 + o, cy + 1 + o, c);
				}
				default -> { }
			}
		}
	}

	private static void drawCross(DrawContext ctx, int cx, int cy, int len, int gap, int color, int o) {
		ctx.fill(cx - gap - len - o, cy - o, cx - gap + o, cy + 1 + o, color);
		ctx.fill(cx + 1 + gap - o, cy - o, cx + 1 + gap + len + o, cy + 1 + o, color);
		ctx.fill(cx - o, cy - gap - len - o, cx + 1 + o, cy - gap + o, color);
		ctx.fill(cx - o, cy + 1 + gap - o, cx + 1 + o, cy + 1 + gap + len + o, color);
	}

	private static void drawBox(DrawContext ctx, int cx, int cy, int r, int color, int o) {
		ctx.fill(cx - r - o, cy - r - o, cx + r + 1 + o, cy - r + 1 + o, color);
		ctx.fill(cx - r - o, cy + r - o, cx + r + 1 + o, cy + r + 1 + o, color);
		ctx.fill(cx - r - o, cy - r - o, cx - r + 1 + o, cy + r + 1 + o, color);
		ctx.fill(cx + r - o, cy - r - o, cx + r + 1 + o, cy + r + 1 + o, color);
	}

	// ------------------------------------------------------------ основной HUD

	private static void render(DrawContext ctx, RenderTickCounter tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		VisualsConfig cfg = VisualsConfig.INSTANCE;
		if (mc.player == null || mc.world == null || mc.options.hudHidden) {
			return;
		}
		trackInput(mc);
		if (!cfg.hud) {
			return;
		}

		int w = ctx.getScaledWindowWidth();
		int h = ctx.getScaledWindowHeight();

		drawInfoPanel(ctx, mc, cfg, w, h);
		if (cfg.keystrokes) {
			drawKeystrokes(ctx, mc, cfg, w, h);
		}
		int topY = 6;
		if (cfg.compass) {
			drawCompass(ctx, mc, cfg, w, topY);
			topY += 20;
		}
		if (cfg.targetInfo) {
			drawTarget(ctx, mc, cfg, w, topY);
		}
		if (cfg.armor || cfg.itemInfo) {
			drawGear(ctx, mc, cfg, h);
		}
		if (cfg.effects) {
			drawEffects(ctx, mc, cfg, h);
		}
	}

	private static void trackInput(MinecraftClient mc) {
		long now = System.currentTimeMillis();

		boolean left = mc.currentScreen == null && mc.options.attackKey.isPressed();
		boolean right = mc.currentScreen == null && mc.options.useKey.isPressed();
		if (left && !leftDown) {
			LEFT_CLICKS.addLast(now);
		}
		if (right && !rightDown) {
			RIGHT_CLICKS.addLast(now);
		}
		leftDown = left;
		rightDown = right;
		while (!LEFT_CLICKS.isEmpty() && now - LEFT_CLICKS.peekFirst() > 1000) {
			LEFT_CLICKS.pollFirst();
		}
		while (!RIGHT_CLICKS.isEmpty() && now - RIGHT_CLICKS.peekFirst() > 1000) {
			RIGHT_CLICKS.pollFirst();
		}

		double x = mc.player.getX();
		double z = mc.player.getZ();
		if (lastSpeedTime == 0) {
			lastX = x;
			lastZ = z;
			lastSpeedTime = now;
		} else if (now - lastSpeedTime >= 200) {
			double dt = (now - lastSpeedTime) / 1000.0;
			speed = Math.hypot(x - lastX, z - lastZ) / dt;
			lastX = x;
			lastZ = z;
			lastSpeedTime = now;
		}
	}

	private static void drawInfoPanel(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int w, int h) {
		List<String> lines = new ArrayList<>();
		if (cfg.watermark) {
			lines.add("Cloude Visual");
		}
		if (cfg.fps) {
			lines.add("FPS: " + mc.getCurrentFps());
		}
		if (cfg.coords) {
			lines.add(String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f",
					mc.player.getX(), mc.player.getY(), mc.player.getZ()));
		}
		if (cfg.netherCoords) {
			if (mc.world.getRegistryKey() == World.OVERWORLD) {
				lines.add(String.format(Locale.ROOT, "Nether: %.0f / %.0f",
						mc.player.getX() / 8.0, mc.player.getZ() / 8.0));
			} else if (mc.world.getRegistryKey() == World.NETHER) {
				lines.add(String.format(Locale.ROOT, "Overworld: %.0f / %.0f",
						mc.player.getX() * 8.0, mc.player.getZ() * 8.0));
			}
		}
		if (cfg.direction) {
			lines.add("Facing: " + cardinal(mc.player.getYaw()));
		}
		if (cfg.biome) {
			String biome = mc.world.getBiome(mc.player.getBlockPos()).getKey()
					.map(key -> key.getValue().getPath().replace('_', ' '))
					.orElse("unknown");
			lines.add("Biome: " + biome);
		}
		if (cfg.ping) {
			ClientPlayNetworkHandler handler = mc.getNetworkHandler();
			PlayerListEntry entry = handler == null ? null : handler.getPlayerListEntry(mc.player.getUuid());
			lines.add("Ping: " + (entry == null ? "?" : entry.getLatency() + " ms"));
		}
		if (cfg.speed) {
			lines.add(String.format(Locale.ROOT, "Speed: %.1f b/s", speed));
		}
		if (cfg.light) {
			lines.add("Light: " + mc.world.getLightLevel(mc.player.getBlockPos()));
		}
		if (cfg.cps) {
			lines.add("CPS: " + LEFT_CLICKS.size() + " | " + RIGHT_CLICKS.size());
		}
		if (cfg.memory) {
			Runtime rt = Runtime.getRuntime();
			long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
			long max = rt.maxMemory() / (1024 * 1024);
			lines.add("Mem: " + used + " / " + max + " MB");
		}
		if (cfg.session) {
			lines.add("Session: " + formatSeconds((System.currentTimeMillis() - ClaudeVisualsClient.START_MS) / 1000));
		}
		if (cfg.clock) {
			lines.add("Time: " + LocalTime.now().format(TIME));
		}
		if (lines.isEmpty()) {
			return;
		}

		int lineHeight = mc.textRenderer.fontHeight + 2;
		int maxWidth = 0;
		for (String line : lines) {
			maxWidth = Math.max(maxWidth, mc.textRenderer.getWidth(line));
		}
		int blockHeight = lines.size() * lineHeight - 2;

		boolean right = cfg.position == 1 || cfg.position == 3;
		boolean bottom = cfg.position >= 2;
		int x = right ? w - 10 - maxWidth : 10;
		int y = bottom ? h - 8 - blockHeight : 8;

		int accent = themeColor(cfg.theme, 0);
		if (cfg.background) {
			ctx.fill(x - 4, y - 3, x + maxWidth + 4, y + blockHeight + 3, 0x90000000);
		}
		if (right) {
			ctx.fill(x + maxWidth + 4, y - 3, x + maxWidth + 6, y + blockHeight + 3, accent);
		} else {
			ctx.fill(x - 6, y - 3, x - 4, y + blockHeight + 3, accent);
		}

		for (int i = 0; i < lines.size(); i++) {
			int color;
			if (cfg.theme >= THEME_COLORS.length) {
				color = themeColor(cfg.theme, i * 14L);
			} else {
				color = (i == 0 && cfg.watermark) ? accent : 0xFFFFFFFF;
			}
			ctx.drawTextWithShadow(mc.textRenderer, lines.get(i), x, y + i * lineHeight, color);
		}
	}

	private static void drawKeystrokes(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int w, int h) {
		int x0 = w - 80;
		int y0 = h / 2 - 32;
		int accent = themeColor(cfg.theme, 0);

		key(ctx, mc, "W", x0 + 22, y0, 20, 20, mc.options.forwardKey.isPressed(), accent);
		key(ctx, mc, "A", x0, y0 + 22, 20, 20, mc.options.leftKey.isPressed(), accent);
		key(ctx, mc, "S", x0 + 22, y0 + 22, 20, 20, mc.options.backKey.isPressed(), accent);
		key(ctx, mc, "D", x0 + 44, y0 + 22, 20, 20, mc.options.rightKey.isPressed(), accent);
		key(ctx, mc, "LMB", x0, y0 + 44, 31, 20, mc.options.attackKey.isPressed(), accent);
		key(ctx, mc, "RMB", x0 + 33, y0 + 44, 31, 20, mc.options.useKey.isPressed(), accent);
		key(ctx, mc, "SPACE", x0, y0 + 66, 64, 14, mc.options.jumpKey.isPressed(), accent);
	}

	private static void key(DrawContext ctx, MinecraftClient mc, String label,
							int x, int y, int bw, int bh, boolean pressed, int accent) {
		ctx.fill(x, y, x + bw, y + bh, pressed ? (0xC0000000 | (accent & 0xFFFFFF)) : 0x80000000);
		int tx = x + (bw - mc.textRenderer.getWidth(label)) / 2;
		int ty = y + (bh - mc.textRenderer.fontHeight) / 2 + 1;
		ctx.drawTextWithShadow(mc.textRenderer, label, tx, ty, pressed ? 0xFF000000 : 0xFFFFFFFF);
	}

	private static void drawCompass(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int w, int y) {
		int cx = w / 2;
		int half = 100;
		float yaw = mc.player.getYaw();
		ctx.fill(cx - half, y - 2, cx + half, y + 11, 0x70000000);

		int accent = themeColor(cfg.theme, 0);
		for (int i = 0; i < DIRS.length; i++) {
			float delta = MathHelper.wrapDegrees(DIR_ANGLES[i] - yaw);
			if (Math.abs(delta) > 85f) {
				continue;
			}
			int x = cx + (int) (delta / 90f * half);
			boolean cardinal = i % 2 == 0;
			String s = DIRS[i];
			ctx.drawTextWithShadow(mc.textRenderer, s, x - mc.textRenderer.getWidth(s) / 2, y,
					cardinal ? accent : 0xFFAAAAAA);
		}
		ctx.fill(cx, y + 11, cx + 1, y + 14, 0xFFFFFFFF);
	}

	private static void drawTarget(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int w, int y) {
		HitResult hit = mc.crosshairTarget;
		if (hit == null) {
			return;
		}
		String text = null;
		if (hit.getType() == HitResult.Type.ENTITY) {
			Entity entity = ((EntityHitResult) hit).getEntity();
			text = entity.getName().getString();
			if (entity instanceof LivingEntity living) {
				text += String.format(Locale.ROOT, "  %.1f/%.1f HP", living.getHealth(), living.getMaxHealth());
			}
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = ((BlockHitResult) hit).getBlockPos();
			text = mc.world.getBlockState(pos).getBlock().getName().getString();
		}
		if (text == null) {
			return;
		}
		int tw = mc.textRenderer.getWidth(text);
		int x = (w - tw) / 2;
		ctx.fill(x - 4, y - 2, x + tw + 4, y + mc.textRenderer.fontHeight + 2, 0x80000000);
		ctx.drawTextWithShadow(mc.textRenderer, text, x, y, themeColor(cfg.theme, 0));
	}

	private static void drawGear(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int h) {
		int x = 8;
		int y = h / 2 - 40;

		if (cfg.armor) {
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			for (EquipmentSlot slot : slots) {
				ItemStack stack = mc.player.getEquippedStack(slot);
				if (!stack.isEmpty()) {
					drawStackRow(ctx, mc, stack, x, y, false);
				}
				y += 18;
			}
		}
		if (cfg.itemInfo) {
			ItemStack stack = mc.player.getMainHandStack();
			if (!stack.isEmpty()) {
				drawStackRow(ctx, mc, stack, x, y, true);
			}
		}
	}

	private static void drawStackRow(DrawContext ctx, MinecraftClient mc, ItemStack stack, int x, int y, boolean withName) {
		ctx.fill(x - 2, y - 1, x + 18 + (withName ? 100 : 38), y + 17, 0x70000000);
		ctx.drawItem(stack, x, y);

		StringBuilder text = new StringBuilder();
		if (withName) {
			text.append(stack.getName().getString());
			if (stack.getCount() > 1) {
				text.append(" x").append(stack.getCount());
			}
		}
		int color = 0xFFFFFFFF;
		if (stack.isDamageable()) {
			int max = stack.getMaxDamage();
			int left = max - stack.getDamage();
			if (text.length() > 0) {
				text.append("  ");
			}
			text.append(left);
			float pct = max == 0 ? 0f : (float) left / max;
			color = 0xFF000000 | MathHelper.hsvToRgb(Math.max(0f, Math.min(1f, pct)) * 0.33f, 0.8f, 1f);
		}
		if (text.length() > 0) {
			ctx.drawTextWithShadow(mc.textRenderer, text.toString(), x + 20, y + 5, color);
		}
	}

	private static void drawEffects(DrawContext ctx, MinecraftClient mc, VisualsConfig cfg, int h) {
		Collection<StatusEffectInstance> list = mc.player.getStatusEffects();
		int x = 8;
		int y = h / 2 + 38;
		int lineHeight = mc.textRenderer.fontHeight + 3;
		int accent = themeColor(cfg.theme, 0);

		for (StatusEffectInstance effect : list) {
			// наш Fullbright не показываем как эффект
			if (cfg.fullbright && effect.isInfinite() && effect.getEffectType().equals(StatusEffects.NIGHT_VISION)) {
				continue;
			}
			String name = effect.getEffectType().value().getName().getString();
			if (effect.getAmplifier() > 0) {
				name += " " + (effect.getAmplifier() + 1);
			}
			String time = effect.isInfinite() ? "inf" : formatSeconds(effect.getDuration() / 20);
			String line = name + "  " + time;
			int tw = mc.textRenderer.getWidth(line);
			ctx.fill(x - 3, y - 2, x + tw + 3, y + mc.textRenderer.fontHeight + 1, 0x70000000);
			ctx.drawTextWithShadow(mc.textRenderer, name, x, y, 0xFFFFFFFF);
			ctx.drawTextWithShadow(mc.textRenderer, time, x + mc.textRenderer.getWidth(name + "  "), y, accent);
			y += lineHeight + 2;
		}
	}

	// ------------------------------------------------------------- утилиты

	private static String formatSeconds(long total) {
		long hours = total / 3600;
		long minutes = (total % 3600) / 60;
		long seconds = total % 60;
		if (hours > 0) {
			return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
		}
		return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
	}

	private static String cardinal(float yaw) {
		float a = MathHelper.wrapDegrees(yaw) + 180f; // 0 = север, 90 = восток, 180 = юг, 270 = запад
		int index = ((int) Math.floor((a + 22.5f) / 45f)) % 8;
		return DIRS[index];
	}
}
