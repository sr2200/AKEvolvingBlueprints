package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.Site;
import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.world.BuiltBlueprint;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * T10：同梱のデータパックがすべて読み込め、おかしな所が1つも無い。ブロックが全部ある。
 * 種類の遺伝子が手順の既定の一覧と同じ。どの種類 × 材料の組でも、全部のマスがブロックになる。
 */
class BundledDataTest {
	private static final Set<String> BIOME_PALETTES = Set.of("plains", "desert", "savanna", "snowy", "taiga", "jungle", "swamp", "cherry", "nether");
	/** 様式の組（段階12、R62）。 */
	private static final Set<String> STYLES = Set.of("japanese", "chinese", "southeast_asia", "italian", "dutch", "french", "english", "mediterranean",
			"spanish", "nordic", "alpine", "russian", "turkish", "western_frontier", "medieval", "steampunk", "modern", "starter");
	private static final Set<String> PALETTES = java.util.stream.Stream.concat(BIOME_PALETTES.stream(), STYLES.stream()).collect(Collectors.toSet());

	/** 和風の種類（段階12g、R59）。 */
	static final List<String> JAPANESE = List.of("storehouse", "machiya", "farmhouse_thatched", "inn", "temple", "shrine", "pagoda", "japanese_castle",
			"tea_house", "torii", "stone_lantern", "bell_tower_jp");
	/** 洋風の種類（段階12g、R60）。 */
	static final List<String> WESTERN = List.of("tavern", "smithy", "bakery", "church", "clock_tower", "market_hall", "castle", "garden_gazebo");
	/** 現代の種類（段階12g、R58）。 */
	static final List<String> MODERN = List.of("modern_house", "apartment", "mansion", "office", "shop", "station", "school", "garage",
			"greenhouse");
	/** そのほかの種類（段階12g、R61）。 */
	static final List<String> OTHER = List.of("wizard_tower", "treehouse", "harbor");

	@Test
	void bundledDataHasNoWarnings() {
		Definitions.Loaded loaded = TestDefinitions.bundled();
		assertEquals(List.of(), loaded.warnings());
		Definitions defs = loaded.definitions();
		Set<String> kinds = new java.util.HashSet<>(Set.of("cottage", "tower", "well", "gazebo", "streetlamp", "watchtower", "stall", "fountain",
				"barn", "lighthouse", "windmill", "watermill", "bridge", "gate", "village"));
		kinds.addAll(JAPANESE); // 段階12g
		kinds.addAll(WESTERN);
		kinds.addAll(MODERN);
		kinds.addAll(OTHER);
		assertEquals(kinds, defs.kinds().stream().map(k -> k.id().getPath()).collect(Collectors.toSet()));
		assertEquals(PALETTES, defs.palettes().stream().map(p -> p.id().getPath()).collect(Collectors.toSet()));
		// 使われていない材料・飾りが無い（書き間違いの見落としを防ぐ）
		Set<String> used = defs.palettes().stream().flatMap(p -> p.roles().values().stream()).flatMap(List::stream)
				.flatMap(m -> java.util.stream.Stream.concat(java.util.stream.Stream.of(m), m.weathered().stream())) // 古びた時の材料（R37）も使う
				.map(m -> m.id().toString()).collect(Collectors.toCollection(java.util.HashSet::new));
		// 色（R63）の候補も使う
		defs.colors().forEach(c -> java.util.stream.Stream.concat(c.wall().stream(), c.accent().stream()).forEach(m -> used.add(m.id().toString())));
		assertEquals(13, defs.colors().size(), "13 色（R63）");
		assertEquals(defs.materials().keySet().stream().map(Object::toString).collect(Collectors.toSet()), used);
		Set<String> decorations = new java.util.HashSet<>(BIOME_PALETTES);
		decorations.addAll(Set.of("japanese", "modern", "starter"));
		assertEquals(decorations, defs.decorations().keySet().stream().map(id -> id.getPath()).collect(Collectors.toSet()));
		for (PaletteDef p : defs.palettes()) {
			assertNotSame(DecorationDef.NONE, p.decoration(), p.id().toString());
			boolean style = STYLES.contains(p.id().getPath());
			// 様式の組は 1つの役割に 2〜3 個（R62、design.md 2.17）。バイオームの組は 3 個以上
			for (String role : BuildingPlan.MATERIAL_GENES) assertTrue(p.count(role) >= (style ? 2 : 3), p.id() + " " + role + " has few candidates");
			assertEquals(style ? PaletteDef.Group.BIOME != p.group() : PaletteDef.Group.BIOME == p.group(), true, p.id() + " group");
			if (style) assertTrue(p.biomes().isEmpty(), p.id() + " style has no biomes");
		}
	}

