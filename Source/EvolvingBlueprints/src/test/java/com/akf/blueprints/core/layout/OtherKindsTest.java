package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T60：そのほかの種類と納屋の囲い（段階12g。R61、design.md 2.17）。 */
class OtherKindsTest {
	static final Map<LayoutBuilder, Site> MAX = Map.of(
			Presets.WIZARD_TOWER, new Site(15, 15, 44),
			Presets.TREEHOUSE, new Site(15, 15, 24),
			Presets.HARBOR, new Site(21, 29, 16));

	@Test
	void everyOtherKindPassesTheChecks() {
		long seed = 1900;
		for (LayoutBuilder b : Presets.OTHER) {
			JapaneseKindsTest.MAX_EXTRA.put(b, MAX.get(b));
			JapaneseKindsTest.checkMany(b, seed++);
		}
	}

	@Test
	void sameGenomeSameGrid() {
		SplittableRandom r = new SplittableRandom(1910);
		for (LayoutBuilder b : Presets.OTHER) {
			Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			assertEquals(b.build(g, MAX.get(b)).grid(), b.build(g, MAX.get(b)).grid(), b.id());
		}
	}

	@Test
	void treehouseStandsOnATrunkAndHasALadder() {
		SplittableRandom r = new SplittableRandom(1920);
		for (int i = 0; i < 100; i++) {
			Layout l = Presets.TREEHOUSE.build(LayoutChecksTest.randomGenome(Presets.TREEHOUSE.defaultSpec(), r), new Site(13, 13, 18));
			assertTrue(JapaneseKindsTest.count(l.grid(), BuildingRole.TRUNK) >= 3, "幹");
			assertTrue(JapaneseKindsTest.count(l.grid(), BuildingRole.LADDER) >= 3, "はしご");
			assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty(), "はしごで床へ行ける");
		}
	}

	@Test
	void harborHasAPier() {
		Layout l = Presets.HARBOR.build(Presets.HARBOR.defaultSpec().defaults(), new Site(15, 17, 14));
		RoleGrid g = l.grid();
		int front = 0;
		for (int x = 0; x < g.width(); x++) for (int y = 0; y < g.height(); y++) if (g.role(x, y, g.depth() - 1) == BuildingRole.FLOOR) front++;
		assertEquals(HarborLayout.PIER_WIDTH, front, "敷地の手前の端まで桟橋");
	}

	@Test
	void barnPensAddFencesAndZeroKeepsTheOldGrid() {
		Genome old = Layouts.BARN.defaultSpec().defaults();
		assertEquals(0, old.get("pens", -1));
		Site site = new Site(21, 15, 12);
		int fences0 = JapaneseKindsTest.count(Layouts.BARN.build(old, site).grid(), BuildingRole.FENCE);
		for (int pens = 1; pens <= 2; pens++) {
			Layout l = Layouts.BARN.build(old.with("pens", pens), site);
			assertTrue(JapaneseKindsTest.count(l.grid(), BuildingRole.FENCE) > fences0 + 8 * pens, "囲い " + pens);
			assertEquals(pens, JapaneseKindsTest.count(l.grid(), BuildingRole.FENCE_GATE) - JapaneseKindsTest.count(Layouts.BARN.build(old, site).grid(), BuildingRole.FENCE_GATE));
			assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty());
		}
		// 狭い敷地では囲いを付けない
		assertTrue(Layouts.BARN.build(old.with("pens", 2), new Site(13, 15, 12)).fixes().contains("fit_site"));
	}

	@Test
	void cottageCanHaveAToriiOrAStoneLanternInTheYard() {
		Site site = new Site(25, 25, 14);
		Genome house = Layouts.COTTAGE.defaultSpec().defaults();
		Layout none = Layouts.COTTAGE.build(house, site);
		for (int kind : new int[] {8, 9}) {
			Layout l = Layouts.COTTAGE.build(house.with("attach_kind", kind), site);
			assertNotEquals(none.grid(), l.grid(), "庭に置く " + kind);
			assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty());
		}
		assertTrue(JapaneseKindsTest.count(Layouts.COTTAGE.build(house.with("attach_kind", 9), site).grid(), BuildingRole.DECOR_LAMP) >= 1, "石灯籠の明かり");
	}
}
