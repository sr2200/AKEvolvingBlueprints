package com.akf.blueprints.world;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.MaterialDef.Shape;
import com.akf.blueprints.data.MaterialPicks;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T78・T80：机で選んだ使う材料（R84）。T85：使わない材料（R89）。design.md 2.23・2.26。 */
class MaterialPicksTest {
	private static Definitions defs;
	private static PaletteDef plains;

	@BeforeAll
	static void load() {
		defs = TestDefinitions.bundled().definitions();
		plains = defs.palette(Definitions.FALLBACK_PALETTE).orElseThrow();
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("ak_blueprints", path);
	}

	private static Block block(String material) {
		return defs.materials().get(id(material)).getOrBlock(Shape.BLOCK);
	}

	private static Map<String, Integer> genes(String gene, int index) {
		Map<String, Integer> m = new HashMap<>();
		for (String g : BuildingPlan.MATERIAL_GENES) m.put(g, 0);
		m.put(gene, index);
		return m;
	}

	private static MaterialPicks picks(String part, String... materials) {
		MaterialPicks p = MaterialPicks.EMPTY;
		for (String m : materials) p = p.with(part, id(m), true);
		return p;
	}

	@Test
	void pickedPartsUseOnlyThePickedMaterials() {
		MaterialPicks p = picks("wall", "oak", "cobblestone").with("roof", id("spruce"), true);
		PaletteDef picked = p.applyTo(plains, defs.materials());
		assertEquals(plains.count("wall"), picked.count("wall"), "並びの数は元のまま（遺伝子の範囲は変わらない）");
		Set<Block> walls = new HashSet<>();
		for (int i = 0; i < plains.count("wall"); i++) {
			PaletteResolver r = new PaletteResolver(picked, genes("wall", i));
			walls.add(r.state(Cell.of(BuildingRole.WALL)).getBlock());
		}
		assertEquals(Set.of(block("oak"), block("cobblestone")), walls);
		for (int i = 0; i < plains.count("wall_mix_mat"); i++) {
			Block mix = new PaletteResolver(picked, genes("wall_mix_mat", i)).state(Cell.of(BuildingRole.WALL_MIX)).getBlock();
			assertTrue(Set.of(block("oak"), block("cobblestone")).contains(mix), "壁に混ぜる材料も壁の選び");
		}
		for (int i = 0; i < plains.count("roof_mat"); i++) {
			Block roof = new PaletteResolver(picked, genes("roof_mat", i)).state(Cell.of(BuildingRole.ROOF_TOP)).getBlock();
			assertEquals(block("spruce"), roof);
		}
		for (int i = 0; i < plains.count("frame"); i++) {
			assertEquals(plains.material("frame", i), picked.material("frame", i), "選んでいない所は変わらない");
			assertEquals(plains.material("floor", Math.min(i, plains.count("floor") - 1)), picked.material("floor", Math.min(i, plains.count("floor") - 1)));
		}
		assertSame(plains, MaterialPicks.EMPTY.applyTo(plains, defs.materials()));
	}

	@Test
	void trimUsesRoofAndFramePicks() {
		PaletteDef picked = picks("roof", "spruce").with("frame", id("birch"), true).applyTo(plains, defs.materials());
		Set<String> trims = new HashSet<>();
		for (int i = 0; i < plains.count("trim_mat"); i++) trims.add(picked.material("trim_mat", i).id().getPath());
		assertEquals(Set.of("spruce", "birch"), trims);
	}

	@Test
	void picksWinOverColors() {
		int red = defs.colors().stream().filter(c -> c.id().getPath().equals("red")).findFirst().orElseThrow().index();
		Genome redWall = Genome.of(Map.of("main_color", red));
		// 選んだうち色に合う物（レンガ）だけにする
		PaletteDef picked = picks("wall", "oak", "bricks").applyTo(plains, defs.materials());
		for (int i = 0; i < plains.count("wall"); i++) {
			assertEquals(block("bricks"), new PaletteResolver(picked, genes("wall", i), redWall).state(Cell.of(BuildingRole.WALL)).getBlock());
		}
		// 色に合う物が無ければ、選んだ材料のまま
		PaletteDef oakOnly = picks("wall", "oak").applyTo(plains, defs.materials());
		for (int i = 0; i < plains.count("wall"); i++) {
			assertEquals(block("oak"), new PaletteResolver(oakOnly, genes("wall", i), redWall).state(Cell.of(BuildingRole.WALL)).getBlock());
		}
	}

