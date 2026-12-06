package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T54：平面の形（R53、design.md 2.17）。 */
class PlanShapeTest {
	static final Site BIG = new Site(25, 25, 30);

	static Layout build(Map<String, Integer> genes, Site site) {
		return Layouts.COTTAGE.build(Genome.of(genes), site);
	}

	static HousePlan plan(Map<String, Integer> genes, Site site) {
		return Layouts.COTTAGE.plan(Genome.of(genes), site, MaterialLookup.NONE, new ArrayList<>());
	}

	static void assertChecksPass(Layout l) {
		List<Problem> problems = BuildingChecks.of(l).check(l.grid());
		assertTrue(problems.isEmpty(), problems + "\n" + GridDump.dump(l.grid()));
	}

	/** 遺伝子が無い時と 0 の時は、前と同じ格子。 */
	@Test
	void zeroIsTheSameAsBefore() {
		SplittableRandom r = new SplittableRandom(54);
		for (int i = 0; i < 2000; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			Site site = LayoutChecksTest.randomSite(r);
			Map<String, Integer> without = new HashMap<>(g.values());
			for (String n : List.of("wing1_height", "wing2_height", "plan", "engawa")) without.remove(n);
			Map<String, Integer> zero = new HashMap<>(without);
			for (String n : List.of("wing1_height", "wing2_height", "plan", "engawa")) zero.put(n, 0);
			assertEquals(GridDump.dump(build(without, site).grid()), GridDump.dump(build(zero, site).grid()), "#" + i);
		}
	}

	@Test
	void fullHeightWingsShareTheRoof() {
		for (int side = 0; side <= 2; side++) {
			for (int shape : new int[] {0, 1, 2, 4, 5, 6, 7, 8}) {
				Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 9, "floors", 2, "eaves", 1, "roof_shape", shape,
						"wing_count", 1, "wing1_side", side, "wing1_size", 2, "wing1_height", 1));
				HousePlan p = plan(m, BIG);
				assertTrue(p.wings.getFirst().full);
				Layout l = build(m, BIG);
				assertChecksPass(l);
				int[] b = HouseLayout.wingBox(p, p.wings.getFirst());
				// 棟の2階にも部屋がある
				int mx = (b[0] + b[2]) / 2, mz = (b[1] + b[3]) / 2;
				if (!(mx >= p.x0() && mx <= p.x1() && mz >= p.z0() && mz <= p.z1())) {
					assertEquals(BuildingRole.FLOOR, l.grid().role(mx, p.floorY(1), mz), "side=" + side + " shape=" + shape);
				}
			}
		}
	}

	@Test
	void oneStoryWingIsUnchangedByTheNewGene() {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 9, "floors", 2, "wing_count", 1, "wing1_size", 2));
		Map<String, Integer> zero = new HashMap<>(m);
		zero.put("wing1_height", 0);
		assertEquals(GridDump.dump(build(m, BIG).grid()), GridDump.dump(build(zero, BIG).grid()));
	}

	@Test
	void courtyardIsReachableAndOutside() {
		for (int shape : new int[] {0, 1, 2, 3, 5, 6}) {
			Map<String, Integer> m = new HashMap<>(Map.of("width", 15, "depth", 13, "floors", 2, "eaves", 1, "roof_shape", shape, "plan", 1));
			HousePlan p = plan(m, BIG);
			assertTrue(p.court());
			Layout l = build(m, BIG);
			assertChecksPass(l);
			int[] c = p.courtBox();
			assertTrue(c[2] - c[0] + 1 >= HousePlan.MIN_COURT && c[3] - c[1] + 1 >= HousePlan.MIN_COURT);
			Pos mid = new Pos((c[0] + c[2]) / 2, p.foundation + 1, (c[1] + c[3]) / 2);
			assertTrue(l.rooms().stream().anyMatch(room -> room.contains(mid)), "中庭は行ける所");
			assertFalse(l.inside().contains(mid), "中庭は外");
			RoleGrid g = l.grid();
			assertEquals(BuildingRole.DOOR_LOWER, g.role(p.courtDoorX(), p.foundation + 1, c[3] + 1), "中庭へ出る扉");
			for (int y = p.foundation + 1; y < g.height(); y++) {
				var role = g.role(mid.x(), y, mid.z());
				assertTrue(role == BuildingRole.AIR || role == BuildingRole.KEEP, "中庭の真ん中の上は空く y=" + y);
			}
		}
	}

	@Test
	void smallBodyFallsBackToTheBox() {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 13, "plan", 1));
		assertFalse(plan(m, BIG).court());
		Map<String, Integer> narrow = new HashMap<>(Map.of("width", 13, "depth", 13, "plan", 1));
		assertFalse(plan(narrow, new Site(10, 25, 30)).court(), "敷地に合わせて縮んだら箱");
	}

	@Test
	void courtyardDropsWingsDormersAndTower() {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 13, "depth", 13, "plan", 1, "wing_count", 2, "dormers", 2, "roof_shape", 1));
		HousePlan p = plan(m, BIG);
		assertTrue(p.court());
		assertTrue(p.wings.isEmpty());
		assertEquals(0, p.dormers);
		Map<String, Integer> t = new HashMap<>(Map.of("width", 13, "depth", 13, "plan", 1, "attach_kind", 1));
		HousePlan q = HousePlan.fromGenome(Genome.of(t), BIG, MaterialLookup.NONE, Layouts.COTTAGE.attachments());
		assertTrue(q.tower());
		new com.akf.blueprints.core.layout.fix.PlanFit().apply(q);
		assertFalse(q.tower());
	}

	@Test
	void engawaRunsAlongTheFront() {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 7, "foundation", 1, "engawa", 1, "planters", 1));
		HousePlan p = plan(m, BIG);
		assertTrue(p.hasEngawa());
		assertFalse(p.wantPlanters, "縁側は植え込みを取る");
		Layout l = build(m, BIG);
		assertChecksPass(l);
		RoleGrid g = l.grid();
		for (int x = p.x0() + 1; x < p.x1(); x++) {
			if (x == p.x0() + p.doorAlong) continue;
			assertEquals(BuildingRole.FLOOR, g.role(x, p.foundation, p.z1() + 1), "床の高さの板の段");
		}
		assertEquals(BuildingRole.ROOF_EDGE, g.role(p.x0() + 1, p.foundation + p.floorHeight + 1, p.z1() + 1), "軒");
	}
}
