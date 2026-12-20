package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.fix.check.Reachable;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T111〜T115：内装・部屋割り・床の模様・中の明かり・折り返し階段（R114〜R117、design.md 2.32）。 */
class InteriorTest {
	private static final Site SITE = new Site(19, 17, 24);
	private static final List<String> NEW_GENES = List.of("floor_pattern", "inner_light", "interior_level", "room_theme", "rooms", "partition_dir",
			"stair_shape", "ground_fill");

	static Genome cottage(Map<String, Integer> genes) {
		Genome g = Layouts.COTTAGE.defaultSpec().defaults().with("width", 13).with("depth", 11).with("floors", 2).with("floor_height", 3)
				.with("roof_shape", 0).with("wing_count", 0).with("attach_kind", 0).with("porch", 0).with("chimney", 0);
		for (Map.Entry<String, Integer> e : genes.entrySet()) g = g.with(e.getKey(), e.getValue());
		return g;
	}

	static Map<BuildingRole, Integer> count(RoleGrid g) {
		Map<BuildingRole, Integer> out = new EnumMap<>(BuildingRole.class);
		g.forEach((x, y, z, c) -> out.merge((BuildingRole) c.role(), 1, Integer::sum));
		return out;
	}

	static int furniture(RoleGrid g) {
		int[] n = {0};
		g.forEach((x, y, z, c) -> {
			if (((BuildingRole) c.role()).furniture()) n[0]++;
		});
		return n[0];
	}

