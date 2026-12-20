package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/**
 * 小屋を数で表したもの。遺伝子から作り（{@link #fromGenome}）、直す決まり（{@code core/layout/fix}）が変え、
 * {@link HouseLayout} が役割の格子にする。正面（扉の面）は南（z の大きい方）。
 *
 * <p>高さ：土台は y = 0〜{@code foundation - 1}。階 k の床は {@link #floorY(int)}、その上に {@code floorHeight} マスの部屋。
 * いちばん上の床（天井）は {@link #ceilingY()}、屋根はその1つ上から。
 */
public final class HousePlan extends BuildingPlan {
	public static final int MIN_BODY = 4;
	public static final int MIN_FLOOR_HEIGHT = 3;
	/** 階の数の上（マンション・ビルの 10階。小屋などは種類のデータの範囲で 4階まで。Q45）。 */
	public static final int MAX_FLOORS = 10;
	public static final int MAX_PITCH = 6;
	public static final int MIN_WING_EXT = 3;
	/** ロの字（R53）にできる本体の幅・奥行きの下（Q36）。 */
	public static final int MIN_COURT_BODY = 11;
	/** ロの字の中庭の幅・奥行きの下（Q36）。 */
	public static final int MIN_COURT = 3;
	/** ロの字の棟の奥行きの上。 */
	public static final int MAX_RING = 5;

	/** 張り出しの場所（正面から見て）。正面（R101）は後ろに足した（遺伝子の値 3）。 */
	public enum Side { LEFT, RIGHT, BACK, FRONT }

	/** 本体の壁。 */
	public enum Wall { FRONT, BACK, LEFT, RIGHT }

	/** 張り出し（翼）。本体と壁1枚を共にする。 */
	public static final class Wing {
		public Side side;
		/** 外へ出る長さ（共にする壁は数えない）。 */
		public int ext;
		/** 本体の壁に沿った長さ（両側の壁を含む）。 */
		public int len;
		/** 本体の壁のはしから、張り出しの始まりまで。 */
		public int offset;
		/** 本体の壁の、張り出しへの出入口の場所（壁のはしからの番号）。 */
		public int opening;
		/** 本体と同じ高さの棟（R53。false なら1階だけで、片流れの屋根）。 */
		public boolean full;
		/** 高さの遺伝子（0 1階だけ・1 本体と同じ・2 1階低い・3 1階高い。R102）。 */
		public int height;
		/** 場所の遺伝子（0 真ん中・1 前の角（後ろ・正面は左の角）・2 後ろの角（右の角）。R98）。 */
		public int pos;
		/** 出の遺伝子（0 今の出・1 本体の半分・2 本体と同じ。R99）。 */
		public int reach;
		/** 出の遺伝子が 0 の時の出（{@code MIN_WING_EXT} ＋ 大きさ）。 */
		public int baseExt;

		public Wing(Side side, int ext, int len, int offset) {
			this.side = side;
			this.ext = ext;
			this.len = len;
			this.offset = offset;
			this.baseExt = ext;
		}

		/** 高さを変える（棟かどうかも合わせる）。 */
		public void setHeight(int h) {
			height = h;
			full = h != 0;
		}
	}

	/** 窓。{@code along} は壁のはしからの番号、{@code bottom} は床からの高さ（1 なら床の1つ上の段）。 */
	public static final class Window {
		public final Wall wall;
		public final int floor;
		public int along;
		public final int width;
		public final int height;

		public Window(Wall wall, int floor, int along, int width, int height) {
			this.wall = wall;
			this.floor = floor;
			this.along = along;
			this.width = width;
			this.height = height;
		}

		public int end() {
			return along + width - 1;
		}
	}

	public int width;
	public int depth;
	public int floors;
	public int floorHeight;
	public final List<Wing> wings = new ArrayList<>();
	/** 2階から上を正面へ張り出す遺伝子（0 なし・1 1マス）。1階だけの時は張り出さない（{@link #jettyOut()}）。 */
	public int jetty;

	public RoofShape roof;
	public int pitch;
	public int eaves;
	public boolean ridgeAlongX;
	public int dormers;
	/** 屋根の窓の形（0 屋根に埋めた窓・1 出っ張るドーマー。R82）。 */
	public int dormerStyle;
	/** 屋根のふちを柱と梁の材料で縁取るか。 */
	public boolean roofTrim;
	/** 張り出しの屋根の段の上限（直す決まり「張り出しの屋根」が決める）。 */
	public int wingRoofCap = Integer.MAX_VALUE;
	/** 屋根の高さの上限（R94。0 なし・1 高さの 3分の2・2 半分）。 */
	public int roofCap;
	/** 妻側の出（R95。0 軒と同じ・1 軒より 1 少ない・2 軒より 1 多い）。 */
	public int gableEaves;
	/** 棟をずらす（R96。0 真ん中・1 前（棟が奥へ向く時は左）・2 後ろ（右））。 */
	public int ridgeOffset;
	/** 屋根の付け根を上げる段の数（R97）。 */
	public int kneeWall;
	/**
	 * 屋根の高さの上限（R94）を、敷地の高さに合わせる時にも使うか。遺伝子 {@code roof_cap} のある設計図だけ（前の版の設計図は、
	 * 入らない時に今までどおり煙突を取って平らにする。形を変えないため）。
	 */
	public boolean capToFit;

	/** 扉の場所の遺伝子（0 真ん中・1 左寄り・2 右寄り）。 */
	public int doorPos;
	/** 扉の場所（正面の壁のはしからの番号）。 */
	public int doorAlong;
	public int windowGap;
	public int windowWidth;
	public int windowHeight;
	public int windowSill;
	public final List<Window> windows = new ArrayList<>();

