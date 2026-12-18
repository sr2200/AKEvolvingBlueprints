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
 * 層を重ねる作り（段階12、design.md 2.17「種類を増やす土台」）。五重塔・天守・楼閣が使う。
 * 四角い箱（層）を上ほど細く重ね、各層の上のまわりに張り出す屋根（裳階のような、まわりだけの屋根）を、いちばん上の層には屋根を付ける。
 * 下に石垣（下が太く上が細い、段ごとに1マスずつ内へ入る土台）を置ける。正面はいつも南（z の大きい方）。
 * 入れる部屋はいちばん下の層だけ（上の層は閉じた屋根裏）。
 */
public final class TieredLayout implements LayoutBuilder {
	public static final String ID = "tiered";
	public static final Site MIN_SITE = new Site(7, 7, 8);
	/** 層の一辺の最小。 */
	static final int MIN_TIER = 3;
	static final int MAX_PITCH = 3;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("size", "shape", 5, 15, 9),
			GeneSpec.of("tier_count", "shape", 1, 7, 3),
			GeneSpec.of("tier_shrink", "shape", 0, 3, 1),
			GeneSpec.of("tier_height", "shape", 3, 6, 4),
			GeneSpec.of("stone_base", "shape", 0, 6, 0),
			new GeneSpec("tier_roof", "roof", 0, 2, 0, true),
			GeneSpec.of("roof_pitch", "roof", 0, MAX_PITCH, 1),
			GeneSpec.of("eaves", "roof", 1, 2, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			GeneSpec.of("window_gap", "openings", 2, 4, 2)),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(GeneSpec.of("finial", "decoration", 0, 1, 1),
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

	/** 層を重ねた建物を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		/** いちばん下の層の一辺（奇数）。 */
		public int size;
		public int tiers;
		/** 上の層ほど、片側で何マス細くするか。 */
		public int shrink;
		/** 層の壁の高さ（床の上から）。 */
		public int tierHeight;
		/** 石垣の段の数（0 なら石垣なし）。 */
		public int stoneBase;
		/** いちばん上の屋根（0 寄棟・1 入母屋・2 とんがり）。 */
		public int roofShape;
		public int pitch;
		/** 屋根の張り出し。 */
		public int eaves;
		public boolean roofTrim;
		public int windowGap;
		public boolean finial;
		public boolean lights;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			size = odd(gene(g, "size", 9, MIN_TIER, Site.MAX_SIDE));
			tiers = gene(g, "tier_count", 3, 1, 7);
			shrink = gene(g, "tier_shrink", 1, 0, 3);
			tierHeight = gene(g, "tier_height", 4, 3, 8);
			stoneBase = gene(g, "stone_base", 0, 0, 8);
			roofShape = Math.floorMod(g.get("tier_roof", 0), 3);
			pitch = gene(g, "roof_pitch", 1, 0, MAX_PITCH);
			eaves = gene(g, "eaves", 1, 0, 2);
			roofTrim = g.get("roof_trim", 0) > 0;
			windowGap = gene(g, "window_gap", 2, 2, 4);
			finial = g.get("finial", 1) > 0;
			lights = g.get("lights", 0) > 0;
		}

		private static int odd(int v) {
			return v % 2 == 0 ? v - 1 : v;
		}

		RoofShape topShape() {
			return switch (roofShape) {
				case 1 -> RoofShape.HIP_GABLE;
				case 2 -> RoofShape.SPIRE;
				default -> RoofShape.HIP;
			};
		}

		/** 層 {@code t} の一辺。 */
		public int side(int t) {
			return size - 2 * shrink * t;
		}

		/** 石垣の上の平らな所の一辺（いちばん下の層のまわりに、屋根の張り出し＋1 の余り）。 */
		int platform() {
			return size + 2 * (eaves + 1);
		}

		/** 横の広さ（石垣があれば石垣のいちばん下、無ければ屋根の張り出しまで）。 */
		public int footprint() {
			return stoneBase > 0 ? platform() + 2 * stoneBase : size + 2 * eaves;
		}

		/** 層 {@code t} の床の段。 */
		public int floorY(int t) {
			return stoneBase + t * (tierHeight + 1);
		}

