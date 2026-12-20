package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.data.DecorationDef.Slot;
import com.akf.blueprints.data.MaterialDef.Shape;
import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T10：読み込みでおかしな所を見つけ、その所だけ使わない（design.md 7章の表）。 */
class DefinitionsTest {
	private static final String ROLES_OK = """
			"wall": ["test:oak"], "frame": ["test:oak"], "roof_mat": ["test:oak"],
			"floor": ["test:oak"], "glass": ["test:oak"], "accent": ["test:oak"]""";

	@BeforeAll
	static void boot() {
		TestDefinitions.boot();
	}

	private static Map<Identifier, JsonElement> oak() {
		return TestDefinitions.one("oak", """
				{"block": "minecraft:oak_planks", "stairs": "minecraft:oak_stairs"}""");
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("test", path);
	}

	private static Definitions.Loaded build(Map<Identifier, JsonElement> kinds, Map<Identifier, JsonElement> palettes,
			Map<Identifier, JsonElement> materials, Map<Identifier, JsonElement> decorations) {
		return TestDefinitions.build(kinds, palettes, materials, decorations);
	}

	@Test
	void materialShapes() {
		Map<Identifier, JsonElement> m = new LinkedHashMap<>(oak());
		m.putAll(TestDefinitions.one("odd", """
				{"block": "minecraft:stone", "stairs": "minecraft:no_such_block", "roof": "minecraft:stone"}"""));
		m.putAll(TestDefinitions.one("noblock", """
				{"stairs": "minecraft:stone_stairs"}"""));
		Definitions.Loaded r = build(Map.of(), Map.of(), m, Map.of());
		MaterialDef odd = r.definitions().materials().get(id("odd"));
		assertEquals(Blocks.STONE, odd.getOrBlock(Shape.STAIRS), "unknown block → that shape is dropped and falls back to block");
		assertTrue(odd.get(Shape.STAIRS).isEmpty());
		assertFalse(r.definitions().materials().containsKey(id("noblock")));
		assertEquals(Blocks.OAK_STAIRS, r.definitions().materials().get(id("oak")).getOrBlock(Shape.STAIRS));
		assertEquals(3, r.warnings().size(), r.warnings().toString()); // 知らないブロック・知らない形・block が無い
	}

	@Test
	void paletteDropsUnknownMaterialsAndNeedsAllRoles() {
		Map<Identifier, JsonElement> p = new LinkedHashMap<>();
		p.putAll(TestDefinitions.one("good", "{\"roles\": {" + ROLES_OK.replace("\"wall\": [\"test:oak\"]", "\"wall\": [\"test:oak\", \"test:missing\"]") + "}}"));
		p.putAll(TestDefinitions.one("short", "{\"roles\": {\"wall\": [\"test:oak\"]}}"));
		p.putAll(TestDefinitions.one("empty_role", "{\"roles\": {" + ROLES_OK.replace("\"glass\": [\"test:oak\"]", "\"glass\": [\"test:missing\"]") + "}}"));
		p.putAll(TestDefinitions.one("bad_deco", "{\"decoration\": \"test:nothing\", \"roles\": {" + ROLES_OK + "}}"));
		Definitions.Loaded r = build(Map.of(), p, oak(), Map.of());
		Definitions d = r.definitions();
		assertEquals(1, d.palette(id("good")).orElseThrow().count("wall"), "unknown material is dropped");
		// T38：2026-12-05 に足した役割は省ける（accent・frame・wall の候補を使う）
		PaletteDef good = d.palette(id("good")).orElseThrow();
		assertEquals(good.roles().get("accent"), good.roles().get("base_mat"));
		assertEquals(good.roles().get("frame"), good.roles().get("trim_mat"));
		assertEquals(good.roles().get("wall"), good.roles().get("wall_mix_mat"));
		assertTrue(d.palette(id("short")).isEmpty(), "palette without all roles is skipped");
		assertTrue(d.palette(id("empty_role")).isEmpty(), "palette with an empty role is skipped");
		assertSame(DecorationDef.NONE, d.palette(id("bad_deco")).orElseThrow().decoration());
		assertEquals(5, r.warnings().size(), r.warnings().toString());
	}