	public int porch;
	/** 煙突の場所（無ければ null）。 */
	public Side chimney;
	/** 煙突の場所（その側の壁のはしからの番号）。 */
	public int chimneyAlong;
	/** 植え込みの場所（正面の壁のはしからの番号）。 */
	public final TreeSet<Integer> planters = new TreeSet<>();
	public boolean wantPlanters;
	public boolean windowBoxes;
	public boolean shutters;
	public boolean lights;
	public boolean banner;
	/** 1階の壁を差し色の材料にする（0 なし・1 いちばん下の段（腰壁）・2 1階の壁ぜんぶ）。 */
	public int lowerWall;
	/** 細かい形（R47。0 なし・1 窓台・2 窓台と軒の下の飾りと柱の根元）。 */
	public int detail;
	/** 壁の奥行き（R57、design.md 2.17。0 平ら・1 柱を出す・2 窓を下げる・3 両方）。 */
	public int wallDepth;
	/** 出窓（R57。正面の1階の、扉からいちばん遠い窓。{@link #bay()}）。 */
	public boolean bayWindow;
	/** 窓の形（R62。0 四角・1 アーチ）。 */
	public int windowShape;
	/** 平面の形（R53。0 箱・1 ロの字）。 */
	public int plan;
	/** 縁側（R53。1階の正面に、床の高さの板の段と軒）。 */
	public boolean engawa;
	/** 1階から2階へは階段（false ならはしご）。2階より上は、いつもはしご。 */
	public boolean stairs;
	// ---- 内装・部屋割り・斜面（段階27、R114〜R118、design.md 2.32）。遺伝子が無ければ 0（前の版と同じ形） ----
	/** 階段の形の遺伝子（0 まっすぐ・1 折り返し。R117）。 */
	public int stairShape;
	/** 1階から2階の階段が折り返し（直す決まり {@code FloorAccess} が決める。{@link #stairs} も true）。 */
	public boolean switchback;
	/** 床の模様（0 一色・1 市松・2 縁取り・3 真ん中にじゅうたん。R114）。 */
	public int floorPattern;
	/** 中の明かり（0 なし・1 吊る・2 壁・3 床。R114）。 */
	public int innerLight;
	/** 内装の段階（0 なし・1 小物・2 最低限・3 ふつう。R115）。 */
	public int interiorLevel;
	/** 部屋の役割の並びのずれ（R116・Q81）。 */
	public int roomTheme;
	/** 1つの階の部屋の数（R117。直す決まり {@code rooms} が減らすことがある）。 */
	public int rooms;
	/** 仕切りの向き（0 左右に分ける＝仕切りが前後に走る・1 前後に分ける。R117）。 */
	public int partitionDir;
	/** 左・右の壁の外に要る余り（水車小屋の車。段階11、design.md 2.16）。小屋では 0。 */
	public int extraLeft;
	public int extraRight;

	// ---- 付ける物（段階11、R51、design.md 2.16）。付ける物が無ければ、前の版と同じ形 ----
	/** 庭に置く物の、敷地の角の大きさの上（付ける物だけの敷地。小屋の敷地が小さければそちら）。 */
	public static final int YARD_SITE = 15;
	/** 付ける物（無ければ null）。遺伝子 {@code attach_kind} の値は {@link #attachIndex}。 */
	public Attachment attach;
	public int attachIndex;
	/** 場所（0 左前・1 右前・2 左後ろ・3 右後ろ）。 */
	public int attachPlace;
	/** 大きさ・高さ・形の型・屋根の型（0〜2）。 */
	public int attachSize;
	public int attachHeight;
	public int attachStyle;
	public int attachRoof;
	/** 本体のまわり（{@link #totalWidth()} の箱）の西・北のはしの下と、東・南のはしの上（庭に置く物のために寄せる。直す決まり {@code FitSite}）。 */
	public int extentMinX = Integer.MIN_VALUE;
	public int extentMaxX = Integer.MAX_VALUE;
	public int extentMinZ = Integer.MIN_VALUE;
	public int extentMaxZ = Integer.MAX_VALUE;
	private final Genome genome;
	private int[] yardKey;
	private Layout yardLayout;
	private int[] yardBox;

	private HousePlan(Genome g, Site site, MaterialLookup lookup) {
		super(g, site, lookup);
		this.genome = g;
	}

	public static HousePlan fromGenome(Genome g, Site site, MaterialLookup lookup) {
		return fromGenome(g, site, lookup, List.of());
	}

