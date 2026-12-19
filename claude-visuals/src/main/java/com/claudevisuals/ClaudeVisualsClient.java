package com.claudevisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.lwjgl.glfw.GLFW;

public class ClaudeVisualsClient implements ClientModInitializer {
	public static final String MOD_ID = "claudevisuals";

	/** Клавиша открытия/закрытия меню. */
	public static final int MENU_KEY = GLFW.GLFW_KEY_RIGHT_SHIFT;
	/** Клавиша зума (держать). */
	public static final int ZOOM_KEY = GLFW.GLFW_KEY_C;
	private static final int ZOOM_FOV = 30;

	private boolean menuKeyWasDown;
	private boolean zooming;
	private int savedFov;
	private boolean nightVisionApplied;

	@Override
	public void onInitializeClient() {
		VisualsConfig.load();
		HudRenderer.register();
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(MinecraftClient client) {
		long window = client.getWindow().getHandle();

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

		tickFullbright(client);
		tickZoom(client, window);
	}

	/** Fullbright через клиентский эффект ночного зрения (на сервер ничего не отправляется). */
	private void tickFullbright(MinecraftClient client) {
		if (client.player == null) {
			nightVisionApplied = false;
			return;
		}
		boolean want = VisualsConfig.INSTANCE.fullbright;
		if (want && !client.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
			client.player.addStatusEffect(new StatusEffectInstance(
					StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
			nightVisionApplied = true;
		} else if (!want && nightVisionApplied) {
			client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
			nightVisionApplied = false;
		}
	}

	/** Zoom: держи C, FOV уменьшается до 30 и возвращается обратно. */
	private void tickZoom(MinecraftClient client, long window) {
		boolean want = VisualsConfig.INSTANCE.zoom
				&& client.currentScreen == null
				&& client.player != null
				&& GLFW.glfwGetKey(window, ZOOM_KEY) == GLFW.GLFW_PRESS;

		if (want && !zooming) {
			savedFov = client.options.getFov().getValue();
			client.options.getFov().setValue(ZOOM_FOV);
			zooming = true;
		} else if (!want && zooming) {
			client.options.getFov().setValue(savedFov);
			zooming = false;
		}
	}
}
