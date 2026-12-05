package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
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

	/** T35：R36 で足した形の高さの表。 */
	@Test
	void hipGableIsAHipBelowAndAGableAbove() {
		int[][] lv = Roof.levels(RoofShape.HIP_GABLE, 13, 9, 1, true);
		// 棟と直角の幅 9 → 半分 5 → 棟のはしから 3 マス入った所で切妻になる
		int[] end = new int[9], gable = new int[9];
		for (int j = 0; j < 9; j++) {
			end[j] = lv[2][j];
			gable[j] = lv[3][j];
		}
		assertArrayEquals(new int[]{0, 1, 2, 2, 2, 2, 2, 1, 0}, end, "はしの近くは寄棟");
		assertArrayEquals(new int[]{0, 1, 2, 3, 4, 3, 2, 1, 0}, gable, "切妻の所");
		RoleGrid g = new RoleGrid(13, 8, 9, BuildingRole.KEEP);
		Roof.place(g, 0, 0, lv, 1, RoofShape.HIP_GABLE);
		assertEquals(BuildingRole.WALL, g.role(3, 4, 4), "切妻の三角の段の差は壁で埋める");
	}

	@Test
	void mansardIsAGambrelOnAllSides() {
		int[][] lv = Roof.levels(RoofShape.MANSARD, 9, 9, 1, true);
		assertArrayEquals(new int[]{0, 2, 4, 5, 6, 5, 4, 2, 0}, lv[4]);
		assertEquals(lv[4][2], lv[2][4], "4方向とも同じ");
	}

	@Test
	void sawtoothRepeatsAShedAndGlazesTheDrop() {
		int[][] lv = Roof.levels(RoofShape.SAWTOOTH, 12, 5, 1, true);
		int[] row = new int[12];
		for (int i = 0; i < 12; i++) row[i] = lv[i][2];
		assertArrayEquals(new int[]{0, 1, 2, 3, 0, 1, 2, 3, 0, 1, 2, 3}, row);
		RoleGrid g = new RoleGrid(12, 6, 5, BuildingRole.KEEP);
		Roof.place(g, 0, 0, lv, 1, RoofShape.SAWTOOTH);
		assertEquals(Cell.of(BuildingRole.WINDOW, Dir.EAST), g.get(3, 2, 2), "落ちる面は低い方を向いた窓");
		assertArrayEquals(Roof.levels(RoofShape.SHED, 7, 5, 1, true), Roof.levels(RoofShape.SAWTOOTH, 7, 5, 1, true), "短ければ片流れ");
	}

	@Test
	void curvedFlattensTheEaves() {
		int[][] lv = Roof.levels(RoofShape.CURVED, 3, 9, 1, true);
		assertArrayEquals(new int[]{0, 0, 1, 2, 3, 2, 1, 0, 0}, lv[1]);
		assertEquals(BuildingRole.ROOF_EDGE, Roof.cell(lv, 1, 0, 3).role(), "軒先はハーフブロック");
		assertEquals(Cell.of(BuildingRole.ROOF, Dir.SOUTH), Roof.cell(lv, 1, 1, 3), "その内は階段");
	}

	@Test
	void domeFollowsACircle() {
		int[][] lv = Roof.levels(RoofShape.DOME, 9, 9, 3, true);
		assertArrayEquals(new int[]{0, 2, 3, 3, 4, 3, 3, 2, 0}, lv[4], "r = 4。傾きは使わない");
		assertEquals(Cell.of(BuildingRole.ROOF_TOP), Roof.cell(lv, 4, 4, 4));
	}

	@Test
	void flatLeanToIsSlabs() {
		int[][] lv = Roof.leanTo(3, 4, Dir.EAST, 1, 0);
		assertEquals(0, Roof.max(lv));
		assertEquals(BuildingRole.ROOF_EDGE, Roof.cell(lv, 1, 1, 0).role());
	}
}
