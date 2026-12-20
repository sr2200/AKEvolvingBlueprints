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
	/** 壁に混ぜた2つ目の材料（R42。組み立ての最後に {@link #WALL} の一部を置きかえる。{@link WallMix}）。 */
	WALL_MIX(true, false, true, false),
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
	DECOR_CHIMNEY(true, false, true, false),
	/** 窓台（R47。窓の下の外の、逆さの階段。材料は縁取り）。向きは、はり付く壁の方。 */
	DECOR_SILL(true, false, true, false),
	/** 柱の根元（R47。本体の四隅の柱の外の、地面の1つ上の階段。材料は土台）。向きは柱の方（高い方）。 */
	DECOR_POST_BASE(true, false, true, false),
	/** アーチの窓の上の角（壁の材料の逆さの階段。向きは、階段の高い方＝窓の外のはし。R62）。 */
	ARCH(true, false, true, false),
	/**
	 * 古びた壁・壁に混ぜた材料・土台・差し色（R37。組み立ての最後に、元の役割の一部を置きかえる。{@link Weathering}）。
	 * 性質は元の役割と同じ。マスの向きは、材料の一式の {@code weathered} のどれを使うかの番号に使う（ブロックに向きは無い）。
	 */
	WALL_AGED(true, false, true, false),
	WALL_MIX_AGED(true, false, true, false),
	FOUNDATION_AGED(true, false, true, false),
	ACCENT_AGED(true, false, true, false),
	// ---- 段階11 で足した役割（design.md 2.16。後ろに足すだけにする） ----
	/** 手すり・欄干・細い柱（材料 {@code frame} の {@code fence}。木はフェンス、石は塀）。跳んで越えられないので「立てない」。 */
	FENCE(true, false, false, false),
	/** 戸（材料 {@code frame} の {@code fence_gate}）。向きは通る向き。 */
	FENCE_GATE(true, true, false, false),
	/** 水（水源）。歩ける確かめでは通れない。浮きの確かめでは、ブロックの無いマス。 */
	WATER(false, false, false, false),
	/** 水車のふち（材料 {@code trim_mat} の {@code block}）。 */
	WHEEL(true, false, true, false),
	/** 鎖（飾り {@code chain}）。 */
	CHAIN(true, true, false, false),
	/** 置く明かり（飾り {@code lamp}、{@code hanging=false}）。 */
	DECOR_LAMP(true, true, false, false),
	/** 吊るす明かり（飾り {@code lamp}、{@code hanging=true}）。 */
	DECOR_LAMP_HANGING(true, true, false, false),
	/** 灯台の灯（飾り {@code beacon}。光る全部のブロック）。 */
	DECOR_BEACON(true, false, true, false),
	/** 干し草（飾り {@code hay}）。 */
	HAY(true, false, true, false),
	/** 風車の布の羽（飾り {@code sail}）。 */
	SAIL(true, false, true, false),
	/** 屋台の日よけ（飾り {@code awning}）。マスの向きは候補の番号（2色のしま）。 */
	AWNING(true, false, true, false),
	/** 屋台の品物（飾り {@code goods}）。マスの向きは候補の番号。 */
	DECOR_GOODS(true, false, true, false),
	// ---- 段階12 で足した役割（design.md 2.17。後ろに足すだけにする） ----
	/** 木の幹（材料 {@code frame} の {@code pillar}。ツリーハウス）。 */
	TRUNK(true, false, true, false),
	/** 葉（飾り {@code leaves}。消えない葉）。 */
	LEAVES(true, false, true, false),
	/** 壁の看板（飾り {@code sign}）。向きは、はり付く壁と反対。 */
	DECOR_SIGN(true, true, false, false),
	/** 鐘（上から吊る）。向きは鐘の面。 */
	DECOR_BELL(true, false, false, false),
	/** 時計の文字盤（飾り {@code clock}）。 */
	DECOR_CLOCK(true, false, true, false),
	/** 耕した土。 */
	FARMLAND(true, false, true, false),
	/** 作物（飾り {@code crop}。育ちきった形）。耕した土の上だけ。マスの向きは候補の番号。 */
	CROP(false, true, false, false),
	/** かまど（飾り {@code furnace}）。向きは前。 */
	FURNACE(true, false, true, false),
	/** 道（材料 {@code road_mat}）。 */
	PATH(true, false, true, false),
	/** 石垣の上り下りの階段（材料 {@code base_mat} の階段）。向きは高い方。 */
	BASE_STAIR(true, false, true, false),
	// ---- 2026-12-08 に足した役割（後ろに足すだけにする） ----
	/** 窓の額縁（R57 の「窓を下げる」。窓のまわりの壁の外。材料 {@code trim_mat} の全部のブロック）。 */
	WINDOW_FRAME(true, false, true, false),
	// ---- 段階27 で足した役割（R114〜R116、design.md 2.32。後ろに足すだけにする） ----
	/** 床の模様の2つ目の色（材料 {@code accent} の全部のブロック）。 */
	FLOOR_ACCENT(true, false, true, false),
	/** じゅうたん（飾り {@code carpet}。差し色があればその色）。通れる。 */
	CARPET(false, true, false, false),
	/** ベッドの足の方（飾り {@code bed}）。向きは頭の方。 */
	FURN_BED_FOOT(true, false, false, false),
	/** ベッドの頭の方。向きは頭の方（足から頭へ）。 */
	FURN_BED_HEAD(true, false, false, false),
	FURN_CRAFTING(true, false, true, false),
	/** チェスト（中は空）。向きは前。 */
	FURN_CHEST(true, false, true, false),
	FURN_BARREL(true, false, true, false),
	FURN_BOOKSHELF(true, false, true, false),
	/** 書見台。向きは前。 */
	FURN_LECTERN(true, false, true, false),
	/** 鉢植え（飾り {@code pot}）。 */
	FURN_POT(true, false, false, false),
	/** テーブル（材料 {@code frame} の上のハーフブロック）。 */
	FURN_TABLE(true, false, true, false),
	/** 椅子（材料 {@code frame} の階段）。向きは背もたれの方（高い方）。 */
	FURN_CHAIR(true, false, true, false),
	FURN_CAULDRON(true, false, true, false),
	FURN_COMPOSTER(true, false, true, false),
	/** 燻製器。向きは前。 */
	FURN_SMOKER(true, false, true, false);

	/** 家具（R115。家具の役割と、かまど）。 */
	public boolean furniture() {
		return switch (this) {
			case FURN_BED_FOOT, FURN_BED_HEAD, FURN_CRAFTING, FURN_CHEST, FURN_BARREL, FURN_BOOKSHELF, FURN_LECTERN, FURN_POT, FURN_TABLE,
					FURN_CHAIR, FURN_CAULDRON, FURN_COMPOSTER, FURN_SMOKER -> true;
			default -> false;
		};
	}

	/** 古びる前の役割（古びた役割でなければ、この役割）。 */
	public BuildingRole fresh() {
		return switch (this) {
			case WALL_AGED -> WALL;
			case WALL_MIX_AGED -> WALL_MIX;
			case FOUNDATION_AGED -> FOUNDATION;
			case ACCENT_AGED -> ACCENT;
			default -> this;
		};
	}

	/** 古びた役割（無ければ null）。 */
	public BuildingRole aged() {
		return switch (this) {
			case WALL -> WALL_AGED;
			case WALL_MIX -> WALL_MIX_AGED;
			case FOUNDATION -> FOUNDATION_AGED;
			case ACCENT -> ACCENT_AGED;
			default -> null;
		};
	}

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

	/**
	 * 使う材料の遺伝子の名前（{@link BuildingPlan#MATERIAL_GENES}）。材料の組を使わない役割（空気・飾りなど）は null。
	 * {@code PaletteResolver} の置き換えと同じ対応（見た目の比べ方 {@link LayoutAppearance} が使う。design.md 2.5・2.14）。
	 */
	public String materialGene() {
		return switch (this) {
			case FOUNDATION, FOUNDATION_AGED, DECOR_POST_BASE, BASE_STAIR -> "base_mat";
			case FLOOR, STAIR -> "floor";
			case WALL, WALL_AGED -> "wall";
			case WALL_MIX, WALL_MIX_AGED -> "wall_mix_mat";
			case ARCH -> "wall";
			case FRAME, DOOR_LOWER, DOOR_UPPER, DECOR_SHUTTER, FENCE, FENCE_GATE, TRUNK -> "frame";
			case PATH -> "road_mat";
			case ROOF, ROOF_EDGE, ROOF_TOP -> "roof_mat";
			case ROOF_TRIM, ROOF_TRIM_EDGE, ROOF_TRIM_TOP, BRACKET, DECOR_SILL, WHEEL, WINDOW_FRAME -> "trim_mat";
			case WINDOW -> "glass";
			case ACCENT, ACCENT_AGED, FLOOR_ACCENT -> "accent";
			case FURN_TABLE, FURN_CHAIR -> "frame";
			default -> null;
		};
	}

	/** ブロックを置かない所（空気・残す所）。 */
	public boolean open() {
		return this == AIR || this == KEEP;
	}
}