	@Test
	void unknownAndGlassAreSkipped() {
		MaterialPicks p = new MaterialPicks(Map.of("wall", List.of(id("glass"), id("no_such_material")), "door", List.of(id("oak"))));
		assertFalse(p.picks().containsKey("door"), "知らない所は捨てる");
		assertTrue(p.resolve(defs.materials()).isEmpty());
		assertEquals(plains.roles(), p.applyTo(plains, defs.materials()).roles());
	}

	@Test
	void limitAndDuplicates() {
		MaterialPicks p = MaterialPicks.EMPTY;
		List<Identifier> ids = defs.materials().values().stream().filter(MaterialPicks::pickable).map(m -> m.id()).limit(MaterialPicks.LIMIT + 1).toList();
		for (Identifier i : ids) p = p.with("floor", i, true);
		assertEquals(MaterialPicks.LIMIT, p.get("floor").size());
		assertSame(p, p.with("floor", ids.getFirst(), true), "同じ物は足さない");
		assertEquals(MaterialPicks.LIMIT - 1, p.with("floor", ids.getFirst(), false).get("floor").size());
		assertTrue(p.cleared("floor").isEmpty());
	}

	/** T85：使わない材料（R89）は候補から外れる。使う材料を選んだ所では効かない。全部外れる時は外さない。縁取りは屋根と柱の使わない材料を合わせる。 */
	@Test
	void avoidedMaterialsAreRemoved() {
		// 平原の壁の候補の1つ目を使わないにすると、どの番号でも出ない（ほかの候補は残る）
		Identifier first = plains.material("wall", 0).id();
		Set<Identifier> others = new HashSet<>();
		for (int i = 0; i < plains.count("wall"); i++) others.add(plains.material("wall", i).id());
		others.remove(first);
		assertFalse(others.isEmpty(), "平原の壁の候補は2つ以上");
		PaletteDef avoided = MaterialPicks.EMPTY.withAvoid("wall", first, true).applyTo(plains, defs.materials());
		assertEquals(plains.count("wall"), avoided.count("wall"), "並びの数は元のまま");
		for (int i = 0; i < plains.count("wall"); i++) {
			assertNotEquals(first, avoided.material("wall", i).id());
			assertTrue(others.contains(avoided.material("wall", i).id()));
		}
		for (int i = 0; i < plains.count("wall_mix_mat"); i++) assertNotEquals(first, avoided.material("wall_mix_mat", i).id(), "壁に混ぜる材料も");
		for (int i = 0; i < plains.count("roof_mat"); i++) assertEquals(plains.material("roof_mat", i), avoided.material("roof_mat", i), "ほかの所は変わらない");

		// 全部を使わないにすると、外さない（材料が無くならない）
		MaterialPicks all = MaterialPicks.EMPTY;
		for (int i = 0; i < plains.count("roof_mat"); i++) all = all.withAvoid("roof", plains.material("roof_mat", i).id(), true);
		assertEquals(plains.roles().get("roof_mat"), all.applyTo(plains, defs.materials()).roles().get("roof_mat"));

		// 使う材料を選んだ所は、使う材料が先
		PaletteDef both = picks("wall", "oak", "cobblestone").withAvoid("wall", id("birch"), true).applyTo(plains, defs.materials());
		Set<String> walls = new HashSet<>();
		for (int i = 0; i < plains.count("wall"); i++) walls.add(both.material("wall", i).id().getPath());
		assertEquals(Set.of("oak", "cobblestone"), walls);

		// 縁取りは屋根と柱の使わない材料を合わせて外す
		Identifier trim0 = plains.material("trim_mat", 0).id();
		PaletteDef trim = MaterialPicks.EMPTY.withAvoid("frame", trim0, true).applyTo(plains, defs.materials());
		for (int i = 0; i < plains.count("trim_mat"); i++) assertNotEquals(trim0, trim.material("trim_mat", i).id());
	}

