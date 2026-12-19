package com.claudevisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Настройки мода. Хранятся в config/claudevisuals.json */
public final class VisualsConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("claudevisuals.json");

	public static VisualsConfig INSTANCE = new VisualsConfig();

	// ---- HUD ----
	public boolean hud = true;
	public boolean watermark = true;
	public boolean background = true;
	public int position = 0;      // 0 TL, 1 TR, 2 BL, 3 BR
	public int theme = 0;         // см. HudRenderer.THEME_NAMES
	public boolean fps = true;
	public boolean coords = true;
	public boolean netherCoords = false;
	public boolean direction = true;
	public boolean biome = false;

	// ---- Info ----
	public boolean clock = false;
	public boolean ping = false;
	public boolean speed = false;
	public boolean light = false;
	public boolean memory = false;
	public boolean session = false;
	public boolean cps = false;
	public boolean keystrokes = false;
	public boolean targetInfo = false;
	public boolean compass = false;

	// ---- Visuals ----
	public boolean fullbright = false;
	public boolean zoom = true;
	public int zoomLevel = 0;     // 0 = сильный, 1 = средний, 2 = слабый
	public int tint = 0;
	public boolean noFovEffects = false;
	public boolean noBobbing = false;
	public boolean noHurtCam = false;
	public boolean noShadows = false;
	public boolean lowHealth = false;
	public boolean cinematic = false;

	// ---- Gear / Crosshair ----
	public int crosshair = 0;     // 0 = ванильный
	public int crosshairSize = 1;
	public boolean crosshairGap = true;
	public boolean crosshairDynamic = true;
	public boolean armor = false;
	public boolean itemInfo = false;
	public boolean effects = false;

	public static void load() {
		if (!Files.exists(PATH)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(PATH)) {
			VisualsConfig loaded = GSON.fromJson(reader, VisualsConfig.class);
			if (loaded != null) {
				INSTANCE = loaded;
				INSTANCE.sanitize();
			}
		} catch (Exception e) {
			System.err.println("[CloudeVisual] Не удалось прочитать конфиг, используются значения по умолчанию: " + e);
			INSTANCE = new VisualsConfig();
		}
	}

	/** Защита от кривых значений в файле. */
	private void sanitize() {
		position = clamp(position, 0, 3);
		theme = clamp(theme, 0, 6);
		zoomLevel = clamp(zoomLevel, 0, 2);
		tint = clamp(tint, 0, 6);
		crosshair = clamp(crosshair, 0, 4);
		crosshairSize = clamp(crosshairSize, 0, 2);
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}

	public static void save() {
		try (Writer writer = Files.newBufferedWriter(PATH)) {
			GSON.toJson(INSTANCE, writer);
		} catch (IOException e) {
			System.err.println("[CloudeVisual] Не удалось сохранить конфиг: " + e);
		}
	}
}
