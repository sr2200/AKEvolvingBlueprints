package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** T32：建築のコツの遺伝子（2階の張り出し・屋根の縁取り・腰壁、design.md 2.3）。 */
class BuilderTechniquesTest {
	static final Site SITE = new Site(15, 15, 30);

	static Genome genome(Map<String, Integer> genes) {
		return Genome.of(new TreeMap<>(genes));
	}

	static HousePlan plan(Map<String, Integer> genes) {
		return Layouts.COTTAGE instanceof HouseLayout h ? h.plan(genome(genes), SITE, MaterialLookup.NONE, new ArrayList<>()) : null;
	}

	static void assertPasses(Layout l) {
		assertTrue(BuildingChecks.of(l).passes(l.grid()), () -> BuildingChecks.of(l).check(l.grid()) + "\n" + GridDump.dump(l.grid()));
	}

	@Test
	void newGenesAtZeroChangeNothing() {
		Map<String, Integer> base = Map.of("width", 9, "depth", 7, "floors", 2, "roof_shape", 1, "porch", 1, "banner", 1);
		Map<String, Integer> zeros = new TreeMap<>(base);
		zeros.put("jetty", 0);
		zeros.put("roof_trim", 0);
		zeros.put("lower_wall", 0);
		assertEquals(Layouts.COTTAGE.build(genome(base), SITE).grid(), Layouts.COTTAGE.build(genome(zeros), SITE).grid(),
				"前の版の設計図（新しい遺伝子が無い）は、見た目が変わらない");
	}

	@Test
	void jettyPushesUpperFloorsForwardWithBrackets() {
		Map<String, Integer> genes = Map.of("width", 7, "depth", 7, "floors", 2, "eaves", 0, "jetty", 1);
		HousePlan p = plan(genes);
		assertEquals(p.z1() + 1, p.zTop());
		Layout l = Layouts.COTTAGE.build(genome(genes), SITE);
		RoleGrid g = l.grid();
		int y2 = p.floorY(1) + 1;
		assertEquals(BuildingRole.FRAME, g.role(p.x0(), y2, p.zTop()), "2階の正面の角の柱は1マス前");
		assertEquals(BuildingRole.AIR, g.role(p.x0() + 1, y2, p.z1()), "2階の部屋は、1階の正面の壁の上まで広がる");
		assertEquals(Cell.of(BuildingRole.BRACKET, Dir.NORTH), g.get(p.x0(), p.floorY(1) - 1, p.z1() + 1), "張り出しの下の腕木");
		assertEquals(Cell.of(BuildingRole.BRACKET, Dir.NORTH), g.get(p.x1(), p.floorY(1) - 1, p.z1() + 1));
		assertPasses(l);
	}

	@Test
	void jettyNeedsTwoFloors() {
		HousePlan p = plan(Map.of("floors", 1, "jetty", 1));
		assertEquals(0, p.jettyOut());
		assertEquals(p.z1(), p.zTop());
	}

	@Test
	void roofTrimOutlinesTheRoofEdge() {
		for (int shape = 0; shape <= 4; shape++) {
			if (shape == 3) continue; // 平らな屋根に縁取りは無い
			Map<String, Integer> genes = Map.of("width", 9, "depth", 7, "roof_shape", shape, "roof_trim", 1, "wing_count", 1);
			Layout l = Layouts.COTTAGE.build(genome(genes), SITE);
			List<BuildingRole> roles = new ArrayList<>();
			l.grid().forEach((x, y, z, c) -> roles.add((BuildingRole) c.role()));
			assertTrue(roles.contains(BuildingRole.ROOF_TRIM) || roles.contains(BuildingRole.ROOF_TRIM_EDGE), "形 " + shape);
			assertTrue(roles.contains(BuildingRole.ROOF) || roles.contains(BuildingRole.ROOF_EDGE), "ふちの内側は、ふつうの屋根のまま（形 " + shape + "）");
			assertPasses(l);
		}
	}

	@Test
	void roofTrimOnlyChangesTheRing() {
		int[][] lv = Roof.levels(RoofShape.GABLE, 5, 5, 1, true);
		RoleGrid g = new RoleGrid(5, 6, 5, BuildingRole.KEEP);
		Roof.place(g, 0, 0, lv, 0);
		Roof.trim(g, 0, 0, lv, 0);
		assertEquals(new Cell(BuildingRole.ROOF_TRIM, Dir.SOUTH, Roof.cell(lv, 0, 1, Roof.max(lv)).corner()), g.get(0, 1, 1), "妻のふちの階段は、向きを変えずに縁取り");
		assertEquals(BuildingRole.ROOF, g.role(2, 1, 1), "ふちでない所は変えない");
		assertEquals(BuildingRole.ROOF_TRIM, g.role(2, 0, 0), "軒先の階段も縁取り");
		assertEquals(BuildingRole.ROOF_TRIM_TOP, g.role(0, 2, 2));
	}

	@Test
	void towerRoofTrim() {
		for (int shape : new int[]{0, 2}) {
			Layout l = Layouts.TOWER.build(genome(Map.of("girth", 7, "height", 14, "roof_shape", shape, "roof_trim", 1)), SITE);
			List<BuildingRole> roles = new ArrayList<>();
			l.grid().forEach((x, y, z, c) -> roles.add((BuildingRole) c.role()));
			assertTrue(roles.contains(BuildingRole.ROOF_TRIM) || roles.contains(BuildingRole.ROOF_TRIM_EDGE), "形 " + shape);
			assertPasses(l);
		}
	}

	@Test
	void lowerWallUsesTheAccentOnTheGroundFloor() {
		for (int value = 1; value <= 2; value++) {
			HousePlan p = plan(Map.of("floors", 2, "lower_wall", value));
			RoleGrid g = Layouts.COTTAGE.build(genome(Map.of("floors", 2, "lower_wall", value)), SITE).grid();
			int f = p.foundation, mid = p.x0() + 2;
			assertEquals(BuildingRole.FRAME, g.role(p.x0(), f + 1, p.z0()), "角の柱は柱のまま");
			assertEquals(BuildingRole.ACCENT, g.role(mid, f + 1, p.z0()), "1階のいちばん下の段は差し色");
			assertEquals(value == 2 ? BuildingRole.ACCENT : BuildingRole.WALL, g.role(mid, f + p.floorHeight, p.z0()), "値 " + value);
			assertEquals(BuildingRole.WALL, g.role(mid, p.floorY(1) + 1, p.z0()), "2階の壁は壁のまま");
		}
	}
}
