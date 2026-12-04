package com.akf.blueprints.core.shared.grid;

/** 横の4方向。x が東、z が南（Minecraft と同じ）。 */
public enum Dir {
	NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

	private final int dx;
	private final int dz;

	Dir(int dx, int dz) {
		this.dx = dx;
		this.dz = dz;
	}

	public int dx() {
		return dx;
	}

	public int dz() {
		return dz;
	}

	/** 上から見て時計回りに 90度。 */
	public Dir clockwise() {
		return values()[(ordinal() + 1) & 3];
	}

	/** 上から見て反時計回りに 90度（その向きから見て左）。 */
	public Dir counterClockwise() {
		return values()[(ordinal() + 3) & 3];
	}

	public Dir opposite() {
		return values()[(ordinal() + 2) & 3];
	}
}
