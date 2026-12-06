package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T59：層を重ねる作りと石垣（段階12f。design.md 2.17「種類を増やす土台」）。 */
class TieredLayoutTest {
	static final TieredLayout TIERED = Layouts.TIERED;
	static final Site MAX = new Site(25, 25, 48);

	@Test
	void everyTieredBuildingPassesTheChecks() {
		SplittableRandom r = new SplittableRandom(1201);
		Site min = TIERED.minSite();
		for (int i = 0; i < LayoutChecksTest.COUNT; i++) {
			Genome genome = LayoutChecksTest.randomGenome(TIERED.defaultSpec(), r);
			Site site = new Site(r.nextInt(min.width(), MAX.width() + 1), r.nextInt(min.depth(), MAX.depth() + 1), r.nextInt(min.height(), MAX.height() + 1));
			Layout layout = TIERED.build(genome, site);
			List<Problem> problems = BuildingChecks.of(layout).check(layout.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + genome + " fixes=" + layout.fixes() + "\n" + problems + "\n" + GridDump.dump(layout.grid()));
		}
	}

	@Test
	void sameGenomeSameGrid() {
		Genome g = TIERED.defaultSpec().defaults().with("tier_count", 5).with("stone_base", 3);
		Site site = new Site(25, 25, 48);
		assertEquals(TIERED.build(g, site).grid(), TIERED.build(g, site).grid());
	}

	@Test
	void upperTiersAreNarrowerAndEachHasARoofAround() {
		Genome g = TIERED.defaultSpec().defaults().with("size", 11).with("tier_count", 4).with("tier_shrink", 1).with("eaves", 1);
		Site site = new Site(25, 25, 48);
		List<String> fixes = new ArrayList<>();
		TieredLayout.Plan p = TIERED.plan(g, site, MaterialLookup.NONE, fixes);
		assertEquals(List.of(), fixes);
		RoleGrid grid = TIERED.build(g, site).grid();
		int cx = 12, cz = 12;
		for (int t = 0; t < p.tiers; t++) {
			int h = p.side(t) / 2, wallY = p.floorY(t) + p.tierHeight;
			assertEquals(BuildingRole.FRAME, grid.role(cx - h, wallY, cz - h), "層 " + t + " の角の柱");
			assertTrue(((BuildingRole) grid.role(cx - h - 1, wallY, cz - h)).open(), "層 " + t + " の外は空き");
			if (t > 0) assertEquals(p.side(t - 1) - 2, p.side(t), "上の層ほど細い");
			// 層の上のまわりに屋根が張り出す（壁の外1マス、屋根の下の段の高さ）
			int base = p.floorY(t) + p.tierHeight + 1;
			BuildingRole eave = (BuildingRole) grid.role(cx, base, cz + h + 1);
			assertTrue(eave == BuildingRole.ROOF || eave == BuildingRole.ROOF_EDGE || eave == BuildingRole.ROOF_TOP, "層 " + t + " の軒: " + eave);
		}
	}

	@Test
	void stoneBaseIsWideAtTheBottomWithStairs() {
		Genome g = TIERED.defaultSpec().defaults().with("size", 7).with("tier_count", 2).with("stone_base", 3);
		Site site = new Site(25, 25, 48);
		List<String> fixes = new ArrayList<>();
		TieredLayout.Plan p = TIERED.plan(g, site, MaterialLookup.NONE, fixes);
		assertEquals(3, p.stoneBase);
		RoleGrid grid = TIERED.build(g, site).grid();
		int cx = 12, cz = 12, top = p.platform() / 2;
		for (int k = 0; k <= 3; k++) {
			int half = top + 3 - k;
			assertEquals(BuildingRole.FOUNDATION, grid.role(cx - half, k, cz), "段 " + k + " の西のはし");
			assertTrue(((BuildingRole) grid.role(cx - half - 1, k, cz)).open(), "段 " + k + " の外");
			if (k > 0) assertEquals(BuildingRole.BASE_STAIR, grid.role(cx, k, cz + half), "正面の石の階段 " + k);
		}
		assertEquals(3, p.floorY(0), "いちばん下の層は石垣の上");
	}

	@Test
	void smallSitesDropTheStoneBaseThenTiers() {
		Genome g = TIERED.defaultSpec().defaults().with("size", 15).with("tier_count", 7).with("stone_base", 6).with("tier_height", 6);
		Layout l = TIERED.build(g, new Site(9, 9, 12));
		assertTrue(l.fixes().contains("fit_site"));
		assertTrue(l.fixes().contains("fit_height"));
		assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty());
	}
}
