package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.EnumSet;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T36：古び具合（R37、design.md 2.13）。 */
class WeatheringTest {
	static final Site SITE = new Site(13, 13, 20);
	static final Set<BuildingRole> AGEABLE = EnumSet.of(BuildingRole.WALL, BuildingRole.WALL_MIX, BuildingRole.FOUNDATION, BuildingRole.ACCENT);

	@Test
	void zeroAgesNothingAndOnlyAgeableRolesAge() {
		SplittableRandom r = new SplittableRandom(37);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 200; i++) {
				Genome g = b.defaultSpec().random(r);
				RoleGrid fresh = b.build(g.with(Weathering.GENE, 0), SITE).grid();
				for (int level = 1; level <= 2; level++) {
					RoleGrid aged = b.build(g.with(Weathering.GENE, level), SITE).grid();
					assertEquals(aged, b.build(g.with(Weathering.GENE, level), SITE).grid(), "同じ遺伝子なら同じマス");
					for (int x = 0; x < fresh.width(); x++)
						for (int y = 0; y < fresh.height(); y++)
							for (int z = 0; z < fresh.depth(); z++) {
								BuildingRole before = (BuildingRole) fresh.role(x, y, z), after = (BuildingRole) aged.role(x, y, z);
								assertNotEquals(BuildingRole.WALL_AGED, before, "0 なら古びない");
								if (after != before) {
									assertTrue(AGEABLE.contains(before), "古びるのは壁・土台・差し色だけ: " + before);
									assertEquals(before.aged(), after);
									assertEquals(before.materialGene(), after.materialGene(), "材料は同じ");
								}
							}
				}
			}
		}
	}

	@Test
	void ratesRoughlyMatchAndLowerRowsAgeMore() {
		int top = 19;
		for (int level = 1; level <= 2; level++) {
			int aged = 0, n = 0, low = 0, lowN = 0, high = 0, highN = 0;
			for (int y = 0; y <= top; y++) {
				for (int x = 0; x < 200; x++) {
					boolean a = Weathering.isAged(WallMix.hash(x, y, 0, 99), y, top + 1, level, false);
					n++;
					if (a) aged++;
					if (y < 5) { lowN++; if (a) low++; }
					if (y > top - 5) { highN++; if (a) high++; }
				}
			}
			int pct = aged * 100 / n;
			if (level == 1) assertTrue(pct >= 10 && pct <= 20, "1 で約 15%: " + pct);
			else assertTrue(pct >= 25 && pct <= 45, "2 で約 35%: " + pct);
			assertTrue(low * highN > 2 * high * lowN, "下の段ほど多い: " + low + "/" + lowN + " " + high + "/" + highN);
		}
		assertFalse(Weathering.isAged(0, 0, 20, 0, true));
	}
}
