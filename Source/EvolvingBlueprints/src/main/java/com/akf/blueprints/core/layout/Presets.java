package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 段階12g で足した、使い回しの種類（{@link PresetLayout}。design.md 2.17「新しい種類」）。手順の名前は種類の ID と同じ。
 * 小屋の値の番号：屋根 0 切妻・1 寄棟・2 片流れ・3 平ら・4 腰折れ・5 入母屋・6 マンサード・7 のこぎり・8 反り・9 段の破風・10 看板壁・11 かまぼこ・12 ドーム。
 */
public final class Presets {
	private Presets() {
	}

	/** 同梱の種類を、庭に置く付ける物にする（神社・寺の付ける物。種類のデータの {@code attachments} と同じ並び）。 */
	static Attachment yard(LayoutBuilder b) {
		return new Attachment("ak_blueprints:" + b.id(), Attachment.Mode.YARD, b);
	}

	/** 小屋の張り出し・付ける物を省いたもの（和風・洋風・現代の家の元）。 */
	static PresetLayout.Builder cottage(String id) {
		return PresetLayout.of(id, Layouts.COTTAGE)
				.weights("roof_shape").weights("chimney") // 小屋のらしさ（R75）の出やすさは受け継がない
				.fix("wing_count", 0).drop("wing1_side", "wing2_side", "wing1_size", "wing2_size", "wing1_pos", "wing2_pos", "wing1_reach", "wing2_reach")
				.fix("attach_kind", 0)
				.fix("bay_window", 0)
				.drop(INTERIOR_GENES);
	}

	/** 内装・部屋割り・斜面の遺伝子（段階27）。最初は小屋だけに入れるので、使い回しの種類からは外す（design.md 2.32）。 */
	static final String[] INTERIOR_GENES = {"floor_pattern", "inner_light", "interior_level", "room_theme", "rooms", "partition_dir", "stair_shape",
			"ground_fill"};

	/**
	 * 和風の種類の元（R93〜R97 のらしさ、design.md 2.27）：急な屋根と付け根を上げた屋根は出にくく、屋根の上限と深い妻側の出は出やすい。
	 * 丸い屋根（R104・R105）は選ばない（{@code roof_shape} に 11・12 を入れない）。
	 */
	static PresetLayout.Builder japanese(String id) {
		return cottage(id).weights("roof_pitch", 1, 4, 4, 4).weights("roof_cap", 2, 2, 1).weights("gable_eaves", 2, 1, 3).weights("knee_wall", 8, 1, 1);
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
	public static final PresetLayout STOREHOUSE = japanese("storehouse")
			.range("width", 5, 11, 7).range("depth", 5, 11, 7).range("floors", 1, 2, 2)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 1, 5).fix("dormers", 0)
			.range("window_gap", 3, 4, 4).fix("window_size", 0).fix("wall_depth", 0).fix("window_shape", 0)
			.fix("porch", 0).fix("chimney", 0).fix("planters", 0).fix("window_boxes", 0).fix("banner", 0)
			.range("lower_wall", 1, 2, 1)
			.build();

	/** 町家：間口が狭く奥に長い。棟は通りに平行、軒が深い。のれん（旗）。 */
	public static final PresetLayout MACHIYA = japanese("machiya")
			.range("width", 5, 9, 7).range("depth", 9, 21, 13).range("floors", 1, 2, 2)
			.fix("plan", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 8).fix("ridge_dir", 1).range("eaves", 1, 2, 2).fix("dormers", 0)
			.fix("wall_depth", 0).fix("window_shape", 0)
			.fix("porch", 0).fix("chimney", 0).fix("planters", 0)
			.build();

