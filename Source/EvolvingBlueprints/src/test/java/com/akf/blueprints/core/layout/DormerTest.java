package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T76：出っ張るドーマー（R82、design.md 2.22）。 */
class DormerTest {
	private static final Site SITE = new Site(17, 15, 24);

	private static Genome cottage(int dormers, Integer style) {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 11, "depth", 9, "floors", 1, "roof_shape", 0, "ridge_dir", 0, "roof_pitch", 1,
				"dormers", dormers));
		if (style != null) m.put("dormer_style", style);
		Genome g = Layouts.COTTAGE.defaultSpec().defaults();
		for (Map.Entry<String, Integer> e : m.entrySet()) g = g.with(e.getKey(), e.getValue());
		return g;
	}

	/** 出っ張るドーマーの窓（前が空いていて、左右が壁、上の左右が真ん中へ上る屋根）の数。 */
	static int count(RoleGrid g) {
		int n = 0;
		for (int x = 1; x < g.width() - 1; x++) {
			for (int y = 0; y < g.height() - 1; y++) {
				for (int z = 0; z < g.depth() - 1; z++) {
					Cell c = g.get(x, y, z);
					if (c == null || c.role() != BuildingRole.WINDOW || c.facing() != Dir.SOUTH) continue;
					if (!((BuildingRole) g.role(x, y, z + 1)).open()) continue;
					if (g.role(x - 1, y, z) != BuildingRole.WALL || g.role(x + 1, y, z) != BuildingRole.WALL) continue;
					int top = y + 1;
					while (top < g.height() && g.role(x, top, z) == BuildingRole.WINDOW) top++;
					Cell l = g.get(x - 1, top, z), r = g.get(x + 1, top, z);
					if (l != null && l.role() == BuildingRole.ROOF && l.facing() == Dir.EAST && r != null && r.role() == BuildingRole.ROOF
							&& r.facing() == Dir.WEST) n++;
				}
			}
		}
		return n;
	}

	@Test
	void styleOneMakesDormersThatStickOut() {
		assertEquals(1, count(Layouts.COTTAGE.build(cottage(1, 1), SITE).grid()));
		assertEquals(2, count(Layouts.COTTAGE.build(cottage(2, 1), SITE).grid()));
		assertEquals(0, count(Layouts.COTTAGE.build(cottage(2, 0), SITE).grid()), "0 は前の形");
	}

	/** 前の版の設計図（dormer_style が無い）は、0 と同じ格子になる。 */
	@Test
	void oldBlueprintsKeepTheOldLook() {
		Genome old = cottage(2, null);
		Map<String, Integer> m = new HashMap<>(old.values());
		m.remove("dormer_style");
		Genome without = Genome.of(m);
		assertEquals(Layouts.COTTAGE.build(cottage(2, 0), SITE).grid(), Layouts.COTTAGE.build(without, SITE).grid());
	}

	/** 乱数の小屋に出っ張るドーマーを付けても、確かめがすべて通る。ドーマーの付く小屋が十分ある。 */
	@Test
	void randomCottagesWithDormersPassTheChecks() {
		SplittableRandom r = new SplittableRandom(82);
		int with = 0, total = 3000;
		for (int i = 0; i < total; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("dormers", 1 + r.nextInt(2)).with("dormer_style", 1);
			Site site = LayoutChecksTest.randomSite(r);
			Layout l = Layouts.COTTAGE.build(g, site);
			List<Problem> problems = BuildingChecks.of(l).check(l.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + g + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
			if (count(l.grid()) > 0) with++;
		}
		// 2026-12-18（段階23）：丸い屋根（ドーマーを付けない）と屋根の上限が増えたので、1/20 から 1/25 にした
		assertTrue(with >= total / 25, "ドーマーの付いた小屋 " + with);
	}
}
