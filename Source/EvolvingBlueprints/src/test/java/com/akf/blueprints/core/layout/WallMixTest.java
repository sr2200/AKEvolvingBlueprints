package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T38：壁に混ぜる（R42、design.md 2.14）。 */
class WallMixTest {
	static final Site SITE = new Site(11, 11, 16);

	static int count(RoleGrid g, BuildingRole role) {
		int n = 0;
		for (int x = 0; x < g.width(); x++)
			for (int y = 0; y < g.height(); y++)
				for (int z = 0; z < g.depth(); z++) if (g.role(x, y, z) == role) n++;
		return n;
	}

	@Test
	void zeroChangesNothingAndOnlyWallsChange() {
		SplittableRandom r = new SplittableRandom(31);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 200; i++) {
				Genome g = b.defaultSpec().random(r).with(Weathering.GENE, 0); // 古び具合は WeatheringTest で見る
				RoleGrid none = b.build(g.with(WallMix.GENE, 0), SITE).grid();
				assertEquals(0, count(none, BuildingRole.WALL_MIX));
				for (int mode = 1; mode <= 3; mode++) {
					RoleGrid mixed = b.build(g.with(WallMix.GENE, mode), SITE).grid();
					for (int x = 0; x < none.width(); x++)
						for (int y = 0; y < none.height(); y++)
							for (int z = 0; z < none.depth(); z++) {
								if (mixed.role(x, y, z) == BuildingRole.WALL_MIX) assertEquals(BuildingRole.WALL, none.role(x, y, z));
								else assertEquals(none.get(x, y, z), mixed.get(x, y, z), "混ぜる所のほかは変わらない");
							}
					assertEquals(mixed, b.build(g.with(WallMix.GENE, mode), SITE).grid(), "同じ遺伝子なら同じ（R12）");
					Layout l = b.build(g.with(WallMix.GENE, mode), SITE);
					assertTrue(BuildingChecks.of(l).passes(l.grid()), "確かめが通る");
				}
			}
		}
	}

	@Test
	void speckleIsAboutAQuarterAndStripesEveryThirdRow() {
		SplittableRandom r = new SplittableRandom(32);
		long walls = 0, mixed = 0;
		for (int i = 0; i < 200; i++) {
			Genome g = Layouts.COTTAGE.defaultSpec().random(r);
			RoleGrid none = Layouts.COTTAGE.build(g.with(WallMix.GENE, 0), SITE).grid();
			RoleGrid speckle = Layouts.COTTAGE.build(g.with(WallMix.GENE, WallMix.SPECKLE), SITE).grid();
			walls += count(none, BuildingRole.WALL);
			mixed += count(speckle, BuildingRole.WALL_MIX);
			RoleGrid stripes = Layouts.COTTAGE.build(g.with(WallMix.GENE, WallMix.STRIPES), SITE).grid();
			for (int x = 0; x < stripes.width(); x++)
				for (int y = 0; y < stripes.height(); y++)
					for (int z = 0; z < stripes.depth(); z++)
						if (none.role(x, y, z) == BuildingRole.WALL)
							assertEquals(y % WallMix.STRIPE_EVERY == 1, stripes.role(x, y, z) == BuildingRole.WALL_MIX);
		}
		double ratio = (double) mixed / walls;
		assertTrue(ratio > 0.15 && ratio < 0.35, "まだらの割合 " + ratio);
	}

	/** T43：グラデーション（R46）。下の段ほど多く、5段目から上には無い。まだら・しまは前の数え方のまま。 */
	@Test
	void gradientFadesUpward() {
		int[] counts = new int[6];
		for (int row = 0; row < 6; row++)
			for (int x = 0; x < 400; x++) if (WallMix.mixed(WallMix.GRADIENT, x, row, 3, 11)) counts[row]++;
		assertEquals(240, counts[0], 40, "いちばん下は約 60%");
		assertTrue(counts[0] > counts[1] && counts[1] > counts[2] && counts[2] > counts[3], java.util.Arrays.toString(counts));
		assertEquals(0, counts[4]);
		assertEquals(0, counts[5]);
		assertFalse(WallMix.mixed(WallMix.GRADIENT, 0, -1, 0, 11), "土台には混ぜない");

		// 小屋：1階の壁の段からだけ混ざる（2階から上には無い）
		HousePlan p = HousePlan.fromGenome(Genome.of(java.util.Map.of("width", 9, "depth", 9, "floors", 2, "foundation", 1, WallMix.GENE, 3)),
				new Site(13, 13, 20), MaterialLookup.NONE);
		RoleGrid g = Layouts.COTTAGE.build(Genome.of(java.util.Map.of("width", 9, "depth", 9, "floors", 2, "foundation", 1, WallMix.GENE, 3)), new Site(13, 13, 20)).grid();
		int mixedUpstairs = 0, mixedDown = 0;
		for (int x = 0; x < g.width(); x++)
			for (int y = 0; y < g.height(); y++)
				for (int z = 0; z < g.depth(); z++) {
					if (g.role(x, y, z) != BuildingRole.WALL_MIX) continue;
					if (y > p.floorY(1)) mixedUpstairs++;
					else mixedDown++;
				}
		assertEquals(0, mixedUpstairs, "2階より上には混ぜない");
		assertTrue(mixedDown > 0);
	}
}
