package com.akf.blueprints.config;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.Ranges;
import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 設定 {@code config/ak_blueprints.json}（Docs/design.md の「設定」）。Gson だけで読み書きし、YACL には依存しない。
 * ファイルの項目名は snake_case（フィールド {@code exampleEnabled} → {@code example_enabled}）。
 * <p>
 * 項目を足す時：ここのフィールド・{@link #clamp()}、{@code client/config/ConfigScreen}、言語ファイル 2つ、README の「設定」、
 * Docs/design.md の「設定」、{@code src/dist/README.txt}。
 */
public final class ModConfig {
	// TODO：見本の項目。本物に置きかえる
	public static final boolean DEFAULT_EXAMPLE_ENABLED = true;
	public static final int DEFAULT_EXAMPLE_VALUE = 10;
	public static final int MIN_EXAMPLE_VALUE = 0;
	public static final int MAX_EXAMPLE_VALUE = 100;

	private static final Gson GSON = new GsonBuilder()
			.setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private static volatile ModConfig current = new ModConfig();

	/** 見本：機能を使うか。 */
	public boolean exampleEnabled = DEFAULT_EXAMPLE_ENABLED;
	/** 見本：数（{@link #MIN_EXAMPLE_VALUE}〜{@link #MAX_EXAMPLE_VALUE}）。 */
	public int exampleValue = DEFAULT_EXAMPLE_VALUE;

	/** 使っている設定。 */
	public static ModConfig get() {
		return current;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(AkBlueprints.MOD_ID + ".json");
	}

	/**
	 * ファイルを読んで使う設定にする。無ければ既定の値で作る。壊れていれば既定の値で動き、ファイルは上書きしない
	 * （書きかけの手直しを消さないため）。読めた時は、足りない項目も入れて全項目を書き直す。
	 */
	public static ModConfig load() {
		Path file = path();
		ModConfig config;
		if (!Files.exists(file)) {
			config = new ModConfig();
			write(file, config);
			AkBlueprints.LOGGER.info("Created {}", file);
		} else {
			try {
				config = parse(Files.readString(file, StandardCharsets.UTF_8));
				write(file, config);
			} catch (IOException | JsonParseException e) {
				AkBlueprints.LOGGER.error("Could not read {}, using defaults", file, e);
				config = new ModConfig();
			}
		}
		current = config;
		return config;
	}

	/** 範囲を直して保存し、使う設定にする（設定画面の「保存」）。 */
	public static void save(ModConfig config) {
		config.clamp();
		write(path(), config);
		current = config;
	}

	/** JSON の文字列から読む。足りない項目は既定の値。範囲は直す。空なら既定の値。 */
	public static ModConfig parse(String json) {
		ModConfig config = GSON.fromJson(json, ModConfig.class);
		if (config == null) config = new ModConfig();
		return config.clamp();
	}

	public String toJson() {
		return GSON.toJson(this);
	}

	/** 写し（設定画面は写しを書きかえ、「保存」の時だけ使う設定にする）。 */
	public ModConfig copy() {
		return GSON.fromJson(toJson(), ModConfig.class);
	}

	/** 範囲の外の値を収める。 */
	public ModConfig clamp() {
		exampleValue = Ranges.clamp(exampleValue, MIN_EXAMPLE_VALUE, MAX_EXAMPLE_VALUE);
		return this;
	}

	private static void write(Path file, ModConfig config) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, config.toJson(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AkBlueprints.LOGGER.error("Could not write {}", file, e);
		}
	}
}
