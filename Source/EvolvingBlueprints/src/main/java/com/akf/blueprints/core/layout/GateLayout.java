package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 門の組み立て（R50、design.md 2.16）。正面（南）から奥（北）へ通り抜ける。幅は壁の長さ。
 * 西から：塀・わき（壁・太い柱・塔）・開口・わき・塀。塔は中にはしご、階は門の上の高さと、そこから4段ごと。
 * 部屋：奥の地面（通り抜けられる）・塔の各階・上の通路（塔から行ける時）。
 */
public final class GateLayout implements LayoutBuilder {
	public static final String ID = "gate";
	public static final Site MIN_SITE = new Site(7, 3, 6);
	static final int MAX_PITCH = 6;
	static final int STORY = 4;
	static final int MIN_OPENING = 3;
	static final int MIN_OPENING_HEIGHT = 3;
	static final int MIN_TOWER = 3;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("opening", "shape", 3, 9, 5),
			GeneSpec.of("opening_height", "shape", 3, 7, 4),
			GeneSpec.of("thickness", "shape", 1, 3, 2),
			new GeneSpec("towers", "shape", 0, 2, 2, true),
			GeneSpec.of("tower_girth", "shape", 3, 7, 5).withActiveIf(new GeneSpec.ActiveIf("towers", 1)),
			GeneSpec.of("tower_height", "shape", 0, 3, 1).withActiveIf(new GeneSpec.ActiveIf("towers", 1)),
			GeneSpec.of("wall_wing", "shape", 0, 4, 0),
			new GeneSpec("roof_shape", "roof", 0, 2, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			new GeneSpec("arch", "openings", 0, 1, 1, true),
			GeneSpec.of("doors", "openings", 0, 1, 0),
			GeneSpec.of("slit_gap", "openings", 2, 5, 3).withActiveIf(new GeneSpec.ActiveIf("towers", 2))),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(GeneSpec.of("walkway", "decoration", 0, 1, 1),
					GeneSpec.of("banner", "decoration", 0, 1, 0),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
					GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 門を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int opening;
		public int openingHeight;
		public int thickness;
		/** 両わき（0 壁だけ・1 太い柱・2 塔）。 */
		public int towers;
		public int towerGirth;
		public int towerHeight;
		public int wing;
		/** 屋根（0 平ら（ぎざぎざ）・1 門の上に切妻・2 塔の上だけとんがり）。 */
		public int roof;
		public int pitch;
		public boolean roofTrim;
		public boolean arch;
		public boolean doors;
		public int slitGap;
		public boolean walkway;
		public boolean banner;
		public boolean lights;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			opening = gene(g, "opening", 5, 1, Site.MAX_SIDE);
			openingHeight = gene(g, "opening_height", 4, MIN_OPENING_HEIGHT, Site.MAX_HEIGHT);
			thickness = gene(g, "thickness", 2, 1, Site.MAX_SIDE);
			towers = Math.floorMod(g.get("towers", 2), 3);
			towerGirth = gene(g, "tower_girth", 5, MIN_TOWER, Site.MAX_SIDE);
			towerHeight = gene(g, "tower_height", 1, 0, Site.MAX_HEIGHT / STORY);
			wing = gene(g, "wall_wing", 0, 0, Site.MAX_SIDE);
			roof = Math.floorMod(g.get("roof_shape", 0), 3);
			pitch = gene(g, "roof_pitch", 1, 1, MAX_PITCH);
			roofTrim = g.get("roof_trim", 0) > 0;
			arch = Math.floorMod(g.get("arch", 1), 2) == 1;
			doors = g.get("doors", 0) > 0;
			slitGap = gene(g, "slit_gap", 3, 2, 8);
			walkway = g.get("walkway", 1) > 0;
			banner = g.get("banner", 0) > 0;
			lights = g.get("lights", 0) > 0;
		}

		/** わきの幅。 */
		int side() {
			return towers == 0 ? 2 : towerGirth;
		}

		int totalWidth() {
			return 2 * wing + 2 * side() + opening;
		}

		/** 門の壁の、奥行きの全体（壁・塔・通路のいちばん厚い所）。 */
		int structureDepth() {
			return Math.max(Math.max(thickness, towers > 0 ? towerGirth : 0), walkway ? 3 : 0);
		}