	/** 茅葺きの農家：急な屋根を干し草で葺く。土間（縁側）。 */
	public static final PresetLayout FARMHOUSE_THATCHED = japanese("farmhouse_thatched")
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
	public static final PresetLayout TEA_HOUSE = japanese("tea_house")
			.range("width", 5, 7, 5).range("depth", 5, 7, 5).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0)
			.choose("roof_shape", 0, 1, 5, 0).range("eaves", 1, 2, 1).fix("dormers", 0)
			.fix("wall_depth", 0).fix("window_shape", 0).fix("window_size", 0)
			.fix("porch", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0)
			.minSite(new Site(5, 5, 6))
			// 庭に置く時（2026-12-20）：大きさ＝幅、高さ＝階の高さ、形の型＝縁側、屋根の型＝屋根（寄棟・入母屋・切妻）
			.yard(new Attachable.Reading("width", 5, 6, 7), new Attachable.Reading("floor_height", 3, 3, 4), new Attachable.Reading("engawa", 0, 0, 1),
					new Attachable.Reading("roof_shape", 0, 1, 2))
			.build();

	/** 鐘つき堂：あずまやの真ん中に鐘を吊るす。小屋・寺の庭に置ける（2026-12-20）。寺の付ける物に使うので、寺より前に置く。 */
	public static final PresetLayout BELL_TOWER_JP = PresetLayout.of("bell_tower_jp", Layouts.GAZEBO)
			.fix("plan", 0).range("size", 5, 9, 5).range("post_height", 3, 4, 3)
			.fix("roof_shape", 0).fix("eaves", 1)
			.fix("benches", 0).fix("lights", 1).fix("planters", 0)
			.yard(new Attachable.Reading("size", 5, 7, 9), new Attachable.Reading("post_height", 3, 3, 4), null, null)
			.finish(replace(r -> switch (r) {
				case DECOR_LAMP_HANGING -> DECOR_BELL;
				case CHAIN -> FRAME;
				default -> r;
			}))
			.build();

	/** 宿：2〜3階、縁側、のれん。 */
	public static final PresetLayout INN = japanese("inn")
			.range("width", 11, 21, 13).range("depth", 9, 15, 11).range("floors", 2, 3, 2)
			.fix("plan", 0)
			.choose("roof_shape", 0, 5, 1, 8).range("eaves", 1, 2, 2).fix("dormers", 0)
			.fix("window_shape", 0).fix("chimney", 0)
			.range("engawa", 0, 1, 1)
			.build();

	/** 寺：大きな本堂。入母屋・反り屋根、深い軒、高い土台、縁側。ロの字（回廊）も。 */
	public static final PresetLayout TEMPLE = japanese("temple")
			.range("width", 13, 25, 15).range("depth", 11, 21, 13).range("floors", 1, 2, 1)
			.fix("jetty", 0)
			.choose("roof_shape", 0, 5, 1, 8).range("eaves", 1, 2, 2).fix("dormers", 0)
			.range("foundation", 1, 2, 1).range("engawa", 0, 1, 1)
			.fix("window_shape", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0).fix("shutters", 0)
			.attachments(4, List.of(yard(Layouts.STONE_LANTERN), yard(BELL_TOWER_JP), yard(TEA_HOUSE))) // 庭に置く物（2026-12-20）
			.build();

	/** 神社：拝殿。切妻・反り屋根・入母屋、高い土台、縁側。 */
	public static final PresetLayout SHRINE = japanese("shrine")
			.range("width", 7, 13, 9).range("depth", 7, 13, 9).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0)
			.choose("roof_shape", 1, 0, 8, 5).range("eaves", 1, 2, 2).fix("dormers", 0)
			.range("foundation", 1, 2, 1).range("engawa", 0, 1, 1)
			.fix("window_shape", 0).fix("chimney", 0).fix("banner", 0).fix("window_boxes", 0).fix("planters", 0)
			.attachments(4, List.of(yard(Layouts.TORII), yard(Layouts.STONE_LANTERN))) // 庭に置く物（2026-12-20）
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

	public static final List<LayoutBuilder> JAPANESE = List.of(STOREHOUSE, MACHIYA, FARMHOUSE_THATCHED, TEA_HOUSE, INN, TEMPLE, SHRINE, PAGODA,
			JAPANESE_CASTLE, BELL_TOWER_JP, Layouts.TORII, Layouts.STONE_LANTERN);

	// ---- 手を加える処理（洋風から） ----

	/** いちばん下の扉（無ければ null）。{@code [x, y, z]} と外の向き。 */
	static Object[] door(RoleGrid g) {
		Object[] found = {null};
		g.forEach((x, y, z, c) -> {
			if (c.role() == DOOR_LOWER && (found[0] == null || y < ((int[]) ((Object[]) found[0])[0])[1])) {
				found[0] = new Object[] {new int[] {x, y, z}, c.facing()};
			}
		});
		return (Object[]) found[0];
	}

	/** 扉の横の壁に看板を掛ける（扉の上の段か、その上。左か右の1〜2マス横の、後ろが壁の所）。 */
	static Layout signByDoor(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		Object[] d = door(g);
		if (d == null) return l;
		int[] p = (int[]) d[0];
		Dir out = (Dir) d[1];
		Dir side = out.clockwise();
		for (int dy = 1; dy <= 2; dy++) {
			for (int k = 1; k <= 2; k++) {
				for (Dir s : new Dir[] {side, side.opposite()}) {
					int x = p[0] + k * s.dx() + out.dx(), y = p[1] + dy, z = p[2] + k * s.dz() + out.dz();
					if (!g.inBounds(x, y, z) || !((BuildingRole) g.role(x, y, z)).open()) continue;
					if (!DecorSupport.supported(g, x, y, z, out)) continue;
					g.set(x, y, z, Cell.of(DECOR_SIGN, out));
					return l;
				}
			}
		}
		return l;
	}

	/** 中に、かまどを置く：扉からまっすぐ奥の壁の手前（階段・はしごの横は避ける）。部屋の行き先から外す。 */
	static Layout furnaceInside(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		Object[] d = door(g);
		if (d == null) return l;
		int[] p = (int[]) d[0];
		Dir in = ((Dir) d[1]).opposite();
		int x = p[0] + in.dx(), y = p[1], z = p[2] + in.dz();
		while (g.inBounds(x + in.dx(), y, z + in.dz()) && g.role(x + in.dx(), y, z + in.dz()) == AIR) {
			x += in.dx();
			z += in.dz();
		}
		if (g.role(x, y, z) != AIR || g.role(x, y - 1, z) != FLOOR) return l;
		if (Math.abs(x - p[0]) + Math.abs(z - p[2]) < 2) return l; // 扉のすぐ前には置かない
		for (Dir s : Dir.values()) {
			BuildingRole r = (BuildingRole) g.role(x + s.dx(), y, z + s.dz());
			if (r == STAIR || r == LADDER) return l;
		}
		g.set(x, y, z, Cell.of(FURNACE, in.opposite()));
		Pos at = new Pos(x, y, z);
		List<List<Pos>> rooms = new ArrayList<>();
		for (List<Pos> room : l.rooms()) rooms.add(room.stream().filter(q -> !q.equals(at)).toList());
		List<Pos> inside = l.inside().stream().filter(q -> !q.equals(at)).toList();
		Layout out = new Layout(g, l.start(), rooms, inside, l.materials(), l.fixes());
		if (BuildingChecks.of(out).passes(g)) return out;
		g.set(x, y, z, AIR); // 行けない所ができるなら置かない
		return l;
	}

	/** 壁か（混ぜた材料・古びた壁も）。手を加える処理が、壁の混ぜ方・古び具合で変わらないように。 */
	static boolean wallLike(BuildingRole r) {
		BuildingRole f = r.fresh();
		return f == WALL || f == WALL_MIX;
	}

	/** 塔の上の方の四方の真ん中に、時計の文字盤を付ける：上から見て、四方の壁の真ん中が壁か窓で、外が空いている最初の段。 */
	static Layout clockFaces(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		for (int y = g.height() - 2; y >= 2; y--) {
			int x0 = Integer.MAX_VALUE, x1 = -1, z0 = Integer.MAX_VALUE, z1 = -1;
			for (int x = 0; x < g.width(); x++) {
				for (int z = 0; z < g.depth(); z++) {
					BuildingRole r = (BuildingRole) g.role(x, y, z);
					if (wallLike(r) || r == WINDOW) {
						x0 = Math.min(x0, x);
						x1 = Math.max(x1, x);
						z0 = Math.min(z0, z);
						z1 = Math.max(z1, z);
					}
				}
			}
			if (x1 - x0 < 2 || z1 - z0 < 2) continue;
			int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
			List<int[]> faces = new ArrayList<>();
			for (Dir d : Dir.values()) {
				int x = d.dx() > 0 ? x1 : d.dx() < 0 ? x0 : cx, z = d.dz() > 0 ? z1 : d.dz() < 0 ? z0 : cz;
				BuildingRole r = (BuildingRole) g.role(x, y, z);
				if (!(wallLike(r) || r == WINDOW)) break;
				if (!g.inBounds(x + d.dx(), y, z + d.dz()) || !((BuildingRole) g.role(x + d.dx(), y, z + d.dz())).open()) break;
				faces.add(new int[] {x, z});
			}
			if (faces.size() < 4) continue;
			for (int[] f : faces) g.set(f[0], y, f[1], DECOR_CLOCK);
			DecorSupport.prune(g);
			return l;
		}
		return l;
	}

	/** 壁に付く飾り。 */
	private static final java.util.Set<BuildingRole> WALL_DECOR = java.util.EnumSet.of(DECOR_SILL, DECOR_SHUTTER, DECOR_WINDOW_BOX, DECOR_LIGHT,
			DECOR_BANNER, DECOR_SIGN, DECOR_PLANTER);

	/** いちばん下の階の壁を取り、柱だけにする（市場の建物）。中の空気の確かめから、その階を外す。 */
	static Layout openGroundFloor(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		Object[] d = door(g);
		if (d == null) return l;
		int y0 = ((int[]) d[0])[1], y1 = Math.min(g.height() - 1, y0 + Math.max(2, genome.get("floor_height", 3)) - 1);
		int[] bb = {Integer.MAX_VALUE, -1, Integer.MAX_VALUE, -1};
		g.forEach((x, y, z, c) -> {
			if (y == y0 && (c.role() == FRAME)) {
				bb[0] = Math.min(bb[0], x);
				bb[1] = Math.max(bb[1], x);
				bb[2] = Math.min(bb[2], z);
				bb[3] = Math.max(bb[3], z);
			}
		});
		for (int y = y0; y <= y1; y++) {
			for (int x = 0; x < g.width(); x++) {
				for (int z = 0; z < g.depth(); z++) {
					BuildingRole r = (BuildingRole) g.role(x, y, z);
					// 扉の所は柱にしない（入り口）
					boolean post = r != DOOR_LOWER && r != DOOR_UPPER && (r == FRAME || (x - bb[0]) % 3 == 0 && (z - bb[2]) % 3 == 0);
					switch (r) {
						case WALL, WALL_MIX, WALL_AGED, WALL_MIX_AGED, WINDOW, DOOR_LOWER, DOOR_UPPER, ARCH -> {
							g.set(x, y, z, post ? FRAME : AIR);
							// 取った壁に付いていた飾り（窓台・よろい戸・窓の花・明かり・旗・看板）も取る
							for (int dy = -1; dy <= 1; dy++) {
								for (Dir dir : Dir.values()) {
									int nx = x + dir.dx(), ny = y + dy, nz = z + dir.dz();
									if (g.inBounds(nx, ny, nz) && WALL_DECOR.contains((BuildingRole) g.role(nx, ny, nz))) g.set(nx, ny, nz, AIR);
								}
							}
						}
						default -> {
						}
					}
				}
			}
		}
		DecorSupport.prune(g);
		// 階段の口から上の階の中の空気も外につながるので、中の空気の確かめはしない（屋根は元の小屋で確かめてある）
		return new Layout(g, l.start(), l.rooms(), List.of(), l.materials(), l.fixes());
	}

	// ---- 洋風（R60） ----

	/** 教会：細長い本体に、塔をくっつける。アーチの窓。 */
	public static final PresetLayout CHURCH = cottage("church")
			.range("width", 7, 11, 9).range("depth", 11, 21, 15).fix("floors", 1).range("floor_height", 4, 5, 5)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 9, 11, 12).weights("roof_shape", 3, 3, 1, 2).fix("ridge_dir", 0).fix("dormers", 0)
			.fix("window_shape", 1).range("window_size", 1, 2, 2)
			.fix("porch", 0).fix("chimney", 0).fix("window_boxes", 0).fix("shutters", 0).fix("banner", 0)
			.fix("attach_kind", 1).keep("attach_place", "attach_size", "attach_height", "attach_style", "attach_roof")
			.build();

	/** 時計塔：高い塔の上の方の四方に、時計の文字盤。 */
	public static final PresetLayout CLOCK_TOWER = PresetLayout.of("clock_tower", Layouts.TOWER)
			.fix("plan", 0).range("girth", 5, 9, 7).range("height", 16, 44, 24).fix("taper", 0)
			.choose("roof_shape", 0, 0, 3, 2).fix("banner", 0).fix("planters", 0)
			.finish(Presets::clockFaces)
			.minSite(new Site(7, 7, 18))
			.build();

	/** 洋風の城：中庭を囲む平らな屋根の城（ロの字）に、角の塔。 */
	public static final PresetLayout CASTLE = cottage("castle")
			.range("width", 15, 29, 21).range("depth", 15, 29, 21).range("floors", 1, 3, 2)
			.fix("plan", 1).fix("jetty", 0).fix("engawa", 0)
			.fix("roof_shape", 3).fix("dormers", 0).fix("eaves", 0)
			.range("foundation", 1, 2, 1).fix("window_size", 0).fix("window_shape", 1)
			.fix("porch", 0).fix("chimney", 0).fix("window_boxes", 0).fix("planters", 0).fix("shutters", 0)
			.fix("attach_kind", 1).keep("attach_place", "attach_size", "attach_height", "attach_style", "attach_roof")
			.build();

	/** 酒場：2階建て、2階の張り出し、煙突、看板。 */
	public static final PresetLayout TAVERN = cottage("tavern")
			.range("width", 9, 15, 11).range("depth", 9, 13, 9).range("floors", 2, 3, 2)
			.fix("plan", 0).range("jetty", 0, 1, 1).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 5, 4, 11, 12).weights("roof_shape", 3, 3, 3, 1, 1).range("chimney", 1, 3, 1)
			.finish(Presets::signByDoor)
			.build();

	/** 鍛冶屋：平屋、大きな煙突、作業場（ポーチ）、中にかまど、看板。 */
	public static final PresetLayout SMITHY = cottage("smithy")
			.range("width", 7, 13, 9).range("depth", 7, 11, 9).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 2, 1, 11, 12).weights("roof_shape", 3, 3, 3, 1, 1).range("chimney", 1, 3, 3).range("porch", 1, 2, 2)
			.fix("window_boxes", 0).fix("banner", 0)
			.finish(Presets::furnaceInside).finish(Presets::signByDoor)
			.build();

	/** パン屋：窯（かまど）と煙突、店先の窓、看板。 */
	public static final PresetLayout BAKERY = cottage("bakery")
			.range("width", 7, 13, 9).range("depth", 7, 11, 9).range("floors", 1, 2, 1)
			.fix("plan", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 1, 5, 11, 12).weights("roof_shape", 3, 3, 3, 1, 1).range("chimney", 1, 3, 2).range("window_size", 1, 2, 2)
			.range("window_boxes", 0, 1, 1)
			.finish(Presets::furnaceInside).finish(Presets::signByDoor)
			.build();

	/** 市場の建物：1階は柱だけの広い場所、2階は部屋。 */
	public static final PresetLayout MARKET_HALL = cottage("market_hall")
			.range("width", 11, 19, 13).range("depth", 9, 15, 11).fix("floors", 2).range("floor_height", 3, 4, 4)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0)
			.choose("roof_shape", 0, 0, 1, 5, 11, 12).weights("roof_shape", 3, 3, 3, 1, 1).fix("porch", 0).fix("chimney", 0).fix("planters", 0).fix("window_boxes", 0)
			.fix("lower_wall", 0).fix("wall_depth", 0)
			.finish(Presets::openGroundFloor)
			.build();

	/** ガゼボ（R83、design.md 2.22）：あずまやの作りで、八角・高い床・とんがりかドームの屋根。梁の下の飾りと、てっぺんの飾り。 */
	public static final PresetLayout GARDEN_GAZEBO = PresetLayout.of("garden_gazebo", Layouts.GAZEBO)
			.choose("plan", 0, 2, 1).range("size", 7, 11, 9).range("post_height", 3, 4, 3).fix("floor_raise", 1)
			.choose("roof_shape", 0, 1, 2).fix("railing", 1).range("lights", 0, 1, 1)
			.minSite(new Site(7, 7, 7))
			.finish(Presets::gazeboFringe).finish(Presets::finialOnTop)
			.build();

	public static final List<LayoutBuilder> WESTERN = List.of(CHURCH, CLOCK_TOWER, CASTLE, TAVERN, SMITHY, BAKERY, MARKET_HALL, GARDEN_GAZEBO);

	/** 梁の下の飾り：ふちの梁の真下が空気なら、フェンスを吊るす。床から 3 段より低くなる時は付けない（R83）。 */
	static Layout gazeboFringe(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		int[] floorY = {-1}, beamY = {-1};
		g.forEach((x, y, z, c) -> {
			if (c.role() == FLOOR) floorY[0] = Math.max(floorY[0], y);
			// 梁：真下が柱（FRAME）の FRAME のうち、いちばん高い段
			if (c.role() == FRAME && y > 0 && g.role(x, y - 1, z) == FRAME) beamY[0] = Math.max(beamY[0], y);
		});
		int by = beamY[0];
		if (floorY[0] < 0 || by < 0 || by - 1 < floorY[0] + 3) return l;
		List<int[]> hang = new ArrayList<>();
		g.forEach((x, y, z, c) -> {
			if (y == by && c.role() == FRAME && g.role(x, by - 1, z) == AIR) hang.add(new int[] {x, z});
		});
		for (int[] q : hang) g.set(q[0], by - 1, q[1], FENCE);
		return l;
	}

	/** てっぺんの飾り：屋根のいちばん高いマス（真ん中に近いもの）の上に、フェンスを1本立てる（空いている時だけ）。 */
	static Layout finialOnTop(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		int[] best = null;
		for (int y = g.height() - 1; y >= 0 && best == null; y--) {
			for (int x = 0; x < g.width(); x++) {
				for (int z = 0; z < g.depth(); z++) {
					BuildingRole r = (BuildingRole) g.role(x, y, z);
					if (r != ROOF && r != ROOF_TOP && r != ROOF_EDGE) continue;
					int d = Math.abs(2 * x - (g.width() - 1)) + Math.abs(2 * z - (g.depth() - 1));
					if (best == null || d < best[3]) best = new int[] {x, y, z, d};
				}
			}
		}
		if (best == null || !g.inBounds(best[0], best[1] + 1, best[2]) || !Roof.open(g, best[0], best[1] + 1, best[2])) return l;
		g.set(best[0], best[1] + 1, best[2], FENCE);
		return l;
	}

	// ---- 手を加える処理（現代から） ----

	/** 壁の面：正面（扉の側）・横・裏。 */
	enum Face {
		FRONT, SIDE, BACK
	}

	/**
	 * 外が空いている壁を窓（ガラス）にする（R58）。{@code faces} の面の、{@code ground}（いちばん下の階）か {@code upper}（その上の階）の壁だけ。
	 * はしごの付いた壁と、扉の上の壁は残す。
	 */
	static PresetLayout.Finish glassWalls(java.util.Set<Face> faces, boolean ground, boolean upper) {
		return (l, genome, site) -> {
			RoleGrid g = l.grid();
			Object[] d = door(g);
			if (d == null) return l;
			int[] p = (int[]) d[0];
			Dir out = (Dir) d[1];
			int top = p[1] + Math.max(2, genome.get("floor_height", 3)) - 1; // いちばん下の階の天井の下
			List<int[]> to = new ArrayList<>();
			g.forEach((x, y, z, c) -> {
				if (!(c.role() instanceof BuildingRole r) || !wallLike(r)) return;
				if (y < p[1] || (y <= top ? !ground : !upper)) return;
				if (x == p[0] && z == p[2] && y > p[1]) return; // 扉の上
				Dir face = null;
				for (Dir dir : Dir.values()) {
					int nx = x + dir.dx(), nz = z + dir.dz();
					if (g.inBounds(nx, y, nz) && (g.role(nx, y, nz) == LADDER || g.role(nx, y, nz) == DECOR_SIGN)) return; // はしご・看板の付いた壁は残す
					if (outside(g, x, y, z, dir)) face = dir;
				}
				if (face == null) return;
				Face f = face == out ? Face.FRONT : face == out.opposite() ? Face.BACK : Face.SIDE;
				if (faces.contains(f)) to.add(new int[] {x, y, z});
			});
			for (int[] q : to) {
				Cell c = g.get(q[0], q[1], q[2]);
				g.set(q[0], q[1], q[2], new Cell(WINDOW, c.facing(), c.corner()));
			}
			DecorSupport.prune(g);
			return l;
		};
	}

	/**
	 * 平らな屋根の屋上の手すり（R75。現代の家）。屋根の板（{@link BuildingRole#ROOF_TOP}）のふちの柱と梁の上の塀を、まわり全部そろえる：
	 * 上に1段あけば、塀を壁に戻してその上にガラスの手すり（窓のマス＝板ガラス）を置く。あかなければ、塀をガラスの手すりにする。
	 * 平らでない屋根には、この形（ふちの柱と梁の横に屋根の板）が無いので何もしない。
	 */
	static Layout roofRail(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		List<int[]> rail = new ArrayList<>();
		g.forEach((x, y, z, c) -> {
			if (c.role() != FRAME || !g.inBounds(x, y + 1, z)) return;
			if (!(g.role(x, y + 1, z) instanceof BuildingRole above) || !(wallLike(above) || above == WINDOW)) return;
			boolean slab = false;
			for (int dx = -1; dx <= 1 && !slab; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (g.inBounds(x + dx, y, z + dz) && g.role(x + dx, y, z + dz) == ROOF_TOP) {
						slab = true;
						break;
					}
				}
			}
			if (slab) rail.add(new int[] {x, y + 1, z});
		});
		if (rail.isEmpty()) return l;
		boolean room = true;
		for (int[] q : rail) {
			if (!g.inBounds(q[0], q[1] + 1, q[2]) || !((BuildingRole) g.role(q[0], q[1] + 1, q[2])).open()) room = false;
		}
		for (int[] q : rail) {
			if (room) {
				if (g.role(q[0], q[1], q[2]) == WINDOW) g.set(q[0], q[1], q[2], WALL);
				g.set(q[0], q[1] + 1, q[2], WINDOW);
			} else {
				g.set(q[0], q[1], q[2], WINDOW);
			}
		}
		DecorSupport.prune(g);
		return l;
	}

	/** {@code (x, y, z)} から {@code dir} へまっすぐ、空いたマスだけで敷地の端まで行けるか（その向きが外か）。 */
	private static boolean outside(RoleGrid g, int x, int y, int z, Dir dir) {
		int nx = x + dir.dx(), nz = z + dir.dz();
		if (!g.inBounds(nx, y, nz)) return false;
		for (; g.inBounds(nx, y, nz); nx += dir.dx(), nz += dir.dz()) {
			if (!(g.role(nx, y, nz) instanceof BuildingRole r) || !r.open()) return false;
		}
		return true;
	}

	/** 扉の上の、いちばん高い外が空いた壁に、時計の文字盤を1つ付ける（学校）。 */
	static Layout clockAboveDoor(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		Object[] d = door(g);
		if (d == null) return l;
		int[] p = (int[]) d[0];
		Dir out = (Dir) d[1];
		for (int y = g.height() - 1; y > p[1] + 1; y--) {
			if (!(g.role(p[0], y, p[2]) instanceof BuildingRole r) || !wallLike(r)) continue;
			int ox = p[0] + out.dx(), oz = p[2] + out.dz();
			if (!g.inBounds(ox, y, oz) || !((BuildingRole) g.role(ox, y, oz)).open()) continue;
			g.set(p[0], y, p[2], DECOR_CLOCK);
			return l;
		}
		return l;
	}

	/** 中の床に、1列おきに畑（耕した土と育った作物）を作る（温室）。扉からまっすぐの列は通り道に残す。行けない所ができるなら作らない。 */
	static Layout cropsInside(Layout l, Genome genome, Site site) {
		RoleGrid g = l.grid();
		Object[] d = door(g);
		if (d == null) return l;
		int[] p = (int[]) d[0];
		Dir out = (Dir) d[1];
		Dir side = out.clockwise();
		int y = p[1];
		List<Pos> crops = new ArrayList<>();
		for (int x = 0; x < g.width(); x++) {
			for (int z = 0; z < g.depth(); z++) {
				int s = (x - p[0]) * side.dx() + (z - p[2]) * side.dz();
				if (s % 2 == 0) continue; // 扉の列と、1列おきは通り道
				if (g.role(x, y, z) != AIR || g.role(x, y - 1, z) != FLOOR || !g.inBounds(x, y + 1, z) || g.role(x, y + 1, z) != AIR) continue;
				boolean nearStairs = false, nearWall = true;
				int walls = 0;
				for (Dir dir : Dir.values()) {
					BuildingRole r = (BuildingRole) g.role(x + dir.dx(), y, z + dir.dz());
					if (r == STAIR || r == LADDER || r == DOOR_LOWER || r == FURNACE) nearStairs = true;
					if (r != AIR && r != CROP) walls++;
				}
				if (nearStairs || walls > 2) continue;
				crops.add(new Pos(x, y, z));
			}
		}
		if (crops.isEmpty()) return l;
		for (Pos q : crops) {
			g.set(q.x(), q.y() - 1, q.z(), FARMLAND);
			g.set(q.x(), q.y(), q.z(), CROP);
		}
		java.util.Set<Pos> at = new java.util.HashSet<>(crops);
		List<List<Pos>> rooms = new ArrayList<>();
		for (List<Pos> room : l.rooms()) rooms.add(room.stream().filter(q -> !at.contains(q)).toList());
		List<Pos> inside = l.inside().stream().filter(q -> !at.contains(q)).toList();
		Layout done = new Layout(g, l.start(), rooms, inside, l.materials(), l.fixes());
		if (BuildingChecks.of(done).passes(g)) return done;
		for (Pos q : crops) {
			g.set(q.x(), q.y() - 1, q.z(), FLOOR);
			g.set(q.x(), q.y(), q.z(), AIR);
		}
		return l;
	}

	// ---- 現代（R58） ----

	private static final java.util.Set<Face> ALL_FACES = java.util.EnumSet.allOf(Face.class);

	/** 現代の家の元：平らな屋根・煙突なし・よろい戸なし。 */
	private static PresetLayout.Builder modern(String id) {
		return cottage(id).weights("roof_pitch", 1, 4, 4, 4).fix("plan", 0).fix("engawa", 0).fix("dormers", 0).fix("chimney", 0).fix("shutters", 0).fix("window_boxes", 0)
				.fix("window_shape", 0).fix("lower_wall", 0);
	}

	/**
	 * 現代の家：箱、2階の張り出し（上の箱のずれ）、裏は全面ガラス、正面も2階より上は全面ガラス。屋根は平ら（既定）・片流れ・切妻・寄棟（2026-12-06 に選べるようにした）。
	 * らしさ（R75、2026-12-07）：平らな屋根・張り出し・大きな窓・詰まった窓の並びが出やすい（小屋と見分けられるように）。
	 * 平らな屋根なら屋上のまわりにガラスの手すり（2026-12-08）。
	 */
	public static final PresetLayout MODERN_HOUSE = modern("modern_house")
			.range("width", 7, 13, 9).range("depth", 7, 11, 9).range("floors", 1, 2, 2).range("jetty", 0, 1, 1, 1, 3)
			.choose("roof_shape", 0, 3, 2, 0, 1).weights("roof_shape", 6, 2, 1, 1).range("window_size", 1, 2, 2, 1, 3).weights("window_gap", 3, 2, 1)
			.fix("banner", 0)
			.finish(glassWalls(java.util.EnumSet.of(Face.BACK), true, true)).finish(glassWalls(java.util.EnumSet.of(Face.FRONT), false, true))
			.finish(Presets::roofRail)
			.build();

	/** アパート：横に長い 2〜3階。窓が並ぶ。 */
	public static final PresetLayout APARTMENT = modern("apartment")
			.range("width", 11, 19, 13).range("depth", 7, 11, 9).range("floors", 2, 3, 3)
			.choose("roof_shape", 0, 3, 0, 11, 12).weights("roof_shape", 3, 3, 1, 1).range("window_gap", 2, 3, 2).fix("window_size", 1).fix("jetty", 0).fix("porch", 0)
			.build();

	/** マンション：4〜10階建て（敷地が高い時だけ5階から上。Q45）、平らな屋根、大きな窓、明かり。 */
	public static final PresetLayout MANSION = modern("mansion")
			.range("width", 11, 19, 13).range("depth", 9, 15, 11).range("floors", 4, 10, 4).fix("floor_height", 3)
			.fix("roof_shape", 3).range("window_gap", 2, 3, 2).range("window_size", 1, 2, 2).fix("jetty", 0).fix("lights", 1)
			.build();

	/** ビル：3〜10階（敷地が高い時だけ5階から上。Q45）、上の階は全面ガラス。入口のひさし（ポーチ）。 */
	public static final PresetLayout OFFICE = modern("office")
			.range("width", 9, 17, 11).range("depth", 9, 15, 11).range("floors", 3, 10, 4).range("floor_height", 3, 4, 3)
			.fix("roof_shape", 3).fix("window_size", 2).fix("jetty", 0).range("porch", 0, 1, 1).fix("planters", 0)
			.finish(glassWalls(ALL_FACES, false, true))
			.build();

	/** お店：平屋、正面は全面ガラス、扉の横に看板。 */
	public static final PresetLayout SHOP = modern("shop")
			.range("width", 7, 11, 7).range("depth", 5, 9, 7).fix("floors", 1)
			.choose("roof_shape", 0, 3, 0, 1, 11, 12).weights("roof_shape", 3, 3, 3, 1, 1).fix("window_size", 2).fix("jetty", 0).range("porch", 0, 1, 1)
			.finish(Presets::signByDoor).finish(glassWalls(java.util.EnumSet.of(Face.FRONT), true, false))
			.build();

	/** 駅：高い床（ホーム）の上に、柱と屋根。ベンチと明かり。 */
	public static final PresetLayout STATION = PresetLayout.of("station", Layouts.GAZEBO)
			.fix("plan", 0).range("size", 9, 13, 11).range("post_height", 3, 4, 3).fix("floor_raise", 1)
			.choose("roof_shape", 0, 0, 2).weights("roof_shape", 3, 2).fix("railing", 0).fix("benches", 1).fix("lights", 1)
			.minSite(new Site(9, 9, 7))
			.build();

	/** 学校：横に長い 2階建て。窓の列。正面の上に時計。 */
	public static final PresetLayout SCHOOL = modern("school")
			.range("width", 15, 25, 19).range("depth", 9, 13, 11).fix("floors", 2)
			.choose("roof_shape", 1, 0, 1, 3, 11, 12).weights("roof_shape", 3, 3, 3, 1, 2).range("window_gap", 2, 3, 2).range("window_size", 1, 2, 1).fix("jetty", 0)
			.range("porch", 0, 1, 1)
			.finish(Presets::clockAboveDoor)
			.build();

	/** ガレージ：納屋の作りで、大きな入口。屋根裏・馬房・干し草なし。 */
	public static final PresetLayout GARAGE = PresetLayout.of("garage", Layouts.BARN)
			.range("width", 7, 11, 9).range("depth", 9, 13, 9).range("wall_height", 4, 5, 4).fix("loft", 0).fix("lean_to", 0)
			.choose("roof_shape", 0, 0, 2, 3).weights("roof_shape", 1, 1, 3).choose("big_door", 0, 0, 2).fix("stalls", 0).fix("hay", 0).fix("pens", 0).fix("lower_wall", 0)
			.build();

	/** 温室：平屋、壁は全面ガラス、中に畑。 */
	public static final PresetLayout GREENHOUSE = modern("greenhouse")
			.range("width", 7, 13, 9).range("depth", 7, 13, 11).fix("floors", 1).fix("floor_height", 4)
			.choose("roof_shape", 0, 0, 1, 11).weights("roof_shape", 1, 1, 3).fix("window_size", 2).fix("jetty", 0).fix("porch", 0).fix("planters", 0).fix("lights", 0)
			.fix("banner", 0).fix("wall_depth", 0)
			.finish(glassWalls(ALL_FACES, true, true)).finish(Presets::cropsInside)
			.build();

	public static final List<LayoutBuilder> MODERN = List.of(MODERN_HOUSE, APARTMENT, MANSION, OFFICE, SHOP, STATION, SCHOOL, GARAGE, GREENHOUSE);

	// ---- そのほか（R61） ----

	/** 魔法使いの塔：細く高い塔、細る胴、とんがり屋根か玉ねぎ屋根。 */
	public static final PresetLayout WIZARD_TOWER = PresetLayout.of("wizard_tower", Layouts.TOWER)
			.fix("plan", 0).range("girth", 5, 9, 5).range("height", 14, 40, 22).range("taper", 1, 2, 1)
			.choose("roof_shape", 0, 0, 4).range("roof_pitch", 2, 3, 3)
			.build();

	/** ツリーハウスの小屋（種類にはしない。ツリーハウスの上に置く）。 */
	static final PresetLayout TREEHOUSE_HUT = cottage("treehouse_hut")
			.range("width", 5, 7, 5).range("depth", 5, 7, 5).fix("floors", 1)
			.fix("plan", 0).fix("jetty", 0).fix("engawa", 0).fix("foundation", 0)
			.choose("roof_shape", 0, 0, 1, 4).fix("dormers", 0)
			.fix("porch", 0).fix("chimney", 0).fix("planters", 0).fix("lower_wall", 0)
			.build();

	/** ツリーハウス：幹の上の小屋。はしごで上る。屋根のまわりに葉。 */
	public static final TreehouseLayout TREEHOUSE = new TreehouseLayout(TREEHOUSE_HUT);

	/** 港の倉庫の建物（種類にはしない）：高い土台の納屋。 */
	static final PresetLayout HARBOR_WAREHOUSE = PresetLayout.of("harbor_warehouse", Layouts.BARN)
			.range("width", 9, 15, 11).range("depth", 9, 17, 11).range("wall_height", 4, 6, 5).range("loft", 0, 1, 1).fix("lean_to", 0)
			.fix("foundation", 1).choose("roof_shape", 0, 0, 2).choose("big_door", 1, 0, 2)
			.fix("stalls", 0).fix("hay", 0).fix("pens", 0)
			.build();

	/** 港の倉庫：倉庫と、正面の桟橋（柱の上の板の道）。 */
	public static final HarborLayout HARBOR = new HarborLayout(HARBOR_WAREHOUSE);

	public static final List<LayoutBuilder> OTHER = List.of(WIZARD_TOWER, TREEHOUSE, HARBOR);
}