	/**
	 * @param attachments 付ける物の一覧（遺伝子 {@code attach_kind} の 1, 2, … 番。付けられない物は null）
	 */
	public static HousePlan fromGenome(Genome g, Site site, MaterialLookup lookup, List<Attachment> attachments) {
		HousePlan p = new HousePlan(g, site, lookup);
		int k = g.get("attach_kind", 0);
		if (k >= 1 && k <= attachments.size() && attachments.get(k - 1) != null) {
			p.attach = attachments.get(k - 1);
			p.attachIndex = k;
			p.attachPlace = Math.floorMod(g.get("attach_place", 0), 4);
			p.attachSize = gene(g, "attach_size", 0, 0, 2);
			p.attachHeight = gene(g, "attach_height", 0, 0, 2);
			p.attachStyle = gene(g, "attach_style", 0, 0, 2);
			p.attachRoof = gene(g, "attach_roof", 0, 0, 2);
		}
		p.width = gene(g, "width", 7, MIN_BODY, Site.MAX_SIDE);
		p.depth = gene(g, "depth", 7, MIN_BODY, Site.MAX_SIDE);
		p.floors = gene(g, "floors", 1, 1, MAX_FLOORS);
		p.floorHeight = gene(g, "floor_height", 3, MIN_FLOOR_HEIGHT, 6);
		p.foundation = gene(g, "foundation", 0, 0, 3);
		p.jetty = gene(g, "jetty", 0, 0, 1);
		int wingCount = gene(g, "wing_count", 0, 0, 2);
		for (int i = 1; i <= wingCount; i++) {
			Side side = Side.values()[Math.floorMod(g.get("wing" + i + "_side", i - 1), 4)];
			int size = gene(g, "wing" + i + "_size", 1, 0, 2);
			int along = p.sideLength(side);
			int len = Math.max(MIN_BODY, along * (2 + size) / 5);
			Wing w = new Wing(side, MIN_WING_EXT + size, len, (along - len) / 2);
			w.setHeight(gene(g, "wing" + i + "_height", 0, 0, 3));
			w.pos = gene(g, "wing" + i + "_pos", 0, 0, 2);
			w.reach = gene(g, "wing" + i + "_reach", 0, 0, 2);
			w.ext = p.reachExt(w);
			p.placeWing(w);
			p.wings.add(w);
		}
		int roof = g.get("roof_shape", 0);
		p.roof = switch (roof) {
			case 1 -> RoofShape.HIP;
			case 2 -> RoofShape.SHED;
			case 3 -> RoofShape.FLAT;
			case 4 -> RoofShape.GAMBREL;
			case 5 -> RoofShape.HIP_GABLE;
			case 6 -> RoofShape.MANSARD;
			case 7 -> RoofShape.SAWTOOTH;
			case 8 -> RoofShape.CURVED;
			case 9 -> RoofShape.STEP_GABLE;
			case 10 -> RoofShape.FALSE_FRONT;
			case 11 -> RoofShape.VAULT;
			case 12 -> RoofShape.DOME;
			default -> RoofShape.GABLE;
		};
		p.pitch = gene(g, "roof_pitch", 1, 0, MAX_PITCH);
		p.eaves = gene(g, "eaves", 1, 0, 2);
		p.roofCap = gene(g, "roof_cap", 0, 0, 2);
		p.capToFit = g.has("roof_cap");
		p.gableEaves = gene(g, "gable_eaves", 0, 0, 2);
		p.ridgeOffset = gene(g, "ridge_offset", 0, 0, 2);
		p.kneeWall = gene(g, "knee_wall", 0, 0, 2);
		p.ridgeAlongX = g.get("ridge_dir", 0) == 0;
		p.dormers = gene(g, "dormers", 0, 0, 3);
		p.dormerStyle = gene(g, "dormer_style", 0, 0, 1);
		p.roofTrim = g.get("roof_trim", 0) != 0;
		p.doorPos = gene(g, "door_pos", 0, 0, 2);
		p.windowGap = gene(g, "window_gap", 3, 1, 6);
		int size = gene(g, "window_size", 0, 0, 2);
		p.windowWidth = size == 2 ? 2 : 1;
		p.windowHeight = size == 0 ? 1 : 2;
		p.windowSill = gene(g, "window_sill", 1, 1, 2);
		p.porch = gene(g, "porch", 0, 0, 2);
		int chimney = gene(g, "chimney", 0, 0, 3);
		p.chimney = chimney == 0 ? null : Side.values()[chimney - 1];
		p.wantPlanters = g.get("planters", 0) != 0;
		p.windowBoxes = g.get("window_boxes", 0) != 0;
		p.shutters = g.get("shutters", 0) != 0;
		p.lights = g.get("lights", 0) != 0;
		p.banner = g.get("banner", 0) != 0;
		p.lowerWall = gene(g, "lower_wall", 0, 0, 2);
		p.detail = gene(g, "detail", 0, 0, 2);
		p.wallDepth = gene(g, "wall_depth", 0, 0, 3);
		p.bayWindow = g.get("bay_window", 0) != 0;
		p.plan = gene(g, "plan", 0, 0, 1);
		p.windowShape = gene(g, "window_shape", 0, 0, 1);
		p.engawa = g.get("engawa", 0) != 0;
		p.stairShape = gene(g, "stair_shape", 0, 0, 1);
		p.floorPattern = gene(g, "floor_pattern", 0, 0, 3);
		p.innerLight = gene(g, "inner_light", 0, 0, 3);
		p.interiorLevel = gene(g, "interior_level", 0, 0, 3);
		p.roomTheme = Math.floorMod(g.get("room_theme", 0), 4);
		p.rooms = gene(g, "rooms", 1, 1, 4);
		p.partitionDir = gene(g, "partition_dir", 0, 0, 1);
		p.updateDoor();
		return p;
	}

	// ---- 形から出る数 ----

	/** 屋根が本体から外へ出る長さ（平らな屋根は 0）。 */
	public int eavesOut() {
		return flatRoof() ? 0 : eaves;
	}

	/** 妻側（三角の側）のある屋根の形か（R95。段の破風は破風の壁が屋根より高いので入れない）。 */
	public boolean hasGables() {
		return roof == RoofShape.GABLE || roof == RoofShape.GAMBREL || roof == RoofShape.CURVED || roof == RoofShape.SHED || roof == RoofShape.VAULT;
	}

	/** 屋根が妻側（棟のはし）で本体から外へ出る長さ（R95。妻側の無い形は軒と同じ）。 */
	public int gableOut() {
		int e = eavesOut();
		if (!hasGables()) return e;
		return switch (gableEaves) {
			case 1 -> Math.max(0, e - 1);
			case 2 -> Math.min(3, e + 1);
			default -> e;
		};
	}

	/** 丸い屋根（かまぼこ屋根・ドーム。R104・R105）か。 */
	public boolean roundRoof() {
		return roof == RoofShape.VAULT || roof == RoofShape.DOME;
	}

	/** 屋根の高さの上限（R94）を使う形か。 */
	public boolean capsRoof() {
		return !flatRoof() && !roundRoof();
	}

	/** 屋根が左右の壁の外へ出る長さ（ロの字は軒と妻側の大きい方）。 */
	public int roofOutX() {
		if (court()) return Math.max(eavesOut(), gableOut());
		return ridgeAlongX ? gableOut() : eavesOut();
	}

	/** 屋根が正面・裏の壁の外へ出る長さ。 */
	public int roofOutZ() {
		if (court()) return Math.max(eavesOut(), gableOut());
		return ridgeAlongX ? eavesOut() : gableOut();
	}

	/** 屋根の付け根を上げる段の数（R97。平らな屋根では 0）。 */
	public int kneeOut() {
		return flatRoof() ? 0 : kneeWall;
	}

