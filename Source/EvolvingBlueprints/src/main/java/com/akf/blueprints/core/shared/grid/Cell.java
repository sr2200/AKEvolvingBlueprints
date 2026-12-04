package com.akf.blueprints.core.shared.grid;

import java.util.Objects;

/**
 * 格子の1マス：役割＋向き＋角の形。
 * 向きの意味は役割で決まる。階段は高い方の向き、扉・はしご・飾りは外（はり付く壁と反対）の向き。
 */
public record Cell(Role role, Dir facing, Corner corner) {
	public Cell {
		Objects.requireNonNull(role, "role");
		Objects.requireNonNull(facing, "facing");
		Objects.requireNonNull(corner, "corner");
	}

	/** 向きの無いマス（向きは北にしておく）。 */
	public static Cell of(Role role) {
		return new Cell(role, Dir.NORTH, Corner.STRAIGHT);
	}

	public static Cell of(Role role, Dir facing) {
		return new Cell(role, facing, Corner.STRAIGHT);
	}

	/** 向きを回したマス。角の左右は変わらない。 */
	public Cell rotate(Rotation rotation) {
		return rotation == Rotation.NONE ? this : new Cell(role, rotation.apply(facing), corner);
	}
}
