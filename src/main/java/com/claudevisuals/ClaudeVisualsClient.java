package com.claudevisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;

public class ClaudeVisualsClient implements ClientModInitializer {
	public static final String MOD_ID = "claudevisuals";
	public static final String MOD_NAME = "Cloude Visual";
	public static final long START_MS = System.currentTimeMillis();

	/** Клавиша открытия/закрытия меню. */
	public static final int MENU_KEY = GLFW.GLFW_KEY_RIGHT_SHIFT;
	/** Клавиша зума (держать). */
	public static final int ZOOM_KEY = GLFW.GLFW_KEY_C;
	/** FOV для уровней зума: сильный, средний, слабый. */
	public static final int[] ZOOM_FOVS = {30, 45, 60};

	private boolean menuKeyWasDown;
	private boolean zooming;
	private int savedFov;
	private boolean nightVisionApplied;
	private boolean iconApplied;
	private int tickCounter;

	private final OptionOverride<Boolean> bobbing = new OptionOverride<>();
	private final OptionOverride<Boolean> shadows = new OptionOverride<>();
	private final OptionOverride<Double> fovEffects = new OptionOverride<>();
	private final OptionOverride<Double> hurtCam = new OptionOverride<>();

	@Override
	public void onInitializeClient() {
		VisualsConfig.load();
		HudRenderer.register();
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
		// вернуть пользовательские настройки перед выходом из игры
		ClientLifecycleEvents.CLIENT_STOPPING.register(this::restoreAll);
	}

	private void onTick(MinecraftClient client) {
		long window = client.getWindow().getHandle();

		// --- название окна и иконка ---
		if (!iconApplied) {
			iconApplied = true;
			applyWindowIcon(window);
		}
		if (tickCounter++ % 20 == 0) {
			GLFW.glfwSetWindowTitle(window, MOD_NAME);
		}

		// --- Right Shift: открыть / закрыть меню ---
		boolean menuDown = GLFW.glfwGetKey(window, MENU_KEY) == GLFW.GLFW_PRESS;
		boolean justPressed = menuDown && !menuKeyWasDown;
		menuKeyWasDown = menuDown;

		if (justPressed) {
			if (client.currentScreen instanceof VisualsScreen screen) {
				screen.close();
			} else if (client.currentScreen == null && client.player != null) {
				client.setScreen(new VisualsScreen(null));
			}
		}

		VisualsConfig cfg = VisualsConfig.INSTANCE;
		GameOptions options = client.options;

		tickFullbright(client, cfg);
		tickZoom(client, cfg, window);

		bobbing.update(options.getBobView(), cfg.noBobbing, Boolean.FALSE);
		shadows.update(options.getEntityShadows(), cfg.noShadows, Boolean.FALSE);
		fovEffects.update(options.getFovEffectScale(), cfg.noFovEffects, 0.0);
		hurtCam.update(options.getDamageTiltStrength(), cfg.noHurtCam, 0.0);
	}

	/** Fullbright через клиентский эффект ночного зрения (на сервер ничего не отправляется). */
	private void tickFullbright(MinecraftClient client, VisualsConfig cfg) {
		if (client.player == null) {
			nightVisionApplied = false;
			return;
		}
		boolean want = cfg.fullbright;
		if (want && !client.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
			client.player.addStatusEffect(new StatusEffectInstance(
					StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
			nightVisionApplied = true;
		} else if (!want && nightVisionApplied) {
			client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
			nightVisionApplied = false;
		}
	}

	/** Zoom: держи C, FOV уменьшается и возвращается обратно. */
	private void tickZoom(MinecraftClient client, VisualsConfig cfg, long window) {
		boolean want = cfg.zoom
				&& client.currentScreen == null
				&& client.player != null
				&& GLFW.glfwGetKey(window, ZOOM_KEY) == GLFW.GLFW_PRESS;

		if (want && !zooming) {
			savedFov = client.options.getFov().getValue();
			client.options.getFov().setValue(ZOOM_FOVS[cfg.zoomLevel]);
			zooming = true;
		} else if (!want && zooming) {
			client.options.getFov().setValue(savedFov);
			zooming = false;
		}
	}

	private void restoreAll(MinecraftClient client) {
		GameOptions options = client.options;
		if (zooming) {
			options.getFov().setValue(savedFov);
			zooming = false;
		}
		bobbing.restore(options.getBobView());
		shadows.restore(options.getEntityShadows());
		fovEffects.restore(options.getFovEffectScale());
		hurtCam.restore(options.getDamageTiltStrength());
		VisualsConfig.save();
	}

	/** Ставит иконку окна из assets/claudevisuals/icon.png. */
	private void applyWindowIcon(long window) {
		try (InputStream in = ClaudeVisualsClient.class.getResourceAsStream("/assets/" + MOD_ID + "/icon.png")) {
			if (in == null) {
				return;
			}
			BufferedImage image = ImageIO.read(in);
			int w = image.getWidth();
			int h = image.getHeight();
			int[] argb = image.getRGB(0, 0, w, h, null, 0, w);

			ByteBuffer pixels = MemoryUtil.memAlloc(w * h * 4);
			for (int p : argb) {
				pixels.put((byte) (p >> 16));
				pixels.put((byte) (p >> 8));
				pixels.put((byte) p);
				pixels.put((byte) (p >>> 24));
			}
			pixels.flip();

			GLFWImage.Buffer icons = GLFWImage.malloc(1);
			icons.get(0).set(w, h, pixels);
			GLFW.glfwSetWindowIcon(window, icons);
			icons.free();
			MemoryUtil.memFree(pixels);
		} catch (Exception e) {
			System.err.println("[CloudeVisual] Не удалось поставить иконку окна: " + e);
		}
	}

	/** Временно подменяет значение настройки игры и возвращает его обратно. */
	private static final class OptionOverride<T> {
		private boolean applied;
		private T saved;

		void update(SimpleOption<T> option, boolean want, T value) {
			if (want && !applied) {
				saved = option.getValue();
				option.setValue(value);
				applied = true;
			} else if (!want && applied) {
				option.setValue(saved);
				applied = false;
			}
		}

		void restore(SimpleOption<T> option) {
			if (applied) {
				option.setValue(saved);
				applied = false;
			}
		}
	}
}