	/**
	 * 棟をずらす量（R96）：棟と直角の向きの添え字の大きい方へのマスの数（負なら小さい方へ）。切妻・反り屋根・段の破風で、屋根の長方形の棟と直角の辺が 7 以上の時だけ。
	 * 量は、その辺の 4分の1（1 以上）から、長い側の屋根が「壁の線で 1段（天井の段）・軒先で 2段」より下りず、部屋の上にかからない所まで減らしたもの。
	 * 長い側に1階だけの張り出しがある時はずらさない（張り出しの屋根とぶつかる）。
	 */
	public int ridgeShift() {
		if (ridgeOffset == 0 || court()) return 0;
		if (roof != RoofShape.GABLE && roof != RoofShape.CURVED && roof != RoofShape.STEP_GABLE) return 0;
		int e = eavesOut();
		int across = ridgeAlongX ? depth + jettyOut() + 2 * e : width + 2 * e;
		if (across < 7) return 0;
		// 棟が横向き：1 は前（南、z の大きい方）。棟が奥へ：1 は左（西、x の小さい方）
		boolean toLarger = ridgeAlongX ? ridgeOffset == 1 : ridgeOffset == 2;
		Side longSide = ridgeAlongX ? (toLarger ? Side.BACK : null) : (toLarger ? Side.LEFT : Side.RIGHT);
		for (Wing w : wings) if (!w.full && w.side == longSide) return 0;
		int curved = roof == RoofShape.CURVED ? 1 : 0; // 反り屋根は軒先の1マスが平ら
		for (int s = Math.max(1, across / 4); s >= 1; s--) {
			// 長い側のふちからの距離：e が壁の線、e + 1 が部屋の上
			int wall = Roof.steps(e - 2 * s - (e - 2 * s >= 1 ? curved : 0), pitch), inner = Roof.steps(e + 1 - 2 * s - (e + 1 - 2 * s >= 1 ? curved : 0), pitch);
			if (wall >= -1 && inner >= 0) return toLarger ? s : -s;
		}
		return 0;
	}

	/** 本体の四隅の柱と床の段の梁を、壁の面の1マス外にも出すか（R57）。 */
	public boolean postsOut() {
		return wallDepth == 1 || wallDepth == 3;
	}

	/** 窓を1マス奥へ下げるか（R57）。 */
	public boolean recessWindows() {
		return wallDepth >= 2;
	}

	/** 出窓にする窓：正面の1階の窓のうち、扉からいちばん遠いもの（出窓なし・窓が無ければ null）。 */
	public Window bay() {
		if (!bayWindow) return null;
		Window pick = null;
		int best = -1;
		for (Window w : windows) {
			if (w.wall != Wall.FRONT || w.floor != 0) continue;
			int dist = Math.abs(2 * doorAlong - w.along - w.end());
			if (dist > best) {
				best = dist;
				pick = w;
			}
		}
		return pick;
	}

	/** 平らな屋根（看板壁も。R62）か。 */
	public boolean flatRoof() {
		return roof == RoofShape.FLAT || roof == RoofShape.FALSE_FRONT;
	}

	/** 看板壁の、屋根より上の高さ（R62）。 */
	public int falseFrontHeight() {
		return roof == RoofShape.FALSE_FRONT ? Math.max(2, Math.min(4, width / 3)) : 0;
	}

	/** アーチの窓にするか（R62。窓の幅が 2 の時だけ）。 */
	public boolean archWindows() {
		return windowShape == 1 && windowWidth >= 2 && windowHeight >= 2;
	}

	/** 2階から上が正面へ出る長さ（1階だけなら 0）。 */
	public int jettyOut() {
		return floors >= 2 ? jetty : 0;
	}

	/** 張り出しの出（R99）：出の遺伝子から。今の出（{@link Wing#baseExt}）より短くしない。 */
	public int reachExt(Wing w) {
		int along = w.side == Side.BACK || w.side == Side.FRONT ? width : depth;
		return switch (w.reach) {
			case 1 -> Math.max(w.baseExt, along / 2);
			case 2 -> Math.max(w.baseExt, along - 1);
			default -> w.baseExt;
		};
	}

	/** 張り出しを場所の遺伝子（R98）の所に置く：真ん中、または外のふちを本体の角にそろえる。 */
	public void placeWing(Wing w) {
		int along = sideLength(w.side);
		w.offset = switch (w.pos) {
			// 横の張り出しは 1 前（南、番号の大きい方）・2 後ろ。後ろ・正面は 1 左（番号の小さい方）・2 右
			case 1 -> w.side == Side.LEFT || w.side == Side.RIGHT ? along - w.len : 0;
			case 2 -> w.side == Side.LEFT || w.side == Side.RIGHT ? 0 : along - w.len;
			default -> (along - w.len) / 2;
		};
		w.offset = Math.max(0, Math.min(along - w.len, w.offset));
	}

	/** 張り出しの階の数（1階だけ・本体と同じ・1階低い・1階高い。R102）。 */
	public int wingFloors(Wing w) {
		return switch (w.height) {
			case 0 -> 1;
			case 2 -> Math.max(1, floors - 1);
			case 3 -> Math.min(4, floors + 1);
			default -> floors;
		};
	}

	/** 張り出しの天井（いちばん上の床）の y。 */
	public int wingCeilingY(Wing w) {
		return floorY(wingFloors(w));
	}

	/** 本体と棟の天井のいちばん高い y（1階高い棟（R102）があれば、その天井）。 */
	public int topCeilingY() {
		int c = ceilingY();
		for (Wing w : wings) if (w.full) c = Math.max(c, wingCeilingY(w));
		return c;
	}

	/** 正面の張り出し（R101。無ければ null）。 */
	public Wing frontWing() {
		for (Wing w : wings) if (w.side == Side.FRONT) return w;
		return null;
	}

	/** 扉が正面の棟の正面にあるか（本体の正面に3マスの空きが無い時。Q69）。 */
	public boolean doorOnWing;

	/** 扉のある壁の z（ふつうは本体の正面。正面の棟の正面のこともある）。 */
	public int doorZ() {
		Wing w = frontWing();
		return doorOnWing && w != null ? z1() + w.ext : z1();
	}

