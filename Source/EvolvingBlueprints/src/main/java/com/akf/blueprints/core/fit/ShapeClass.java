package com.akf.blueprints.core.fit;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Role;

/**
 * 取り込んだ建物と組み立てた建物を比べる時の、マスごとの「形の種類」（design.md 2.29「比べ方」）。ブロックの ID は比べない。
 * 組み立ての役割からはここで決め、取り込んだブロックからは {@code fit/BlockShapes} が決める。
 */
public enum ShapeClass {
	/** 空気・草花などの通れる物。 */
	EMPTY,
	/** 全部のブロック（石・板材・原木など）。 */
	FULL,
	/** 階段。 */
	STAIR,
	/** ハーフブロック。 */
	SLAB,
	/** ガラス・ガラス板。 */
	WINDOW,
	/** 扉。 */
	DOOR,
	/** 柵・松明・ランタン・旗・トラップドア・はしごなど。 */
	DECOR;

	private static final ShapeClass[] VALUES = values();

	public byte code() {
		return (byte) ordinal();
	}

	public static ShapeClass of(int code) {
		return VALUES[code];
	}

	/** 組み立ての役割の形の種類。知らない役割は、支えになれば「全部」、なれなければ「空」。 */
	public static ShapeClass ofRole(Role role) {
		if (!(role instanceof BuildingRole r)) return role.solid() ? FULL : EMPTY;
		return switch (r) {
			case AIR, KEEP, WATER, CROP -> EMPTY;
			// 家具（R115）：取り込んだブロックの形（{@code BlockShapes}）と同じにする
			case FURN_CRAFTING, FURN_BOOKSHELF, FURN_BARREL, FURN_SMOKER -> FULL;
			case FURN_TABLE -> SLAB;
			case FURN_CHAIR -> STAIR;
			case CARPET, FURN_BED_FOOT, FURN_BED_HEAD, FURN_CHEST, FURN_LECTERN, FURN_POT, FURN_CAULDRON, FURN_COMPOSTER -> DECOR;
			case ROOF, ROOF_TRIM, BRACKET, STAIR, DECOR_SILL, DECOR_POST_BASE, ARCH, BASE_STAIR -> STAIR;
			case ROOF_EDGE, ROOF_TRIM_EDGE -> SLAB;
			case WINDOW -> WINDOW;
			case DOOR_LOWER, DOOR_UPPER -> DOOR;
			case LADDER, DECOR_LIGHT, DECOR_BANNER, DECOR_SHUTTER, DECOR_WINDOW_BOX, FENCE, FENCE_GATE, CHAIN, DECOR_LAMP, DECOR_LAMP_HANGING,
					AWNING, DECOR_SIGN, DECOR_BELL -> DECOR;
			default -> r.solid() ? FULL : EMPTY;
		};
	}
}