	@Test
	void avoidedWallMaterialsAreSkippedByColors() {
		int red = defs.colors().stream().filter(c -> c.id().getPath().equals("red")).findFirst().orElseThrow().index();
		Genome redWall = Genome.of(Map.of("main_color", red));
		PaletteDef base = plains.colored(redWall);
		Identifier first = base.material("wall", 0).id();
		Set<Identifier> reds = new HashSet<>();
		for (int i = 0; i < base.count("wall"); i++) reds.add(base.material("wall", i).id());
		if (reds.size() < 2) return; // 赤の候補が1つしか無ければ、外さないのが正しい
		PaletteDef avoided = MaterialPicks.EMPTY.withAvoid("wall", first, true).applyTo(plains, defs.materials()).colored(redWall);
		for (int i = 0; i < avoided.count("wall"); i++) assertNotEquals(first, avoided.material("wall", i).id(), "色の候補からも外れる");
	}

	@Test
	void useAndAvoidExcludeEachOther() {
		MaterialPicks p = picks("wall", "oak").withAvoid("wall", id("oak"), true);
		assertTrue(p.get("wall").isEmpty(), "使わないにすると使うから外れる");
		assertEquals(List.of(id("oak")), p.avoided("wall"));
		p = p.with("wall", id("oak"), true);
		assertEquals(List.of(id("oak")), p.get("wall"));
		assertTrue(p.avoided("wall").isEmpty(), "使うにすると使わないから外れる");
		MaterialPicks a = MaterialPicks.EMPTY.withAvoid("roof", id("spruce"), true);
		assertFalse(a.isEmpty());
		assertTrue(a.cleared("roof").isEmpty(), "おまかせで使わない材料も外れる");
		// 保存の形：使わない材料は avoid_ の名前。使う材料だけの前の形も読める
		MaterialPicks both = picks("wall", "oak").withAvoid("roof", id("spruce"), true);
		var json = MaterialPicks.CODEC.encodeStart(JsonOps.INSTANCE, both).getOrThrow();
		assertTrue(json.getAsJsonObject().has("avoid_roof"), json.toString());
		assertEquals(both, MaterialPicks.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		json.getAsJsonObject().remove("avoid_roof");
		assertEquals(picks("wall", "oak"), MaterialPicks.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
	}

	/** T80：設計図に入れて保存・読み直しでき、組み立てると選んだ材料のブロックになる。前の形の設計図も読める。 */
	@Test
	void blueprintKeepsPicksAndBuildsWithThem() {
		var kind = defs.kind(id("cottage")).orElseThrow();
		Genome genes = plains.specFor(kind.spec()).defaults();
		MaterialPicks p = picks("wall", "cobblestone").with("roof", id("oak"), true).with("floor", id("spruce"), true);
		BlueprintComponent bp = BlueprintComponent.of(kind.id(), plains.id(), genes, kind.defaultSite(), null, 0).withMaterialPicks(p);
		var json = BlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, bp).getOrThrow();
		assertTrue(json.toString().contains("material_picks"), json.toString());
		assertEquals(bp, BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		json.getAsJsonObject().remove("material_picks");
		assertTrue(BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().materialPicks().isEmpty(), "前の形は選んでいない");
		var plain = BlueprintComponent.of(kind.id(), plains.id(), genes, kind.defaultSite(), null, 0);
		assertFalse(BlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().toString().contains("material_picks"), "選んでいなければ書かない");

		BuiltBlueprint built = BuiltBlueprint.build(bp, defs).orElseThrow();
		Set<Block> walls = new HashSet<>(), floors = new HashSet<>(), roofs = new HashSet<>();
		built.layout().grid().forEach((x, y, z, cell) -> {
			BuildingRole role = (BuildingRole) cell.role();
			Block b = built.resolver().state(cell) == null ? null : built.resolver().state(cell).getBlock();
			if (role == BuildingRole.WALL) walls.add(b);
			if (role == BuildingRole.FLOOR) floors.add(b);
			if (role == BuildingRole.ROOF_TOP) roofs.add(b);
		});
		assertEquals(Set.of(block("cobblestone")), walls);
		assertEquals(Set.of(block("spruce")), floors);
		if (!roofs.isEmpty()) assertEquals(Set.of(block("oak")), roofs);
	}
}
