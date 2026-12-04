package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import org.junit.jupiter.api.Test;

/** 役割の格子と向き。 */
class GridTest {
	@Test
	void directionsTurn() {
		assertEquals(Dir.EAST, Dir.NORTH.clockwise());
		assertEquals(Dir.WEST, Dir.NORTH.counterClockwise());
		assertEquals(Dir.SOUTH, Dir.NORTH.opposite());
		assertEquals(Corner.OUTER_LEFT, Corner.outer(Dir.NORTH, Dir.WEST));
		assertEquals(Corner.INNER_RIGHT, Corner.inner(Dir.NORTH, Dir.EAST));
	}

	@Test
	void clockwiseMovesTheNorthWestCornerToTheNorthEast() {
		// 幅 4・奥行き 2 の北西の角は、時計回りで幅 2・奥行き 4 の北東の角へ
		assertEquals(new Pos(1, 0, 0), Rotation.CLOCKWISE_90.apply(new Pos(0, 0, 0), 4, 2));
		assertEquals(new Pos(0, 0, 3), Rotation.COUNTERCLOCKWISE_90.apply(new Pos(0, 0, 0), 4, 2));
		assertEquals(Dir.EAST, Rotation.CLOCKWISE_90.apply(Dir.NORTH));
		assertEquals(Rotation.NONE, Rotation.CLOCKWISE_90.then(Rotation.COUNTERCLOCKWISE_90));
		assertEquals(Rotation.COUNTERCLOCKWISE_90, Rotation.CLOCKWISE_90.inverse());
	}

	@Test
	void rotatingFourTimesGivesTheSameGrid() {
		RoleGrid g = new RoleGrid(4, 2, 3, TestRole.AIR);
		g.set(0, 0, 0, new Cell(TestRole.STAIR, Dir.NORTH, Corner.OUTER_LEFT));
		g.set(3, 1, 2, Cell.of(TestRole.WALL, Dir.EAST));
		RoleGrid r = g.rotated(Rotation.CLOCKWISE_90);
		assertEquals(3, r.width());
		assertEquals(4, r.depth());
		assertEquals(new Cell(TestRole.STAIR, Dir.EAST, Corner.OUTER_LEFT), r.get(2, 0, 0));
		RoleGrid back = r.rotated(Rotation.CLOCKWISE_90).rotated(Rotation.CLOCKWISE_90).rotated(Rotation.CLOCKWISE_90);
		assertEquals(g, back);
	}

	@Test
	void writesOutsideAreCountedNotThrown() {
		RoleGrid g = new RoleGrid(2, 2, 2, TestRole.AIR);
		assertFalse(g.set(2, 0, 0, TestRole.WALL));
		assertEquals(1, g.dropped());
		assertNull(g.get(-1, 0, 0));
	}
}
