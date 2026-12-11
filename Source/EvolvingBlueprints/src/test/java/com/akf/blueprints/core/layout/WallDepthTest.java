package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.layout.fix.FitSite;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T53：壁の奥行き（R57、design.md 2.17）。 */
class WallDepthTest {
	static final Site SITE = new Site(15, 15, 24);

	static Map<String, Integer> house(int wallDepth, int bay) {
		return new HashMap<>(Map.of("width", 9, "depth", 7, "floors", 2, "eaves", 1, "foundation", 1, "roof_shape", 1,
				"window_size", 1, "wall_depth", wallDepth, "bay_window", bay));
	}

	static RoleGrid grid(Map<String, Integer> genes, Site site) {
		return Layouts.COTTAGE.build(Genome.of(genes), site).grid();
	}

	static HousePlan plan(Map<String, Integer> genes, Site site) {
		return Layouts.COTTAGE.plan(Genome.of(genes), site, MaterialLookup.NONE, new ArrayList<>());
	}

	/** 遺伝子が無い時と 0 の時は、前と同じ格子。 */
	@Test
	void zeroIsTheSameAsBefore() {
		SplittableRandom r = new SplittableRandom(53);
		for (int i = 0; i < 2000; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			Site site = LayoutChecksTest.randomSite(r);
			Map<String, Integer> without = new HashMap<>(g.values());
			without.remove("wall_depth");
			without.remove("bay_window");
			Map<String, Integer> zero = new HashMap<>(without);
			zero.put("wall_depth", 0);
			zero.put("bay_window", 0);
			assertEquals(GridDump.dump(grid(without, site)), GridDump.dump(grid(zero, site)), "#" + i);
		}
	}

	@Test
	void postsReachTheGroundAndBeamsRingTheFloors() {
		HousePlan p = plan(house(1, 0), SITE);
		RoleGrid g = grid(house(1, 0), SITE);
		for (int y = 0; y <= p.ceilingY(); y++) {
			assertEquals(BuildingRole.FRAME, g.role(p.x0() - 1, y, p.z0()), "左後ろの柱 y=" + y);
			assertEquals(BuildingRole.FRAME, g.role(p.x0() - 1, y, p.z0() - 1), "斜め");
			assertEquals(BuildingRole.FRAME, g.role(p.x1() + 1, y, p.z1()), "右前の柱");
		}
		for (int x = p.x0(); x <= p.x1(); x++) assertEquals(BuildingRole.FRAME, g.role(x, p.floorY(1), p.z0() - 1), "2階の床の段の梁");
		assertEquals(0, plan(house(0, 0), SITE).wallDepth);
	}

	/** 窓を下げる（2026-12-08 に直した）：ガラスは壁の面のまま、窓のまわりの外に額縁。部屋の中は平らな壁の時と同じ。 */
	@Test
	void windowsGetAFrameOutside() {
		HousePlan p = plan(house(2, 0), SITE);
		RoleGrid g = grid(house(2, 0), SITE);
		RoleGrid flat = grid(house(0, 0), SITE);
		int framed = 0;
		for (Window w : p.windows) {
			if (w.wall != Wall.RIGHT && w.wall != Wall.LEFT) continue;
			int y = HouseLayout.windowBottom(p, w), x = w.wall == Wall.RIGHT ? p.x1() : p.x0(), out = w.wall == Wall.RIGHT ? 1 : -1;
			for (int a = w.along; a <= w.end(); a++) {
				assertEquals(BuildingRole.WINDOW, g.role(x, y, p.z0() + a), "ガラスは壁の面のまま");
				assertEquals(flat.role(x - out, y, p.z0() + a), g.role(x - out, y, p.z0() + a), "部屋の中は変わらない");
			}
			assertEquals(BuildingRole.WINDOW_FRAME, g.role(x + out, y, p.z0() + w.along - 1), "左右の額縁");
			assertEquals(BuildingRole.WINDOW_FRAME, g.role(x + out, y, p.z0() + w.end() + 1), "左右の額縁");
			assertEquals(BuildingRole.WINDOW_FRAME, g.role(x + out, y + w.height, p.z0() + w.along), "上の額縁");
			assertEquals(BuildingRole.WINDOW_FRAME, g.role(x + out, y - 1, p.z0() + w.along), "下の額縁");
			assertTrue(((BuildingRole) g.role(x + out, y, p.z0() + w.along)).open(), "窓の前は空いている");
			framed++;
		}
		assertTrue(framed > 0);
	}

