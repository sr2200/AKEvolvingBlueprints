package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T61：村の区画図（R55、design.md 2.17）。 */
class VillagePlanTest {
	static final VillageLayout V = Layouts.VILLAGE;

	static List<Layout> members(SplittableRandom r) {
		List<LayoutBuilder> kinds = List.of(Layouts.COTTAGE, Layouts.TOWER, Layouts.WELL, Layouts.STALL, Presets.SHOP, Layouts.BARN);
		List<Layout> out = new ArrayList<>();
		int n = 1 + r.nextInt(VillageLayout.MEMBER_SLOTS);
		for (int i = 0; i < n; i++) {
			LayoutBuilder b = kinds.get(r.nextInt(kinds.size()));
			Site s = b.minSite();
			Site site = new Site(Math.max(s.width(), 7 + r.nextInt(7)), Math.max(s.depth(), 7 + r.nextInt(7)), Math.max(s.height(), 12));
			out.add(b.build(LayoutChecksTest.randomGenome(b.defaultSpec(), r), site));
		}
		return out;
	}

	@Test
	void everyBuildingIsReachableFromTheRoadAndNothingOverlaps() {
		SplittableRandom r = new SplittableRandom(2100);
		for (int i = 0; i < 200; i++) {
			List<Layout> ms = members(r);
			Genome g = LayoutChecksTest.randomGenome(V.defaultSpec(), r);
			Site site = new Site(25 + r.nextInt(24), 25 + r.nextInt(24), 16);
			VillageLayout.Result res = V.plan(g, site, MaterialLookup.NONE, ms);
			Layout l = res.layout();
			assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty(), "道から扉の前へ " + i + " " + BuildingChecks.of(l).check(l.grid()));
			assertTrue(res.placed() > 0 || l.fixes().contains("fit_site"), "入らない時は直した印 " + i);
			// 建物のマスの数は、置いた建物のマスの数の合計（重なっていない）
			int[] cells = new int[VillageLayout.MEMBER_SLOTS];
			l.grid().forEach((x, y, z, c) -> {
				if (c.role() instanceof MemberRole m) cells[m.member()]++;
			});
			assertEquals(res.placed() > 0, Arrays.stream(cells).sum() > 0, "置けた建物だけマスがある " + i);
		}
	}

	@Test
	void sameGenesAndBlueprintsGiveTheSameGrid() {
		SplittableRandom r = new SplittableRandom(2110);
		List<Layout> ms = members(r);
		Genome g = LayoutChecksTest.randomGenome(V.defaultSpec(), r);
		Site site = new Site(31, 31, 16);
		assertEquals(V.build(g, site, MaterialLookup.NONE, ms).grid(), V.build(g, site, MaterialLookup.NONE, ms).grid());
	}

	@Test
	void buildingsThatDoNotFitAreLeftOut() {
		Layout house = Layouts.COTTAGE.build(Layouts.COTTAGE.defaultSpec().defaults(), new Site(11, 11, 12));
		Genome many = V.defaultSpec().defaults().with("house_count", VillageLayout.MAX_COUNT).with("spacing", 3);
		VillageLayout.Result small = V.plan(many, new Site(15, 15, 16), MaterialLookup.NONE, List.of(house));
		assertTrue(small.placed() < VillageLayout.MAX_COUNT);
		assertTrue(small.layout().fixes().contains("fit_site"));
		VillageLayout.Result big = V.plan(V.defaultSpec().defaults(), new Site(48, 48, 16), MaterialLookup.NONE, List.of(house));
		assertEquals(4, big.placed(), "既定は 4つ");
		assertTrue(big.layout().fixes().isEmpty());
	}

	@Test
	void withoutBlueprintsOnlyTheRoadIsBuilt() {
		Layout l = V.build(V.defaultSpec().defaults(), new Site(31, 31, 16));
		assertTrue(l.rooms().isEmpty());
		assertTrue(l.fixes().isEmpty());
		assertTrue(JapaneseKindsTest.count(l.grid(), BuildingRole.PATH) > 0);
	}

	@Test
	void eachArrangementPlacesBuildingsFacingTheRoad() {
		Layout house = Layouts.COTTAGE.build(Layouts.COTTAGE.defaultSpec().defaults(), new Site(9, 9, 12));
		for (int a = 0; a < 3; a++) {
			for (int plaza = 0; plaza < 3; plaza++) {
				Genome g = V.defaultSpec().defaults().with("arrangement", a).with("plaza", plaza);
				VillageLayout.Result res = V.plan(g, new Site(41, 41, 16), MaterialLookup.NONE, List.of(house));
				Layout l = res.layout();
				assertEquals(4, res.placed(), "並べ方 " + a);
				assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty(), "並べ方 " + a);
				RoleGrid grid = l.grid();
				int doors = JapaneseKindsTest.count(grid, BuildingRole.DOOR_LOWER);
				assertEquals(0, doors, "建物のマスは包む");
			}
		}
	}
}
