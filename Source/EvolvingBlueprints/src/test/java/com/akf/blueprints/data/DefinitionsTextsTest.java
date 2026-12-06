package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T24：定義をクライアントに送る形（JSON の文字、design.md 4.4 {@code DefinitionsS2C}）にして読み直すと、同じ定義になる。 */
class DefinitionsTextsTest {
	@Test
	void textsRoundTrip() {
		TestDefinitions.boot();
		BlueprintData.Raw raw = new BlueprintData.Raw(TestDefinitions.read("kind"), TestDefinitions.read("palette"), TestDefinitions.read("material"),
				TestDefinitions.read("decoration"), TestDefinitions.read("color"));
		BlueprintData.Raw back = BlueprintData.Texts.of(raw).parse();
		assertEquals(raw, back);
		Definitions.Loaded loaded = Definitions.build(back.kinds(), back.palettes(), back.materials(), back.decorations(), back.colors(),
				id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		assertEquals(List.of(), loaded.warnings());
		Definitions bundled = TestDefinitions.bundled().definitions();
		assertEquals(bundled.kinds().stream().map(k -> k.spec().genes()).toList(), loaded.definitions().kinds().stream().map(k -> k.spec().genes()).toList());
		assertEquals(bundled.palettes().stream().map(PaletteDef::id).toList(), loaded.definitions().palettes().stream().map(PaletteDef::id).toList());
		assertEquals(bundled.colors().stream().map(c -> c.id()).toList(), loaded.definitions().colors().stream().map(c -> c.id()).toList(), "色も送る（R63）");
	}
}
