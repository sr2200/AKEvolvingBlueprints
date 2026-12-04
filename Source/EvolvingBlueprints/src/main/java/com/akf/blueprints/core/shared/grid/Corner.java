package com.akf.blueprints.core.shared.grid;

/**
 * 角の形（階段など）。左右は、マスの向き（{@link Cell#facing()}）から見た左右。
 * 内角は高い所が3つの4分の1、外角は1つの4分の1。
 */
public enum Corner {
	STRAIGHT, INNER_LEFT, INNER_RIGHT, OUTER_LEFT, OUTER_RIGHT;

	/** 向き {@code facing} と、もう1つの向き {@code side}（直角）の内角。 */
	public static Corner inner(Dir facing, Dir side) {
		return side == facing.counterClockwise() ? INNER_LEFT : INNER_RIGHT;
	}

	/** 向き {@code facing} と、もう1つの向き {@code side}（直角）の外角。 */
	public static Corner outer(Dir facing, Dir side) {
		return side == facing.counterClockwise() ? OUTER_LEFT : OUTER_RIGHT;
	}
}