	/** T55：様式の項目（group・order・weights・colors、R62）を読み、おかしな値の組は読まない。 */
	@Test
	void styleFields() {
		Map<Identifier, JsonElement> p = new LinkedHashMap<>();
		p.putAll(TestDefinitions.one("style", "{\"group\": \"asia\", \"order\": 3, \"colors\": [\"test:red\"], "
				+ "\"weights\": {\"ak_blueprints:cottage\": {\"roof_shape\": [0, 0, 5]}}, \"roles\": {" + ROLES_OK + "}}"));
		p.putAll(TestDefinitions.one("bad_group", "{\"group\": \"moon\", \"roles\": {" + ROLES_OK + "}}"));
		p.putAll(TestDefinitions.one("zero_weights", "{\"weights\": {\"ak_blueprints:cottage\": {\"roof_shape\": [0, 0]}}, \"roles\": {" + ROLES_OK + "}}"));
		p.putAll(TestDefinitions.one("negative", "{\"weights\": {\"ak_blueprints:cottage\": {\"roof_shape\": [1, -1]}}, \"roles\": {" + ROLES_OK + "}}"));
		p.putAll(TestDefinitions.one("plain", "{\"roles\": {" + ROLES_OK + "}}"));
		Definitions.Loaded r = build(Map.of(), p, oak(), Map.of());
		Definitions d = r.definitions();
		PaletteDef style = d.palette(id("style")).orElseThrow();
		assertEquals(PaletteDef.Group.ASIA, style.group());
		assertEquals(3, style.order());
		assertEquals(List.of("test:red"), style.colors());
		assertEquals(List.of(0, 0, 5), style.weightsFor("ak_blueprints:cottage").get("roof_shape"));
		assertEquals(List.of(0, 0, 5), style.weightsFor("cottage").get("roof_shape"), "名前空間を省いても合う");
		PaletteDef plain = d.palette(id("plain")).orElseThrow();
		assertEquals(PaletteDef.Group.BIOME, plain.group());
		assertEquals(PaletteDef.DEFAULT_ORDER, plain.order());
		assertTrue(d.palette(id("bad_group")).isEmpty());
		assertTrue(d.palette(id("zero_weights")).isEmpty());
		assertTrue(d.palette(id("negative")).isEmpty());
		assertEquals(3, r.warnings().size(), r.warnings().toString());
	}