	/** そのマスの天井（いちばん上の床）の y：本体と、そのマスにかかる棟の天井の高い方（平面の外なら本体）。 */
	public int ceilingAt(int x, int z) {
		int c = -1;
		if (x >= x0() && x <= x1() && z >= z0() && z <= zTop()) c = ceilingY();
		for (Wing w : wings) {
			if (!w.full) continue;
			int[] b = HouseLayout.wingBox(this, w);
			if (x >= b[0] && x <= b[2] && z >= b[1] && z <= b[3]) c = Math.max(c, wingCeilingY(w));
		}
		return c < 0 ? ceilingY() : c;
	}

	/** 張り出しが本体の外へ出る長さ（棟は屋根の軒も入れる）。 */
	public int wingExt(Side side) {
		int e = 0;
		// 棟の張り出しの外のはしは妻側（棟は本体から外へ向く。R95）
		for (Wing w : wings) if (w.side == side) e = Math.max(e, w.ext + (w.full ? gableOut() : 0));
		return e;
	}

	// ---- ロの字（R53） ----

	public boolean court() {
		return plan == 1;
	}

	/** ロの字の棟の奥行き（外の壁と中庭の側の壁を入れる）。 */
	public int ring() {
		return Math.min(MAX_RING, (Math.min(width, depth) - MIN_COURT) / 2);
	}

	/** 中庭（壁を入れない）：{x0, z0, x1, z1}。ロの字でなければ null。 */
	public int[] courtBox() {
		if (!court()) return null;
		int t = ring();
		return new int[] {x0() + t, z0() + t, x1() - t, z1() - t};
	}

	/** 中庭へ出る扉の x（正面の棟の、中庭の側の壁。扉の場所に近い所）。 */
	public int courtDoorX() {
		int[] c = courtBox();
		return Math.max(c[0], Math.min(c[2], x0() + doorAlong));
	}

	/** 平面で建物のあるマスか（本体から中庭を除いた所と、棟の張り出し）。 */
	public boolean inFootprint(int x, int z) {
		if (x >= x0() && x <= x1() && z >= z0() && z <= zTop()) {
			int[] c = courtBox();
			return c == null || x < c[0] || x > c[2] || z < c[1] || z > c[3];
		}
		for (Wing w : wings) {
			if (!w.full) continue;
			int[] b = HouseLayout.wingBox(this, w);
			if (x >= b[0] && x <= b[2] && z >= b[1] && z <= b[3]) return true;
		}
		return false;
	}

	/** 平面の外のふち（横の隣のどれかが建物の外か中庭）か。 */
	public boolean footprintEdge(int x, int z) {
		return inFootprint(x, z) && (!inFootprint(x - 1, z) || !inFootprint(x + 1, z) || !inFootprint(x, z - 1) || !inFootprint(x, z + 1));
	}

	/**
	 * 屋根の高さの表：本体（ロの字なら4つの棟）と、本体と同じ高さの張り出し（棟）を、それぞれの軒の広さで作って重ね、高い方を取る。
	 * 屋根の無いマスは -1。表の西・北のはしは {@link #roofOrigin()}。棟の向きは、張り出しは本体から外へ、ロの字の棟は長い向き。
	 */
	public int[][] mergedRoof() {
		List<int[]> parts = roofParts();
		if (parts.size() == 1 && !court()) return roofLevels();
		int[] o = roofOrigin(parts);
		int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (int[] r : parts) {
			maxX = Math.max(maxX, r[0] + r[2] - 1);
			maxZ = Math.max(maxZ, r[1] + r[3] - 1);
		}
		int[][] lv = new int[maxX - o[0] + 1][maxZ - o[1] + 1];
		for (int[] col : lv) Arrays.fill(col, Roof.NONE);
		List<int[][]> levels = new ArrayList<>();
		int raw = Integer.MIN_VALUE;
		for (int n = 0; n < parts.size(); n++) {
			int[] r = parts.get(n);
			// 棟をずらすのは本体の屋根だけ（いちばん初めの長方形。ロの字ではずらさない）
			int[][] part = Roof.levels(roof, r[2], r[3], pitch, r[4] == 1, n == 0 ? ridgeShift() : 0, true);
			levels.add(part);
			raw = Math.max(raw, Roof.max(part));
		}
		// 屋根の高さの上限（R94）は、それぞれの屋根の付け根からの高さで切る（1階低い・高い棟（R102）も同じ上限）
		int limit = capLimit(raw);
		for (int n = 0; n < parts.size(); n++) {
			int[] r = parts.get(n);
			int[][] part = levels.get(n);
			int delta = r.length > 5 ? r[5] : 0;
			for (int i = 0; i < r[2]; i++) {
				for (int j = 0; j < r[3]; j++) {
					int a = r[0] - o[0] + i, b = r[1] - o[1] + j;
					if (part[i][j] != Roof.NONE) lv[a][b] = Math.max(lv[a][b], Math.min(part[i][j], limit) + delta);
				}
			}
		}
		return lv;
	}

	/** 屋根の高さの上限（R94）：棟の高さ {@code max} の時、これより高いマスを切る高さ（切らなければ {@code Integer.MAX_VALUE}）。 */
	private int capLimit(int max) {
		if (roofCap <= 0 || !capsRoof() || max <= 1) return Integer.MAX_VALUE;
		return Math.max(1, roofCap == 1 ? max * 2 / 3 : max / 2);
	}

	/** 屋根の高さの上限（R94）：上限より高いマスを上限にする。棟が1段以下の時は切らない。 */
	private void cap(int[][] lv) {
		int limit = capLimit(Roof.max(lv));
		for (int[] col : lv) for (int j = 0; j < col.length; j++) if (col[j] > limit) col[j] = limit;
	}

	/** {@link #mergedRoof()} の表の西・北のはし {x, z}。 */
	public int[] roofOrigin() {
		return roofOrigin(roofParts());
	}

	private static int[] roofOrigin(List<int[]> parts) {
		int x = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
		for (int[] r : parts) {
			x = Math.min(x, r[0]);
			z = Math.min(z, r[1]);
		}
		return new int[] {x, z};
	}

