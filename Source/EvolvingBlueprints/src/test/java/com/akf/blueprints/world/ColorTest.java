package com.akf.blueprints.world;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.DistinctRoles;
import com.akf.blueprints.core.layout.Layouts;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.data.ColorDef;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.MaterialDef;
import com.akf.blueprints.data.MaterialDef.Shape;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.export.LitematicWriter;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T56・T57：メインの色・差し色（R63）と旗の模様（R54）。design.md 2.17。 */
class ColorTest {
	private static Definitions defs;
	private static PaletteDef plains;

	@BeforeAll
	static void load() {
		defs = TestDefinitions.bundled().definitions();
		plains = defs.palette(Definitions.FALLBACK_PALETTE).orElseThrow();
	}

	private static Map<String, Integer> zeros() {
		Map<String, Integer> m = new HashMap<>();
		for (String g : BuildingPlan.MATERIAL_GENES) m.put(g, 0);
		return m;
	}

	private static Block wall(PaletteResolver r) {
		return r.state(Cell.of(BuildingRole.WALL)).getBlock();
	}

	private static int index(String path) {
		return defs.colors().stream().filter(c -> c.id().getPath().equals(path)).findFirst().orElseThrow().index();
	}

	@Test
	void colorsAreInHueOrder() {
		assertEquals(List.of("red", "orange", "yellow", "beige", "brown", "green", "light_blue", "blue", "purple", "pink", "white", "gray", "black"),
				defs.colors().stream().map(c -> c.id().getPath()).toList());
		assertEquals(MaterialGenes.COLOR_COUNT, defs.colors().size());
	}

	@Test
	void autoKeepsThePaletteBlocks() {
		for (int w = 0; w < plains.count("wall"); w++) {
			Map<String, Integer> genes = zeros();
			genes.put("wall", w);
			PaletteResolver before = new PaletteResolver(plains, genes);
			PaletteResolver auto = new PaletteResolver(plains, genes, Genome.of(Map.of("main_color", 0, "accent_color", 0)));
			assertEquals(wall(before), wall(auto));
		}
		assertSame(plains, plains.colored(Genome.of(Map.of("main_color", 0))));
	}

	/** 組と色の両方にある材料にしぼる。番号は余りで当てる。 */
	@Test
	void mainColorNarrowsToBoth() {
		ColorDef red = defs.color(index("red")).orElseThrow();
		List<MaterialDef> both = plains.roles().get("wall").stream().filter(red.wall()::contains).toList();
		assertFalse(both.isEmpty(), "plains has bricks");
		for (int w = 0; w < plains.count("wall"); w++) {
			Map<String, Integer> genes = zeros();
			genes.put("wall", w);
			PaletteResolver r = new PaletteResolver(plains, genes, Genome.of(Map.of("main_color", red.index())));
			assertEquals(both.get(w % both.size()).getOrBlock(Shape.BLOCK), wall(r), "wall " + w);
		}
		assertEquals(plains.count("wall"), plains.colored(Genome.of(Map.of("main_color", red.index()))).count("wall"), "遺伝子の範囲は変えない");
	}

	/** 両方に無ければ、色の候補だけにする（色を優先。Q38）。 */
	@Test
	void colorWinsWhenNothingMatches() {
		ColorDef purple = defs.color(index("purple")).orElseThrow();
		assertTrue(plains.roles().get("wall").stream().noneMatch(purple.wall()::contains));
		for (int w = 0; w < plains.count("wall"); w++) {
			Map<String, Integer> genes = zeros();
			genes.put("wall", w);
			PaletteResolver r = new PaletteResolver(plains, genes, Genome.of(Map.of("main_color", purple.index())));
			assertEquals(purple.wall().get(w % purple.wall().size()).getOrBlock(Shape.BLOCK), wall(r));
		}
	}

	@Test
	void accentColorPaintsAccentBannerAndAwning() {
		ColorDef blue = defs.color(index("blue")).orElseThrow();
		PaletteResolver r = new PaletteResolver(plains, zeros(), Genome.of(Map.of("accent_color", blue.index())));
		assertTrue(blue.accent().stream().anyMatch(m -> m.getOrBlock(Shape.BLOCK) == r.state(Cell.of(BuildingRole.ACCENT)).getBlock()));
		Block banner = r.state(Cell.of(BuildingRole.DECOR_BANNER, Dir.SOUTH)).getBlock();
		assertEquals(DyeColor.BLUE, ((AbstractBannerBlock) banner).getColor(), "旗は差し色の染料");
		assertEquals(Blocks.WOOL.pick(DyeColor.BLUE), r.state(Cell.of(BuildingRole.AWNING, Dir.NORTH)).getBlock(), "日よけの1色目");
		// 屋根は色で変えない（Q39）
		PaletteResolver main = new PaletteResolver(plains, zeros(), Genome.of(Map.of("main_color", blue.index())));
		assertEquals(new PaletteResolver(plains, zeros()).state(Cell.of(BuildingRole.ROOF_TOP)), main.state(Cell.of(BuildingRole.ROOF_TOP)));
	}

