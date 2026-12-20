package com.akf.blueprints.core.build;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import org.junit.jupiter.api.Test;

/** T118：改築の重ね方（R120、design.md 2.33）。足す所・壊す所だけが残り、前の部屋の中とそのままの所は数えない。 */
class RenovationTest {
	private static final java.util.function.BiPredicate<Cell, Cell> SAME_ROLE = (a, b) -> a.role() == b.role();

	private static RoleGrid grid(int w, int h, int d, BuildingRole fill) {
		return new RoleGrid(w, h, d, fill);
	}

	@Test
	void cellRules() {
		Cell wall = Cell.of(BuildingRole.WALL), roof = Cell.of(BuildingRole.ROOF), air = Cell.of(BuildingRole.AIR), keep = Cell.of(BuildingRole.KEEP);
		assertEquals(BuildingRole.KEEP, Renovation.cell(wall, wall, SAME_ROLE).role(), "同じブロックは数えない");
		assertEquals(BuildingRole.ROOF, Renovation.cell(roof, wall, SAME_ROLE).role(), "置きかえる");
		assertEquals(BuildingRole.WALL, Renovation.cell(wall, null, SAME_ROLE).role(), "足す");
		assertEquals(BuildingRole.AIR, Renovation.cell(air, wall, SAME_ROLE).role(), "壊す");
		assertEquals(BuildingRole.KEEP, Renovation.cell(air, air, SAME_ROLE).role(), "前の部屋の中は触らない");
		assertEquals(BuildingRole.AIR, Renovation.cell(air, keep, SAME_ROLE).role(), "広げた所の空気はふつうと同じ");
		assertEquals(BuildingRole.AIR, Renovation.cell(keep, wall, SAME_ROLE).role(), "前にだけある所は壊す");
		assertEquals(BuildingRole.AIR, Renovation.cell(null, wall, SAME_ROLE).role(), "新しい格子の外でも壊す");
		assertEquals(BuildingRole.KEEP, Renovation.cell(keep, air, SAME_ROLE).role());
		assertEquals(BuildingRole.KEEP, Renovation.cell(null, null, SAME_ROLE).role());
	}

	@Test
	void mergeCoversBothAndKeepsOffsets() {
		// 前：3×2×3 の壁。新しい：東へ 2 ずれた 3×3×3 の屋根
		RoleGrid before = grid(3, 2, 3, BuildingRole.WALL);
		RoleGrid after = grid(3, 3, 3, BuildingRole.ROOF);
		Renovation.Merged m = Renovation.merge(before, new Pos(10, 64, 5), after, new Pos(12, 64, 5), SAME_ROLE);
		assertEquals(new Pos(10, 64, 5), m.origin());
		assertEquals(5, m.grid().width());
		assertEquals(3, m.grid().height());
		assertEquals(3, m.grid().depth());
		assertEquals(BuildingRole.AIR, m.grid().role(0, 0, 0), "前にだけある所");
		assertEquals(BuildingRole.ROOF, m.grid().role(2, 0, 0), "重なる所は新しいブロック");
		assertEquals(BuildingRole.ROOF, m.grid().role(4, 2, 2), "新しいだけの所");
		assertEquals(BuildingRole.KEEP, m.grid().role(0, 2, 0), "どちらにも無い所");
	}

	@Test
	void sameBuildingLeavesNothingToDo() {
		RoleGrid g = grid(5, 4, 5, BuildingRole.WALL);
		g.set(2, 1, 2, BuildingRole.AIR);
		Renovation.Merged m = Renovation.merge(g, new Pos(0, 0, 0), g, new Pos(0, 0, 0), SAME_ROLE);
		int[] counted = {0};
		m.grid().forEach((x, y, z, c) -> {
			if (c.role() != BuildingRole.KEEP) counted[0]++;
		});
		assertEquals(0, counted[0]);
	}
}