	/** T55：様式の重みは、材料の組と合わせた遺伝子の一覧の重みになる（自由に選ぶ時だけ使う）。 */
	@Test
	void styleWeightsReplaceKindWeights() {
		Definitions d = TestDefinitions.bundled().definitions();
		var cottage = d.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		PaletteDef dutch = d.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "dutch")).orElseThrow();
		PaletteDef plains = d.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow();
		var g = dutch.specFor(cottage.spec()).gene("roof_shape").orElseThrow();
		assertEquals(6, g.weight(9), "段の破風が出やすい");
		assertEquals(0, g.weight(1));
		assertEquals(cottage.spec().gene("roof_shape").orElseThrow().weights(), plains.specFor(cottage.spec()).gene("roof_shape").orElseThrow().weights());
		var spec = dutch.specFor(cottage.spec());
		java.util.SplittableRandom rnd = new java.util.SplittableRandom(1);
		for (int i = 0; i < 200; i++) {
			int v = spec.random(rnd).get("roof_shape", -1);
			assertTrue(v == 0 || v == 9, "自由に選ぶと様式の重みに従う: " + v);
		}
	}

	@Test
	void kindsNeedKnownLayoutAndValidGenes() {
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		String site = "\"default_site\": {\"width\": 30, \"depth\": 2, \"height\": 12}, \"max_site\": {\"width\": 11, \"depth\": 11, \"height\": 16}";
		k.putAll(TestDefinitions.one("good", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9},"
				+ " \"wall\": {\"group\": \"materials\", \"min\": 3, \"max\": 99}}, " + site + "}"));
		k.putAll(TestDefinitions.one("unknown_layout", "{\"layout\": \"spaceship\", \"genes\": {}, " + site + "}"));
		k.putAll(TestDefinitions.one("bad_range", "{\"layout\": \"tower\", \"genes\": {\"girth\": {\"group\": \"shape\", \"min\": 9, \"max\": 3}}, " + site + "}"));
		k.putAll(TestDefinitions.one("no_range", "{\"layout\": \"tower\", \"genes\": {\"girth\": {\"group\": \"shape\"}}, " + site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		KindDef good = r.definitions().kind(id("good")).orElseThrow();
		assertEquals("test:good", good.spec().id());
		assertEquals(5, good.spec().gene("width").orElseThrow().defaultValue(), "default is min when omitted");
		assertEquals(0, good.spec().gene("wall").orElseThrow().max(), "material ranges come from the palette");
		assertEquals(11, good.defaultSite().width(), "default site is clamped to max_site");
		assertEquals(5, good.defaultSite().depth(), "default site is at least the minimum");
		assertEquals(List.of("test:good"), r.definitions().kinds().stream().map(x -> x.id().toString()).toList());
		assertEquals(3, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void decorationsDropUnknownBlocksAndFallBack() {
		Definitions.Loaded r = build(Map.of(), Map.of(), Map.of(), TestDefinitions.one("d", """
				{"planter": ["minecraft:no_such_leaves", "minecraft:birch_leaves"], "light": ["minecraft:no_such_torch"], "rocket": []}"""));
		DecorationDef d = r.definitions().decorations().get(id("d"));
		assertEquals(Blocks.BIRCH_LEAVES, d.pick(Slot.PLANTER, 7));
		assertEquals(Slot.LIGHT.fallback(), d.pick(Slot.LIGHT, 0), "an empty list falls back");
		assertEquals(Slot.BANNER.fallback(), d.pick(Slot.BANNER, 3));
		assertEquals(3, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void brokenJsonIsSkipped() {
		Definitions.Loaded r = build(TestDefinitions.one("k", "[1, 2]"), TestDefinitions.one("p", "{\"roles\": 5}"), oak(), Map.of());
		assertTrue(r.definitions().kinds().isEmpty());
		assertTrue(r.definitions().palettes().isEmpty());
		assertEquals(2, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void paletteFallback() {
		Definitions d = TestDefinitions.bundled().definitions();
		assertEquals(Definitions.FALLBACK_PALETTE, d.paletteOrFallback(id("gone")).orElseThrow().id());
		assertEquals("ak_blueprints:desert", d.paletteOrFallback(Identifier.fromNamespaceAndPath("ak_blueprints", "desert")).orElseThrow().id().toString());
		assertTrue(Definitions.EMPTY.paletteOrFallback(id("gone")).isEmpty());
	}

	@Test
	void kindsReadFitSiteAndClampMaxSite() {
		// T39：fit_site を読む。知らない axis はその種類を読まない。max_site は Mod 全体の最大まで
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		String big = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 999, \"depth\": 20, \"height\": 999}";
		k.putAll(TestDefinitions.one("fit", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 29,"
				+ " \"fit_site\": {\"axis\": \"width\", \"minus\": 2}}, \"floors\": {\"group\": \"shape\", \"min\": 1, \"max\": 4,"
				+ " \"fit_site\": {\"axis\": \"height\", \"minus\": 4, \"per\": 9, \"at_least\": 3}}}, " + big + "}"));
		k.putAll(TestDefinitions.one("bad_axis", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 29,"
				+ " \"fit_site\": {\"axis\": \"diagonal\"}}}, " + big + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		KindDef fit = r.definitions().kind(id("fit")).orElseThrow();
		assertEquals(com.akf.blueprints.core.layout.Site.MAX_SIDE, fit.maxSite().width());
		assertEquals(20, fit.maxSite().depth());
		assertEquals(com.akf.blueprints.core.layout.Site.MAX_HEIGHT, fit.maxSite().height());
		assertEquals(5, fit.siteFits().get("width").atLeast(), "at_least is min when omitted");
		var small = fit.fitToSite(fit.spec(), new com.akf.blueprints.core.layout.Site(9, 9, 12));
		assertEquals(7, small.gene("width").orElseThrow().max());
		assertEquals(3, small.gene("floors").orElseThrow().max());
		assertEquals(29, fit.spec().gene("width").orElseThrow().max(), "the kind's own range is unchanged");
		assertTrue(r.definitions().kind(id("bad_axis")).isEmpty());
		assertEquals(1, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void kindsReadWeights() {
		// T42：weights を読む。短い並びは最後の数を使う。全部 0・負の数はその種類を読まない
		String site = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("weighted", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9,"
				+ " \"weights\": [0, 1, 2]}}, " + site + "}"));
		k.putAll(TestDefinitions.one("all_zero", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9,"
				+ " \"weights\": [0, 0]}}, " + site + "}"));
		k.putAll(TestDefinitions.one("negative", "{\"layout\": \"cottage\", \"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9,"
				+ " \"weights\": [1, -1]}}, " + site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		var width = r.definitions().kind(id("weighted")).orElseThrow().spec().gene("width").orElseThrow();
		assertEquals(List.of(0, 1, 2), width.weights());
		assertEquals(0, width.weight(5), "0 は選ばない");
		assertEquals(1, width.weight(6));
		assertEquals(2, width.weight(9), "短い並びは最後の数");
		assertTrue(r.definitions().kind(id("all_zero")).isEmpty());
		assertTrue(r.definitions().kind(id("negative")).isEmpty());
		assertEquals(2, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void kindsReadTab() {
		// T59：tab を読む。省くと basic、知らないタブは basic にして警告（段階12f、design.md 7.1）
		String site = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		String genes = "\"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9}}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("plain", "{\"layout\": \"cottage\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("jp", "{\"layout\": \"cottage\", \"tab\": \"japanese\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("odd", "{\"layout\": \"cottage\", \"tab\": \"space\", " + genes + ", " + site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		Definitions d = r.definitions();
		assertEquals(KindDef.Tab.BASIC, d.kind(id("plain")).orElseThrow().tab());
		assertEquals(KindDef.Tab.JAPANESE, d.kind(id("jp")).orElseThrow().tab());
		assertEquals(KindDef.Tab.BASIC, d.kind(id("odd")).orElseThrow().tab(), "知らないタブは基本");
		assertEquals(1, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void kindsReadHidden() {
		// T64：hidden を読む。省くと false（2026-12-06、design.md 7.1）
		String site = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		String genes = "\"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9}}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("plain", "{\"layout\": \"cottage\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("secret", "{\"layout\": \"cottage\", \"hidden\": true, " + genes + ", " + site + "}"));
		Definitions d = build(k, Map.of(), Map.of(), Map.of()).definitions();
		assertFalse(d.kind(id("plain")).orElseThrow().hidden());
		assertTrue(d.kind(id("secret")).orElseThrow().hidden());
	}

	@Test
	void kindsReadOrderCategoryAndMinSite() {
		// T46：order・category・min_site を読む。おかしな値の種類は読まない（段階11、design.md 7.1）
		String site = "\"default_site\": {\"width\": 2, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		String genes = "\"genes\": {\"width\": {\"group\": \"shape\", \"min\": 5, \"max\": 9}}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("a_last", "{\"layout\": \"cottage\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("b_small", "{\"layout\": \"cottage\", \"order\": 100, \"category\": \"small\", "
				+ "\"min_site\": {\"width\": 1, \"depth\": 1, \"height\": 3}, " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("c_first", "{\"layout\": \"tower\", \"order\": 0, " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("d_same", "{\"layout\": \"tower\", \"order\": 100, \"category\": \"large\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("bad_category", "{\"layout\": \"tower\", \"category\": \"huge\", " + genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("too_small", "{\"layout\": \"tower\", \"min_site\": {\"width\": 0, \"depth\": 1, \"height\": 3}, "
				+ genes + ", " + site + "}"));
		k.putAll(TestDefinitions.one("min_over_max", "{\"layout\": \"tower\", \"min_site\": {\"width\": 20, \"depth\": 5, \"height\": 8}, "
				+ genes + ", " + site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		Definitions d = r.definitions();
		assertEquals(List.of("c_first", "b_small", "d_same", "a_last"), d.kinds().stream().map(x -> x.id().getPath()).toList(),
				"order の順、同じなら ID の順。省くと 1000");
		KindDef last = d.kind(id("a_last")).orElseThrow();
		assertEquals(KindDef.DEFAULT_ORDER, last.order());
		assertEquals(KindDef.Category.MAIN, last.category());
		assertEquals(com.akf.blueprints.core.layout.Site.DEFAULT_MIN, last.minSite(), "min_site を省くと 5×5×8");
		assertEquals(5, last.defaultSite().width(), "既定の敷地は最小より小さくしない");
		KindDef small = d.kind(id("b_small")).orElseThrow();
		assertEquals(KindDef.Category.SMALL, small.category());
		assertEquals(new com.akf.blueprints.core.layout.Site(1, 1, 3), small.minSite());
		assertEquals(2, small.defaultSite().width());
		assertEquals(new com.akf.blueprints.core.layout.Site(1, 1, 3), small.clampSite(0, 0, 0), "組み立ての敷地は min_site に収める");
		assertEquals(new com.akf.blueprints.core.layout.Site(5, 5, 8), last.clampSite(1, 1, 1));
		assertEquals(KindDef.Category.LARGE, d.kind(id("d_same")).orElseThrow().category());
		assertTrue(d.kind(id("bad_category")).isEmpty());
		assertTrue(d.kind(id("too_small")).isEmpty());
		assertTrue(d.kind(id("min_over_max")).isEmpty());
		assertEquals(3, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void kindsReadAttachments() {
		// T46：attachments を読む。無い種類・付けられない付け方は「なし」（ログ）。attach_kind の max が並びの数と違う・手順が持てない時は読まない
		String site = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		String tower = "{\"layout\": \"tower\", \"genes\": {\"girth\": {\"group\": \"shape\", \"min\": 3, \"max\": 9}}, " + site + "}";
		String house = "{\"layout\": \"cottage\", \"attachments\": [%s], \"genes\": {\"attach_kind\": {\"group\": \"attachment\", \"min\": 0, \"max\": %d}}, " + site + "}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("t", tower));
		k.putAll(TestDefinitions.one("ok", house.formatted(
				"{\"kind\": \"test:t\", \"mode\": \"join\"}, {\"kind\": \"test:none\", \"mode\": \"yard\"}, {\"kind\": \"test:t\", \"mode\": \"yard\"}", 3)));
		k.putAll(TestDefinitions.one("bad_max", house.formatted("{\"kind\": \"test:t\", \"mode\": \"join\"}", 2)));
		k.putAll(TestDefinitions.one("not_house", "{\"layout\": \"tower\", \"attachments\": [{\"kind\": \"test:t\", \"mode\": \"join\"}], "
				+ "\"genes\": {\"girth\": {\"group\": \"shape\", \"min\": 3, \"max\": 9}}, " + site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		var ok = (com.akf.blueprints.core.layout.HouseLayout) r.definitions().kind(id("ok")).orElseThrow().builder();
		assertEquals(3, ok.attachments().size());
		assertEquals("test:t", ok.attachments().get(0).kind());
		assertEquals(com.akf.blueprints.core.layout.Attachment.Mode.JOIN, ok.attachments().get(0).mode());
		assertNull(ok.attachments().get(1), "無い種類は「なし」");
		assertNull(ok.attachments().get(2), "塔は庭に置けない");
		assertTrue(r.definitions().kind(id("bad_max")).isEmpty());
		assertTrue(r.definitions().kind(id("not_house")).isEmpty());
		assertEquals(4, r.warnings().size(), r.warnings().toString());
		// 同梱の小屋は全部付けられ、コードの並びと同じ（鐘つき堂・茶室は、コードでは初めて使う時に引く物なので、種類と付け方で比べる）
		var bundled = (com.akf.blueprints.core.layout.HouseLayout) TestDefinitions.bundled().definitions()
				.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow().builder();
		java.util.function.Function<java.util.List<com.akf.blueprints.core.layout.Attachment>, java.util.List<String>> keys = list -> list.stream()
				.map(a -> a.kind() + "/" + a.mode() + "/" + a.builder().id()).toList();
		assertEquals(keys.apply(com.akf.blueprints.core.layout.Layouts.COTTAGE.attachments()), keys.apply(bundled.attachments()));
		// 神社・寺（小屋の使い回し）も付ける物を持つ（2026-12-20）
		for (String kind : java.util.List.of("shrine", "temple")) {
			var preset = (com.akf.blueprints.core.layout.PresetLayout) TestDefinitions.bundled().definitions()
					.kind(Identifier.fromNamespaceAndPath("ak_blueprints", kind)).orElseThrow().builder();
			var code = (com.akf.blueprints.core.layout.PresetLayout) com.akf.blueprints.core.layout.Layouts.byId(kind).orElseThrow();
			assertEquals(keys.apply(((com.akf.blueprints.core.layout.HouseLayout) code.base()).attachments()),
					keys.apply(((com.akf.blueprints.core.layout.HouseLayout) preset.base()).attachments()), kind);
			assertFalse(((com.akf.blueprints.core.layout.HouseLayout) preset.base()).attachments().contains(null), kind);
		}
	}

	@Test
	void kindsReadActiveIf() {
		// T46：active_if を読む。知らない遺伝子を指したら、その種類を読まない
		String site = "\"default_site\": {\"width\": 9, \"depth\": 9, \"height\": 12}, \"max_site\": {\"width\": 15, \"depth\": 15, \"height\": 30}";
		Map<Identifier, JsonElement> k = new LinkedHashMap<>();
		k.putAll(TestDefinitions.one("ok", "{\"layout\": \"cottage\", \"genes\": {"
				+ "\"attach_kind\": {\"group\": \"attachment\", \"min\": 0, \"max\": 0},"
				+ "\"attach_size\": {\"group\": \"attachment\", \"min\": 0, \"max\": 2, \"active_if\": {\"gene\": \"attach_kind\", \"min\": 1}}}, "
				+ site + "}"));
		k.putAll(TestDefinitions.one("unknown_ref", "{\"layout\": \"cottage\", \"genes\": {"
				+ "\"attach_size\": {\"group\": \"attachment\", \"min\": 0, \"max\": 2, \"active_if\": {\"gene\": \"nothing\", \"min\": 1}}}, "
				+ site + "}"));
		Definitions.Loaded r = build(k, Map.of(), Map.of(), Map.of());
		var spec = r.definitions().kind(id("ok")).orElseThrow().spec();
		var size = spec.gene("attach_size").orElseThrow();
		assertEquals(new com.akf.blueprints.core.shared.gene.GeneSpec.ActiveIf("attach_kind", 1), size.activeIf());
		assertFalse(spec.active(size, spec.defaults()), "attach_kind が既定の 0 なら使わない");
		assertTrue(spec.active(size, spec.defaults().with("attach_kind", 2)));
		assertTrue(spec.active(spec.gene("attach_kind").orElseThrow(), spec.defaults()), "条件の無い遺伝子はいつも使う");
		assertTrue(r.definitions().kind(id("unknown_ref")).isEmpty());
		assertEquals(1, r.warnings().size(), r.warnings().toString());
	}

	@Test
	void newMaterialShapesAndDecorationSlots() {
		// T49：材料の一式の fence・fence_gate と、飾りの新しい項目を読む。省いた項目は決まったブロック
		Definitions.Loaded r = build(Map.of(), Map.of(), TestDefinitions.one("oak", """
				{"block": "minecraft:oak_planks", "fence": "minecraft:oak_fence", "fence_gate": "minecraft:oak_fence_gate"}"""),
				TestDefinitions.one("d", """
				{"lamp": ["minecraft:soul_lantern"], "awning": ["minecraft:blue_wool", "minecraft:white_wool"]}"""));
		MaterialDef oak = r.definitions().materials().get(id("oak"));
		assertEquals(Blocks.OAK_FENCE, oak.getOrBlock(Shape.FENCE));
		assertEquals(Blocks.OAK_FENCE_GATE, oak.getOrBlock(Shape.FENCE_GATE));
		DecorationDef d = r.definitions().decorations().get(id("d"));
		assertEquals(Blocks.SOUL_LANTERN, d.pick(Slot.LAMP, 5));
		assertNotEquals(d.pick(Slot.AWNING, 0), d.pick(Slot.AWNING, 1), "しまは2色");
		assertEquals(Blocks.IRON_CHAIN, d.pick(Slot.CHAIN, 0), "省くと鎖");
		assertNotEquals(DecorationDef.NONE.pick(Slot.AWNING, 0), DecorationDef.NONE.pick(Slot.AWNING, 1), "飾りが無くても、しまは2色");
		assertEquals(List.of(), r.warnings());
	}
}