	@Test
	void kindGenesMatchLayoutDefaults() {
		for (KindDef kind : TestDefinitions.bundled().definitions().kinds()) {
			KindSpec data = kind.spec();
			KindSpec code = kind.builder().defaultSpec();
			assertEquals(names(code), names(data), kind.id() + ": gene order");
			for (GeneSpec c : code.genes()) {
				GeneSpec d = data.gene(c.name()).orElseThrow();
				assertEquals(c.group(), d.group(), c.name());
				assertEquals(c.swap(), d.swap(), c.name());
				if (c.group().equals(MaterialGenes.GROUP)) continue; // 範囲は材料の組で決まる
				// 効き目（R77）はデータの読み込みで名前ごとの既定にする（コードの一覧は「中」のまま）
				assertEquals(c.withImpact(d.impact()), d, kind.id() + " " + c.name());
				assertEquals(d.impact(), com.akf.blueprints.core.layout.GeneImpacts.of(c.name()), kind.id() + " " + c.name() + " impact");
			}
			assertTrue(kind.defaultSite().width() <= kind.maxSite().width());
		}
	}

	private static List<String> names(KindSpec spec) {
		return spec.genes().stream().map(GeneSpec::name).toList();
	}

	/** どの種類 × 材料の組でも、乱数の案の全部のマスがブロックになり、要るアイテムが分かる。 */
	@Test
	void everyKindAndPaletteResolves() {
		Definitions defs = TestDefinitions.bundled().definitions();
		SplittableRandom random = new SplittableRandom(10);
		for (KindDef kind : defs.kinds()) {
			for (PaletteDef palette : defs.palettes()) {
				KindSpec spec = palette.specFor(kind.spec());
				for (int i = 0; i < 20; i++) {
					Genome g = spec.random(random);
					BuiltBlueprint b = BuiltBlueprint.build(kind, palette, g, kind.defaultSite().width(), kind.defaultSite().depth(), kind.defaultSite().height(), false);
					b.layout().grid().forEach((x, y, z, cell) -> {
						boolean keep = cell.role() == BuildingRole.KEEP;
						assertEquals(keep, b.resolver().state(cell) == null, kind.id() + "/" + palette.id() + " " + cell);
						if (!((BuildingRole) cell.role()).open() && cell.role() != BuildingRole.DOOR_UPPER && cell.role() != BuildingRole.FURN_BED_HEAD) {
							assertNotNull(b.resolver().itemId(cell), kind.id() + "/" + palette.id() + " " + cell);
						}
					});
					assertFalse(b.requiredMaterials().isEmpty());
				}
			}
		}
	}

	/** 種類・材料の組の名前の翻訳キーが、言語ファイルにある。 */
	@Test
	void namesAreTranslated() throws IOException {
		JsonObject en;
		try (InputStream in = BundledDataTest.class.getResourceAsStream("/assets/ak_blueprints/lang/en_us.json")) {
			en = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
		}
		Definitions defs = TestDefinitions.bundled().definitions();
		for (KindDef k : defs.kinds()) assertTrue(en.has(k.translationKey()), k.translationKey());
		for (PaletteDef p : defs.palettes()) {
			String key = "palette." + p.id().getNamespace() + "." + p.id().getPath();
			assertTrue(en.has(key), key);
		}
	}

