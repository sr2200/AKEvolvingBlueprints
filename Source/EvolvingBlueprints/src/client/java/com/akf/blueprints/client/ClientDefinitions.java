package com.akf.blueprints.client;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.data.BlueprintData;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.net.DefinitionsS2C;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * サーバーから受け取った定義（design.md 4.4 {@code DefinitionsS2C}）。サーバーの {@link Definitions#current()} とは別に持つ
 * （1人で遊ぶ時に、同じ入れ物を書きかえ合わないため）。
 */
public final class ClientDefinitions {
	private static volatile Definitions current = Definitions.EMPTY;

	private ClientDefinitions() {
	}

	public static Definitions current() {
		return current;
	}

	/** 受け取った JSON の文字を、サーバーと同じ読み方で読む。 */
	public static void apply(DefinitionsS2C payload) {
		BlueprintData.Raw raw = new BlueprintData.Texts(payload.kinds(), payload.palettes(), payload.materials(), payload.decorations(), payload.colors()).parse();
		Definitions.Loaded loaded = Definitions.build(raw.kinds(), raw.palettes(), raw.materials(), raw.decorations(), raw.colors(),
				id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		loaded.warnings().forEach(w -> AkBlueprints.LOGGER.debug("Blueprint data (client): {}", w));
		current = loaded.definitions();
		DeskMeshes.clear();
	}

	/** サーバーから出た時。 */
	public static void clear() {
		current = Definitions.EMPTY;
		DeskMeshes.clear();
	}
}
