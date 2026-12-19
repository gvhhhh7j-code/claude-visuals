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

	// HUD
	public boolean hud = true;
	public boolean watermark = true;
	public boolean fps = true;
	public boolean coords = true;
	public boolean direction = true;
	public boolean clock = false;
	public boolean rainbow = false;

	// Визуальные функции
	public boolean fullbright = false;
	public boolean zoom = true;

	public static void load() {
		if (!Files.exists(PATH)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(PATH)) {
			VisualsConfig loaded = GSON.fromJson(reader, VisualsConfig.class);
			if (loaded != null) {
				INSTANCE = loaded;
			}
		} catch (Exception e) {
			System.err.println("[ClaudeVisuals] Не удалось прочитать конфиг, используются значения по умолчанию: " + e);
			INSTANCE = new VisualsConfig();
		}
	}

	public static void save() {
		try (Writer writer = Files.newBufferedWriter(PATH)) {
			GSON.toJson(INSTANCE, writer);
		} catch (IOException e) {
			System.err.println("[ClaudeVisuals] Не удалось сохранить конфиг: " + e);
		}
	}
}