		/** まわりの屋根の高さの表（層 {@code t} の上。いちばん上の層はその屋根）。次の層の下は -1。 */
		int[][] levels(int t) {
			int rw = side(t) + 2 * eaves;
			if (t == tiers - 1) return Roof.levels(topShape(), rw, rw, pitch, true);
			int[][] lv = Roof.levels(RoofShape.HIP, rw, rw, pitch, true);
			int in = eaves + shrink, next = side(t + 1);
			for (int i = 0; i < rw; i++) for (int j = 0; j < rw; j++) if (i >= in && i < in + next && j >= in && j < in + next) lv[i][j] = Roof.NONE;
			return lv;
		}

		/** 屋根のてっぺんの段（上の飾りを除く）。 */
		int roofTop() {
			int t = tiers - 1;
			return floorY(t) + tierHeight + 1 + Roof.max(levels(t));
		}

		/** 建物のいちばん上の段（上の飾りを含む）。 */
		public int topY() {
			return roofTop() + (finial && hasPeak() ? 2 : 0);
		}

		/** いちばん上の屋根に、真ん中の1マスのてっぺんがあるか。 */
		boolean hasPeak() {
			return roofShape != 1;
		}

		/** 敷地に合わせる（横 → 高さ）。直した決まりの名前を返す。 */
		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int side = Math.min(site.width(), site.depth());
			boolean wide = false;
			for (int guard = 0; guard < 100 && footprint() > side; guard++) {
				wide = true;
				if (stoneBase > 0) stoneBase--;
				else if (eaves > 1) eaves--;
				else if (size > MIN_TIER + 2) size -= 2;
				else if (eaves > 0) eaves--;
				else break;
			}
			// いちばん上の層が細くなりすぎない：細くする数 → 層の数を減らす
			for (int guard = 0; guard < 20 && side(tiers - 1) < MIN_TIER; guard++) {
				wide = true;
				if (shrink > 0 && size - 2 * (shrink - 1) * (tiers - 1) >= MIN_TIER && tiers > 1) shrink--;
				else if (tiers > 1) tiers--;
				else break;
			}
			if (wide) fixes.add("fit_site");
			boolean tall = false;
			for (int guard = 0; guard < 100 && topY() > site.height() - 1; guard++) {
				tall = true;
				if (tierHeight > 3) tierHeight--;
				else if (pitch < MAX_PITCH && Roof.max(levels(tiers - 1)) > 0) pitch++;
				else if (finial) finial = false;
				else if (stoneBase > 0) stoneBase--;
				else if (tiers > 1) tiers--;
				else if (roofShape == 2) roofShape = 0; // とんがり → 寄棟
				else if (size > MIN_TIER + 2) size -= 2;
				else if (eaves > 0) eaves--;
				else break;
			}
			if (tall) fixes.add("fit_height");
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
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int cx = site.width() / 2, cz = site.depth() / 2;
		int e = p.eaves;

		// 石垣：段 k（0〜段の数）の一辺は、平らな所の一辺 ＋ 2×(段の数 − k)。外まわりの1周だけ置く（中は閉じた空き）。正面の真ん中に石の階段
		int sb = p.stoneBase;
		int frontZ;
		if (sb > 0) {
			int pl = p.platform();
			for (int k = 0; k <= sb; k++) {
				int half = (pl + 2 * (sb - k)) / 2;
				for (int x = cx - half; x <= cx + half; x++) {
					for (int z = cz - half; z <= cz + half; z++) {
						boolean rim = Math.abs(x - cx) == half || Math.abs(z - cz) == half;
						if (rim || k == sb) g.set(x, k, z, FOUNDATION);
					}
				}
			}
			for (int k = 1; k <= sb; k++) {
				int z = cz + pl / 2 + (sb - k);
				for (int x = cx - 1; x <= cx + 1; x++) g.set(x, k, z, Cell.of(BASE_STAIR, Dir.NORTH));
			}
			frontZ = cz + pl / 2 + sb + 1;
		} else {
			frontZ = cz + p.side(0) / 2 + 1;
		}

