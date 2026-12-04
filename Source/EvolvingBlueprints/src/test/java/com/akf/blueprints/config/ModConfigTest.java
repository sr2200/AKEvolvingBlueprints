package com.akf.blueprints.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設定ファイルの読み書き（ファイルには触らず、文字列で確かめる）。 */
class ModConfigTest {
	@Test
	void namesAreSnakeCase() {
		String json = new ModConfig().toJson();
		assertTrue(json.contains("\"example_enabled\""), json);
		assertTrue(json.contains("\"example_value\""), json);
	}

	@Test
	void missingKeysKeepTheDefaults() {
		ModConfig config = ModConfig.parse("{\"example_enabled\": false}");
		assertFalse(config.exampleEnabled);
		assertEquals(ModConfig.DEFAULT_EXAMPLE_VALUE, config.exampleValue);
	}

	@Test
	void emptyFileGivesTheDefaults() {
		ModConfig config = ModConfig.parse("");
		assertEquals(ModConfig.DEFAULT_EXAMPLE_ENABLED, config.exampleEnabled);
		assertEquals(ModConfig.DEFAULT_EXAMPLE_VALUE, config.exampleValue);
	}

	@Test
	void valuesOutOfRangeAreClamped() {
		assertEquals(ModConfig.MAX_EXAMPLE_VALUE, ModConfig.parse("{\"example_value\": 9999}").exampleValue);
		assertEquals(ModConfig.MIN_EXAMPLE_VALUE, ModConfig.parse("{\"example_value\": -1}").exampleValue);
	}

	@Test
	void writtenTextReadsBackTheSame() {
		ModConfig config = new ModConfig();
		config.exampleEnabled = false;
		config.exampleValue = 42;
		ModConfig back = ModConfig.parse(config.toJson());
		assertEquals(config.exampleEnabled, back.exampleEnabled);
		assertEquals(config.exampleValue, back.exampleValue);
	}

	@Test
	void copyIsSeparate() {
		ModConfig config = new ModConfig();
		ModConfig copy = config.copy();
		copy.exampleValue = 77;
		assertEquals(ModConfig.DEFAULT_EXAMPLE_VALUE, config.exampleValue);
	}
}
