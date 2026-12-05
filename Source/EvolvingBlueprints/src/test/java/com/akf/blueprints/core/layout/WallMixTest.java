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
				Genome g = b.defaultSpec().random(r);
				RoleGrid none = b.build(g.with(WallMix.GENE, 0), SITE).grid();
				assertEquals(0, count(none, BuildingRole.WALL_MIX));
				for (int mode = 1; mode <= 2; mode++) {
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
}