	/**
	 * 屋根の長方形の一覧 {西のはし, 北のはし, 幅, 奥行き, 棟が x の向きなら 1}（軒を入れる）。いちばん初めは本体（ロの字は正面の棟）。
	 * 棟の向きの両はし（妻側）は妻側の出（R95）、ほかは軒の出だけ広げる。
	 */
	private List<int[]> roofParts() {
		int e = eavesOut(), ge = gableOut(), x0 = x0(), z0 = z0(), x1 = x1(), zt = zTop();
		List<int[]> parts = new ArrayList<>();
		if (court()) {
			int t = ring();
			parts.add(new int[] {x0 - ge, z0 - e, width + 2 * ge, t + 2 * e, 1});
			parts.add(new int[] {x0 - ge, zt - (t - 1) - jettyOut() - e, width + 2 * ge, t + jettyOut() + 2 * e, 1});
			parts.add(new int[] {x0 - e, z0 - ge, t + 2 * e, depth + jettyOut() + 2 * ge, 0});
			parts.add(new int[] {x1 - (t - 1) - e, z0 - ge, t + 2 * e, depth + jettyOut() + 2 * ge, 0});
		} else {
			int[] o = bodyRoofOrigin();
			parts.add(new int[] {o[0], o[1], width + 2 * (x0 - o[0]), depth + jettyOut() + 2 * (z0 - o[1]), ridgeAlongX ? 1 : 0});
		}
		for (Wing w : wings) {
			if (!w.full) continue;
			int[] b = HouseLayout.wingBox(this, w);
			boolean alongX = w.side == Side.LEFT || w.side == Side.RIGHT;
			int ex = alongX ? ge : e, ez = alongX ? e : ge;
			// 6つ目：本体の屋根の付け根からの高さの差（1階低い・高い棟。R102）
			parts.add(new int[] {b[0] - ex, b[1] - ez, b[2] - b[0] + 1 + 2 * ex, b[3] - b[1] + 1 + 2 * ez, alongX ? 1 : 0, wingCeilingY(w) - ceilingY()});
		}
		return parts;
	}

	/** 本体の屋根（{@link #roofLevels()}）の長方形の西・北のはし {x, z}。 */
	public int[] bodyRoofOrigin() {
		int e = eavesOut(), ge = gableOut();
		return new int[] {x0() - (ridgeAlongX ? ge : e), z0() - (ridgeAlongX ? e : ge)};
	}


	/** 正面の外の飾り（植え込み・明かり・旗・窓の飾り）があるか。 */
	public boolean frontDecor() {
		return wantPlanters || lights || banner || windowBoxes || shutters;
	}

	/** 縁側を置くか（ポーチがあればポーチを先にする）。 */
	public boolean hasEngawa() {
		return engawa && porch == 0;
	}

	/** 正面の外の踏み段（ポーチか、土台がある時の踏み台＋階段）の奥行き。 */
	public int stepsDepth() {
		int landing = porch > 0 ? porch : (foundation > 0 || engawa ? 1 : 0);
		return landing + Math.max(0, foundation - 1);
	}

	public int leftExtent() {
		return Math.max(Math.max(Math.max(Math.max(roofOutX(), wingEaves(true)), wingExt(Side.LEFT)), chimney == Side.LEFT ? 1 : 0), Math.max(extraLeft, towerOut(true)));
	}

	public int rightExtent() {
		return Math.max(Math.max(Math.max(Math.max(roofOutX(), wingEaves(true)), wingExt(Side.RIGHT)), chimney == Side.RIGHT ? 1 : 0), Math.max(extraRight, towerOut(false)));
	}

	/**
	 * 棟の横の軒が本体の外へ出る長さ：後ろ・正面の棟は左右へ、左右の棟は前後へ軒の分だけ出る（角に寄せた時。R98）。
	 * 本体の妻側の出（R95）が軒より短い時に効く。
	 */
	private int wingEaves(boolean xAxis) {
		for (Wing w : wings) {
			if (!w.full) continue;
			boolean across = w.side == Side.BACK || w.side == Side.FRONT;
			if (across == xAxis) return eavesOut();
		}
		return 0;
	}

	/** くっつけた塔が左（右）の壁の外へ出る長さ。 */
	private int towerOut(boolean left) {
		return tower() && attachLeft() == left ? towerGirth() - 1 : 0;
	}

	public int backExtent() {
		return Math.max(Math.max(Math.max(roofOutZ(), wingEaves(false)), wingExt(Side.BACK)), chimney == Side.BACK ? 1 : 0);
	}

	public int frontExtent() {
		int e = Math.max(Math.max(Math.max(roofOutZ(), wingEaves(false)) + jettyOut(), stepsDepth()), 1); // 扉の前1マスはいつも要る
		Wing w = frontWing();
		if (w == null) return e;
		// 正面の棟（R101）：棟の出と屋根。扉が棟の正面にあれば、その前の踏み段も
		return Math.max(e, Math.max(wingExt(Side.FRONT), w.ext + (doorOnWing ? Math.max(1, stepsDepth()) : 0)));
	}

	public int totalWidth() {
		return leftExtent() + width + rightExtent();
	}

	public int totalDepth() {
		return backExtent() + depth + frontExtent();
	}

	/** 本体の西のはし（敷地の真ん中に置く。庭に置く物がある時は、それを避けて寄せる）。 */
	public int x0() {
		return start(site.width(), totalWidth(), extentMinX, extentMaxX) + leftExtent();
	}

	public int z0() {
		return start(site.depth(), totalDepth(), extentMinZ, extentMaxZ) + backExtent();
	}

	/** まわりの箱の始まり：真ん中。{@code min}・{@code max} があれば、その間に収める。 */
	private static int start(int side, int total, int min, int max) {
		int s = (side - total) / 2;
		if (s < min) s = min;
		if (max != Integer.MAX_VALUE && s + total - 1 > max) s = max - total + 1;
		return s;
	}

	public int x1() {
		return x0() + width - 1;
	}

	public int z1() {
		return z0() + depth - 1;
	}

	/** 2階から上の正面の壁（張り出しがあれば {@link #z1()} の1つ前）。 */
	public int zTop() {
		return z1() + jettyOut();
	}

	public int floorY(int k) {
		return foundation + k * (floorHeight + 1);
	}

