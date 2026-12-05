package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** T44：細かい形（R47、design.md 2.15）。 */
class DetailTest {
	static final Site SITE = new Site(13, 13, 20);

	static Map<String, Integer> house(int detail) {
		return new HashMap<>(Map.of("width", 9, "depth", 7, "floors", 2, "eaves", 1, "foundation", 1, "roof_shape", 1, "detail", detail));
	}

	static int count(RoleGrid g, BuildingRole role) {
		int n = 0;
		for (int x = 0; x < g.width(); x++)
			for (int y = 0; y < g.height(); y++)
				for (int z = 0; z < g.depth(); z++) if (g.role(x, y, z) == role) n++;
		return n;
	}

	@Test
	void levelsAddSillsThenBracketsAndPostBases() {
		RoleGrid none = Layouts.COTTAGE.build(Genome.of(house(0)), SITE).grid();
		RoleGrid some = Layouts.COTTAGE.build(Genome.of(house(1)), SITE).grid();
		RoleGrid many = Layouts.COTTAGE.build(Genome.of(house(2)), SITE).grid();
		assertEquals(0, count(none, BuildingRole.DECOR_SILL));
		assertTrue(count(some, BuildingRole.DECOR_SILL) > 0);
		assertEquals(0, count(some, BuildingRole.DECOR_POST_BASE));
		assertEquals(8, count(many, BuildingRole.DECOR_POST_BASE), "四隅の外の2面");
		assertEquals(count(none, BuildingRole.BRACKET) + 8, count(many, BuildingRole.BRACKET), "寄棟は四隅の外の2面に軒の下の飾り");

		Map<String, Integer> flat = house(2);
		flat.put("roof_shape", 3);
		assertEquals(0, count(Layouts.COTTAGE.build(Genome.of(flat), SITE).grid(), BuildingRole.BRACKET), "軒が無ければ付けない");
	}

	@Test
	void sillsSitUnderWindowsOutside() {
		HousePlan p = Layouts.COTTAGE.plan(Genome.of(house(1)), SITE, MaterialLookup.NONE, new ArrayList<>());
		RoleGrid g = Layouts.COTTAGE.build(Genome.of(house(1)), SITE).grid();
		for (Window w : p.windows) {
			if (w.wall != HousePlan.Wall.BACK) continue;
			for (int a = w.along; a <= w.end(); a++) {
				assertEquals(BuildingRole.DECOR_SILL, g.role(p.x0() + a, HouseLayout.windowBottom(p, w) - 1, p.z0() - 1), "窓の下の外");
			}
		}
		Map<String, Integer> boxes = house(1);
		boxes.put("window_boxes", 1);
		HousePlan q = Layouts.COTTAGE.plan(Genome.of(boxes), SITE, MaterialLookup.NONE, new ArrayList<>());
		RoleGrid gb = Layouts.COTTAGE.build(Genome.of(boxes), SITE).grid();
		for (Window w : q.windows) {
			if (w.wall != HousePlan.Wall.FRONT) continue;
			assertNotEquals(BuildingRole.DECOR_SILL, gb.role(q.x0() + w.along, HouseLayout.windowBottom(q, w) - 1, HouseLayout.frontZ(q, w) + 1), "植木箱の窓には付けない");
		}
	}
}
