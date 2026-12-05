package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingChecks;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BuiltBlueprint;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** T26：見本の設計図（{@code ak_blueprints/sample}）が読め、設計図になり、組み立てるとおかしな所が無い。名前の翻訳がある。 */
class SampleDefTest {
	@Test
	void bundledSamplesBuild() throws IOException {
		JsonObject en;
		try (InputStream in = SampleDefTest.class.getResourceAsStream("/assets/ak_blueprints/lang/en_us.json")) {
			en = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
		}
		Definitions defs = TestDefinitions.bundled().definitions();
		Map<Identifier, JsonElement> samples = TestDefinitions.read("sample");
		assertTrue(samples.size() >= 6, "few samples: " + samples.size());
		for (Map.Entry<Identifier, JsonElement> e : samples.entrySet()) {
			SampleDef s = SampleDef.parse(e.getKey(), e.getValue());
			BlueprintComponent bp = s.toBlueprint(defs).orElseThrow(() -> new AssertionError(e.getKey() + " has no kind"));
			assertTrue(bp.sample(), e.getKey().toString());
			assertTrue(en.has(bp.name()), bp.name() + " is not translated");
			BuiltBlueprint b = BuiltBlueprint.build(bp, defs).orElseThrow();
			assertEquals(java.util.List.of(), BuildingChecks.of(b.layout()).check(b.layout().grid()), e.getKey() + " has problems");
			assertFalse(b.requiredMaterials().isEmpty(), e.getKey().toString());
		}
	}

	@Test
	void genesOverlayDefaultsAndUnknownGenesAreDropped() {
		Definitions defs = TestDefinitions.bundled().definitions();
		SampleDef s = SampleDef.parse(Identifier.fromNamespaceAndPath("test", "s"), JsonParser.parseString("""
				{"kind": "ak_blueprints:cottage", "palette": "test:missing", "name": "x",
				 "genes": {"floors": 2, "no_such_gene": 5}, "site": {"width": 11, "depth": 11, "height": 14}, "weight": 0}"""));
		assertEquals(1, s.weight());
		BlueprintComponent bp = s.toBlueprint(defs).orElseThrow();
		assertEquals(2, bp.genes().get("floors", -1));
		assertFalse(bp.genes().values().containsKey("no_such_gene"));
		assertEquals("plains", bp.palette().getPath()); // 無い材料の組は平原
		assertEquals(0, bp.generation());

		SampleDef unknownKind = SampleDef.parse(Identifier.fromNamespaceAndPath("test", "u"), JsonParser.parseString("""
				{"kind": "test:none", "palette": "ak_blueprints:plains", "name": "x", "site": {"width": 9, "depth": 9, "height": 9}}"""));
		assertTrue(unknownKind.toBlueprint(defs).isEmpty());
		assertThrows(IllegalArgumentException.class, () -> SampleDef.parse(Identifier.fromNamespaceAndPath("test", "b"), JsonParser.parseString("{}")));
	}
}