	public int ceilingY() {
		return floorY(floors);
	}

	/** 屋根の高さの表の 0 段目の y（付け根を上げた分（R97）だけ天井より上）。 */
	public int roofBase() {
		return ceilingY() + 1 + kneeOut();
	}

	/** 屋根の広さ（本体＋軒）の高さの表。西・北のはしは {@link #bodyRoofOrigin()}。 */
	public int[][] roofLevels() {
		int e = eavesOut();
		int[] o = bodyRoofOrigin();
		int[][] lv = Roof.levels(roof, width + 2 * (x0() - o[0]), depth + jettyOut() + 2 * (z0() - o[1]), pitch, ridgeAlongX, ridgeShift(), true);
		if (roof == RoofShape.STEP_GABLE) {
			// 段の破風：棟のはしの軒は出さない（破風の壁が屋根より上に出る。R62）
			for (int i = 0; i < lv.length; i++) {
				for (int j = 0; j < lv[0].length; j++) {
					boolean end = ridgeAlongX ? i < e || i >= lv.length - e : j < e || j >= lv[0].length - e;
					if (end) lv[i][j] = Roof.NONE;
				}
			}
		}
		cap(lv);
		return lv;
	}

	public int roofTopY() {
		if (flatRoof()) return Math.max(roofBase() + falseFrontHeight(), topCeilingY() + 1);
		return roofBase() + Roof.max(mergedRoof()) + (roof == RoofShape.STEP_GABLE ? 1 : 0);
	}

	public int chimneyTopY() {
		return roofBase() + Math.max(1, flatRoof() ? 0 : Roof.max(mergedRoof()));
	}

	/** いちばん上のブロックまでの高さ（段の数。くっつけた塔も入れる）。 */
	public int totalHeight() {
		return Math.max(houseHeight(), tower() ? towerHeight() : 0);
	}

	/** 付ける物を入れない高さ。 */
	public int houseHeight() {
		return Math.max(roofTopY(), chimney != null ? chimneyTopY() : 0) + 1;
	}

	// ---- 付ける物 ----

	public boolean tower() {
		return attach != null && attach.mode() == Attachment.Mode.JOIN;
	}

	public boolean yard() {
		return attach != null && attach.mode() == Attachment.Mode.YARD;
	}

	/** 付ける物を取る。 */
	public void removeAttachment() {
		attach = null;
		attachIndex = 0;
	}

	/** 場所が左（左前・左後ろ）か。 */
	public boolean attachLeft() {
		return attachPlace % 2 == 0;
	}

	/** 場所が前（左前・右前）か。 */
	public boolean attachFront() {
		return attachPlace < 2;
	}

	/** 付ける物の遺伝子 {@code slot}（0 大きさ・1 高さ・2 形の型・3 屋根の型）の値（0〜2）。 */
	private int attachValue(int slot) {
		return switch (slot) {
			case 0 -> attachSize;
			case 1 -> attachHeight;
			case 2 -> attachStyle;
			default -> attachRoof;
		};
	}

	/** 付ける種類の遺伝子の値に読みかえた値（読み方が無ければ {@code fallback}）。 */
	private int reading(int slot, int fallback) {
		Attachable.Reading r = attach.attachable().attachReadings().get(slot);
		return r == null ? fallback : r.values()[attachValue(slot)];
	}

	/** 塔の太さ。 */
	public int towerGirth() {
		return reading(0, 3 + 2 * attachSize);
	}

	/** 塔の平面（0 四角・1 角を落とした四角・2 八角）。 */
	public int towerPlan() {
		return reading(2, attachStyle);
	}

	/** 塔の屋根（塔の遺伝子 {@code roof_shape} と同じ読み方）。 */
	public RoofShape towerRoof() {
		return switch (reading(3, 0)) {
			case 1 -> RoofShape.FLAT;
			case 2 -> RoofShape.GABLE;
			case 3 -> RoofShape.DOME;
			default -> RoofShape.SPIRE;
		};
	}

	/** 塔の箱（共にする壁を含む）：{x0, z0, x1, z1}。 */
	public int[] towerBox() {
		int s = towerGirth();
		int bx0 = attachLeft() ? x0() - s + 1 : x1();
		int bz0 = attachFront() ? z1() - s + 1 : z0();
		return new int[] {bx0, bz0, bx0 + s - 1, bz0 + s - 1};
	}

	/** 塔の上の部屋の床（本体の屋根のてっぺんと同じ・2 上・4 上）。 */
	public int towerRoomY() {
		return roofTopY() + 2 * attachHeight;
	}

	/** 塔のてっぺんの床（上の部屋は高さ 3）。 */
	public int towerTopY() {
		return towerRoomY() + 4;
	}

	public int[][] towerRoofLevels() {
		int s = towerGirth();
		return Roof.levels(towerRoof(), s, s, 1, true);
	}

	public int towerHeight() {
		if (towerRoof() == RoofShape.FLAT) return towerTopY() + 2;
		return towerTopY() + 1 + Roof.max(towerRoofLevels()) + 1;
	}

	/** 庭に置く物の敷地（小屋の敷地の角。付ける種類の最小より小さければ null）。 */
	private Site yardSite() {
		Site min = attach.builder().minSite();
		int w = Math.min(site.width(), YARD_SITE), d = Math.min(site.depth(), YARD_SITE);
		if (w < min.width() || d < min.depth() || site.height() < min.height()) return null;
		return new Site(w, d, site.height());
	}

	/** 庭に置く物の組み立て（付ける物だけの敷地。組み立てられなければ null）。 */
	public Layout yardLayout() {
		int[] key = {attachIndex, attachSize, attachHeight, attachStyle, attachRoof};
		if (!Arrays.equals(key, yardKey)) {
			yardKey = key;
			Site s = yardSite();
			yardLayout = s == null ? null
					: attach.builder().build(attach.attachable().attachGenome(genome, new int[] {attachSize, attachHeight, attachStyle, attachRoof}), s, lookup);
			yardBox = yardLayout == null ? null : box(yardLayout.grid());
		}
		return yardLayout;
	}