	/** 色の番号の抜け・重なりは読まない。 */
	@Test
	void colorIndexGapsAndDuplicatesAreSkipped() {
		Map<Identifier, JsonElement> materials = new LinkedHashMap<>(TestDefinitions.one("w", "{\"block\": \"minecraft:white_wool\"}"));
		Map<Identifier, JsonElement> colors = new LinkedHashMap<>();
		colors.putAll(TestDefinitions.one("a", "{\"index\": 1, \"dye\": \"red\", \"wall\": [\"test:w\"], \"accent\": [\"test:w\"]}"));
		colors.putAll(TestDefinitions.one("b", "{\"index\": 1, \"dye\": \"blue\", \"wall\": [\"test:w\"], \"accent\": [\"test:w\"]}"));
		colors.putAll(TestDefinitions.one("c", "{\"index\": 2, \"dye\": \"nope\", \"wall\": [\"test:w\"], \"accent\": [\"test:w\"]}"));
		colors.putAll(TestDefinitions.one("d", "{\"index\": 3, \"dye\": \"green\", \"wall\": [\"test:w\"], \"accent\": [\"test:w\"]}"));
		TestDefinitions.boot();
		Definitions.Loaded loaded = Definitions.build(Map.of(), Map.of(), materials, Map.of(), colors,
				id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		assertEquals(List.of("a"), loaded.definitions().colors().stream().map(c -> c.id().getPath()).toList());
		assertEquals(3, loaded.warnings().size(), loaded.warnings().toString());
	}

	/** R44：メインと差し色が同じなら、差し色（選んでいなければ）を隣へ。 */
	@Test
	void mainAndAccentDiffer() {
		KindSpec spec = plains.specFor(defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow().spec());
		Genome same = spec.normalize(Genome.of(Map.of("main_color", 5, "accent_color", 5)), false);
		Genome moved = DistinctRoles.apply(spec, same, plains.lookup(), Set.of());
		assertEquals(5, moved.get("main_color", 0));
		assertEquals(6, moved.get("accent_color", 0));
		Genome fixedAccent = DistinctRoles.apply(spec, same, plains.lookup(), Set.of(), Set.of("accent_color"));
		assertEquals(6, fixedAccent.get("main_color", 0), "差し色を選んでいればメインを動かす");
		assertEquals(5, fixedAccent.get("accent_color", 0));
		Genome auto = spec.normalize(Genome.of(Map.of("main_color", 0, "accent_color", 0)), false);
		assertEquals(auto, DistinctRoles.apply(spec, auto, plains.lookup(), Set.of()), "おまかせどうしは動かさない");
		Genome top = spec.normalize(Genome.of(Map.of("main_color", 13, "accent_color", 13)), false);
		assertEquals(12, DistinctRoles.apply(spec, top, plains.lookup(), Set.of()).get("accent_color", 0));
	}

	/** 様式の色（colors）を書いた組は、自由に選ぶ時にその色とおまかせだけが出る。 */
	@Test
	void styleColorsLimitFreeChoice() {
		PaletteDef med = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "mediterranean")).orElseThrow();
		assertFalse(med.colors().isEmpty());
		KindSpec spec = med.specFor(defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow().spec());
		SplittableRandom random = new SplittableRandom(56);
		for (int i = 0; i < 500; i++) {
			int c = spec.random(random).get("main_color", 0);
			if (c == 0) continue;
			String id = defs.color(c).orElseThrow().id().getPath();
			assertTrue(med.colors().contains(id) || med.colors().contains("ak_blueprints:" + id), id);
		}
	}

	/** T57：旗の模様。0 なら無し、同じ遺伝子なら同じ模様、模様の色は旗と違う。 */
	@Test
	void bannerPatterns() {
		Cell banner = Cell.of(BuildingRole.DECOR_BANNER, Dir.SOUTH);
		assertNull(new PaletteResolver(plains, zeros(), Genome.of(Map.of("banner_pattern", 0))).banner(banner));
		assertNull(new PaletteResolver(plains, zeros(), Genome.of(Map.of("banner_pattern", 3))).banner(Cell.of(BuildingRole.WALL)));
		for (int p = 1; p <= MaterialGenes.PATTERN_COUNT; p++) {
			Genome g = Genome.of(Map.of("banner_pattern", p, "accent_color", index("red"), "main_color", index("white")));
			PaletteResolver.BannerLayer a = new PaletteResolver(plains, zeros(), g).banner(banner);
			assertEquals(a, new PaletteResolver(plains, zeros(), g).banner(banner));
			assertEquals(PaletteResolver.BANNER_PATTERNS.get(p - 1), a.pattern());
			assertEquals(DyeColor.WHITE, a.color(), "模様はメインの色");
		}
		PaletteResolver.BannerLayer white = new PaletteResolver(plains, zeros(),
				Genome.of(Map.of("banner_pattern", 1, "accent_color", index("white")))).banner(banner);
		assertEquals(DyeColor.BLACK, white.color(), "白い旗の模様は黒");
	}

	/** T57：書き出しの TileEntities に模様が入る。 */
	@Test
	void exportWritesBannerPatterns() {
		var kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		Genome g = plains.specFor(kind.spec()).normalize(Genome.of(Map.of("banner", 1, "banner_pattern", 4, "accent_color", index("blue"))), false);
		BuiltBlueprint b = BuiltBlueprint.build(kind, plains, g, 11, 11, 12, false);
		BlueprintStates st = BlueprintStates.of(b);
		assertEquals(1, st.banners().size());
		CompoundTag nbt = LitematicWriter.toNbt(new LitematicWriter.Schematic("t", "a", "", st, 0));
		CompoundTag region = nbt.getCompoundOrEmpty("Regions").getCompoundOrEmpty("t");
		ListTag te = region.getListOrEmpty("TileEntities");
		assertEquals(1, te.size());
		CompoundTag tag = te.getCompoundOrEmpty(0);
		assertEquals("minecraft:banner", tag.getStringOr("id", ""));
		CompoundTag layer = tag.getListOrEmpty("patterns").getCompoundOrEmpty(0);
		assertEquals("minecraft:cross", layer.getStringOr("pattern", ""));
		int i = st.banners().keySet().iterator().next();
		assertTrue(st.states()[i].getBlock() instanceof AbstractBannerBlock);
		assertEquals(i, st.index(tag.getIntOr("x", -1), tag.getIntOr("y", -1), tag.getIntOr("z", -1)));
	}
}