		/** 門の壁のいちばん上の段（開口の上に1段）。 */
		int wallTop() {
			return openingHeight + 1;
		}

		boolean spire() {
			return roof == 2 && towers > 0;
		}

		/** 塔の、門の壁の上の階の数（とんがりの時は1つ多い。屋根の下の部屋）。 */
		int towerStories() {
			return towerHeight + (spire() ? 1 : 0);
		}

		/** 塔のいちばん上の床（平らなら屋上、とんがりなら屋根の下の天井）。太い柱は柱のてっぺん。 */
		int towerTop() {
			return towers == 2 ? wallTop() + STORY * towerStories() : wallTop() + towerHeight;
		}

		int[][] spireLevels() {
			return Roof.levels(RoofShape.SPIRE, towerGirth, towerGirth, pitch, true);
		}

		/** 門の上の切妻の高さの表（x が棟の向き）。 */
		int[][] gableLevels() {
			return Roof.levels(RoofShape.GABLE, spanWidth() + 2 * gableEave(), thickness + 2, pitch, true);
		}

		/** 門の壁の、開口の上の長さ（わきが壁だけなら、わきを入れる）。 */
		int spanWidth() {
			return towers == 0 ? opening + 2 * side() : opening;
		}

		int gableEave() {
			return towers == 0 && wing == 0 && totalWidth() + 2 <= site.width() ? 1 : 0;
		}