		// 層：床・壁・角の柱・中の空気
		List<Pos> room = new ArrayList<>();
		List<Pos> inside = new ArrayList<>();
		for (int t = 0; t < p.tiers; t++) {
			int s = p.side(t), h = s / 2, fy = p.floorY(t);
			for (int x = cx - h; x <= cx + h; x++) {
				for (int z = cz - h; z <= cz + h; z++) {
					g.set(x, fy, z, t == 0 && sb == 0 ? FOUNDATION : FLOOR);
					boolean edgeX = Math.abs(x - cx) == h, edgeZ = Math.abs(z - cz) == h;
					for (int y = fy + 1; y <= fy + p.tierHeight; y++) {
						if (edgeX && edgeZ) g.set(x, y, z, FRAME);
						else if (edgeX || edgeZ) g.set(x, y, z, WALL);
						else {
							g.set(x, y, z, AIR);
							inside.add(new Pos(x, y, z));
							if (t == 0 && y == fy + 1) room.add(new Pos(x, y, z));
						}
					}
				}
			}
		}
		// 層の間の床（下の層の全部を覆う。上の層の床にもなる）と、まわりの屋根。いちばん上は屋根の下を空気にする
		for (int t = 0; t < p.tiers; t++) {
			int s = p.side(t), h = s / 2, base = p.floorY(t) + p.tierHeight + 1;
			int[][] lv = p.levels(t);
			int rx0 = cx - h - e, rz0 = cz - h - e;
			if (t < p.tiers - 1) {
				for (int x = cx - h; x <= cx + h; x++) for (int z = cz - h; z <= cz + h; z++) g.set(x, base, z, FLOOR);
			} else {
				for (int i = 0; i < lv.length; i++) {
					for (int j = 0; j < lv.length; j++) {
						int x = rx0 + i, z = rz0 + j;
						if (Math.abs(x - cx) > h || Math.abs(z - cz) > h) continue;
						boolean wall = Math.abs(x - cx) == h || Math.abs(z - cz) == h;
						for (int y = base; y < base + lv[i][j]; y++) {
							// 壁の上は屋根まで壁でふさぐ。中は屋根裏の空気
							g.set(x, y, z, wall ? WALL : AIR);
							if (!wall) inside.add(new Pos(x, y, z));
						}
					}
				}
			}
			Roof.place(g, rx0, rz0, lv, base, t == p.tiers - 1 ? p.topShape() : RoofShape.HIP);
			if (p.roofTrim) Roof.trim(g, rx0, rz0, lv, base);
			// 明かり：屋根の四隅の下に吊るす
			if (p.lights && e > 0) {
				for (int[] c : new int[][] {{0, 0}, {lv.length - 1, 0}, {0, lv.length - 1}, {lv.length - 1, lv.length - 1}}) {
					int x = rx0 + c[0], z = rz0 + c[1], y = base + lv[c[0]][c[1]] - 1;
					if (open(g, x, y, z)) g.set(x, y, z, DECOR_LAMP_HANGING);
				}
			}
		}
		Roof.matchVanilla(g);
		// 上の飾り：てっぺんに細い柱
		if (p.finial && p.hasPeak()) {
			int top = p.roofTop();
			for (int y = top + 1; y <= top + 2; y++) if (g.inBounds(cx, y, cz)) g.set(cx, y, cz, FENCE);
		}

		// 扉（いちばん下の層の正面の真ん中）と、窓（外が空いている所だけ）
		int fy0 = p.floorY(0), front = cz + p.side(0) / 2;
		g.set(cx, fy0 + 1, front, Cell.of(DOOR_LOWER, Dir.SOUTH));
		g.set(cx, fy0 + 2, front, Cell.of(DOOR_UPPER, Dir.SOUTH));
		for (int t = 0; t < p.tiers; t++) {
			int s = p.side(t), h = s / 2, wy = p.floorY(t) + Math.min(2, p.tierHeight - 1);
			for (Dir d : Dir.values()) {
				for (int k = -h + 1; k <= h - 1; k++) {
					if (Math.floorMod(k, p.windowGap) != 0) continue;
					int x = d.dx() != 0 ? cx + d.dx() * h : cx + k, z = d.dz() != 0 ? cz + d.dz() * h : cz + k;
					if (t == 0 && d == Dir.SOUTH && Math.abs(x - cx) <= 1) continue; // 扉のまわり
					if (g.role(x, wy, z) != WALL) continue;
					if (!open(g, x + d.dx(), wy, z + d.dz())) continue;
					g.set(x, wy, z, Cell.of(WINDOW, d));
				}
			}
		}

		WallMix.apply(g, p.wallMix, p.materials, fy0 + 1);
		Weathering.apply(g, p.weathering, p.materials);
		DecorSupport.prune(g);
		return new Layout(g, new Pos(cx, 1, Math.min(site.depth() - 1, frontZ)), List.of(room), inside, p.materials, fixes);
	}

	/** 格子の中で、ブロックを置かない所か。 */
	private static boolean open(RoleGrid g, int x, int y, int z) {
		return g.inBounds(x, y, z) && g.role(x, y, z) instanceof BuildingRole r && r.open();
	}
}
