package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** T116：斜面に合わせる（R118）。伸ばす深さ・高床の柱・広げた格子。 */
class GroundFillTest {
	/** 5×5 の敷地。地面の段は土台、上に壁を1段。 */
	private static RoleGrid house() {
		RoleGrid g = new RoleGrid(5, 3, 5, BuildingRole.AIR);
		for (int x = 0; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				g.set(x, 0, z, Cell.of(BuildingRole.FOUNDATION));
				if (x == 0 || z == 0 || x == 4 || z == 4) g.set(x, 1, z, Cell.of(BuildingRole.WALL));
			}
		}
		g.set(0, 0, 0, Cell.of(BuildingRole.FRAME));
		return g;
	}

	/** 東へ下る坂：x の列ごとに地面が x 段下がる。 */
	private static final GroundFill.Open SLOPE = (x, depth, z) -> depth <= x;

	@Test
	void depthFollowsTerrainAndLimit() {
		RoleGrid g = house();
		int[] d = GroundFill.depths(g, SLOPE, 16, false);
		for (int x = 0; x < 5; x++) {
			for (int z = 0; z < 5; z++) assertEquals(x, d[z * 5 + x], x + "," + z);
		}
		int[] limited = GroundFill.depths(g, SLOPE, 2, false);
		assertEquals(2, GroundFill.max(limited));
		assertEquals(1, limited[1]);
		assertEquals(0, GroundFill.max(GroundFill.depths(g, SLOPE, 0, false)), "設定 0 で伸ばさない");
		assertEquals(0, GroundFill.max(GroundFill.depths(g, (x, depth, z) -> false, 16, false)), "平らな所では伸ばさない");
	}

	@Test
	void emptyColumnsAreNotFilled() {
		RoleGrid g = house();
		g.set(2, 0, 2, Cell.of(BuildingRole.AIR));
		int[] d = GroundFill.depths(g, (x, depth, z) -> true, 4, false);
		assertEquals(0, d[2 * 5 + 2]);
		assertEquals(4, d[0]);
	}

	@Test
	void stiltsOnlyOnPosts() {
		RoleGrid g = house();
		int[] d = GroundFill.depths(g, (x, depth, z) -> true, 3, true);
		for (int x = 0; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				boolean edge = x == 0 || z == 0 || x == 4 || z == 4;
				boolean corner = (x == 0 || x == 4) && (z == 0 || z == 4);
				int v = d[z * 5 + x];
				if (!edge) assertEquals(0, v, "中は柱にしない " + x + "," + z);
				else if (corner) assertEquals(3, v, "角は柱 " + x + "," + z);
				else assertEquals((x + z) % 3 == 0 ? 3 : 0, v, x + "," + z);
			}
		}
	}

	@Test
	void extendGrowsDownward() {
		RoleGrid g = house();
		int[] d = GroundFill.depths(g, SLOPE, 16, false);
		RoleGrid out = GroundFill.extend(g, d, false);
		assertEquals(5, out.width());
		assertEquals(5, out.depth());
		assertEquals(g.height() + 4, out.height());
		// 上の段は元のまま
		g.forEach((x, y, z, c) -> assertEquals(c, out.get(x, y + 4, z)));
		// x = 3 の列は下へ 3 段の土台、その下は触らない
		for (int k = 1; k <= 3; k++) assertEquals(BuildingRole.FOUNDATION, out.role(3, 4 - k, 1));
		assertEquals(BuildingRole.KEEP, out.role(3, 0, 1));
		assertEquals(BuildingRole.KEEP, out.role(0, 3, 0), "伸ばさない列は触らない");
		// 柱の列は柱を伸ばす、高床なら柱
		RoleGrid all = GroundFill.extend(g, GroundFill.depths(g, (x, depth, z) -> true, 2, true), true);
		assertEquals(BuildingRole.FRAME, all.role(0, 0, 0));
		assertEquals(BuildingRole.FRAME, all.role(4, 0, 4));
		assertSame(g, GroundFill.extend(g, new int[25], false), "伸ばさない時は同じ格子");
	}
}
