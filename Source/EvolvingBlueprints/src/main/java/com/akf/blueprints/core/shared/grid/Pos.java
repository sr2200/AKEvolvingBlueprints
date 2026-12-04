package com.akf.blueprints.core.shared.grid;

/** 格子の中の位置。 */
public record Pos(int x, int y, int z) {
	public Pos offset(Dir dir) {
		return new Pos(x + dir.dx(), y, z + dir.dz());
	}

	public Pos offset(int dx, int dy, int dz) {
		return new Pos(x + dx, y + dy, z + dz);
	}

	public Pos above() {
		return new Pos(x, y + 1, z);
	}

	public Pos below() {
		return new Pos(x, y - 1, z);
	}
}
