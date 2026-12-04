package com.akf.blueprints.core.shared.grid;

/** 上から見た回し方（90度ずつ）。 */
public enum Rotation {
	NONE, CLOCKWISE_90, CLOCKWISE_180, COUNTERCLOCKWISE_90;

	/** 時計回りに {@code n} 回 90度まわす（負なら反時計回り）。 */
	public static Rotation ofQuarterTurns(int n) {
		return values()[Math.floorMod(n, 4)];
	}

	public int quarterTurns() {
		return ordinal();
	}

	/** これの後に {@code next} を当てた回し方。 */
	public Rotation then(Rotation next) {
		return ofQuarterTurns(ordinal() + next.ordinal());
	}

	public Rotation inverse() {
		return ofQuarterTurns(-ordinal());
	}

	public Dir apply(Dir dir) {
		Dir d = dir;
		for (int i = 0; i < ordinal(); i++) d = d.clockwise();
		return d;
	}

	/** 幅 {@code width}・奥行き {@code depth} の格子を回した後の幅。 */
	public int width(int width, int depth) {
		return (ordinal() & 1) == 0 ? width : depth;
	}

	public int depth(int width, int depth) {
		return (ordinal() & 1) == 0 ? depth : width;
	}

	/** 幅 {@code width}・奥行き {@code depth} の格子の中の位置を、回した格子の中の位置にする。 */
	public Pos apply(Pos p, int width, int depth) {
		return switch (this) {
			case NONE -> p;
			case CLOCKWISE_90 -> new Pos(depth - 1 - p.z(), p.y(), p.x());
			case CLOCKWISE_180 -> new Pos(width - 1 - p.x(), p.y(), depth - 1 - p.z());
			case COUNTERCLOCKWISE_90 -> new Pos(p.z(), p.y(), width - 1 - p.x());
		};
	}
}
