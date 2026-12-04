package com.akf.blueprints.client.config;

import com.akf.blueprints.config.ModConfig;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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
		ModConfig edit = ModConfig.get().copy();
		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "title"))
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "category.general"))
						// TODO：見本の項目。本物に置きかえる
						.option(bool("example_enabled", ModConfig.DEFAULT_EXAMPLE_ENABLED,
								() -> edit.exampleEnabled, v -> edit.exampleEnabled = v))
						.option(intSlider("example_value", ModConfig.DEFAULT_EXAMPLE_VALUE,
								() -> edit.exampleValue, v -> edit.exampleValue = v,
								ModConfig.MIN_EXAMPLE_VALUE, ModConfig.MAX_EXAMPLE_VALUE))
						.build())
				.save(() -> ModConfig.save(edit))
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

	/** 範囲のある数の項目（つまみ）。 */
	private static Option<Integer> intSlider(String name, int def, Supplier<Integer> get, Consumer<Integer> set, int min, int max) {
		return Option.<Integer>createBuilder()
				.name(Component.translatable(KEY + name))
				.description(OptionDescription.of(Component.translatable(KEY + name + ".description")))
				.binding(def, get, set)
				.controller(option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(1))
				.build();
	}
}