	/** 庭に置く物の、ブロックのある所の箱（付ける物だけの敷地の中）：{x0, z0, x1, z1}。無ければ null。 */
	public int[] yardBox() {
		yardLayout();
		return yardBox;
	}

	/** 庭に置く物の箱の、小屋の敷地での西・北のはし：{x, z}。 */
	public int[] yardOrigin() {
		int[] b = yardBox();
		int fw = b[2] - b[0] + 1, fd = b[3] - b[1] + 1;
		return new int[] {attachLeft() ? 0 : site.width() - fw, attachFront() ? site.depth() - fd : 0};
	}

	private static int[] box(RoleGrid g) {
		int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
		g.forEach((x, y, z, cell) -> {
			if (cell.role() == BuildingRole.KEEP) return;
			b[0] = Math.min(b[0], x);
			b[1] = Math.min(b[1], z);
			b[2] = Math.max(b[2], x);
			b[3] = Math.max(b[3], z);
		});
		return b[2] < 0 ? null : b;
	}

	/** 張り出しが付く本体の壁の長さ。 */
	public int sideLength(Side side) {
		return side == Side.BACK || side == Side.FRONT ? width : depth;
	}

	public int wallLength(Wall wall) {
		return wall == Wall.FRONT || wall == Wall.BACK ? width : depth;
	}

	public static Wall wallOf(Side side) {
		return switch (side) {
			case LEFT -> Wall.LEFT;
			case RIGHT -> Wall.RIGHT;
			case BACK -> Wall.BACK;
			case FRONT -> Wall.FRONT;
		};
	}

	/**
	 * 階段が入る広さか（奥の壁に沿って、上り口＋段の数（階の高さ＋1）＋両はしの壁）。
	 * 3階より上があれば、2階のはしご（西の壁の奥の隅）の下に段がかからないよう、もう1マス要る。
	 */
	public boolean stairsFit() {
		return floors >= 2 && width >= floorHeight + (floors >= 3 ? 5 : 4);
	}

	/** 折り返し階段の、1つ目の上りの段の数（R117）。 */
	public int switchbackRun() {
		return (floorHeight + 1) / 2;
	}

	/**
	 * 折り返し階段が入る広さか（R117）。奥の壁に沿って上り口＋1つ目の上り＋踊り場＋西の壁。3階より上があれば、はしごの列も空ける。
	 * 奥行きは、階段の2列と歩く列が要る。
	 */
	public boolean switchbackFit() {
		return floors >= 2 && width >= switchbackRun() + (floors >= 3 ? 5 : 4) && depth >= 5;
	}

	/** 階段のいちばん西のマスの、奥の壁のはしからの番号（奥の張り出しの出入口はこれより西に置く）。 */
	public int stairWestAlong() {
		return switchback ? width - 3 - switchbackRun() : width - 3 - floorHeight;
	}

	/** 階 {@code floor} に、はしごがあるか（はしごは西の壁の奥の隅）。 */
	public boolean ladderOn(int floor) {
		return floor < floors - 1 && (floor > 0 || !stairs);
	}

	/**
	 * 扉の場所を、扉の場所の遺伝子と今の幅から決める（角にしない）。正面の棟（R101）があれば、本体の正面の棟にかからない所の中で読みかえる。
	 * 空きが 3 マスより狭ければ、棟の正面の真ん中にする（Q69）。
	 */
	public void updateDoor() {
		doorOnWing = false;
		Wing fw = frontWing();
		if (fw == null) {
			doorAlong = Math.max(1, Math.min(width - 2, doorIn(1, width - 2)));
			return;
		}
		// 空いた所：棟の左（1〜棟の壁の 1つ前）と右（棟の壁の 1つ後ろ〜幅 − 2）
		int l0 = 1, l1 = fw.offset - 1, r0 = fw.offset + fw.len, r1 = width - 2;
		boolean left = l1 - l0 + 1 >= 3, right = r1 - r0 + 1 >= 3;
		if (!left && !right) {
			doorOnWing = true;
			doorAlong = fw.offset + fw.len / 2;
			return;
		}
		boolean useLeft = switch (doorPos) {
			case 1 -> left;
			case 2 -> !right;
			default -> left && (!right || l1 - l0 >= r1 - r0);
		};
		doorAlong = useLeft ? doorIn(l0, l1) : doorIn(r0, r1);
	}

	/** 扉の場所の遺伝子を、{@code lo}〜{@code hi} の中で読む。 */
	private int doorIn(int lo, int hi) {
		int n = hi - lo + 2; // 前の版の読み方（幅 − 1 を 4 で分ける）と同じになるように
		return switch (doorPos) {
			case 1 -> lo - 1 + n / 4;
			case 2 -> hi + 1 - n / 4;
			default -> lo - 1 + n / 2;
		};
	}

	/** ポーチの幅（扉を真ん中に、本体の幅に収める）の西のはし（本体のはしからの番号）。 */
	public int porchStart() {
		int pw = porchWidth();
		return Math.max(0, Math.min(width - pw, doorAlong - pw / 2));
	}

	public int porchWidth() {
		return Math.min(width, width >= 7 ? 5 : 3);
	}

	/** 窓・植え込み・張り出しの出入口を、今の形から素直に並べる（直す前。重なりは直す決まりが直す）。 */
	public void placeOpenings() {
		windows.clear();
		for (int k = 0; k < floors; k++) {
			for (Wall wall : Wall.values()) {
				int len = wallLength(wall);
				int room = len - 2;
				int n = (room + windowGap) / (windowWidth + windowGap);
				if (n <= 0) continue;
				int used = n * windowWidth + (n - 1) * windowGap;
				int a = 1 + (room - used) / 2;
				for (int i = 0; i < n; i++) windows.add(new Window(wall, k, a + i * (windowWidth + windowGap), windowWidth, windowHeight));
			}
		}
		planters.clear();
		if (wantPlanters) for (int a = 0; a < width; a++) planters.add(a);
		for (Wing w : wings) w.opening = w.offset + w.len / 2;
		chimneyAlong = chimney == Side.BACK ? width - 2 : 1;
	}
}
