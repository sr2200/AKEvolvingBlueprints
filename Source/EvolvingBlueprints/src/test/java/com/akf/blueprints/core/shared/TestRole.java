package com.akf.blueprints.core.shared;

import com.akf.blueprints.core.shared.grid.Role;

/** テスト用の役割（core/shared は建物の役割を知らない）。 */
enum TestRole implements Role {
	AIR(false, true, false, false),
	OUTSIDE(false, true, false, false),
	WALL(true, false, true, false),
	DOOR(true, true, false, false),
	STAIR(true, false, true, false),
	LADDER(true, true, false, true),
	WATER(false, false, false, false);

	private final boolean solid, passable, walkable, climbable;

	TestRole(boolean solid, boolean passable, boolean walkable, boolean climbable) {
		this.solid = solid;
		this.passable = passable;
		this.walkable = walkable;
		this.climbable = climbable;
	}

	@Override
	public boolean solid() {
		return solid;
	}

	@Override
	public boolean passable() {
		return passable;
	}

	@Override
	public boolean walkable() {
		return walkable;
	}

	@Override
	public boolean climbable() {
		return climbable;
	}
}
