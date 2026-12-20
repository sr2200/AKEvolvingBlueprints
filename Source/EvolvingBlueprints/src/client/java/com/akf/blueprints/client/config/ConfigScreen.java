package com.akf.blueprints.client.config;

import com.akf.blueprints.config.ModConfig;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.CyclingListControllerBuilder;
import dev.isxander.yacl3.api.controller.DoubleSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * YACL の設定画面（Mod Menu の「設定」から開く）。{@link ModConfig} の写しを書きかえ、「保存」で書き込んで使う。
 * YACL のクラスを参照してよいのは、このパッケージ（client/config）の中だけ。
 */
public final class ConfigScreen {
	private static final String KEY = "config.ak_blueprints.";

	private ConfigScreen() {
	}

	public static Screen create(Screen parent) {
		ModConfig e = ModConfig.get().copy();
		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "title"))
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "category.desk"))
						.option(Option.<Integer>createBuilder()
								.name(Component.translatable(KEY + "candidate_count"))
								.description(OptionDescription.of(Component.translatable(KEY + "candidate_count.description")))
								.binding(ModConfig.DEFAULT_CANDIDATE_COUNT, () -> e.candidateCount, v -> e.candidateCount = v)
								.controller(option -> CyclingListControllerBuilder.create(option)
										.values(Arrays.stream(ModConfig.CANDIDATE_COUNTS).boxed().toList())
										.formatValue(v -> Component.literal(String.valueOf(v))))
								.build())
						.option(doubleSlider("wild_candidate_chance", ModConfig.DEFAULT_WILD_CANDIDATE_CHANCE,
								() -> e.wildCandidateChance, v -> e.wildCandidateChance = v, 0.0, 1.0, 0.01))
						.option(intSlider("min_difference", ModConfig.DEFAULT_MIN_DIFFERENCE, () -> e.minDifference, v -> e.minDifference = v,
								ModConfig.MIN_MIN_DIFFERENCE, ModConfig.MAX_MIN_DIFFERENCE))
						.option(intSlider("min_visible_difference", ModConfig.DEFAULT_MIN_VISIBLE_DIFFERENCE, () -> e.minVisibleDifference,
								v -> e.minVisibleDifference = v, ModConfig.MIN_MIN_VISIBLE_DIFFERENCE, ModConfig.MAX_MIN_VISIBLE_DIFFERENCE))
						.option(intSlider("history_limit", ModConfig.DEFAULT_HISTORY_LIMIT, () -> e.historyLimit, v -> e.historyLimit = v,
								ModConfig.MIN_HISTORY_LIMIT, ModConfig.MAX_HISTORY_LIMIT))
						.option(intSlider("max_width", ModConfig.DEFAULT_MAX_SIDE, () -> e.maxWidth, v -> e.maxWidth = v,
								ModConfig.MIN_MAX_SIDE, ModConfig.MAX_MAX_SIDE))
						.option(intSlider("max_depth", ModConfig.DEFAULT_MAX_SIDE, () -> e.maxDepth, v -> e.maxDepth = v,
								ModConfig.MIN_MAX_SIDE, ModConfig.MAX_MAX_SIDE))
						.option(intSlider("max_height", ModConfig.DEFAULT_MAX_HEIGHT, () -> e.maxHeight, v -> e.maxHeight = v,
								ModConfig.MIN_MAX_HEIGHT, ModConfig.MAX_MAX_HEIGHT))
						.option(intSlider("paper_cost", ModConfig.DEFAULT_PAPER_COST, () -> e.paperCost, v -> e.paperCost = v,
								ModConfig.MIN_PAPER_COST, ModConfig.MAX_PAPER_COST))
						.build())
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "category.build"))
						.option(doubleSlider("completion_ratio", ModConfig.DEFAULT_COMPLETION_RATIO, () -> e.completionRatio, v -> e.completionRatio = v,
								ModConfig.MIN_COMPLETION_RATIO, ModConfig.MAX_COMPLETION_RATIO, 0.01))
						.option(bool("keep_marker_after_complete", ModConfig.DEFAULT_KEEP_MARKER_AFTER_COMPLETE,
								() -> e.keepMarkerAfterComplete, v -> e.keepMarkerAfterComplete = v))
						.option(doubleSlider("auto_build_speed", ModConfig.DEFAULT_AUTO_BUILD_SPEED, () -> e.autoBuildSpeed, v -> e.autoBuildSpeed = v,
								ModConfig.MIN_AUTO_BUILD_SPEED, ModConfig.MAX_AUTO_BUILD_SPEED, 0.25))
						.option(Option.<String>createBuilder()
								.name(Component.translatable(KEY + "marker_position"))
								.description(OptionDescription.of(Component.translatable(KEY + "marker_position.description")))
								.binding(ModConfig.DEFAULT_MARKER_POSITION, () -> e.markerPosition, v -> e.markerPosition = v)
								.controller(option -> CyclingListControllerBuilder.create(option)
										.values(java.util.List.of(ModConfig.MARKER_FRONT_CENTER, ModConfig.MARKER_FRONT_LEFT))
										.formatValue(v -> Component.translatable(KEY + "marker_position." + v)))
								.build())
						.option(intSlider("ground_fill_depth", ModConfig.DEFAULT_GROUND_FILL_DEPTH, () -> e.groundFillDepth, v -> e.groundFillDepth = v,
								ModConfig.MIN_GROUND_FILL_DEPTH, ModConfig.MAX_GROUND_FILL_DEPTH))
						.build())
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "category.book"))
						.option(intSlider("favorite_limit", ModConfig.DEFAULT_FAVORITE_LIMIT, () -> e.favoriteLimit, v -> e.favoriteLimit = v,
								ModConfig.MIN_FAVORITE_LIMIT, ModConfig.MAX_FAVORITE_LIMIT))
						.option(doubleSlider("sample_loot_chance", ModConfig.DEFAULT_SAMPLE_LOOT_CHANCE, () -> e.sampleLootChance,
								v -> e.sampleLootChance = v, 0.0, 1.0, 0.01))
						.option(bool("world_houses", ModConfig.DEFAULT_WORLD_HOUSES, () -> e.worldHouses, v -> e.worldHouses = v))
						.build())
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "category.display"))
						.option(doubleSlider("ghost_opacity", ModConfig.DEFAULT_GHOST_OPACITY, () -> e.ghostOpacity, v -> e.ghostOpacity = v,
								ModConfig.MIN_GHOST_OPACITY, ModConfig.MAX_GHOST_OPACITY, 0.05))
						.option(intSlider("ghost_distance", ModConfig.DEFAULT_GHOST_DISTANCE, () -> e.ghostDistance, v -> e.ghostDistance = v,
								ModConfig.MIN_GHOST_DISTANCE, ModConfig.MAX_GHOST_DISTANCE))
						.build())
				.save(() -> ModConfig.save(e))
				.build()
				.generateScreen(parent);
	}

	/** オン・オフの項目。名前は {@code config.ak_blueprints.<name>}、説明は {@code <name>.description}。 */
	private static Option<Boolean> bool(String name, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + name))
				.description(OptionDescription.of(Component.translatable(KEY + name + ".description")))
				.binding(def, get, set)
				.controller(TickBoxControllerBuilder::create)
				.build();
	}

	/** 範囲のある整数の項目（つまみ）。 */
	private static Option<Integer> intSlider(String name, int def, Supplier<Integer> get, Consumer<Integer> set, int min, int max) {
		return Option.<Integer>createBuilder()
				.name(Component.translatable(KEY + name))
				.description(OptionDescription.of(Component.translatable(KEY + name + ".description")))
				.binding(def, get, set)
				.controller(option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(1))
				.build();
	}

	/** 範囲のある実数の項目（つまみ）。 */
	private static Option<Double> doubleSlider(String name, double def, Supplier<Double> get, Consumer<Double> set, double min, double max, double step) {
		return Option.<Double>createBuilder()
				.name(Component.translatable(KEY + name))
				.description(OptionDescription.of(Component.translatable(KEY + name + ".description")))
				.binding(def, get, set)
				.controller(option -> DoubleSliderControllerBuilder.create(option).range(min, max).step(step))
				.build();
	}
}