	@Test
	void fitSiteKeepsTheOldRangesOnOldSites() {
		// T39：15 までの敷地（2026-12-05 までの最大）では、前と同じ範囲で案を作る。種類の max_site では範囲を全部使う
		Definitions defs = TestDefinitions.bundled().definitions();
		KindDef cottage = defs.kind(com.akf.blueprints.AkBlueprints.id("cottage")).orElseThrow();
		KindSpec old = cottage.fitToSite(cottage.spec(), new Site(15, 15, 20));
		assertEquals(13, old.gene("width").orElseThrow().max());
		assertEquals(13, old.gene("depth").orElseThrow().max());
		assertEquals(3, old.gene("floors").orElseThrow().max());
		KindDef tower = defs.kind(com.akf.blueprints.AkBlueprints.id("tower")).orElseThrow();
		KindSpec oldTower = tower.fitToSite(tower.spec(), new Site(15, 15, 30));
		assertEquals(9, oldTower.gene("girth").orElseThrow().max());
		assertEquals(30, oldTower.gene("height").orElseThrow().max());
		for (KindDef kind : defs.kinds()) {
			KindSpec full = kind.fitToSite(kind.spec(), kind.maxSite());
			for (String gene : kind.siteFits().keySet()) {
				assertEquals(kind.spec().gene(gene).orElseThrow().max(), full.gene(gene).orElseThrow().max(), kind.id() + " " + gene);
			}
			assertTrue(kind.maxSite().width() <= Site.MAX_SIDE && kind.maxSite().height() <= Site.MAX_HEIGHT, kind.id().toString());
		}
	}

	/** T45・T42：小屋の既定の敷地は 11×11×12。幅・奥行きは大きめが出やすい（R48）。 */
	@Test
	void cottageDefaultsToALargerSite() {
		KindDef cottage = TestDefinitions.bundled().definitions().kind(net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		assertEquals(new Site(11, 11, 16), cottage.defaultSite());
		GeneSpec width = cottage.spec().gene("width").orElseThrow();
		assertEquals(1, width.weight(5));
		assertEquals(2, width.weight(7));
		assertEquals(3, width.weight(13));
	}

	/** T46・T49：同梱の種類の並びと、飾りの新しい項目（段階11、design.md 2.16・7.4）。 */
	@Test
	void stage11BundledData() {
		Definitions defs = TestDefinitions.bundled().definitions();
		assertEquals("cottage", defs.kinds().getFirst().id().getPath(), "机の最初の種類は小屋");
		// 小さな建物（段階11b）・大きな建物（段階11c）：設計書の表の順で、分け方は small・large、最小の敷地は手順と同じ
		assertEquals(List.of("cottage", "tower", "well", "gazebo", "streetlamp", "watchtower", "stall", "fountain",
				"barn", "lighthouse", "windmill", "watermill", "bridge", "gate", "village"),
				defs.kinds().stream().filter(k -> k.tab() == KindDef.Tab.BASIC).map(k -> k.id().getPath()).toList());
		// 村の区画図は、見直してから出すので机の一覧に出さない（2026-12-06、T64）
		assertEquals(List.of("village"), defs.kinds().stream().filter(KindDef::hidden).map(k -> k.id().getPath()).toList());
		for (KindDef k : defs.kinds()) {
			assertEquals(k.builder().minSite(), k.minSite(), k.id().toString());
			if (k.order() < 100 || k.tab() != KindDef.Tab.BASIC) continue;
			assertEquals(k.order() < 200 ? KindDef.Category.SMALL : KindDef.Category.LARGE, k.category(), k.id().toString());
			assertEquals(k.builder().minSite(), k.minSite(), k.id().toString());
		}
		for (DecorationDef d : defs.decorations().values()) {
			for (DecorationDef.Slot slot : DecorationDef.Slot.values()) assertTrue(d.blocks().containsKey(slot), d.id() + " " + slot.key());
			assertTrue(d.blocks().get(DecorationDef.Slot.AWNING).size() >= 2, d.id() + ": しまは2色");
		}
		// 木の材料はフェンスとフェンスゲート、塀のある石は塀
		for (com.akf.blueprints.data.MaterialDef m : defs.materials().values()) {
			if (m.get(com.akf.blueprints.data.MaterialDef.Shape.DOOR).isPresent() && m.id().getPath().indexOf("copper") < 0) {
				assertTrue(m.get(com.akf.blueprints.data.MaterialDef.Shape.FENCE).isPresent(), m.id() + " fence");
				assertTrue(m.get(com.akf.blueprints.data.MaterialDef.Shape.FENCE_GATE).isPresent(), m.id() + " fence_gate");
			}
		}
	}
}