	/** 額縁は、扉の前（頭の高さまで）をふさがない。 */
	@Test
	void framesKeepTheDoorOpen() {
		SplittableRandom r = new SplittableRandom(57);
		for (int i = 0; i < 2000; i++) {
			Map<String, Integer> m = new HashMap<>(LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).values());
			m.put("wall_depth", 2);
			Site site = LayoutChecksTest.randomSite(r);
			HousePlan p = plan(m, site);
			RoleGrid g = grid(m, site);
			int dx = p.x0() + p.doorAlong;
			for (int y = p.foundation + 1; y <= p.foundation + 2; y++) {
				if (!g.inBounds(dx, y, p.z1() + 1)) continue;
				assertNotEquals(BuildingRole.WINDOW_FRAME, g.role(dx, y, p.z1() + 1), "#" + i);
			}
		}
	}

	@Test
	void bayWindowStandsOutWithRoofAndSill() {
		HousePlan p = plan(house(0, 1), SITE);
		Window w = p.bay();
		assertNotNull(w);
		assertEquals(Wall.FRONT, w.wall);
		RoleGrid g = grid(house(0, 1), SITE);
		int bottom = HouseLayout.windowBottom(p, w), oz = p.z1() + 1, x = p.x0() + w.along;
		assertEquals(BuildingRole.WINDOW, g.role(x, bottom, oz));
		assertEquals(BuildingRole.AIR, g.role(x, bottom, p.z1()), "もとの窓のマスは空ける");
		assertEquals(BuildingRole.WALL, g.role(x - 1, bottom, oz), "まわりの壁も出す");
		assertEquals(BuildingRole.ROOF_EDGE, g.role(x, bottom + w.height, oz), "上にハーフブロック");
		assertEquals(BuildingRole.DECOR_SILL, g.role(x, bottom - 1, oz), "下に逆さの階段");
		assertTrue(Math.abs(2 * p.doorAlong - w.along - w.end()) >= 2, "扉から遠い窓");
	}

	@Test
	void bayWindowGivesWayToPorchAndPlanters() {
		Map<String, Integer> m = house(0, 1);
		m.put("planters", 1);
		assertFalse(plan(m, SITE).bayWindow);
		Map<String, Integer> boxes = house(0, 1);
		boxes.put("window_boxes", 1);
		assertFalse(plan(boxes, SITE).bayWindow);
	}

	@Test
	void postsNeedEaves() {
		Map<String, Integer> m = house(3, 0);
		m.put("eaves", 0);
		HousePlan p = plan(m, SITE);
		assertEquals(2, p.wallDepth, "軒 0 なら柱は出さない");
		Map<String, Integer> flat = house(1, 0);
		flat.put("roof_shape", 3);
		assertEquals(0, plan(flat, SITE).wallDepth, "平らな屋根も軒が無い");
	}

	@Test
	void narrowSiteDropsThePostsBeforeTheEaves() {
		Map<String, Integer> m = house(3, 0);
		m.put("width", 7);
		HousePlan p = HousePlan.fromGenome(Genome.of(m), new Site(8, 15, 24), MaterialLookup.NONE);
		assertTrue(new FitSite().apply(p));
		assertEquals(2, p.wallDepth, "3 → 2");
		assertEquals(0, p.eaves);
		Map<String, Integer> one = house(1, 0);
		one.put("width", 7);
		HousePlan q = HousePlan.fromGenome(Genome.of(one), new Site(8, 15, 24), MaterialLookup.NONE);
		new FitSite().apply(q);
		assertEquals(0, q.wallDepth, "1 → 0");
	}

	/** 張り出しがある角は柱を出さない。 */
	@Test
	void wingsKeepTheirCorner() {
		Map<String, Integer> m = house(1, 0);
		m.put("wing_count", 1);
		m.put("wing1_side", 0);
		m.put("wing1_size", 2);
		m.put("depth", 5);
		HousePlan p = plan(m, new Site(21, 15, 24));
		RoleGrid g = grid(m, new Site(21, 15, 24));
		assertFalse(p.wings.isEmpty());
		assertEquals(0, p.wings.getFirst().offset);
		assertEquals(BuildingRole.KEEP, g.role(p.x0() - 1, 0, p.z0() - 1), "張り出しに当たる角は、斜めのマスも出さない");
		assertEquals(BuildingRole.FRAME, g.role(p.x1() + 1, 0, p.z0() - 1), "反対の角は出す");
	}

	/** R39：柱を出しただけ・窓に額縁を付けただけの見た目の違い（3% に届くか）。 */
	@Test
	void visibleDifferenceOfPosts() {
		LayoutAppearance a = new LayoutAppearance(Layouts.COTTAGE, new Site(11, 11, 12), MaterialLookup.NONE);
		Map<String, Integer> base = new HashMap<>(Map.of("width", 7, "depth", 7, "eaves", 1));
		for (int d = 1; d <= 3; d++) {
			Map<String, Integer> m = new HashMap<>(base);
			m.put("wall_depth", d);
			int diff = a.difference(Genome.of(base), Genome.of(m));
			System.out.println("wall_depth " + d + " の見た目の違い：" + diff);
			assertTrue(diff > 0);
		}
	}
}
