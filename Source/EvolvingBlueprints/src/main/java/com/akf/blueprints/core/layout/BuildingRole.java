package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Role;

/**
 * 建物の役割（design.md 2.3）。ブロックへの置き換え（{@code PaletteResolver}）は、役割と材料の組からブロックを決める。
 * 性質：固い（ブロックがある）・通れる・上に立てる・上り下りできる。
 */
public enum BuildingRole implements Role {
	/** 空気にする（中の部屋・屋根裏・扉の前）。 */
	AIR(false, true, false, false),
	/** もとのブロックを残す（敷地の外まわり。いちばん下の段では地面）。 */
	KEEP(false, true, false, false),
	FOUNDATION(true, false, true, false),
	FLOOR(true, false, true, false),
	WALL(true, false, true, false),
	/** 柱と梁。 */
	FRAME(true, false, true, false),
	/** 屋根の階段。向きは高い方。 */
	ROOF(true, false, true, false),
	/** 屋根のふち・ゆるい所（ハーフブロック）。 */
	ROOF_EDGE(true, false, true, false),
	/** 屋根のてっぺんと、段の差を埋める所（全部のブロック）。 */
	ROOF_TOP(true, false, true, false),
	/** 屋根のふちの縁取り（柱と梁の材料の階段）。向き・角の形は {@link #ROOF} と同じ。 */
	ROOF_TRIM(true, false, true, false),
	/** 屋根のふちの縁取り（柱と梁の材料のハーフブロック）。 */
	ROOF_TRIM_EDGE(true, false, true, false),
	/** 屋根のふちの縁取り（柱と梁の材料の全部のブロック）。 */
	ROOF_TRIM_TOP(true, false, true, false),
	/** 張り出しの下の腕木（柱と梁の材料の、逆さの階段）。向きは、はり付く壁の方。 */
	BRACKET(true, false, true, false),
	WINDOW(true, false, true, false),
	DOOR_LOWER(true, true, false, false),
	DOOR_UPPER(true, true, false, false),
	/** 中の階段・外の踏み段。向きは高い方。 */
	STAIR(true, false, true, false),
	/** はしご。向きは、はり付く壁と反対。 */
	LADDER(true, true, false, true),
	/** 差し色（平らな屋根の塀・塔のぎざぎざ・見張り台の手すり）。 */
	ACCENT(true, false, true, false),
	DECOR_PLANTER(true, false, true, false),
	DECOR_LIGHT(true, true, false, false),
	DECOR_BANNER(true, true, false, false),
	DECOR_SHUTTER(true, true, false, false),
	DECOR_WINDOW_BOX(true, true, false, false),
	DECOR_CHIMNEY(true, false, true, false);

	private final boolean solid;
	private final boolean passable;
	private final boolean walkable;
	private final boolean climbable;

	BuildingRole(boolean solid, boolean passable, boolean walkable, boolean climbable) {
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

	/** ブロックを置かない所（空気・残す所）。 */
	public boolean open() {
		return this == AIR || this == KEEP;
	}
}
