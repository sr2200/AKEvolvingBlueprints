package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import org.junit.jupiter.api.Test;

/** 屋根の高さの表と、マスの形（階段の向き・角）。 */
class RoofTest {
	@Test
	void gableRisesToTheRidge() {
		int[][] lv = Roof.levels(RoofShape.GABLE, 3, 5, 1, true);
		assertArrayEquals(new int[]{0, 1, 2, 1, 0}, lv[1]);
		assertEquals(Cell.of(BuildingRole.ROOF, Dir.SOUTH), Roof.cell(lv, 1, 0, 2), "北のふちの階段は南（高い方）を向く");
		assertEquals(Cell.of(BuildingRole.ROOF_TOP), Roof.cell(lv, 1, 2, 2));
	}

	@Test
	void gentlePitchAlternatesSlabsAndStairs() {
		int[][] lv = Roof.levels(RoofShape.GABLE, 1, 8, 2, true);
		assertArrayEquals(new int[]{0, 0, 1, 1, 1, 1, 0, 0}, lv[0]);
		assertEquals(BuildingRole.ROOF_EDGE, Roof.cell(lv, 0, 0, 1).role());
		assertEquals(BuildingRole.ROOF, Roof.cell(lv, 0, 1, 1).role());
	}

	@Test
	void hipCornersAreOuterStairs() {
		int[][] lv = Roof.levels(RoofShape.HIP, 5, 5, 1, true);
		assertEquals(new Cell(BuildingRole.ROOF, Dir.SOUTH, Corner.OUTER_LEFT), Roof.cell(lv, 0, 0, 2), "北西の角：南東だけ高い。南を向くと東が左");
		assertEquals(Cell.of(BuildingRole.ROOF_TOP), Roof.cell(lv, 2, 2, 2));
	}

	@Test
	void flatLeanToIsSlabs() {
		int[][] lv = Roof.leanTo(3, 4, Dir.EAST, 1, 0);
		assertEquals(0, Roof.max(lv));
		assertEquals(BuildingRole.ROOF_EDGE, Roof.cell(lv, 1, 1, 0).role());
	}
}
