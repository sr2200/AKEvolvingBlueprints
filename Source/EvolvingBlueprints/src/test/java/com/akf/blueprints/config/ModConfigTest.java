package com.akf.blueprints.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** T2：設定ファイルの読み書き（ファイルには触らず、文字列で確かめる）。 */
class ModConfigTest {
	@Test
	void namesAreSnakeCase() {
		String json = new ModConfig().toJson();
		for (String key : new String[] {"candidate_count", "wild_candidate_chance", "min_difference", "min_visible_difference", "history_limit", "max_width", "max_depth", "max_height", "paper_cost",
				"completion_ratio", "keep_marker_after_complete", "auto_build_speed", "marker_position", "ground_fill_depth", "favorite_limit", "sample_loot_chance", "world_houses", "ghost_opacity", "ghost_distance"}) {
			assertTrue(json.contains("\"" + key + "\""), key + " in " + json);
		}
		assertFalse(json.contains("example"), json);
	}

	/** T37：案の数は 4・6・9 のどれかに直る（同じだけ近ければ大きい方）。 */
	@Test
	void candidateCountSnapsToAllowedValues() {
		assertEquals(6, new ModConfig().candidateCount);
		int[][] cases = {{0, 4}, {4, 4}, {5, 6}, {6, 6}, {7, 6}, {8, 9}, {9, 9}, {100, 9}, {-3, 4}};
		for (int[] c : cases) {
			assertEquals(c[1], ModConfig.parse("{\"candidate_count\": " + c[0] + "}").candidateCount, "candidate_count " + c[0]);
		}
		assertEquals(ModConfig.MAX_MIN_VISIBLE_DIFFERENCE, ModConfig.parse("{\"min_visible_difference\": 99}").minVisibleDifference);
		assertEquals(0, ModConfig.parse("{\"min_visible_difference\": -1}").minVisibleDifference);
	}

	@Test
	void missingKeysKeepTheDefaults() {
		// 前の版の項目（allow_instant_build、R85 で無くした）は読み飛ばす
		ModConfig config = ModConfig.parse("{\"allow_instant_build\": true, \"paper_cost\": 3}");
		assertFalse(config.toJson().contains("allow_instant_build"));
		assertEquals(ModConfig.DEFAULT_AUTO_BUILD_SPEED, config.autoBuildSpeed);
		assertEquals(ModConfig.MARKER_FRONT_CENTER, config.markerPosition);
		assertEquals(3, config.paperCost);
		assertEquals(ModConfig.DEFAULT_HISTORY_LIMIT, config.historyLimit);
		assertEquals(ModConfig.DEFAULT_GHOST_OPACITY, config.ghostOpacity);
	}

	@Test
	void emptyFileGivesTheDefaults() {
		ModConfig config = ModConfig.parse("");
		assertEquals(ModConfig.DEFAULT_WILD_CANDIDATE_CHANCE, config.wildCandidateChance);
		assertEquals(ModConfig.DEFAULT_MAX_HEIGHT, config.maxHeight);
		assertEquals(ModConfig.DEFAULT_KEEP_MARKER_AFTER_COMPLETE, config.keepMarkerAfterComplete);
	}

	@Test
	void valuesOutOfRangeAreClamped() {
		ModConfig high = ModConfig.parse("{\"wild_candidate_chance\": 5, \"min_difference\": 99, \"history_limit\": 9999, \"max_width\": 1000,"
				+ " \"max_height\": 1000, \"paper_cost\": 64, \"completion_ratio\": 2, \"favorite_limit\": 999, \"sample_loot_chance\": 7, \"ghost_opacity\": 3, \"ghost_distance\": 1000}");
		assertEquals(1.0, high.wildCandidateChance);
		assertEquals(ModConfig.MAX_MIN_DIFFERENCE, high.minDifference);
		assertEquals(ModConfig.MAX_HISTORY_LIMIT, high.historyLimit);
		assertEquals(ModConfig.MAX_MAX_SIDE, high.maxWidth);
		assertEquals(ModConfig.MAX_MAX_HEIGHT, high.maxHeight);
		assertEquals(ModConfig.MAX_PAPER_COST, high.paperCost);
		assertEquals(ModConfig.MAX_COMPLETION_RATIO, high.completionRatio);
		assertEquals(ModConfig.MAX_FAVORITE_LIMIT, high.favoriteLimit);
		assertEquals(1.0, high.sampleLootChance);
		assertEquals(ModConfig.MAX_GHOST_OPACITY, high.ghostOpacity);
		assertEquals(ModConfig.MAX_GHOST_DISTANCE, high.ghostDistance);
		assertEquals(ModConfig.MAX_AUTO_BUILD_SPEED, ModConfig.parse("{\"auto_build_speed\": 99}").autoBuildSpeed);
		assertEquals(0.0, ModConfig.parse("{\"auto_build_speed\": -1}").autoBuildSpeed);
		assertEquals(ModConfig.MARKER_FRONT_CENTER, ModConfig.parse("{\"marker_position\": \"back\"}").markerPosition);
		assertEquals(ModConfig.MARKER_FRONT_LEFT, ModConfig.parse("{\"marker_position\": \"front_left\"}").markerPosition);
		assertEquals(ModConfig.MARKER_FRONT_CENTER, ModConfig.parse("{\"marker_position\": null}").markerPosition);

		ModConfig low = ModConfig.parse("{\"wild_candidate_chance\": -1, \"max_depth\": 0, \"max_height\": 1, \"completion_ratio\": 0.1, \"favorite_limit\": -3, \"sample_loot_chance\": -1, \"ghost_opacity\": 0}");
		assertEquals(0.0, low.wildCandidateChance);
		assertEquals(ModConfig.MIN_MAX_SIDE, low.maxDepth);
		assertEquals(ModConfig.MIN_MAX_HEIGHT, low.maxHeight);
		assertEquals(ModConfig.MIN_COMPLETION_RATIO, low.completionRatio);
		assertEquals(ModConfig.MIN_FAVORITE_LIMIT, low.favoriteLimit);
		assertEquals(0.0, low.sampleLootChance);
		assertEquals(ModConfig.MIN_GHOST_OPACITY, low.ghostOpacity);
	}

	@Test
	void writtenTextReadsBackTheSame() {
		ModConfig config = new ModConfig();
		config.wildCandidateChance = 0.25;
		config.maxWidth = 21;
		config.keepMarkerAfterComplete = true;
		config.ghostDistance = 64;
		ModConfig back = ModConfig.parse(config.toJson());
		assertEquals(config.toJson(), back.toJson());
	}

	@Test
	void copyIsSeparate() {
		ModConfig config = new ModConfig();
		ModConfig copy = config.copy();
		copy.paperCost = 7;
		assertEquals(ModConfig.DEFAULT_PAPER_COST, config.paperCost);
	}
}
