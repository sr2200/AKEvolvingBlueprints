package com.akf.blueprints.item;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.world.BuiltBlueprint;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T11：設計図の付加情報。書いて読み直すと同じ。古い・足りない付加情報も読め、組み立てる時に種類に合わせる。 */
class BlueprintComponentTest {
	private static final Identifier COTTAGE = Identifier.fromNamespaceAndPath("ak_blueprints", "cottage");
	private static final Identifier PLAINS = Identifier.fromNamespaceAndPath("ak_blueprints", "plains");

	@BeforeAll
	static void boot() {
		TestDefinitions.boot();
	}

	private static BlueprintComponent decode(String json) {
		return BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}

	@Test
	void roundTrips() {
		BlueprintComponent full = new BlueprintComponent(1, COTTAGE, PLAINS, Genome.of(Map.of("width", 9, "roof_shape", 2)),
				new BlueprintComponent.SiteSize(9, 11, 12), "My house",
				Optional.of(new BlueprintComponent.Author(UUID.fromString("12345678-1234-1234-1234-123456789abc"), "Alex")), 12,
				List.of(new BlueprintComponent.Parent("Old house", "Steve")), true);
		JsonElement json = BlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow();
		assertEquals(full, BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());

		BlueprintComponent plain = BlueprintComponent.of(COTTAGE, PLAINS, Genome.of(Map.of("width", 7)), new Site(9, 9, 12), null, 0);
		JsonObject written = BlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().getAsJsonObject();
		assertEquals(1, written.get("data_version").getAsInt(), "the version is always written");
		for (String omitted : List.of("name", "author", "generation", "parents", "sample")) assertFalse(written.has(omitted), omitted);
		assertEquals(plain, BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
	}

	/** T61：区画図の中の建物（members）を書いて読み直すと同じ。中の設計図の members は捨てる。 */
	@Test
	void membersRoundTripAndAreNotNested() {
		BlueprintComponent house = BlueprintComponent.of(COTTAGE, PLAINS, Genome.of(Map.of("width", 7)), new Site(9, 9, 12), null, 0);
		BlueprintComponent village = BlueprintComponent.of(net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", "village"), PLAINS,
				Genome.EMPTY, new Site(31, 31, 16), null, 3).withMembers(List.of(house, house.withName("Shop")));
		JsonElement json = BlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, village).getOrThrow();
		assertEquals(village, BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(2, village.members().size());
		BlueprintComponent nested = house.withMembers(List.of(village));
		assertTrue(nested.members().getFirst().members().isEmpty(), "中の設計図は members を持たない");
		assertEquals(BlueprintComponent.MAX_MEMBERS, house.withMembers(List.of(house, house, house, house, house)).members().size());
		// 机に設計図が無くても、members から組み立てられる
		Definitions defs = TestDefinitions.bundled().definitions();
		BuiltBlueprint b = BuiltBlueprint.build(village, defs).orElseThrow();
		assertTrue(b.layout().rooms().size() >= 1);
		assertTrue(b.requiredMaterials().size() > 1);
	}

	@Test
	void readsMinimalOldData() {
		BlueprintComponent bp = decode("""
				{"kind": "ak_blueprints:cottage", "palette": "ak_blueprints:plains", "site": {"width": 9, "depth": 9, "height": 12}}""");
		assertEquals(1, bp.dataVersion());
		assertEquals(Genome.EMPTY, bp.genes());
		assertEquals("", bp.name());
		assertTrue(bp.author().isEmpty());
		assertEquals(0, bp.generation());
		assertFalse(bp.sample());
	}

	@Test
	void fitsGenesAndSiteToTheKindWhenBuilt() {
		Definitions defs = TestDefinitions.bundled().definitions();
		BlueprintComponent bp = decode("""
				{"kind": "ak_blueprints:cottage", "palette": "ak_blueprints:plains", "site": {"width": 2, "depth": 99, "height": 12},
				 "genes": {"width": 99, "wall": 50, "porch_color": 3}}""");
		assertEquals(99, bp.genes().get("width", -1), "the component keeps what it read");
		BuiltBlueprint b = BuiltBlueprint.build(bp, defs).orElseThrow();
		Genome g = b.genome();
		assertFalse(g.has("porch_color"), "unknown genes are dropped");
		// 範囲の外の形の値は残す（見本から受け継いだ珍しい値を、作った設計図でも残す。段階7、2026-12-20）。組み立ては敷地に収める
		assertEquals(99, g.get("width", -1), "out-of-range shape values are kept");
		assertEquals(b.palette().count("wall") - 1, g.get("wall", -1), "material genes are clamped to the palette");
		assertEquals(b.kind().spec().genes().size(), g.names().size(), "missing genes get the default");
		assertEquals(5, b.site().width());
		assertEquals(b.kind().maxSite().depth(), b.site().depth());

		BuiltBlueprint sample = BuiltBlueprint.build(new BlueprintComponent(1, bp.kind(), bp.palette(), bp.genes(), bp.site(), "", Optional.empty(), 0,
				List.of(), true), defs).orElseThrow();
		assertEquals(99, sample.genome().get("width", -1), "a sample keeps rare values");
	}

	@Test
	void unknownKindOrPalette() {
		Definitions defs = TestDefinitions.bundled().definitions();
		BlueprintComponent noKind = decode("""
				{"kind": "ak_blueprints:spaceship", "palette": "ak_blueprints:plains", "site": {"width": 9, "depth": 9, "height": 12}}""");
		assertTrue(BuiltBlueprint.build(noKind, defs).isEmpty());
		BlueprintComponent noPalette = decode("""
				{"kind": "ak_blueprints:tower", "palette": "other:gone", "site": {"width": 9, "depth": 9, "height": 20}}""");
		assertEquals(Definitions.FALLBACK_PALETTE, BuiltBlueprint.build(noPalette, defs).orElseThrow().palette().id());
	}
}