	static void assertChecks(Layout l, String what) {
		List<Problem> problems = BuildingChecks.of(l).check(l.grid());
		assertTrue(problems.isEmpty(), () -> what + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
	}

	/** T111：足した遺伝子を持たない設計図（前の版）は、既定の値と同じ格子。既定は今と同じ（内装も模様も無い）。 */
	@Test
	void oldBlueprintsKeepTheOldLook() {
		SplittableRandom r = new SplittableRandom(111);
		for (int i = 0; i < 300; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			for (String n : NEW_GENES) g = g.with(n, Layouts.COTTAGE.defaultSpec().gene(n).orElseThrow().defaultValue());
			Genome old = g;
			for (String n : NEW_GENES) old = old.without(n);
			Site site = LayoutChecksTest.randomSite(r);
			RoleGrid a = Layouts.COTTAGE.build(g, site).grid(), b = Layouts.COTTAGE.build(old, site).grid();
			assertEquals(a, b, "#" + i);
			Map<BuildingRole, Integer> c = count(a);
			assertEquals(0, furniture(a));
			assertNull(c.get(BuildingRole.FLOOR_ACCENT));
			assertNull(c.get(BuildingRole.CARPET));
		}
	}

	/** T112：部屋の数のとおりに仕切りが入り、どの部屋にも行ける。狭ければ部屋の数を減らす。 */
	@Test
	void partitionsSplitTheFloorAndKeepItReachable() {
		for (int rooms = 2; rooms <= 4; rooms++) {
			for (int dir = 0; dir <= 1; dir++) {
				Layout l = Layouts.COTTAGE.build(cottage(Map.of("rooms", rooms, "partition_dir", dir)), SITE);
				assertChecks(l, "rooms=" + rooms + " dir=" + dir);
				assertFalse(l.fixes().contains(Interior.FIX_ROOMS), "rooms=" + rooms + " dir=" + dir + " " + l.fixes());
				// 仕切りの壁が中にある（本体の外の壁より多い）
				int walls = count(l.grid()).getOrDefault(BuildingRole.WALL, 0);
				int base = count(Layouts.COTTAGE.build(cottage(Map.of()), SITE).grid()).getOrDefault(BuildingRole.WALL, 0);
				assertTrue(walls > base, "rooms=" + rooms + " walls " + walls + " <= " + base);
			}
		}
		// 幅 7・奥行き 7 の家には仕切りが入らない（中の広さ 5 で、3 と 3 に分けられない）
		Layout small = Layouts.COTTAGE.build(cottage(Map.of("width", 7, "depth", 7, "rooms", 4)), new Site(11, 11, 20));
		assertTrue(small.fixes().contains(Interior.FIX_ROOMS));
		assertChecks(small, "small");
	}

	/** T113：段階が上がるほど家具が増え、どの段階でも確かめが通る（扉・階段の前をふさがない）。 */
	@Test
	void furnitureGrowsWithTheLevel() {
		int last = -1;
		for (int level = 0; level <= 3; level++) {
			Layout l = Layouts.COTTAGE.build(cottage(Map.of("interior_level", level, "rooms", 2)), SITE);
			assertChecks(l, "level=" + level);
			int n = furniture(l.grid());
			if (level == 0) assertEquals(0, n);
			else assertTrue(n > last, "level " + level + ": " + n + " <= " + last);
			last = n;
		}
		Map<BuildingRole, Integer> c = count(Layouts.COTTAGE.build(cottage(Map.of("interior_level", 2)), SITE).grid());
		assertEquals(1, c.getOrDefault(BuildingRole.FURN_BED_HEAD, 0), "最低限のベッド");
		assertEquals(1, c.getOrDefault(BuildingRole.FURN_BED_FOOT, 0));
		assertTrue(c.getOrDefault(BuildingRole.FURN_CRAFTING, 0) >= 1);
		assertTrue(c.getOrDefault(BuildingRole.FURN_CHEST, 0) >= 1);
	}

	/** T114：床の模様と中の明かり。 */
	@Test
	void floorPatternsAndLights() {
		assertTrue(count(Layouts.COTTAGE.build(cottage(Map.of("floor_pattern", 1)), SITE).grid()).getOrDefault(BuildingRole.FLOOR_ACCENT, 0) > 10);
		assertTrue(count(Layouts.COTTAGE.build(cottage(Map.of("floor_pattern", 2)), SITE).grid()).getOrDefault(BuildingRole.FLOOR_ACCENT, 0) > 10);
		assertTrue(count(Layouts.COTTAGE.build(cottage(Map.of("floor_pattern", 3)), SITE).grid()).getOrDefault(BuildingRole.CARPET, 0) > 10);
		Map<Integer, BuildingRole> light = Map.of(1, BuildingRole.DECOR_LAMP_HANGING, 2, BuildingRole.DECOR_LIGHT, 3, BuildingRole.DECOR_LAMP);
		for (int v = 1; v <= 3; v++) {
			Layout l = Layouts.COTTAGE.build(cottage(Map.of("inner_light", v, "rooms", 3)), SITE);
			assertChecks(l, "light=" + v);
			int base = count(Layouts.COTTAGE.build(cottage(Map.of("rooms", 3)), SITE).grid()).getOrDefault(light.get(v), 0);
			// 2つの階の3部屋ずつに、1つずつ
			assertTrue(count(l.grid()).getOrDefault(light.get(v), 0) - base >= 6, "light=" + v);
		}
	}

	/** T115：折り返し階段。入る家では折り返しになり、2階へ行ける。入らなければまっすぐかはしご。 */
	@Test
	void switchbackStairs() {
		Map<String, Integer> genes = new HashMap<>(Map.of("stair_shape", 1));
		HousePlan p = HousePlan.fromGenome(cottage(genes), SITE, MaterialLookup.NONE);
		HouseLayout.SHAPE_RULES.apply(p);
		p.placeOpenings();
		HouseLayout.DETAIL_RULES.apply(p);
		assertTrue(p.switchback);
		Layout l = Layouts.COTTAGE.build(cottage(genes), SITE);
		assertChecks(l, "switchback");
		assertNotEquals(Layouts.COTTAGE.build(cottage(Map.of()), SITE).grid(), l.grid());
		// 2階の部屋に、扉から歩いて行ける
		assertTrue(new Reachable(l.start(), List.of(l.rooms().get(1)), 2, 3).check(l.grid()).isEmpty());
		// 幅 5 には入らない：はしご
		HousePlan narrow = HousePlan.fromGenome(cottage(Map.of("stair_shape", 1, "width", 5)), new Site(11, 17, 24), MaterialLookup.NONE);
		HouseLayout.SHAPE_RULES.apply(narrow);
		narrow.placeOpenings();
		HouseLayout.DETAIL_RULES.apply(narrow);
		assertFalse(narrow.switchback);
	}

	/** 乱数の小屋に内装・部屋割りを付けても、確かめがすべて通る。 */
	@Test
	void randomInteriorsPassTheChecks() {
		SplittableRandom r = new SplittableRandom(114);
		for (int i = 0; i < 2000; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("interior_level", 1 + r.nextInt(3))
					.with("rooms", 1 + r.nextInt(4)).with("inner_light", r.nextInt(4)).with("floor_pattern", r.nextInt(4))
					.with("stair_shape", r.nextInt(2));
			Site site = LayoutChecksTest.randomSite(r);
			Layout l = Layouts.COTTAGE.build(g, site);
			List<Problem> problems = BuildingChecks.of(l).check(l.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + g + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
		}
	}
}