		int topY() {
			int top = roof == 1 ? wallTop() + 1 + Roof.max(gableLevels()) : wallTop() + 1;
			if (towers > 0) top = Math.max(top, towerTop() + 1 + (spire() ? Roof.max(spireLevels()) : 0));
			return top;
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			if (roof == 1) walkway = false; // 切妻の下は通路にしない
			boolean siteChanged = false;
			for (int guard = 0; guard < 200; guard++) {
				boolean wide = totalWidth() > site.width(), deep = structureDepth() > site.depth() - 2;
				if (!wide && !deep) break;
				siteChanged = true;
				// 塀 → 通路（通路だけが厚い時）→ 塔の太さ → 開口 → 門の厚み → 通路 → わきを壁だけに
				if (wide && wing > 0) wing--;
				else if (deep && walkway && Math.max(thickness, towers > 0 ? towerGirth : 0) < 3) walkway = false;
				else if (towers > 0 && towerGirth > MIN_TOWER) towerGirth--;
				else if (wide && opening > MIN_OPENING) opening--;
				else if (deep && thickness > 1) thickness--;
				else if (deep && walkway) walkway = false;
				else if (towers > 0) towers = 0;
				else break;
			}
			if (siteChanged) fixes.add("fit_site");
			boolean changed = false;
			for (int guard = 0; guard < Site.MAX_HEIGHT * 2 && topY() > site.height() - 1; guard++) {
				changed = true;
				boolean pitched = roof == 1 ? Roof.max(gableLevels()) > 0 : spire() && Roof.max(spireLevels()) > 0;
				if (pitched && pitch < MAX_PITCH) pitch++;
				else if (towerHeight > 0) towerHeight--;
				else if (openingHeight > MIN_OPENING_HEIGHT) openingHeight--;
				else if (roof != 0) roof = 0;
				else break;
			}
			if (changed) fixes.add("fit_height");
			return fixes;
		}
	}

	public Plan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		Plan p = new Plan(genome, site, materials);
		fixes.addAll(p.fit());
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		Plan p = plan(genome, site, materials, fixes);
		int depth = site.depth(), side = p.side(), oh = p.openingHeight, wh = p.wallTop();
		RoleGrid g = new RoleGrid(site.width(), site.height(), depth, KEEP);
		int xa = (site.width() - p.totalWidth()) / 2;
		int sl0 = xa + p.wing, sl1 = sl0 + side - 1, o0 = sl1 + 1, o1 = o0 + p.opening - 1, sr0 = o1 + 1, sr1 = sr0 + side - 1;
		int sd = p.structureDepth(), zs0 = (depth - sd) / 2, zc = zs0 + (sd - 1) / 2;
		int zw0 = zc - (p.thickness - 1) / 2, zw1 = zw0 + p.thickness - 1;
		int tz0 = zc - (p.towerGirth - 1) / 2, tz1 = tz0 + p.towerGirth - 1;
		int wx0 = p.towers == 0 ? sl0 : o0, wx1 = p.towers == 0 ? sr1 : o1, cxo = o0 + p.opening / 2;

		// 通り道の敷石（正面から奥まで）
		for (int x = o0; x <= o1; x++) for (int z = 0; z < depth; z++) g.set(x, 0, z, FOUNDATION);
		// 門の壁（開口をあける）・塀
		for (int z = zw0; z <= zw1; z++) {
			for (int x = wx0; x <= wx1; x++) {
				g.set(x, 0, z, FOUNDATION);
				boolean jamb = p.towers == 0 && (x == sl1 || x == sr0);
				for (int y = 1; y <= wh; y++) g.set(x, y, z, x >= o0 && x <= o1 && y <= oh ? AIR : jamb ? FRAME : WALL);
			}
			for (int i = 0; i < p.wing; i++) {
				for (int x : new int[] {xa + i, sr1 + 1 + i}) {
					g.set(x, 0, z, FOUNDATION);
					for (int y = 1; y <= oh; y++) g.set(x, y, z, WALL);
					if ((x - xa) % 2 == 0) g.set(x, oh + 1, z, ACCENT);
				}
			}
			if (p.arch && p.opening >= MIN_OPENING) {
				g.set(o0, oh, z, Cell.of(BRACKET, Dir.WEST));
				g.set(o1, oh, z, Cell.of(BRACKET, Dir.EAST));
			}
		}
		if (p.doors) for (int x = o0; x <= o1; x++) g.set(x, 1, zw0, Cell.of(FENCE_GATE, Dir.NORTH));

		List<List<Pos>> rooms = new ArrayList<>();
		List<Pos> north = new ArrayList<>();
		for (int x = o0; x <= o1; x++) north.add(new Pos(x, 1, 0));
		rooms.add(north);

		// 両わき：太い柱か塔
		for (int s = 0; s < 2 && p.towers > 0; s++) {
			boolean left = s == 0;
			int bx0 = left ? sl0 : sr0, bx1 = bx0 + side - 1;
			if (p.towers == 1) pillar(g, p, bx0, bx1, tz0, tz1);
			else rooms.addAll(tower(g, p, left, bx0, bx1, tz0, tz1, zc));
		}

		// 門の上：通路（床と手すり）か、ぎざぎざの塀か、切妻
		if (p.walkway) {
			for (int x = wx0; x <= wx1; x++) {
				for (int z = zc - 1; z <= zc + 1; z++) g.set(x, wh, z, FLOOR);
				for (int z : new int[] {zc - 1, zc + 1}) {
					if (p.roof == 0) {
						if ((x - wx0) % 2 == 0) g.set(x, wh + 1, z, ACCENT);
					} else {
						g.set(x, wh + 1, z, FENCE);
					}
				}
			}
			if (p.towers == 2) {
				List<Pos> walk = new ArrayList<>();
				for (int x = wx0; x <= wx1; x++) walk.add(new Pos(x, wh + 1, zc));
				rooms.add(walk);
			}
		} else if (p.roof == 1) {
			int e = p.gableEave();
			int[][] lv = p.gableLevels();
			Roof.place(g, wx0 - e, zw0 - 1, lv, wh + 1, RoofShape.GABLE);
			if (p.roofTrim) Roof.trim(g, wx0 - e, zw0 - 1, lv, wh + 1);
		} else {
			for (int x = wx0; x <= wx1; x++) {
				if ((x - wx0) % 2 != 0) continue;
				g.set(x, wh + 1, zw1, ACCENT);
				if (zw0 != zw1) g.set(x, wh + 1, zw0, ACCENT);
			}
		}

		// 飾り：開口の上の旗（正面）、開口の両わきの明かり
		if (p.banner && Roof.open(g, cxo, wh, zw1 + 1)) g.set(cxo, wh, zw1 + 1, Cell.of(DECOR_BANNER, Dir.SOUTH));
		if (p.lights) {
			int front = p.towers > 0 ? Math.max(tz1, zw1) : zw1;
			for (int x : new int[] {o0 - 1, o1 + 1}) if (g.inBounds(x, 2, front + 1) && Roof.open(g, x, 2, front + 1)) g.set(x, 2, front + 1, Cell.of(DECOR_LIGHT, Dir.SOUTH));
		}

		WallMix.apply(g, p.wallMix, p.materials, 1);
		Weathering.apply(g, p.weathering, p.materials);
		DecorSupport.prune(g);
		return new Layout(g, new Pos(cxo, 1, depth - 1), rooms, List.of(), p.materials, fixes);
	}

	/** 太い柱：中まで詰めた箱。上はぎざぎざか、とんがり。 */
	private static void pillar(RoleGrid g, Plan p, int x0, int x1, int z0, int z1) {
		int top = p.towerTop();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
				g.set(x, 0, z, FOUNDATION);
				for (int y = 1; y <= top; y++) g.set(x, y, z, ex && ez ? FRAME : WALL);
			}
		}
		top(g, p, x0, x1, z0, z1, top);
	}

	/** 塔：箱の中に部屋。はしごは外側の壁、扉は通り道の側。部屋の位置の並びを返す。 */
	private static List<List<Pos>> tower(RoleGrid g, Plan p, boolean left, int x0, int x1, int z0, int z1, int zc) {
		int wh = p.wallTop(), top = p.towerTop(), stories = p.towerStories();
		List<Integer> floors = new ArrayList<>();
		for (int k = 0; k < stories; k++) floors.add(wh + STORY * k);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1, edge = ex || ez;
				g.set(x, 0, z, edge ? FOUNDATION : FLOOR);
				for (int y = 1; y < top; y++) g.set(x, y, z, edge ? (ex && ez ? FRAME : WALL) : AIR);
				for (int y : floors) g.set(x, y, z, edge ? FRAME : FLOOR);
				g.set(x, top, z, edge ? FRAME : FLOOR);
			}
		}
		// 細い窓（正面と奥の面の真ん中）
		int mid = (x0 + x1) / 2;
		for (int y = 2; y < top; y += p.slitGap) {
			if (floors.contains(y)) continue;
			if (g.role(mid, y, z1) == WALL) g.set(mid, y, z1, Cell.of(WINDOW, Dir.SOUTH));
			if (g.role(mid, y, z0) == WALL) g.set(mid, y, z0, Cell.of(WINDOW, Dir.NORTH));
		}
		// はしご（外側の壁に沿って、屋上か、いちばん上の階まで）
		int lx = left ? x0 + 1 : x1 - 1, ladderTop = p.spire() ? floors.getLast() : top;
		for (int y = 1; y <= ladderTop; y++) g.set(lx, y, zc, Cell.of(LADDER, left ? Dir.EAST : Dir.WEST));
		// 扉（通り道の側）と、通路への出入口
		int ix = left ? x1 : x0;
		Dir in = left ? Dir.EAST : Dir.WEST;
		g.set(ix, 1, zc, Cell.of(DOOR_LOWER, in));
		g.set(ix, 2, zc, Cell.of(DOOR_UPPER, in));
		if (p.walkway && stories > 0) {
			g.set(ix, wh + 1, zc, AIR);
			g.set(ix, wh + 2, zc, AIR);
		}
		top(g, p, x0, x1, z0, z1, top);
		if (p.walkway && stories == 0) g.set(ix, top + 1, zc, AIR); // 屋上から通路へ

		List<List<Pos>> rooms = new ArrayList<>();
		List<Integer> levels = new ArrayList<>();
		levels.add(0);
		levels.addAll(floors);
		if (!p.spire()) levels.add(top);
		for (int y : levels) {
			List<Pos> room = new ArrayList<>();
			for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) room.add(new Pos(x, y + 1, z));
			rooms.add(room);
		}
		return rooms;
	}

	/** 柱・塔の上：とんがりの屋根か、ぎざぎざ。 */
	private static void top(RoleGrid g, Plan p, int x0, int x1, int z0, int z1, int top) {
		if (p.spire()) {
			int[][] lv = p.spireLevels();
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
					for (int y = top + 1; y <= top + lv[x - x0][z - z0]; y++) g.set(x, y, z, edge ? WALL : AIR);
				}
			}
			Roof.place(g, x0, z0, lv, top + 1, RoofShape.SPIRE);
			if (p.roofTrim) Roof.trim(g, x0, z0, lv, top + 1);
			return;
		}
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if ((x == x0 || x == x1 || z == z0 || z == z1) && ((x + z) & 1) == 0) g.set(x, top + 1, z, ACCENT);
			}
		}
	}
}
