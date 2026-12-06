package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.List;
import java.util.function.Function;

/**
 * 段階12g で足した、使い回しの種類（{@link PresetLayout}。design.md 2.17「新しい種類」）。手順の名前は種類の ID と同じ。
 * 小屋の値の番号：屋根 0 切妻・1 寄棟・2 片流れ・3 平ら・4 腰折れ・5 入母屋・6 マンサード・7 のこぎり・8 反り・9 段の破風・10 看板壁。
 */
public final class Presets {
	private Presets() {
	}

	/** 小屋の張り出し・付ける物を省いたもの（和風・洋風・現代の家の元）。 */
	static PresetLayout.Builder cottage(String id) {
		return PresetLayout.of(id, Layouts.COTTAGE)
				.fix("wing_count", 0).drop("wing1_side", "wing2_side", "wing1_size", "wing2_size")
				.fix("attach_kind", 0)
				.fix("bay_window", 0);
	}

	/** 役割を置きかえる（同じ向き・角の形のまま）。 */
	static PresetLayout.Finish replace(Function<BuildingRole, BuildingRole> to) {
		return (l, genome, site) -> {
			RoleGrid g = l.grid();
			g.forEach((x, y, z, cell) -> {
				BuildingRole r = (BuildingRole) cell.role();
				BuildingRole n = to.apply(r);
				if (n != null && n != r) g.set(x, y, z, new Cell(n, cell.facing(), cell.corner()));
			});
			return l;
		};
	}

	// ---- 和風（R59） ----

	/** 蔵：小さく、壁が厚く、窓が少ない。腰壁がある。 */
	public static final PresetLayout STOREHOUSE = cottage("storehouse")
			.range("width", 5, 11, 7).range("depth", 5, 11, 7).range("floors", 1, 2, 2)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 1, 5).fix("dormers", 0)
			.range("window_gap", 3, 4, 4).fix("window_size", 0).fix("wall_depth", 0).fix("window_shape", 0)
			.fix("porch", 0).fix("chimney", 0).fix("planters", 0).fix("window_boxes", 0).fix("banner", 0)
			.range("lower_wall", 1, 2, 1)
			.build();

	/** 町家：間口が狭く奥に長い。棟は通りに平行、軒が深い。のれん（旗）。 */
	public static final PresetLayout MACHIYA = cottage("machiya")
			.range("width", 5, 9, 7).range("depth", 9, 21, 13).range("floors", 1, 2, 2)
			.fix("plan", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 8).fix("ridge_dir", 1).range("eaves", 1, 2, 2).fix("dormers", 0)
			.fix("wall_depth", 0).fix("window_shape", 0)
			.fix("porch", 0).fix("chimney", 0).fix("planters", 0)
			.build();

	/** 茅葺きの農家：急な屋根を干し草で葺く。土間（縁側）。 */
	public static final PresetLayout FARMHOUSE_THATCHED = cottage("farmhouse_thatched")
			.range("width", 9, 15, 11).range("depth", 7, 11, 9).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0)
			.choose("roof_shape", 0, 5, 1, 0).fix("roof_pitch", 1).range("eaves", 1, 2, 2).fix("dormers", 0).fix("roof_trim", 0)
			.fix("wall_depth", 0).fix("window_shape", 0)
			.fix("chimney", 0).fix("banner", 0)
			.finish(replace(r -> switch (r) {
				case ROOF, ROOF_EDGE, ROOF_TOP -> HAY;
				default -> r;
			}))
			.build();

	/** 茶室：とても小さな平屋。 */
	public static final PresetLayout TEA_HOUSE = cottage("tea_house")
			.range("width", 5, 7, 5).range("depth", 5, 7, 5).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0)
			.choose("roof_shape", 0, 1, 5, 0).range("eaves", 1, 2, 1).fix("dormers", 0)
			.fix("wall_depth", 0).fix("window_shape", 0).fix("window_size", 0)
			.fix("porch", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0)
			.minSite(new Site(5, 5, 6))
			.build();

	/** 宿：2〜3階、縁側、のれん。 */
	public static final PresetLayout INN = cottage("inn")
			.range("width", 11, 21, 13).range("depth", 9, 15, 11).range("floors", 2, 3, 2)
			.fix("plan", 0)
			.choose("roof_shape", 0, 5, 1, 8).range("eaves", 1, 2, 2).fix("dormers", 0)
			.fix("window_shape", 0).fix("chimney", 0)
			.range("engawa", 0, 1, 1)
			.build();

	/** 寺：大きな本堂。入母屋・反り屋根、深い軒、高い土台、縁側。ロの字（回廊）も。 */
	public static final PresetLayout TEMPLE = cottage("temple")
			.range("width", 13, 25, 15).range("depth", 11, 21, 13).range("floors", 1, 2, 1)
			.fix("jetty", 0)
			.choose("roof_shape", 0, 5, 1, 8).range("eaves", 1, 2, 2).fix("dormers", 0)
			.range("foundation", 1, 2, 1).range("engawa", 0, 1, 1)
			.fix("window_shape", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0).fix("shutters", 0)
			.build();

	/** 神社：拝殿。切妻・反り屋根・入母屋、高い土台、縁側。 */
	public static final PresetLayout SHRINE = cottage("shrine")
			.range("width", 7, 13, 9).range("depth", 7, 13, 9).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0)
			.choose("roof_shape", 1, 0, 8, 5).range("eaves", 1, 2, 2).fix("dormers", 0)
			.range("foundation", 1, 2, 1).range("engawa", 0, 1, 1)
			.fix("window_shape", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0).fix("planters", 0)
			.build();

	/** 五重塔：3 か 5 の層。いちばん上は寄棟かとんがり、てっぺんに細い柱。 */
	public static final PresetLayout PAGODA = PresetLayout.of("pagoda", Layouts.TIERED)
			.range("size", 7, 13, 9).choose("tier_count", 0, 3, 5).fix("tier_shrink", 1).range("tier_height", 3, 5, 4)
			.range("stone_base", 0, 2, 1).choose("tier_roof", 0, 0, 2).fix("finial", 1)
			.build();

	/** 和風の城：高い石垣の上に天守（層を重ねる）。 */
	public static final PresetLayout JAPANESE_CASTLE = PresetLayout.of("japanese_castle", Layouts.TIERED)
			.range("size", 9, 15, 11).range("tier_count", 2, 5, 3).range("tier_shrink", 1, 2, 1).range("tier_height", 4, 6, 4)
			.range("stone_base", 2, 6, 4).choose("tier_roof", 0, 1, 0).fix("finial", 0)
			.build();

	/** 鐘つき堂：あずまやの真ん中に鐘を吊るす。 */
	public static final PresetLayout BELL_TOWER_JP = PresetLayout.of("bell_tower_jp", Layouts.GAZEBO)
			.fix("plan", 0).range("size", 5, 9, 5).range("post_height", 3, 4, 3)
			.fix("roof_shape", 0).fix("eaves", 1)
			.fix("benches", 0).fix("lights", 1).fix("planters", 0)
			.finish(replace(r -> switch (r) {
				case DECOR_LAMP_HANGING -> DECOR_BELL;
				case CHAIN -> FRAME;
				default -> r;
			}))
			.build();

	public static final List<LayoutBuilder> JAPANESE = List.of(STOREHOUSE, MACHIYA, FARMHOUSE_THATCHED, TEA_HOUSE, INN, TEMPLE, SHRINE, PAGODA,
			JAPANESE_CASTLE, BELL_TOWER_JP, Layouts.TORII, Layouts.STONE_LANTERN);
}
